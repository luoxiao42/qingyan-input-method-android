// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.util.Arrays;
import java.util.LinkedHashSet;

// A corrected sentence remains in preedit. Continuing decodes only its tail.
// Deleting into a corrected syllable reopens it without touching the editor.
final class Revision {
    private String keys = "", text = "", spelling = "";
    boolean active() { return !keys.isEmpty(); }
    void clear() { keys=text=spelling=""; }
    String prefixText() { return text; }
    String tailKeys(String raw) {
        if(keys.isEmpty()) return raw;
        if(!raw.startsWith(keys)) return "";
        String rest=raw.substring(keys.length());
        return rest.startsWith("'") ? rest.substring(1) : rest;
    }
    void extend(String raw,String word,String reading,int consumed) {
        if(keys.isEmpty()) return;
        int offset=keys.length()+(raw.startsWith("'",keys.length())?1:0);
        int end=Math.min(raw.length(),offset+consumed);
        while(end>offset && raw.charAt(end-1)=='\'') end--;
        text=text+word;
        spelling=spelling.isEmpty()?reading:spelling+"'"+reading;
        keys=raw.substring(0,end);
    }
    private static final String MAP = "22233344455566677778889999";

    // Lookup spelling only. Keep the original key span for editing, raw commit and English.
    static String pinyinKeys(String raw) {
        if (raw.indexOf('v') < 0 && raw.indexOf("ue") < 0) return raw;
        char[] keys = null;
        for (int i=1; i<raw.length(); i++) {
            char prev=raw.charAt(i-1), c=raw.charAt(i);
            if (c=='v' && "jqxy".indexOf(prev)>=0) {
                c='u';
            } else if (c=='u' && (prev=='n' || prev=='l') && raw.startsWith("e",i+1)) {
                // Preserve a separate er/en/ei after nu or lu. An explicit cut
                // between u and e already prevents the alias.
                if (i+2<raw.length()) {
                    char next=raw.charAt(i+2);
                    if (next=='i' || ((next=='r' || next=='n') &&
                            (i+3==raw.length() || "aeiouv".indexOf(raw.charAt(i+3))<0))) continue;
                }
                c='v';
            } else continue;
            if (keys==null) keys=raw.toCharArray();
            keys[i]=c;
        }
        return keys==null ? raw : new String(keys);
    }

    static String code(boolean nine, String py) {
        if (!nine) return py;
        StringBuilder digits = new StringBuilder();
        for (int i=0; i<py.length(); i++) digits.append(MAP.charAt(py.charAt(i)-'a'));
        return digits.toString();
    }

    // Each bit represents a possible number of keys consumed so far.
    // Keep both paths when e.g. "zh" can mean a digraph or two initials.
    static boolean shorthand(String raw,String reading) {
        if(raw.isEmpty() || raw.length()>63 || reading.indexOf(39)<0) return false;
        long positions=1;
        for(int start=0;start<reading.length();) {
            int end=reading.indexOf(39,start);
            if(end<0) end=reading.length();
            if(start==end) return false;
            char first=reading.charAt(start);
            boolean digraph=end>start+2 && reading.charAt(start+1)=='h' && "zcs".indexOf(first)>=0;
            long next=0;
            for(long bits=positions;bits!=0;bits&=bits-1) {
                int i=Long.numberOfTrailingZeros(bits);
                if(i>=raw.length() || raw.charAt(i)!=first) continue;
                if("aeiouv".indexOf(first)<0) next|=1L<<(i+1);
                if(digraph && i+1<raw.length() && raw.charAt(i+1)=='h') next|=1L<<(i+2);
                if(raw.regionMatches(i,reading,start,end-start)) next|=1L<<(i+end-start);
            }
            if(next==0) return false;
            positions=next;
            start=end+1;
        }
        return (positions&(1L<<raw.length()))!=0;
    }

    // A local omission must preserve both ends of its syllable, the
    // surrounding syllable boundaries and every other Han character.
    static boolean syllableGap(String text,String reading,String fixed,String spelling) {
        if(text.length()!=fixed.length() || spelling.length()!=reading.length()+1) return false;
        int i=0;
        while(i<reading.length() && reading.charAt(i)==spelling.charAt(i)) i++;
        if(i==0 || i==reading.length() || reading.charAt(i-1)==39 || reading.charAt(i)==39 ||
                spelling.charAt(i)==39 || !reading.regionMatches(i,spelling,i+1,reading.length()-i)) return false;
        int index=0;
        for(int k=0;k<i;k++) if(reading.charAt(k)==39) index++;
        int tail=text.length()-index-1;
        return tail>=0 && text.regionMatches(0,fixed,0,index) && text.charAt(index)!=fixed.charAt(index)
                && text.regionMatches(index+1,fixed,index+1,tail);
    }

