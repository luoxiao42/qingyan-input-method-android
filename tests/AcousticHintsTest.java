// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.offline;

import java.nio.file.Files;
import java.nio.file.Paths;

public class AcousticHintsTest {
    private static int alt(int id,int cost) { return (cost<<16)|id; }
    public static void main(String[] args) throws Exception {
        String[] tokens={"","","","T","D","F","P","n"," notion","d","ker","do","cker","都","可","UI","URI","去","看"};
        assert VoiceModel.verified("")==null && VoiceModel.verified(null)==null;
        for(VoiceModel m:VoiceModel.values()) assert VoiceModel.verified(m.sha)==m;
        assert !VoiceModel.PARA.file.equals(VoiceModel.SENSE.file);
        String[] bpe={"","我","看","gi@@","th@@","ub","issue","了","don't","stop","'s","𫖯"};
        assert VoiceModel.text(bpe,new int[]{1,2,2,3,4,5,6,7},true).equals("我看看 github issue 了");
        assert VoiceModel.text(bpe,new int[]{8,9,9,10,11},true).equals("don't stop stop's 𫖯");
        assert VoiceModel.text(bpe,new int[]{1,3,4,5,7},false).equals("我gi@@th@@ub了");
        assert VoiceModel.text(bpe,new int[]{},true).isEmpty();
        AcousticHints a;
        try(var in=Files.newBufferedReader(Paths.get("data/en_mixed.tsv"))) {
            a=new AcousticHints(tokens,in);
        }
        int[] packed=new int[18];
        packed[0]=alt(6,392);
        assert a.collect(new int[]{3,4,5},packed).equals("TDF≈PDF");
        assert a.collect(new int[]{3,4,5},null).isEmpty();
        assert a.collect(new int[]{3,4,5},new int[17]).isEmpty();
        packed[0]=alt(8,95);
        assert a.collect(new int[]{7},packed).equals("n≈Notion");
        packed[0]=alt(8,160);
        assert a.collect(new int[]{7},packed).isEmpty();
        packed[0]=alt(16,10);
        assert a.collect(new int[]{15},packed).isEmpty();
        packed[0]=alt(11,50); packed[6]=alt(12,340);
        assert a.collect(new int[]{9,10},packed).equals("dker≈Docker");
        assert a.collect(new int[]{13,14},packed).equals("都可≈Docker");
        packed[0]=alt(11,200);
        assert a.collect(new int[]{13,14},packed).isEmpty();
        packed[6]=alt(12,425);
        assert a.collect(new int[]{9,10},packed).isEmpty();
        String[] pieces={"","","","do@@","k@@","er","ck@@","do","ck","re@@","ad","act",
                "ki@@","son","g@@","er@@","i","ge@@","min@@","app","用","ap@@","b","p","mi@@","c","ma@@"};
        AcousticHints para;
        try(var in=Files.newBufferedReader(Paths.get("data/en_mixed.tsv"));
            var common=Files.newBufferedReader(Paths.get("data/en_words.tsv"))) {
            para=new AcousticHints(pieces,in,true);
            para.protect(common);
        }
        int[] slots=new int[6*6];
        slots[6]=alt(6,300);
        assert para.collect(new int[]{3,4,5,19},slots).equals("doker≈Docker");
        assert para.collect(new int[]{3,4,5,20,12,13},slots).isEmpty();
        assert para.collect(new int[]{7,4,5},slots).isEmpty(); // never fuse two words
        assert para.collect(new int[]{3,4},slots).isEmpty();
        slots[6]=alt(8,50);
        assert para.collect(new int[]{3,4,5},slots).isEmpty(); // wrong word boundary
        slots[6]=alt(11,80);
        assert para.collect(new int[]{9,10},slots).isEmpty(); // read is already a word
        slots[6]=alt(23,201);
        assert para.collect(new int[]{21,22},slots).equals("apb≈App");
        slots[0]=alt(26,121);
        slots[6]=0;
        assert para.collect(new int[]{24,25},slots).isEmpty();
        slots[0]=alt(17,450);
        slots[6]=alt(18,470);
        assert para.collect(new int[]{14,15,16},slots).equals("geri≈Gemini");
        slots[7]=slots[6]; slots[6]=alt(9,200);
        assert para.collect(new int[]{14,15,16},slots).isEmpty();
        assert para.collect(new int[]{14,15,16},null).isEmpty();
        // Split acronyms require real per-slot evidence. Keep the original spaces so
        // the IME can verify that the phrase still occurs once in the final text.
        String[] split={"","","","g","k","t","p","a@@","b","ap@@","j","to@@","ti@@","k@@",
                "i","a","u","r","我","love","t@@","s","l","e","x","o","m",
                "je@@","ts","cha@@","gi@@","t","ho@@","b","hu@@","都","可","do@@","cker","do","ck@@","er","re@@","am","ad","act","j@@"};
        try(var in=Files.newBufferedReader(Paths.get("data/en_mixed.tsv"));
            var common=Files.newBufferedReader(Paths.get("data/en_words.tsv"))) {
            para=new AcousticHints(split,in,true);
            para.protect(common);
        }
        int[] evidence=new int[6*16];
        assert para.collect(new int[]{3,4,5},evidence).isEmpty();
        evidence[6]=alt(6,457);
        assert para.collect(new int[]{3,4,5},evidence).equals("g k t≈GPT");
        assert para.collect(new int[]{3,4,5,19},evidence).isEmpty();
        assert para.collect(new int[]{3,4,5,14,14,14,14,14,14,14,14},evidence).isEmpty();
        evidence[6]=alt(6,481);
        assert para.collect(new int[]{3,4,5},evidence).isEmpty();
        evidence[0]=alt(9,0);
        evidence[6]=alt(6,208);
        assert para.collect(new int[]{7,8},evidence).equals("ab≈App");
        evidence[6]=alt(6,241);
        assert para.collect(new int[]{7,8},evidence).isEmpty();
        evidence[6]=0;
        assert para.collect(new int[]{7,8},evidence).isEmpty();
        evidence[0]=alt(12,329);
        assert para.collect(new int[]{10,4,11,4},evidence).equals("j k tok≈TikTok");
        assert para.collect(new int[]{10,4,11,13},evidence).isEmpty();
        assert para.collect(new int[]{10,4,11,4,19},evidence).isEmpty();
        evidence[0]=0;
        evidence[6]=alt(6,100);
        assert para.collect(new int[]{3,6,5},evidence).isEmpty(); // already GPT
        java.util.Arrays.fill(evidence,0);
        evidence[0]=alt(18,55);
        evidence[1]=alt(7,410);
        evidence[6]=alt(18,130);
        assert para.collect(new int[]{17,23},evidence).isEmpty();
        evidence[7]=alt(14,380);
        assert para.collect(new int[]{17,23},evidence).equals("r e≈AI");
        evidence[6]=alt(18,350); // second slot confident
        assert para.collect(new int[]{17,23},evidence).isEmpty();
        evidence[6]=alt(18,130);
        evidence[7]=alt(14,450); // combined gap too large
        assert para.collect(new int[]{17,23},evidence).isEmpty();
        java.util.Arrays.fill(evidence,0);
        evidence[0]=alt(29,200);
        evidence[6]=alt(5,150);
        assert para.collect(new int[]{27,28,3,6,5},evidence).equals("jets g p t≈ChatGPT");
        assert para.collect(new int[]{27,28,3,5,5},evidence).isEmpty();
        evidence[18]=alt(6,200);
        assert para.collect(new int[]{27,28,3,5,5},evidence).equals("jets g t t≈ChatGPT");
        assert para.collect(new int[]{27,28,3,5,5,19},evidence).isEmpty();
        java.util.Arrays.fill(evidence,0);
        evidence[12]=alt(34,150);
        assert para.collect(new int[]{30,31,32,33},evidence).equals("git hob≈GitHub");
        assert para.collect(new int[]{30,31,34,33},evidence).isEmpty();
        evidence[0]=alt(37,100);
        evidence[6]=alt(38,180);
        assert para.collect(new int[]{35,36},evidence).equals("都可≈Docker");
        evidence[0]=alt(39,100); // missing continuation on the first BPE alternative
        assert para.collect(new int[]{35,36},evidence).isEmpty();
        evidence[0]=alt(37,100);
        evidence[6]=0;
        assert para.collect(new int[]{35,36},evidence).isEmpty();
        // A stronger common word on the same path should suppress a weaker technical one.
        java.util.Arrays.fill(evidence,0);
        evidence[6]=alt(45,300);
        assert para.collect(new int[]{42,43},evidence).equals("ream≈React");
        evidence[6]=alt(44,150);
        evidence[7]=alt(45,300);
        assert para.collect(new int[]{42,43},evidence).isEmpty();
        evidence[6]=alt(45,150);
        evidence[7]=alt(44,150);
        assert para.collect(new int[]{42,43},evidence).isEmpty();
        evidence[7]=alt(44,300);
        assert para.collect(new int[]{42,43},evidence).equals("ream≈React");
        java.util.Arrays.fill(evidence,0);
        evidence[0]=alt(29,250);
        evidence[18]=alt(6,150);
        assert para.collect(new int[]{46,5,3,5,5},evidence).equals("jt g t t≈ChatGPT");
        assert para.collect(new int[]{3,5,3,5,5},evidence).isEmpty();
        String[] parts={"","","","al@@","了","a","ol@@","am@@","ve@@","xo@@","ra","xi@@","阿","姨","al","am","go@@"};
        AcousticHints mixed;
        try(var in=Files.newBufferedReader(Paths.get("data/en_mixed.tsv"))) {
            mixed=new AcousticHints(parts,in,true);
        }
        int[] cross=new int[18];
        cross[0]=alt(6,300); cross[6]=alt(7,60);
        assert mixed.collect(new int[]{3,4,5},cross).equals("al 了 a≈Ollama");
        assert mixed.collect(new int[]{14,4,5},cross).isEmpty(); // clean boundary, not broken BPE
        assert mixed.collect(new int[]{12,13,5},cross).isEmpty();
        cross[6]=alt(15,60);
        assert mixed.collect(new int[]{3,4,5},cross).isEmpty(); // no continuation
        cross[6]=alt(7,450);
        assert mixed.collect(new int[]{3,4,5},cross).isEmpty();
        cross[0]=0; cross[6]=alt(11,75);
        int[] proper={8,9,10};
        assert mixed.collect(proper,cross,"云舟设计,Vexira").equals("vexora≈Vexira");
        assert mixed.collect(proper,cross,"").isEmpty(); // no cross-request personal vocabulary
        assert mixed.collect(proper,cross,"Vexira.").isEmpty();
        System.out.println("acoustic alternatives OK");
    }
}
