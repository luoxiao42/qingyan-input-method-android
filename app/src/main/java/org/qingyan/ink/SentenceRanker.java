// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.nio.ByteBuffer;

// Platform-independent scoring shared by the IME and the offline replay.
class SentenceRanker {
    private final ByteBuffer weights;
    private final short[] ids;
    // Owned solely by the serial scorer, scoped to this model and input field.
    private static final int WINDOW_BYTES=64*800; // NextChar::cacheBytes, checked in JNI
    private static final int SCRATCH_BYTES=69144+32*800; // >= NextChar::scratchBytes, checked in JNI
    private static final byte[] ZERO_PAGE=new byte[1024];
    private ByteBuffer windows;
    private ByteBuffer scratch;
    private static void wipe(ByteBuffer buffer) {
        if(buffer==null) return;
        buffer.clear();
        while(buffer.hasRemaining()) buffer.put(ZERO_PAGE,0,Math.min(buffer.remaining(),ZERO_PAGE.length));
        buffer.clear();
    }
    void clearWindows() {
        wipe(windows);
        wipe(scratch);
    }
    static { System.loadLibrary("ink"); }
    private static native float difference(ByteBuffer data,int[] tokens,boolean follow);
    private static native int best(ByteBuffer data,int[] prefix,int[] tokens,int[] decScores,int count,int seqLen,float lambda,ByteBuffer windows,ByteBuffer scratch);

    SentenceRanker(byte[] bytes,short[] vocabulary) {
        ids=vocabulary;
        weights=ByteBuffer.allocateDirect(bytes.length);
        weights.put(bytes).rewind();
    }

    // Same category as tools/lexicon.py (terminal flag 4). A left-to-right
    // model cannot check a final substitution against any following text.
    private static final String PARTICLES="了嘛吗呢吧呀啦啊哇哦呗喽咯";
    static boolean dropsParticle(String first,String alternative) {
        int end=first.length()-1;
        return end>=4 && alternative.length()==end+1 &&
                PARTICLES.indexOf(first.charAt(end))>=0 &&
                PARTICLES.indexOf(alternative.charAt(end))<0 &&
                first.regionMatches(0,alternative,0,end);
    }

    // Full-sentence N-best rerank fused with QYD decoder scores. Never synthesize
    // candidates or promote an incomplete spelling, even when a short prefix scores well.
    String[] rerank(String[] pairs,int[] decScores,String previous,String raw,boolean nine,boolean hasGram) {
        return rerank(pairs,decScores,previous,raw,nine,hasGram,false,0);
    }

