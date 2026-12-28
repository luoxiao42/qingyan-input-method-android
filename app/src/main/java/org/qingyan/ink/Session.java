// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

final class Session implements AutoCloseable {
    static { System.loadLibrary("ink"); }
    static synchronized native boolean install(int fd, long offset, long size, String cachePath);
    private static native long open(String path,String grammar);
    private static native int count(long handle);
    // The IME can collect keys before the first background mapping completes.
    static Session empty() { return new Session(0,false); }
    Session() { this(null); }
    private final boolean model;
    Session(String path) { this(path,null); }
    Session(String path,String grammar) {
        this(open(path,grammar),grammar!=null);
    }
    private Session(long handle,boolean withModel) {
        this.handle=handle;
        model=withModel && handle!=0;
    }
    boolean ready() { return handle!=0; }
    boolean hasModel() { return model; }
    int size() {
        lock.readLock().lock();
        try { return handle==0 ? 0 : count(handle); }
        finally { lock.readLock().unlock(); }
    }
    private static native String[] segments(long handle, int offset, int[] spans, String sound);
    static final class Page {
        final int[] spans = new int[17];
        final String[] items;
        Page(long session, int offset, String sound) {
            spans[0]=-1;
            String[] list=session==0 ? null : segments(session,offset,spans,sound);
            items=list==null ? new String[0] : list;
        }
        int next() { return spans[0]; }
        int count() { return items.length/2; }
        String word(int i) { return items[i*2]; }
        String spelling(int i) { return items[i*2+1]; }
        int length(int i) { return spans[i+1]; }
    }
    Page page(int offset) { return page(offset,null); }
    Page page(int offset,String sound) {
        lock.readLock().lock();
        try { return new Page(handle,offset,sound); }
        finally { lock.readLock().unlock(); }
    }
    private static native void release(long handle);
    private static native String[] decode(long handle, boolean digits, String raw, String pinned,
                                          boolean contextual,long history,int[] scores,int fuzzy,boolean standalone);

    private static native String[] syllables(long handle,boolean segmentOnly);
    private static native String[] repair(long handle,String raw,String edges,boolean fuzzy);
    private static native String[] repairSentence(long handle,boolean digits,String raw,String edges,int[] deltas);
    String[] alternative(String raw,String edges,boolean fuzzy) {
        lock.readLock().lock();
        try { return handle==0 ? null : repair(handle,raw,edges,fuzzy); }
        finally { lock.readLock().unlock(); }
    }
    String[] repairSentence(boolean digits,String raw,String edges,int[] deltas) {
        lock.readLock().lock();
        try { return handle==0 ? null : repairSentence(handle,digits,raw,edges,deltas); }
        finally { lock.readLock().unlock(); }
    }
    String lookupTop(boolean digits,String raw) {
        lock.readLock().lock();
        try {
            if(handle==0) return null;
            String[] list=lookup(handle,digits,raw);
            // lookup returns one BMP character followed by its reading.
            return list!=null && list.length>0 ? list[0].substring(0,1) : null;
        } finally { lock.readLock().unlock(); }
    }
    private static native String[] lookup(long handle,boolean digits,String raw);
    private static native String[] commonPairs(long handle,String raw);
    private static native String[] predict(long handle,String tail);
    String[] predictNext(String tail) {
        if(tail==null || tail.isEmpty()) return null;
        lock.readLock().lock();
        try { return handle==0 || !model ? null : predict(handle,tail); }
        finally { lock.readLock().unlock(); }
    }
    String[] variants(boolean digits,String raw) {
        lock.readLock().lock();
        try { return handle==0 ? null : lookup(handle,digits,raw); }
        finally { lock.readLock().unlock(); }
    }
    private static native boolean moreThan(long handle, int count);
    boolean hasAlternatives(int count) {
        lock.readLock().lock();
        try { return handle!=0 && moreThan(handle, count); }
        finally { lock.readLock().unlock(); }
    }
    String[] nextSyllables() { return nextSyllables(false); }
    String[] nextSyllables(boolean segmentOnly) {
        lock.readLock().lock();
        try {
            String[] items = handle==0 ? null : syllables(handle,segmentOnly);
            return items == null ? new String[0] : items;
        } finally { lock.readLock().unlock(); }
    }

