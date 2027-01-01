// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

/** An explicit edit freezes the prefix the user saw. Later hypotheses own only the suffix. */
final class Dictation {
    // Never expose the source text to the destination editor during translation.
    // ChatGPT can lose provisional text, so commit its transcript exactly once.
    static boolean panelPreview(String owner, boolean draft, boolean polish, int language) {
        return draft || polish || language >= 0 || "com.openai.chatgpt".equals(owner);
    }
    // Only the standalone voice panel owns the saved translation target.
    // Space always dictates. An open 文A draft handles translation separately.
    static int outputLanguage(boolean fromSpace, boolean draft, int saved) {
        return fromSpace || draft ? -1 : saved;
    }

    private String raw="", fixed="";
    private String anchor="";
    private boolean edited;

    boolean edited() { return edited; }
    String revise(String hypothesis) {
        raw=hypothesis;
        if(!edited) return raw;
        return fixed + raw.substring(suffixStart(anchor,raw));
    }

    // A live decoder may insert or delete words before an explicit edit. Locate
    // the end of what we froze, without ever splitting a surrogate pair.
    static int suffixStart(String old,String next) {
        if(next.startsWith(old)) return old.length();
        if(old.startsWith(next)) return next.length(); // transient rollback
        int count=old.codePointCount(0,old.length());
        int available=next.codePointCount(0,next.length());
        int fallback=next.offsetByCodePoints(0,Math.min(count,available));
        // Small bounded edit alignment only after a manual edit and a revision.
        int from=Math.max(0,count-40);
        if(available<=from) return fallback;
        int[] a=old.substring(old.offsetByCodePoints(0,from)).codePoints().toArray();
        int[] b=next.substring(next.offsetByCodePoints(0,from),
                next.offsetByCodePoints(0,Math.min(available,count+10))).codePoints().toArray();
        int[] cost=new int[b.length+1];
        for(int j=0;j<=b.length;j++) cost[j]=j;
        for(int i=1;i<=a.length;i++) {
            int diagonal=cost[0]++;
            for(int j=1;j<=b.length;j++) {
                int prev=cost[j];
                cost[j]=Math.min(Math.min(prev,cost[j-1])+1,diagonal+(a[i-1]==b[j-1]?0:1));
                diagonal=prev;
            }
        }
        int best=Math.min(a.length,b.length);
        for(int j=2;j<=b.length;j++) {
            if(a.length<2 || b[j-1]!=a[a.length-1] || b[j-2]!=a[a.length-2]) continue;
            if(cost[j]<cost[best] || (cost[j]==cost[best] && Math.abs(j-a.length)<Math.abs(best-a.length)))
                best=j;
        }
        if(cost[best]>Math.min(10,a.length/2)) return fallback;
        return next.offsetByCodePoints(0,from+best);
    }
    String edit(String insert) {
        String current=revise(raw);
        if(insert==null && current.isEmpty()) return current;
        fixed=insert!=null?current+insert:current.substring(0,current.offsetByCodePoints(current.length(),-1));
        if(!anchor.startsWith(raw)) anchor=raw;
        edited=true;
        return fixed;
    }
}
