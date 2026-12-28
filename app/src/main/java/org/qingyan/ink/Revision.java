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

    static String code(boolean nine, String py) {
        if (!nine) return py;
        StringBuilder digits = new StringBuilder();
        for (int i=0; i<py.length(); i++) digits.append(MAP.charAt(py.charAt(i)-'a'));
        return digits.toString();
    }

    // Each bit represents a possible number of keys consumed so far.
    // Keep both paths when e.g. "zh" can mean a digraph or two initials.
    static boolean shorthand(String raw,String reading) {
        if(raw.isEmpty() || raw.length()>48 || reading.indexOf(39)<0) return false;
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

    static boolean editable(boolean nine, String raw, String[] choices) {
        return choices.length >= 2 && choices[0].length() > 1 &&
                code(nine, choices[1].replace("'", "")).equals(raw.replace("'", ""));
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