    // Last four confirmed Han characters, packed as History. Host text is
    // truncated by tail() before it reaches this request.
    static final class Request {
        final boolean digits;
        final String raw, pinned;
        final long history;
        final int fuzzy;
        volatile String[] completed;
        // null disables context filling. An empty set still allows confirmed
        // personal alternatives that already have a matching reading in the beam.
        static final String[] EMPTY=new String[0];
        String[] alternatives;
        boolean wholeWord(String word) {
            String[] beam=completed;
            if(beam!=null) for(int i=0;i<beam.length;i+=2)
                if((whole & (1<<(i/2)))!=0 && word.equals(beam[i])) return true;
            return false;
        }
        String[] corrected;
        int margin;
        volatile int[] scores;
        boolean anchored,tryNeighbors;
        int whole, pairSupport;
        // Only the grammar worker runs the extra search. A valid Pinyin
        // spelling, an intentional abbreviation and edge hints take priority.
        void considerNeighbors(String[] items,String hints) {
            if(digits || raw.length()<9 || raw.length()>24 || fuzzy!=0 ||
                    (pinned!=null && !pinned.isEmpty()) || raw.indexOf(39)>=0) return;
            for(int i=0;i<hints.length();i++)
                if(hints.charAt(i)>='a' && hints.charAt(i)<='z') return;
            if(items.length>=2) {
                if(items[1].replace("'","").startsWith(raw)) return;
                // Broken full spelling can also be expanded into a chain
                // of initials. Leave compact abbreviations alone.
                int vowels=0;
                for(int i=0;i<raw.length();i++) if("aeiouv".indexOf(raw.charAt(i))>=0) vowels++;
                if(vowels*4<raw.length() && Revision.shorthand(raw,items[1])) return;
            }
            tryNeighbors=true;
        }
        Request(boolean digits,String raw,String pinned,long history,int fuzzy) {
            this.digits=digits;
            this.raw=raw;
            this.pinned=pinned;
            this.history=history;
            this.fuzzy=fuzzy;
        }
    }
    private final java.util.concurrent.locks.ReentrantReadWriteLock lock =
            new java.util.concurrent.locks.ReentrantReadWriteLock();
    private volatile long handle;
    private volatile int fuzzyMask;
    void setFuzzy(int mask) { fuzzyMask=mask; }
    private long context;
    private Request request;
    // Session_decode appends flags after the candidate scores.
    private static final int ANCHOR=1, COMMON=2;
    private boolean anchored,common;
    private int whole;
    int wholeMask() { return whole; }
    boolean commonReadings() { return common; }
    boolean anchored() { return anchored; }
    private int[] latestScores=new int[0];
    Request request() { return request; }
    int[] scores() { return latestScores; }
    // The grammar history packs four 15-bit Han characters. Never bridge a
    // punctuation mark, a Latin token or an editor boundary.
    static String tail(CharSequence text) {
        if(text==null) return "";
        int end=text.length(),start=end;
        while(start>0 && end-start<4) {
            char c=text.charAt(start-1);
            if(c<0x4e00 || c>0x9fff) break;
            start--;
        }
        if(start==end) return "";
        StringBuilder result=new StringBuilder(4);
        for(int i=start;i<end;i++) result.append(text.charAt(i));
        return result.toString();
    }
    void context(String prefix,String edited) {
        context=0;
        if(!model) return;
        for(String part:new String[]{prefix,edited}) {
            for(int i=Math.max(0,part.length()-4);i<part.length();i++) {
                char ch=part.charAt(i);
                if(ch<0x4e00 || ch>0x9fff) { context=0; continue; }
                context=(context<<15)|(ch-0x4dff);
            }
        }
        context&=0x0fffffffffffffffL;
    }
    // Called on the same serial worker as rank(). The alternate spelling must
    // remain a complete match. Never replace it with a prefix or completion.
    private static native String neighborSpelling(long handle,String input);
    void rankRepair(Request original,String[] repair) {
        String fixed;
        if(repair==null) {
            if(!original.tryNeighbors) return;
            lock.readLock().lock();
            try { fixed=handle==0 ? null : neighborSpelling(handle,original.raw); }
            finally { lock.readLock().unlock(); }
            if(fixed==null) return;
        } else {
            if(repair.length<2 || repair[1].isEmpty()) return;
            fixed=Revision.code(original.digits,repair[1].replace("'",""));
        }
        if(fixed.equals(original.raw)) return;
        Request other=new Request(original.digits,fixed,null,original.history,original.fuzzy);
        // A high standalone frequency must not inflate the repair margin
        // of a different digit sequence against the user's literal input.
        String[] ranked=rank(other,false,false);
        if(ranked!=null && Revision.editable(original.digits,fixed,ranked)) {
            original.corrected=new String[]{ranked[0],ranked[1]};
            if(original.scores!=null && original.scores.length>0)
                original.margin=other.scores[0]-original.scores[0];
        }
    }
    String[] rank(Request r) {
        return rank(r,true,false);
    }
    String[] rankForRerank(Request r) {
        return rank(r,true,true);
    }
    private String[] rank(Request r,boolean standalone,boolean neural) {
        lock.readLock().lock();
        try {
            if(handle==0) return null;
            boolean contextualPair=standalone && r.digits && r.history!=0 &&
                    (r.pinned==null || r.pinned.isEmpty()) && r.raw.length()>=4 &&
                    r.raw.length()<=12 && r.raw.indexOf(39)<0;
            // 16 scores, flags after the last result, optional support mask at index 17.
            int[] values=new int[neural && contextualPair?18:17];
            String[] items=decode(handle,r.digits,r.raw,r.pinned,true,r.history,values,r.fuzzy,standalone);
            r.pairSupport=values.length==18 ? values[17] : 0;
            int flags=items==null ? 0 : values[items.length/2];
            r.anchored=(flags&ANCHOR)!=0;
            r.whole=flags>>>2;
            r.scores=items==null ? null : java.util.Arrays.copyOf(values,items.length/2);
            if(contextualPair && items!=null && items.length>=6 && Revision.exactPair(r.raw,items,0)) {
                String[] common=commonPairs(handle,r.raw);
                r.alternatives=common==null?Request.EMPTY:common;
            }
            return items;
        } finally { lock.readLock().unlock(); }
    }
    String[] suggest(boolean digits, String raw, String pinned) {
        long seed=context;
        int fuzzy=digits?0:fuzzyMask;
        request=model && !raw.isEmpty() ? new Request(digits,raw,pinned,seed,fuzzy) : null;
        context=0;
        lock.readLock().lock();
        try {
            int[] values=new int[17]; // 16 scores and one flags field
            String[] items = handle==0 ? null : decode(handle, digits, raw, pinned,false,model?seed:0,values,fuzzy,true);
            int flags=items==null ? 0 : values[items.length/2];
            anchored=(flags&ANCHOR)!=0;
            common=(flags&COMMON)!=0;
            whole=flags>>>2;
            latestScores=items==null ? new int[0] : java.util.Arrays.copyOf(values,items.length/2);
            return items == null ? new String[0] : items;
        } finally { lock.readLock().unlock(); }
    }
    @Override public void close() {
        long h;
        lock.writeLock().lock();
        try {
            h = handle;
            handle = 0;
        } finally { lock.writeLock().unlock(); }
        if (h != 0) release(h);
    }
}