    static boolean swapped(String a,String b) {
        if(a.length()!=b.length() || a.length()<4) return false;
        int i=0;
        while(i<a.length() && a.charAt(i)==b.charAt(i)) i++;
        return i+1<a.length() && a.charAt(i)==b.charAt(i+1) && a.charAt(i+1)==b.charAt(i)
                && a.regionMatches(i+2,b,i+2,a.length()-i-2);
    }

    static boolean repeatedTap(String raw,String fixed) {
        if(raw.length()!=fixed.length()+1) return false;
        int i=0;
        while(i<fixed.length() && raw.charAt(i)==fixed.charAt(i)) i++;
        return i>0 && raw.charAt(i)==raw.charAt(i-1) && fixed.regionMatches(i,raw,i+1,fixed.length()-i);
    }

    // Cost for an existing proposal that missed the native shortlist.
    // Reject multi-edit guesses outside the search alphabet.
    static int editCost(String raw,String fixed,String hints) {
        if(fixed.isEmpty() || raw.equals(fixed)) return 0;
        if(swapped(raw,fixed)) return 28;
        if(repeatedTap(raw,fixed)) return 16;
        if(raw.length()!=fixed.length()) {
            String a=raw.length()<fixed.length()?raw:fixed;
            String b=raw.length()<fixed.length()?fixed:raw;
            if(b.length()!=a.length()+1) return 0;
            int i=0;
            while(i<a.length() && a.charAt(i)==b.charAt(i)) i++;
            return a.regionMatches(i,b,i+1,a.length()-i)?28:0;
        }
        int cost=0,changes=0;
        for(int i=0;i<fixed.length();i++) if(raw.charAt(i)!=fixed.charAt(i)) {
            if(++changes>2) return 0;
            cost+=i<hints.length() && hints.charAt(i)==fixed.charAt(i)?16:28;
        }
        return cost;
    }

    static boolean editable(boolean nine, String raw, String[] choices) {
        return choices.length >= 2 && choices[0].length() > 1 &&
                code(nine, choices[1].replace("'", "")).equals((nine ? raw : pinyinKeys(raw)).replace("'", ""));
    }

    // A completion or a shorter spelling must not crowd out prefix selection.
    // Compare in place, since this runs on every refresh of the candidate strip.
    static boolean exactPair(String digits, String[] items, int offset) {
        if(offset+1>=items.length || items[offset].length()!=2) return false;
        String reading=items[offset+1];
        if(reading.length()!=digits.length()+1) return false;
        int split=reading.indexOf(39);
        if(split<=0 || split==reading.length()-1) return false;
        for(int i=0;i<reading.length();i++) {
            if(i==split) continue;
            char c=reading.charAt(i);
            if(c<'a' || c>'z' || MAP.charAt(c-'a')!=digits.charAt(i<split?i:i-1)) return false;
        }
        return true;
    }

    // A missed border tap in the last word should not force retyping the
    // whole sentence. Only reuse a prefix whose reading exactly matches the
    // original keys. Limit probes to the last two or three syllables.
    static String[] tailRepair(Session session,boolean nine,String raw,String edges,String[] pairs) {
        if(raw.length()!=edges.length() || raw.indexOf(39)>=0 || pairs.length<2) return null;
        int end=edges.length(),hit=end;
        while(hit>0 && edges.charAt(hit-1)==0) hit--;
        if(hit==0 || end-hit>=16) return null;
        String py=pairs[1], text=pairs[0];
        int chars=text.length(),cut=py.length();
        if(chars<3 || py.isEmpty()) return null;
        for(int k=1;k<=3 && k<chars;k++) {
            cut=py.lastIndexOf(39,cut-1);
            if(cut<1) break;
            int pos=cut-(chars-k-1);
            if(k<2 || pos<1 || pos>=hit || end-pos<4 || end-pos>16) continue;
            String prefix=py.substring(0,cut);
            String letters=prefix.replace("'","");
            if(letters.length()!=pos || !raw.startsWith(code(nine,letters))) continue;
            String[] alt=session.alternative(raw.substring(pos),edges.substring(pos),false);
            if(alt!=null && alt[0].length()==k) {
                String result=text.substring(0,chars-k)+alt[0];
                if(!result.equals(text)) return new String[]{result,prefix+"'"+alt[1]};
            }
        }
        return null;
    }

