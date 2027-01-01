// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

/** One edit session. Offsets use UTF-16, as do TextView and InputConnection. */
final class TranslationDraft {
    String source;
    int caret;
    private String published, output="";
    private int target=-1, end=-1;
    private Object owner;
    boolean paused;

    TranslationDraft(String text) {
        source=text;
        caret=text.length();
    }
    void move(int pos) {
        caret=Math.max(0,Math.min(source.length(),pos));
        if(caret>0 && caret<source.length() && Character.isLowSurrogate(source.charAt(caret))
                && Character.isHighSurrogate(source.charAt(caret-1))) caret--;
    }
    void step(int count) {
        while(count<0 && caret>0) { caret=source.offsetByCodePoints(caret,-1); count++; }
        while(count>0 && caret<source.length()) { caret=source.offsetByCodePoints(caret,1); count--; }
    }
    void insert(String text) {
        source=source.substring(0,caret)+text+source.substring(caret);
        caret+=text.length();
    }
    boolean erase() {
        if(caret==0) return false;
        int old=caret;
        step(-1);
        source=source.substring(0,caret)+source.substring(old);
        return true;
    }
    boolean owns(Object editor) { return editor!=null && (owner==null || editor==owner); }
    boolean linked() { return !output.isEmpty(); }
    boolean current(int language) {
        return !paused && linked() && language==target && source.equals(published);
    }
    void detach() {
        paused=true;
        output="";
        published=null;
        owner=null;
        end=-1;
    }
    interface Editor {
        CharSequence before(int length);
        CharSequence selected();
        boolean select(int start,int end);
        boolean commit(String value);
    }
    // A foreign edit must never turn a refresh into an append. In particular,
    // never delete the old text first: failure must leave the document intact.
    boolean publish(Editor editor,Object connection,int cursor,int language,String value,boolean explicit) {
        if((paused && !explicit) || cursor<0 || connection==null) return false;
        CharSequence selection=editor.selected();
        if(selection!=null && selection.length()!=0) return false;
        int start=cursor;
        if(linked()) {
            if(connection!=owner || cursor!=end) return false;
            CharSequence before=editor.before(output.length());
            if(before==null || !output.contentEquals(before)) return false;
            start=end-output.length();
            if(!value.equals(output)) {
                if(!editor.select(start,end)) return false;
                selection=editor.selected();
                if(selection==null || !output.contentEquals(selection) || !editor.commit(value)) {
                    editor.select(end,end);
                    return false;
                }
            }
        } else if(value.isEmpty() || !editor.commit(value)) return false;
        published=source;
        output=value;
        target=language;
        end=start+value.length();
        owner=value.isEmpty()?null:connection;
        paused=false;
        return true;
    }
    int end() { return end; }
}