    String[] rerank(String[] pairs,int[] decScores,String previous,String raw,boolean nine,boolean hasGram,
                    boolean reuse,int whole) {
        return rerank(pairs,decScores,previous,raw,nine,hasGram,reuse,whole,0);
    }
    String[] rerank(String[] pairs,int[] decScores,String previous,String raw,boolean nine,boolean hasGram,
                    boolean reuse,int whole,int pairSupport) {
        if(pairs.length<4) return pairs;
        if(!nine) raw=Revision.pinyinKeys(raw);
        boolean single=pairs[0].length()==1;
        boolean abbreviated=false;
        // Editing a phrase still requires multiple syllables. Ranking a
        // single exact character is useful only with a real left context.
        if(single) {
            if(previous.isEmpty() || decScores==null || decScores.length<pairs.length/2 ||
                    !Revision.code(nine,pairs[1]).equals(raw)) return pairs;
        } else if(!Revision.editable(nine,raw,pairs)) {
            if(nine || decScores==null || decScores.length<pairs.length/2 ||
                    !Revision.shorthand(raw,pairs[1])) return pairs;
            abbreviated=true;
        }
        if(decScores!=null && decScores.length>=pairs.length/2) {
            String first=pairs[0];
            int length=first.length();
            if(length>=1 && length<=48) {
                int margin=hasGram ? (nine ? 75 : 45) : 60;
                int baseScore=decScores[0];
                int capacity=nine?8:6;
                int[] origIdx=new int[capacity];
                int[] candScores=new int[capacity];
                int maxLen=length;
                int limit=Math.min(capacity*2,pairs.length);
                if(nine && !single) {
                    for(int i=2;i+1<limit;i+=2) {
                        int idx=i/2;
                        if(baseScore-decScores[idx]>margin) continue;
                        int cl=pairs[i].length();
                        if(Math.abs(cl-length)<=1 && cl>maxLen && cl<=48 &&
                                Revision.editable(nine,raw,new String[]{pairs[i],pairs[i+1]})) maxLen=cl;
                    }
                }
                int[] flat=new int[capacity*maxLen];
                int count=0;
                for(int i=0;i+1<limit && count<capacity;i+=2) {
                    int idx=i/2;
                    if(idx>0 && baseScore-decScores[idx]>margin) continue;
                    String cand=pairs[i];
                    int cl=cand.length();
                    if(single) {
                        if(cl!=1 || !Revision.code(nine,pairs[i+1]).equals(raw)) continue;
                    } else if(abbreviated) {
                        if(cl!=length || !Revision.shorthand(raw,pairs[i+1])) continue;
                    } else {
                        if(cl!=length && (!nine || Math.abs(cl-length)>1 || cl>maxLen)) continue;
                        if(idx>0 && !pairs[i+1].equals(pairs[1]) &&
                                !Revision.editable(nine,raw,new String[]{cand,pairs[i+1]})) continue;
                    }
                    boolean ok=true;
                    for(int j=0;j<cl;j++) {
                        int tok=ids[cand.charAt(j)];
                        if(tok==0) { ok=false; break; }
                        flat[count*maxLen+j]=tok;
                    }
                    if(!ok) continue;
                    origIdx[count]=i;
                    candScores[count]=decScores[idx];
                    if(nine && hasGram && idx>0 && dropsParticle(first,cand))
                        candScores[count]-=24;
                    count++;
                }
                if(count>=2 && origIdx[0]==0) {
                    int preLen=Math.min(4,previous.length());
                    int[] pre=new int[preLen];
                    boolean preOk=true;
                    for(int j=0;j<preLen;j++) {
                        int tok=ids[previous.charAt(previous.length()-preLen+j)];
                        if(tok==0) { preOk=false; break; }
                        pre[j]=tok;
                    }
                    if(single && !preOk) return pairs;
                    float decoderWeight=.70f;
                    boolean pair=nine && hasGram && length==2 && previous.isEmpty() && (whole&1)!=0;
                    if(nine && hasGram) {
                        // Short fragments have many near ties. Require clear
                        // neural evidence before changing the original winner.
                        // Longer sentences accumulate more grammar joins.
                        // With no left context the network sees just one
                        // transition. Give a complete keypad pair more say.
                        decoderWeight=pair ? .55f : length<=4 ? .30f : length<8 ? .80f : .40f;
                        candScores[0]+=length<=4 ? 18 : length<8 ? 3 : 6;
                    }
                    if(reuse && windows==null) windows=ByteBuffer.allocateDirect(WINDOW_BYTES);
                    if(reuse && scratch==null) scratch=ByteBuffer.allocateDirect(SCRATCH_BYTES);
                    int order=best(weights,preOk?pre:null,flat,candScores,count,maxLen,decoderWeight,
                            reuse?windows:null,reuse?scratch:null);
                    boolean close=(order&256)!=0;
                    order&=255;
                    String[] ranked=orderCandidates(pairs,origIdx,count,order,previous.isEmpty()?whole:0,pair);
                    if(close && nine && hasGram && previous.isEmpty() && ranked!=pairs)
                        protectCloseReading(ranked,pairs[0]);
                    if(nine && hasGram && length==2 && preLen>=2 && preOk && (pairSupport&1)!=0)
                        keepSupportedLeader(ranked,origIdx,count,order,whole,pairSupport,raw);
                    return ranked;
                }
                return pairs;
            }
        }
        return rerankPair(pairs,previous,raw,nine);
    }

    // Preserve the grammar winner on a near tie that would rewrite multiple
    // characters without changing the number of syllables. The neural choice
    // remains second. Different length parses still compete on segmentation.
    static void protectCloseReading(String[] ranked,String leader) {
        if(ranked.length<4 || !leader.equals(ranked[2]) || ranked[0].length()!=leader.length()) return;
        int changes=0;
        for(int i=0;i<leader.length();i++) if(leader.charAt(i)!=ranked[0].charAt(i)) changes++;
        if(changes<2) return;
        for(int i=0;i<2;i++) {
            String v=ranked[i]; ranked[i]=ranked[i+2]; ranked[i+2]=v;
        }
    }

