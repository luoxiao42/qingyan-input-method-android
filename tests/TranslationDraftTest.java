// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

public final class TranslationDraftTest {
    private static final class Field implements TranslationDraft.Editor {
        String text="A: []";
        int start=4,end=4,writes;
        boolean refuse,hideSelection;
        public CharSequence before(int n) { return text.substring(Math.max(0,start-n),start); }
        public CharSequence selected() { return hideSelection?null:text.substring(start,end); }
        public boolean select(int a,int b) { start=a; end=b; return true; }
        public boolean commit(String value) {
            if(refuse) return false;
            writes++;
            text=text.substring(0,start)+value+text.substring(end);
            end=start+=value.length();
            return true;
        }
    }
    public static void main(String[] args) {
        Field f=new Field();
        TranslationDraft d=new TranslationDraft("我去");
        assert d.publish(f,f,4,1,"I'll go",false);
        assert f.text.equals("A: [I'll go]") && d.current(1) && !d.current(2);
        assert d.owns(f) && !d.owns(null) && !d.owns(new Object());
        d.move(1);
        d.insert("明天");
        assert d.source.equals("我明天去") && !d.current(1);
        assert d.publish(f,f,f.end,1,"I'll go tomorrow",false);
        assert f.text.equals("A: [I'll go tomorrow]");
        assert d.publish(f,f,f.end,2,"Voy mañana",true);
        assert f.text.equals("A: [Voy mañana]") && d.current(2);
        assert d.publish(f,f,f.end,2,"Voy mañana",false) && f.writes==3;
        assert !d.publish(f,new Object(),f.end,1,"bad",true);
        assert !d.publish(f,f,f.end-1,1,"bad",false);
        f.refuse=true;
        assert !d.publish(f,f,f.end,1,"bad",false) && f.start==f.end;
        f.refuse=false;
        f.hideSelection=true;
        assert !d.publish(f,f,f.end,1,"bad",false) && f.start==f.end;
        f.hideSelection=false;
        assert f.text.equals("A: [Voy mañana]") && f.writes==3;
        f.text="A: [Hoy mañana]";
        assert !d.publish(f,f,f.end,1,"bad",false);
        d.detach();
        assert !d.publish(f,f,f.end,1,"bad",false) && f.writes==3;
        assert d.publish(f,f,f.end,1,"!",true);
        assert f.text.equals("A: [Hoy mañana!]");
        d.move(d.source.length());
        while(d.erase()) {}
        assert d.publish(f,f,f.end,1,"",false);
        assert f.text.equals("A: [Hoy mañana]") && !d.linked();
        d.insert("早😀好");
        d.move(2);
        assert d.caret==1;
        d.step(1);
        assert d.erase() && d.source.equals("早好");
        f.select(0,2);
        assert !d.publish(f,f,0,1,"bad",false);
        System.out.println("Translation edits, target changes, guarded replacement and recovery OK");
    }
}
