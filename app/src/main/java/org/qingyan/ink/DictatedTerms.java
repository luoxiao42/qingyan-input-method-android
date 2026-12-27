// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local checks for the Paraformer + DeepSeek editor. No transcript state between calls. */
final class DictatedTerms {
    // Match a complete run, including spelled letters and ASR fragments. Never
    // let “小写” reach across a clause or another term to freeze the whole note.
    private static final Pattern RUN=Pattern.compile("[A-Za-z]++(?:[ .-][A-Za-z]++)*+");
    private static final Pattern BEFORE=Pattern.compile(
            "(?:代号|拼读|拼写|小写|大写|逐字|字母|单词|变量|别改|不要改|原样|保留原来|保留原)"
            +"[的是为叫用成写作 ：:“「\"']{0,6}(?:[a-zA-Z] ?[和与、] ?)?$");
    private static final Pattern AFTER=Pattern.compile(
            "^[ 的”」\"']{0,4}(?:(?:这个|那个|英文)单词|(?:是|作为)(?:内部的|一个|项目|我的){0,3}(?:代号|变量|[大小]写字母|字母)"
            +"|不要(?:改|换)|别改|原样保留|(?:改成|保持|保留|用)(?:全|原来的)?[大小]写)");
    static boolean locked(String raw,int start,int end) {
        return BEFORE.matcher(raw).region(Math.max(0,start-16),start).find()
                || AFTER.matcher(raw).region(end,Math.min(raw.length(),end+16)).lookingAt();
    }
    static boolean editable(String raw) {
        Matcher m=RUN.matcher(raw);
        while(m.find())if(!locked(raw,m.start(),m.end()))return true;
        return false;
    }

    private static String key(String s) {
        return s.toLowerCase(Locale.ROOT).replace(" ","").replace("-","").replace(".","");
    }
    // Cheap veto for unrelated guesses, not a generator of corrections. Allow
    // near spellings, a shared ending, or similar consonants across fragments.
    private static String consonants(String word) {
        StringBuilder out=new StringBuilder();
        for(char c:word.replace("ph","f").toCharArray()) {
            if("aeiou".indexOf(c)>=0)continue;
            if("cqg".indexOf(c)>=0)c='k';
            else if("bfv".indexOf(c)>=0)c='p';
            else if(c=='d')c='t';
            else if(c=='z')c='s';
            if(out.length()==0 || c!=out.charAt(out.length()-1))out.append(c);
        }
        return out.toString();
    }
    private static int distance(String a,String b) {
        int[] row=new int[b.length()+1];
        for(int j=1;j<row.length;j++)row[j]=j;
        for(int i=1;i<=a.length();i++) {
            int prev=row[0];
            row[0]=i;
            for(int j=1;j<row.length;j++) {
                int old=row[j];
                row[j]=Math.min(prev+(a.charAt(i-1)==b.charAt(j-1)?0:1),1+Math.min(old,row[j-1]));
                prev=old;
            }
        }
        return row[b.length()];
    }
    private static boolean plausible(String a,String b,String corrected) {
        int length=Math.max(a.length(),b.length());
        if(length>24)return false;
        // Edit distance on two- and three-letter tokens is unreliable.
        // Keep acronym formatting, but prevent an initial becoming a long name.
        if(length<=3)return true;
        if(a.length()<=2)return b.startsWith(a) || corrected.equals(corrected.toUpperCase(Locale.ROOT));
        if(b.length()<3)return false;
        if(distance(a,b)*2<=length || b.endsWith(a.substring(a.length()-2)))return true;
        String x=consonants(a),y=consonants(b);
        return Math.min(x.length(),y.length())>=2 && distance(x,y)<=1;
    }
    private static int count(Matcher m) {
        int n=0;
        while(m.find())n++;
        m.reset();
        return n;
    }
    static String protect(String draft,String edited,String clues) {
        if(draft.equals(edited))return edited;
        Matcher src=RUN.matcher(draft), dst=RUN.matcher(edited);
        int n=count(src), k=count(dst);
        if(n==0)return edited; // Chinese-only edits checked separately in SpeechText
        if(k==0)return draft;
        if(n!=k) {
            // A deletion or split shifts the indices. Never patch a different
            // word by position. Require each literal to survive in order.
            while(src.find())if(locked(draft,src.start(),src.end())) {
                String term=key(src.group());
                do { if(!dst.find())return draft; } while(!term.equals(key(dst.group())));
            }
            return edited;
        }
        StringBuilder result=new StringBuilder();
        String evidence="；"+clues.toLowerCase(Locale.ROOT)+"；";
        int from=0;
        while(src.find() && dst.find()) {
            String original=src.group(), corrected=dst.group();
            String a=key(original), b=key(corrected);
            if(a.equals(b) && original.contains(".")==corrected.contains("."))continue; // case or letter spacing
            boolean supported=evidence.contains(("；"+original+"≈"+corrected+"；").toLowerCase(Locale.ROOT));
            if(!locked(draft,src.start(),src.end()) && !SpeechText.knownTerm(original)
                    && (supported || corrected.indexOf('.')<0 && original.indexOf('.')<0 && plausible(a,b,corrected)))continue;
            result.append(edited,from,dst.start()).append(original);
            from=dst.end();
        }
        return from==0?edited:result.append(edited,from,edited.length()).toString();
    }
}