    // orderCandidates clones when it promotes a challenger. Only swap the
    // first two positions of that copy. Preserve every split, unknown word,
    // completion and the neural runner-up. Masks refer to the original beam.
    static void keepSupportedLeader(String[] ranked,int[] offsets,int count,int order,
                                            int whole,int support,String digits) {
        int winner=order&15;
        if((support&1)==0 || winner==0 || winner>=count || offsets[0]!=0) return;
        int challenger=1<<(offsets[winner]/2);
        if((whole&1)==0 || (whole&challenger)==0 || (support&challenger)!=0 ||
                !Revision.exactPair(digits,ranked,0) || !Revision.exactPair(digits,ranked,2)) return;
        String word=ranked[0], reading=ranked[1];
        ranked[0]=ranked[2]; ranked[1]=ranked[3];
        ranked[2]=word; ranked[3]=reading;
    }

    // JNI returns the winner in the low nibble and runner-up + 1 in the next.
    // Offsets address (word, reading) pairs before the first promotion.
    static String[] orderCandidates(String[] pairs,int[] offsets,int count,int order,int whole,
                                    boolean protectPair) {
        int winner=order&15, second=(order>>4)-1;
        if(winner>=count) return pairs;
        // One transition is weak evidence for replacing a standalone word
        // with a split. Keep the split selectable in the original list.
        if(protectPair && (whole&(1<<(offsets[winner]/2)))==0) return pairs;
        String[] improved=pairs;
        if(winner>0) {
            int pos=offsets[winner];
            improved=pairs.clone();
            System.arraycopy(pairs,0,improved,2,pos);
            improved[0]=pairs[pos];
            improved[1]=pairs[pos+1];
        }
        // Keep the original leader in the first two slots. For contextual
        // single-character input, don't evict the only multi-character option.
        if(second<0 || second>=count || second==winner) return improved;
        int from=offsets[second];
        int pos=from+(second<winner?2:0);
        if(pos<6) return improved;
        // With no context, keep a real short word or its completion ahead
        // of a phrase assembled from separate dictionary records.
        int third=offsets[winner]>=4?1:2;
        if(pairs[0].length()<=4 && (whole&(1<<third))!=0 && (whole&(1<<(from/2)))==0)
            return improved;
        if(pairs[0].length()==1 && improved[2].length()==1 && improved[4].length()>1)
            return improved;
        if(improved==pairs) improved=pairs.clone();
        System.arraycopy(improved,4,improved,6,pos-4);
        improved[4]=pairs[from];
        improved[5]=pairs[from+1];
        return improved;
    }

    private String[] rerankPair(String[] pairs,String previous,String raw,boolean nine) {
        String first=pairs[0];
        int length=first.length();
        for(int i=2;i+1<Math.min(10,pairs.length);i+=2) {
            String alt=pairs[i];
            if(alt.length()!=length || first.equals(alt)) continue;
            if(!pairs[i+1].equals(pairs[1]) &&
                    !Revision.editable(nine,raw,new String[]{alt,pairs[i+1]})) continue;
            int at=0;
            while(first.charAt(at)==alt.charAt(at)) at++;
            boolean follow=at+1<length;
            if(follow && !first.regionMatches(at+2,alt,at+2,length-at-2)) continue;

            String context=previous+first.substring(0,at);
            int len=Math.min(4,context.length());
            int[] tokens=new int[len+(follow?5:3)];
            tokens[0]=2;
            for(int j=0;j<len;j++) tokens[j+1]=ids[context.charAt(context.length()-len+j)];
            tokens[len+1]=ids[first.charAt(at)];
            tokens[len+2]=ids[alt.charAt(at)];
            if(follow) {
                tokens[len+3]=ids[first.charAt(at+1)];
                tokens[len+4]=ids[alt.charAt(at+1)];
            }
            for(int token:tokens) if(token==0) return pairs;
            float threshold=(nine?3f:3.5f)+0.4f*(i/2-1);
            if(!(difference(weights,tokens,follow)>threshold)) return pairs;
            String[] improved=pairs.clone();
            System.arraycopy(pairs,0,improved,2,i);
            improved[0]=alt;
            improved[1]=pairs[i+1];
            return improved;
        }
        return pairs;
    }
}