    static String[] variants(Session session, boolean nine, String py) {
        return session.variants(nine, code(nine, py));
    }

    // Only called on an explicit edit. Reuse the displayed sentence list,
    // without a new decode or a change to the underlying variant inventory.
    static String[] options(boolean nine,String[] pairs,int at,String[] variants) {
        if(!nine || variants==null || pairs.length<2) return variants;
        String first=pairs[0];
        String[] syllables=pairs[1].split("'");
        if(at<0 || at>=first.length() || first.length()!=syllables.length) return variants;
        LinkedHashSet<String> ordered=new LinkedHashSet<>();
        for(int i=2;i+1<pairs.length && ordered.size()<3;i+=2) {
            String next=pairs[i];
            if(next.length()!=first.length() || next.charAt(at)==first.charAt(at)
                    || !next.regionMatches(0,first,0,at)
                    || !next.regionMatches(at+1,first,at+1,first.length()-at-1)) continue;
            String[] alt=pairs[i+1].split("'");
            if(alt.length!=syllables.length) continue;
            String wanted=next.substring(at,at+1)+alt[at];
            // The native variant list contains only this exact numeric
            // span. Require matching pronunciations at all other positions.
            alt[at]=syllables[at];
            if(Arrays.equals(alt,syllables) && Arrays.asList(variants).contains(wanted))
                ordered.add(wanted);
        }
        // Keep the remaining homophones together in their original order.
        String py=syllables[at];
        for(String value:variants)
            if(value.length()==py.length()+1 && value.endsWith(py)) ordered.add(value);
        for(String value:variants) ordered.add(value);
        return ordered.toArray(new String[0]);
    }

    void replace(boolean nine, String raw, String[] pairs, int at, String ch, String reading) {
        if (!editable(nine, raw, pairs) || at < 0 || at >= pairs[0].length()) return;
        String[] parts = pairs[1].split("'");
        if (!code(nine, parts[at]).equals(code(nine, reading))) return;
        parts[at] = reading;
        text = pairs[0].substring(0, at) + ch + pairs[0].substring(at+1);
        spelling = String.join("'", parts);
        keys = raw.endsWith("'") ? raw.substring(0,raw.length()-1) : raw;
    }

    String[] update(boolean nine, String raw, Session session, Readings readings) {
        return update(nine,raw,session,readings,"");
    }
    String[] update(boolean nine,String raw,Session session,Readings readings,String confirmed) {
        if (raw.isEmpty()) keys = text = spelling = "";
        while (!keys.isEmpty() && !raw.startsWith(keys)) {
            int cut = spelling.lastIndexOf(39);
            int end = keys.length();
            while (end > 0 && keys.charAt(end-1) == 39) --end;
            end -= spelling.length() - cut - 1;
            while (end > 0 && keys.charAt(end-1) == 39) --end;
            spelling = cut < 0 ? "" : spelling.substring(0, cut);
            text = text.substring(0, text.length()-1);
            keys = keys.substring(0, Math.max(0, end));
        }
        boolean boundary=!keys.isEmpty() && raw.startsWith("'",keys.length());
        session.context(boundary ? "" : confirmed,boundary ? "" : text);
        if (keys.isEmpty()) return readings.update(nine, raw, session);
        String tail = raw.substring(keys.length());
        if (tail.startsWith("'")) tail = tail.substring(1);
        String[] pairs = readings.update(nine, tail, session);
        if (tail.isEmpty()) return new String[]{text, spelling};
        if (pairs.length == 0) return new String[]{text + tail, ""};
        return decorate(pairs);
    }
    String[] decorate(String[] pairs) {
        if(keys.isEmpty()) return pairs;
        for (int i=0; i<pairs.length; i+=2) {
            pairs[i] = text + pairs[i];
            pairs[i+1] = spelling + "'" + pairs[i+1];
        }
        return pairs;
    }
}
