// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.offline;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.regex.Pattern;

/** Worker-only. Reassemble a few whole English alternatives from the same CTC emissions or Paraformer slots.
 * The dictionary only validates spellings. Never search it for a nearest neighbour. */
final class AcousticHints {
    static final int FANOUT=6; // qy::fanout. Top 16 bits are the gap in hundredths.
    private final HashMap<String,String> words=new HashMap<>();
    private final HashSet<String> prefixes=new HashSet<>();
    // Only an unambiguous missing doubled consonant in a longer name.
    private final HashMap<String,String> simplified=new HashMap<>();
    private final String[] tokens;
    private final boolean bpe;
    private final HashSet<String> protectedWords=new HashSet<>();

    AcousticHints(String[] tokens,BufferedReader in) throws IOException {
        this(tokens,in,false);
    }
    AcousticHints(String[] tokens,BufferedReader in,boolean bpe) throws IOException {
        this.tokens=tokens;
        this.bpe=bpe;
        for(String line;(line=in.readLine())!=null;) {
            String[] columns=line.split("\t");
            if(columns.length>=2 && columns[0].equalsIgnoreCase(columns[1])) add(columns[1]);
        }
        add("Typeless"); // Also in the speech prompt.
    }
    // Recognized common words are never targets for speculative respelling.
    // They are not added to the search trie.
    void protect(BufferedReader in) throws IOException {
        for(String line;(line=in.readLine())!=null;) {
            int tab=line.indexOf('\t');
            if(tab>0)protectedWords.add(line.substring(0,tab).toLowerCase(Locale.ROOT));
        }
    }
    private void add(String name) {
        if(!letters(name) || name.length()>24)return;
        String key=name.toLowerCase(Locale.ROOT);
        words.put(key,name);
        for(int i=1;i<key.length();i++) {
            prefixes.add(key.substring(0,i));
            if(!bpe || key.length()<5 || key.charAt(i)!=key.charAt(i-1) || "aeiou".indexOf(key.charAt(i))>=0)continue;
            String variant=key.substring(0,i)+key.substring(i+1);
            simplified.merge(variant,name,(a,b)->a.equals(b)?a:"");
            for(int k=1;k<variant.length();k++)prefixes.add(variant.substring(0,k));
        }
    }
    private static boolean letters(String s) {
        if(s.isEmpty())return false;
        for(int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            if(!(c>='a' && c<='z' || c>='A' && c<='Z'))return false;
        }
        return true;
    }
    private String piece(int id) {
        if(id<=2 || id>=tokens.length || tokens[id]==null)return "";
        String s=tokens[id].trim();
        if(bpe && s.endsWith("@@"))s=s.substring(0,s.length()-2);
        return letters(s)?s.toLowerCase(Locale.ROOT):"";
    }
    private static boolean aligned(String a,String b) {
        if(a.length()==1)return b.startsWith(a);
        return b.startsWith(a.substring(0,2)) || b.endsWith(a.substring(a.length()-2))
                || b.charAt(0)==a.charAt(0) && b.charAt(b.length()-1)==a.charAt(a.length()-1);
    }
    private static final Pattern SPELLED_TAIL=Pattern.compile("[a-zA-Z]{2,}(?: [a-zA-Z]){3,6}");
    // Request-scoped. Never add a personal spelling to the resident model.
    private final class Vocabulary {
        final HashMap<String,String> extra;
        Vocabulary(String terms) {
            if(!bpe || terms.isEmpty() || terms.length()>219) { extra=null; return; }
            extra=new HashMap<>();
            for(String w:terms.split(",")) {
                if(extra.size()==20)break;
                if(w.length()>=3 && w.length()<=16 && letters(w))extra.put(w.toLowerCase(Locale.ROOT),w);
            }
        }
        String get(String key) {
            String own=extra==null?null:extra.get(key);
            return own==null?words.get(key):own;
        }
        boolean longer(String key) {
            if(prefixes.contains(key))return true;
            if(extra!=null)for(String w:extra.keySet())if(w.startsWith(key) && w.length()>key.length())return true;
            return false;
        }
    }
    private final class Search {
        final Vocabulary vocab;
        final String original;
        final boolean acronym, split, spelledTail;
        // On longer BPE names, two runner-up fragments may jointly
        // support a word. Never widen the gap limit of an individual slot.
        int best=bpe?1101:601;
        String match;
        Search(String source,Vocabulary vocab) {
            this.vocab=vocab;
            split=bpe && source.indexOf(' ')>=0;
            original=(split?source.replace(" ",""):source).toLowerCase(Locale.ROOT);
            // A stem followed by at least three spelled letters carries
            // independent anchors even when one interior letter is wrong.
            spelledTail=split && SPELLED_TAIL.matcher(source).matches();
            acronym=source.length()==3 && source.equals(source.toUpperCase(Locale.ROOT));
        }
        void visit(int[] ids,int[] choices,int i,int end,String prefix,int edits,int cost,boolean runners) {
            if(cost>best || edits>2 && cost>700)return;
            if(i==end) {
                // The technical dictionary is selective. A stronger ordinary
                // completion of the same BPE path (e.g. read vs React) vetoes
                // a weaker brand hint, but never becomes a suggestion itself.
                if(bpe && !split && edits>0 && protectedWords.contains(prefix) && vocab.get(prefix)==null) {
                    best=cost;
                    match=null;
                    return;
                }
                // Two-letter names are too easy to invent. Only suggest AI for a
                // two-letter run, with both readings in the actual slot alternatives
                // and both top choices uncertain (runner-up within ~20:1 odds).
                boolean ai=split && original.length()==2 && prefix.equals("ai") && edits==2
                        && cost<=850 && (choices[(end-2)*FANOUT]>>>16)<=300
                        && (choices[(end-1)*FANOUT]>>>16)<=300;
                if(!ai && cost>700 && (!runners || prefix.length()<5))return;
                String name=vocab.get(prefix);
                if(name==null && bpe && !split && edits>0 && cost<=500 && original.length()>=4
                        && prefix.endsWith(original.substring(original.length()-2))) {
                    name=simplified.get(prefix);
                    if(name!=null && name.isEmpty())return;
                }
                if(name==null)return;
                boolean spelled=split && original.length()==3 && prefix.length()==3 && edits==1
                        && cost<=480 && name.equals(name.toUpperCase(Locale.ROOT));
                boolean clipped=bpe && !split && original.length()==2 && prefix.length()==3 && runners && cost<=240
                        && edits==2 && prefix.charAt(0)==original.charAt(0);
                boolean initials=bpe && !split && original.length()==3 && prefix.length()==3
                        && edits==1 && cost<=230 && name.equals(name.toUpperCase(Locale.ROOT))
                        && prefix.charAt(1)==original.charAt(1) && prefix.charAt(2)==original.charAt(2);
                boolean shortMatch=acronym || spelled || clipped || initials || bpe && original.length()==3 && cost<=300
                        && edits==1 && prefix.startsWith(original.substring(0,2));
                if(edits==0 || original.length()==1 && cost>140)return;
                boolean anchored=aligned(original,prefix);
                if(spelledTail && prefix.length()>=5 && cost<=700) {
                    int n=original.length(), m=prefix.length();
                    anchored|=original.charAt(n-3)==prefix.charAt(m-3) && original.charAt(n-1)==prefix.charAt(m-1);
                }
                if(!ai && (prefix.length()<(shortMatch?3:4) || !clipped && !anchored))return;
                if(cost<best)match=name;
                else if(!name.equals(match))match=null; // Ambiguous tie.
                best=cost;
                return;
            }
            if(!prefix.isEmpty() && !vocab.longer(prefix))return;
            String main=piece(ids[i]);
            visit(ids,choices,i+1,end,prefix+main,edits,cost,runners);
            if(edits==2 && !spelledTail || edits==3)return;
            for(int j=i*FANOUT;j<(i+1)*FANOUT;j++) {
                int alt=choices[j], gap=alt>>>16;
                if(cost+gap>best)break;
                String s=piece(alt&65535);
                if(bpe && !s.isEmpty() && (!split || i+1==end)
                        && tokens[alt&65535].endsWith("@@")!=(i+1<end))continue;
                if(!s.isEmpty() && !s.equals(main))visit(ids,choices,i+1,end,prefix+s,edits+1,cost+gap,
                        runners && j==i*FANOUT);
            }
        }
    }
    // A Chinese-looking pair needs two independent Latin emissions, not just a
    // phonetic resemblance. Admission of a resulting edit is checked again by the IME.
    private String pair(int[] choices,int i,Vocabulary vocab) {
        int start=i*FANOUT;
        String candidate=null;
        for(int a=start;a<start+FANOUT;a++) {
            int cost=choices[a]>>>16;
            if(cost>160)break;
            String left=piece(choices[a]&65535);
            if(left.isEmpty() || bpe && !tokens[choices[a]&65535].endsWith("@@"))continue;
            for(int b=start+FANOUT;b<start+2*FANOUT;b++) {
                if(cost+(choices[b]>>>16)>=500)break;
                String right=piece(choices[b]&65535);
                if(right.length()<2 || left.length()+right.length()<5
                        || bpe && tokens[choices[b]&65535].endsWith("@@"))continue;
                String word=vocab.get(left+right);
                if(word==null)continue;
                if(candidate!=null && !word.equals(candidate))return null;
                candidate=word;
            }
        }
        return candidate;
    }
    private static boolean han(String s) {
        return s!=null && s.length()==1 && s.charAt(0)>='一' && s.charAt(0)<='鿿';
    }
    // Search only a complete run. Besides spelled initials and a final
    // fragment, allow a fragmented stem plus initials, or two BPE fragments.
    // Two ordinary English words must not become a guessed product name.
    private int fragments(int[] ids,int[] choices,int start,StringBuilder out,Vocabulary vocab) {
        int end=start, first=0, singles=0, parts=0, known=0, wordStart=start;
        StringBuilder span=new StringBuilder();
        StringBuilder tail=new StringBuilder();
        while(end<ids.length && end-start<10) {
            String item=piece(ids[end]);
            if(item.isEmpty())break;
            if(tail.length()==0 && span.length()>0)span.append(' ');
            span.append(item);
            tail.append(item);
            if(tokens[ids[end++]].endsWith("@@"))continue;
            if(parts++==0)first=tail.length();
            if(tail.length()==1)singles++;
            else {
                if(protectedWords.contains(tail.toString()) || vocab.get(tail.toString())!=null)known++;
                if(first>1 && end-wordStart<2)return start;
                if(first>1 && parts>1 && (first<3 || tail.length()<3))return start;
                if(first==1 && (known>0 || end<ids.length && !piece(ids[end]).isEmpty()))return start;
            }
            tail.setLength(0);
            wordStart=end;
        }
        if(parts<2 || singles>6 || span.length()>24 || tail.length()!=0
                || end<ids.length && !piece(ids[end]).isEmpty())return start;
        boolean initials=singles>=2 && singles==parts-1;
        boolean twoPieces=parts==2 && singles==0 && known<2;
        if(first>1 && !initials && !twoPieces)return start;
        Search s=new Search(span.toString(),vocab);
        if(vocab.get(s.original)!=null || protectedWords.contains(s.original))return start;
        s.visit(ids,choices,start,end,"",0,0,true);
        if(s.match==null || out.length()+span.length()+s.match.length()+2>120)return start;
        if(out.length()>0)out.append('；');
        out.append(span).append('≈').append(s.match);
        return end;
    }
    // A BPE continuation followed by one Han token and an English ending
    // can be a broken word. Require a strong Latin alternative at the break.
    // Ambiguous spellings, whole English words and plain Han are left alone.
    private String bridge(int[] ids,int[] choices,int i,Vocabulary vocab) {
        if(i+2>=ids.length || !tokens[ids[i]].endsWith("@@") || !han(tokens[ids[i+1]])
                || i>0 && !piece(ids[i-1]).isEmpty()
                || i+3<ids.length && !piece(ids[i+3]).isEmpty())return null;
        String tail=piece(ids[i+2]);
        if(tail.isEmpty() || tokens[ids[i+2]].endsWith("@@"))return null;
        int middle=choices[(i+1)*FANOUT];
        String mid=piece(middle&65535);
        if(mid.isEmpty() || (middle>>>16)>160 || !tokens[middle&65535].endsWith("@@"))return null;
        String unique=null;
        for(int j=-1;j<FANOUT;j++) {
            int alt=j<0?ids[i]:choices[i*FANOUT+j];
            if((middle>>>16)+(alt>>>16)>500)break;
            String left=piece(alt&65535);
            if(left.isEmpty() || !tokens[alt&65535].endsWith("@@"))continue;
            String path=left+mid+tail;
            if(path.length()<5 || path.length()>24)continue;
            if(protectedWords.contains(path) && vocab.get(path)==null)return null;
            String name=vocab.get(path);
            if(name==null)name=simplified.get(path);
            if(name==null)continue;
            if(name.isEmpty() || unique!=null && !unique.equals(name))return null;
            unique=name;
        }
        if(unique==null)return null;
        String from=piece(ids[i])+" "+tokens[ids[i+1]]+" "+tail;
        return from.length()>24?null:from+"≈"+unique;
    }
    String collect(int[] ids,int[] choices) { return collect(ids,choices,""); }
    String collect(int[] ids,int[] choices,String terms) {
        if(choices==null || ids.length>512 || choices.length<ids.length*FANOUT)return "";
        StringBuilder out=new StringBuilder();
        Vocabulary vocab=new Vocabulary(terms);
        boolean latin=false, unresolved=false;
        for(int i=0;i<ids.length;) {
            if(piece(ids[i]).isEmpty()){i++;continue;}
            latin=true;
            if(bpe) {
                String joined=bridge(ids,choices,i,vocab);
                if(joined!=null && out.length()+joined.length()+1<=120) {
                    if(out.length()>0)out.append('；');
                    out.append(joined);
                    i+=3;
                    continue;
                }
            }
            int start=i;
            StringBuilder source=new StringBuilder(bpe?piece(ids[i]):tokens[ids[i]].trim());
            i++;
            while(i<ids.length && !piece(ids[i]).isEmpty() &&
                    (bpe?tokens[ids[i-1]].endsWith("@@"):!tokens[ids[i]].startsWith(" "))) {
                source.append(bpe?piece(ids[i]):tokens[ids[i]]);
                i++;
            }
            if(bpe && tokens[ids[i-1]].endsWith("@@"))continue;
            if(i-start>12 || source.length()>24)continue;
            if(bpe && i<ids.length && !piece(ids[i]).isEmpty() && (start==0 || piece(ids[start-1]).isEmpty())) {
                int next=fragments(ids,choices,start,out,vocab);
                if(next>start) { i=next; continue; }
            }
            Search search=new Search(source.toString(),vocab);
            if(vocab.get(search.original)!=null || protectedWords.contains(search.original))continue;
            if(bpe && i-start<2)continue;
            search.visit(ids,choices,start,i,"",0,0,true);
            // A partial list can anchor the editor on one name and prevent it
            // correcting the other. Leave competing unknown BPE words to context.
            if(bpe && search.match==null && source.length()>=3)unresolved=true;
            if(search.match!=null) {
                if(out.length()+source.length()+search.match.length()+2>120)break;
                if(out.length()>0)out.append('；');
                out.append(source).append('≈').append(search.match);
            }
        }
        if(unresolved)return "";
        if(!latin) {
            for(int i=0;i+1<ids.length;i++) {
                String a=tokens[ids[i]], b=tokens[ids[i+1]];
                if(!han(a) || !han(b))continue;
                String word=pair(choices,i,vocab);
                if(word==null)continue;
                if(out.length()>0)return "";
                out.append(a).append(b).append('≈').append(word);
            }
        }
        return out.toString();
    }
}
