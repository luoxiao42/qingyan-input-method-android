// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.util.HashMap;
import java.util.Map;

// Offline Chinese-English mixed codebook + arbitrary Han prefix/suffix composition.
// Never feeds Latin letters back into the Han decoder.
final class Mixed {
    private static final class Book {
        // Exact 26-key phrases are not Latin tokens. Keep them out of the
        // substring, prefix-completion, speech and nine-key indexes.
        final HashMap<String, String> phrases = new HashMap<>();
        final HashMap<String, String> digits = new HashMap<>();
        final HashMap<String, String> terms = new HashMap<>();
        final java.util.HashSet<String> ambiguous = new java.util.HashSet<>();
        String[] sortedKeys = new String[0];
        int[] order;
        String[] sortedDisplays = new String[0];
    }

    private static volatile Book active = new Book();

    static void load(java.io.InputStream source) throws java.io.IOException {
        load(source, null);
    }

    static void load(java.io.InputStream source, java.io.InputStream phrases) throws java.io.IOException {
        Book book = new Book();
        java.util.ArrayList<String[]> ordered = new java.util.ArrayList<>(512);
        boolean[] sorted = {true};
        String[] prevKey = {null};
        English.rows(source, 3, row -> {
            book.terms.put(row[0], row[1]);
            if (prevKey[0] != null && prevKey[0].compareTo(row[0]) > 0) sorted[0] = false;
            prevKey[0] = row[0];
            ordered.add(row);
            String key=row[0];
            if(key.length()>=4 || " ai ok ui id pr os api usb pdf ppt app git gpt ".contains(" "+key+" ")) {
                StringBuilder digits=new StringBuilder();
                for(int i=0;i<key.length();i++) {
                    int letter=key.charAt(i)-'a';
                    if(letter<0 || letter>=26) return;
                    digits.append("22233344455566677778889999".charAt(letter));
                }
                book.digits.putIfAbsent(digits.toString(),row[1]);
            }
            if (row[2].equals("1")) book.ambiguous.add(row[0]);
        });
        if (!sorted[0]) ordered.sort(java.util.Comparator.comparing(r -> r[0]));
        int n = ordered.size();
        book.sortedKeys = new String[n];
        book.sortedDisplays = new String[n];
        book.order = new int[n];
        for (int i = 0; i < n; i++) {
            String[] r = ordered.get(i);
            book.sortedKeys[i] = r[0];
            book.sortedDisplays[i] = r[1];
        }
        int rank = 0;
        for (String key : book.terms.keySet())
            book.order[java.util.Arrays.binarySearch(book.sortedKeys, key)] = rank++;
        if (phrases != null) English.rows(phrases, 3, row -> {
            book.phrases.put(row[0], row[1]);
            if (row[2].equals("1")) book.ambiguous.add(row[0]);
        });
        active = book;
    }

    static String displayTerm(String key) { return active.terms.get(key); }
    static boolean exactTerm(String raw) {
        Book book = active;
        return book.terms.containsKey(raw) ||
                (book.phrases.containsKey(raw) && !book.ambiguous.contains(raw));
    }

    static String[] addNine(String digits,String[] pairs) {
        String term=active.digits.get(digits);
        if(term==null) return pairs;
        for(int i=0;i<pairs.length;i+=2) if(term.equals(pairs[i])) return pairs;
        int at=Math.min(4,pairs.length);
        String[] out=java.util.Arrays.copyOf(pairs,Math.min(32,pairs.length+2));
        System.arraycopy(pairs,at,out,at+2,out.length-at-2);
        out[at]=term; out[at+1]="";
        return out;
    }

    private static final HashMap<String, String> parts = new HashMap<>();
    static {
        for (String pair : ("de的 le了 ma吗 ba吧 ne呢 hao好 shi是 zai在 you有 wo我 ni你 yong用 kai开 " +
                "mima密码 zhanghao账号 lianjie链接 xiazai下载 gengxin更新 banben版本 wenjian文件 dizhi地址 " +
                "denglu登录 ruanjian软件 kaifa开发 jiekou接口 wangluo网络 xinhao信号 shouji手机 " +
                "dakai打开 guanbi关闭 anzhuang安装 ceshi测试 fasheng发生 moxing模型 shuru输入 " +
                "shenme什么 shishenme是什么 duoshao多少 shiduoshao是多少 keyi可以 zhege这个 " +
                "fage发个 mingzi名字 shoudao收到 huifu回复 youdian有点 zaima在吗 meiwenti没问题 " +
                "bangwo帮我 fanyi翻译 shipin视频 tupian图片 jiaocheng教程 zhanghu账户 gongju工具 wendang文档 " +
                "kanxia看下 xie写 gei给 geini给你 lianshang连上 xiuge修个 zhuangge装个 kaile开了 " +
                "zhuang装 gai改 xiu修 kan看 fa发 chuan传 shezhi设置 peizhi配置 bushu部署").split(" ")) {
            int i = 0;
            while (i < pair.length() && pair.charAt(i) < 128) i++;
            if (i < pair.length()) parts.put(pair.substring(0, i), pair.substring(i));
        }
    }

    private static String resolveHan(java.util.function.Function<String, String> lookup, String py) {
        if (py.isEmpty()) return "";
        String fast = parts.get(py);
        if (fast != null) return fast;
        if (lookup == null || py.length() < 2 || py.length() > 14) return null;
        return lookup.apply(py);
    }

    static String[] add(String raw, String[] pairs) {
        return add(null, raw, pairs);
    }

    static String[] add(java.util.function.Function<String, String> lookup, String raw, String[] pairs) {
        return add(lookup, null, raw, pairs);
    }

    // When the English lexicon is still loading, keep the old codebook
    // traversal order as a tie-breaker without scanning the map on every key.
    static String[] add(java.util.function.Function<String, String> lookup, English dict, String raw, String[] pairs) {
        if (raw.length() < 2 || raw.length() > 36) return pairs;
        Book book = active;
        HashMap<String, String> terms = book.terms;
        String phrase = book.phrases.get(raw);
        String word = phrase == null ? terms.get(raw) : phrase;
        boolean fullHan = pairs.length > 1 && !pairs[1].isEmpty() && raw.equals(pairs[1].replace("'", ""));
        boolean singleSyl = fullHan && pairs[1].indexOf('\'') < 0;
        // A curated phrase may beat a compositional parse (AI时代 vs 爱时代).
        // Ambiguous phrases such as 用AI still leave the first Han choice intact.
        boolean ambiguous = word != null && (book.ambiguous.contains(raw) || (phrase == null && fullHan));
        int insertAt = ambiguous && pairs.length > 0 ? 2 : 0;

        // 1. Chinese prefix + English term + Chinese suffix (using fast parts + Session Trie lookup)
        if (word == null) {
            for (int i = 0; i + 2 <= raw.length() && word == null; i++) {
                String before = null;
                for (int j = Math.min(i + 15, raw.length()); j >= i + 2; j--) {
                    String sub = raw.substring(i, j);
                    String term = terms.get(sub);
                    if (term == null) continue;
                    // Avoid splitting short ambiguous English tokens inside pure Chinese words
                    // unless both sides are known fast parts.
                    if (sub.length() <= 2 && book.ambiguous.contains(sub) &&
                            ((i > 0 && !parts.containsKey(raw.substring(0, i))) ||
                             (j < raw.length() && !parts.containsKey(raw.substring(j))))) continue;
                    if(before==null) before=resolveHan(lookup,raw.substring(0,i));
                    if(before==null) break;
                    String after = resolveHan(lookup, raw.substring(j));
                    if (after != null) {
                        word = before + term + after;
                        ambiguous = book.ambiguous.contains(sub) || fullHan;
                        // A short English substring inside an exact Han input
                        // is weaker evidence than a typed standalone term.
                        insertAt = fullHan ? 6 : ambiguous && pairs.length > 0 ? 2 : 0;
                        break;
                    }
                }
            }
        }

        // 1b. Chinese fast-part prefix + English dictionary word (e.g. kanxiareview -> 看下review)
        if (word == null && dict != null && !fullHan) {
            for (int i = 2; i <= raw.length() - 4; i++) {
                String prefix = raw.substring(0, i);
                String han = parts.get(prefix);
                if (han == null) continue;
                String sub = raw.substring(i);
                if (dict.exactWeight(sub) >= 140) {
                    word = han + dict.exactWord(sub);
                    insertAt = 0;
                    break;
                }
            }
        }

        // 2. Exact word from the built-in 18k English dictionary
        if (word == null && dict != null) {
            String exact = dict.exactWord(raw);
            int w = exact != null ? dict.exactWeight(raw) : -1;
            if (exact != null) {
                if (fullHan) {
                    if (singleSyl) {
                        if ((raw.length() >= 4 && w >= 140)
                                || (raw.length() == 3 && w >= 165 && Character.isLowerCase(exact.charAt(0)))) {
                            word = exact;
                            insertAt = Math.min(6, pairs.length);
                        }
                    } else if (raw.length() >= 3 && w >= 135) {
                        word = exact;
                        insertAt = 2;
                    }
                } else if (raw.length() >= 5) {
                    word = exact;
                    insertAt = 0;
                } else if (raw.length() == 4) {
                    word = exact;
                    insertAt = (pairs.length == 0 || (w >= 150 && pairs[0].length() >= 3))
                            ? 0 : Math.min(2, pairs.length);
                } else if (raw.length() == 3) {
                    if (pairs.length == 0) {
                        word = exact;
                        insertAt = 0;
                    } else if (w >= 145) {
                        word = exact;
                        insertAt = 2;
                    }
                } else if (raw.length() == 2 && w >= 180) {
                    word = exact;
                    insertAt = pairs.length > 0 ? 2 : 0;
                }
            }
        }

        // 3. Prefix completion for English tech/daily terms when raw doesn't parse as full Chinese pinyin
        if (word == null && raw.length() >= 4 && !fullHan) {
            String bestKey = null, bestDisplay = null;
            int bestIndex = -1;
            String[] sk = book.sortedKeys;
            int pos = java.util.Arrays.binarySearch(sk, raw);
            int start = pos < 0 ? ~pos : pos + 1;
            for (int i = start; i < sk.length; i++) {
                String k = sk[i];
                if (!k.startsWith(raw)) break;
                if (bestKey == null || k.length() < bestKey.length()
                        || (k.length() == bestKey.length() && book.order[i] < book.order[bestIndex])) {
                    bestIndex = i;
                    bestKey = k;
                    bestDisplay = book.sortedDisplays[i];
                }
            }
            if (bestDisplay == null && dict != null) bestDisplay = dict.prefixWord(raw);
            if (bestDisplay != null) {
                word = bestDisplay;
                insertAt = pairs.length > 0 ? 2 : 0;
            }
        }

        if (word == null) return pairs;
        for (int i = 0; i < pairs.length; i += 2) {
            if (word.equals(pairs[i])) return pairs;
        }
        int at = Math.min(insertAt, Math.min(pairs.length, 30));
        at -= at & 1;
        String[] out = new String[Math.min(32, pairs.length + 2)];
        System.arraycopy(pairs, 0, out, 0, at);
        out[at] = word;
        out[at + 1] = "";
        System.arraycopy(pairs, at, out, at + 2, out.length - at - 2);
        return out;
    }
}
