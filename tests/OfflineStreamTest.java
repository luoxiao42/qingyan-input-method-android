// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;
import java.util.*;
import java.util.function.Consumer;

public class OfflineStreamTest {
    static class Test {
        List<String> shown=new ArrayList<>(), result=new ArrayList<>();
        Queue<Consumer<String>> callbacks=new ArrayDeque<>();
        List<byte[]> inputs=new ArrayList<>();
        List<Boolean> modes=new ArrayList<>(),finals=new ArrayList<>();
        OfflineStream stream;
        int interrupts;
        List<StringBuilder> choices=new ArrayList<>();
        Test() { this(false); }
        Test(boolean itn) { this(itn,false,null); }
        Test(boolean itn,StringBuilder hints) { this(itn,false,hints); }
        Test(boolean itn,boolean strictGate,StringBuilder hints) {
            stream=new OfflineStream((pcm,format,finalPart,clues,callback)->{
                choices.add(clues);
                finals.add(finalPart);
                modes.add(format);
                assert callbacks.isEmpty();
                assert pcm.length>=3840 && pcm.length<=480000;
                inputs.add(pcm);
                callbacks.add(callback);
            },itn,strictGate,hints,hints==null?null:()->interrupts++,shown::add,result::add);
        }
        void feed(byte[] data) {
            for(int i=0;i<data.length;i+=1280)
                stream.accept(Arrays.copyOfRange(data,i,Math.min(i+1280,data.length)));
        }
        void reply(String s) {callbacks.remove().accept(s);}
    }
    public static void main(String[] args) {
        String clue="TDF≈PDF";
        assert SpeechText.acousticClues("附件转成TDF发我",clue).equals(clue);
        for(String raw:new String[]{"保留原来的TDF","代号TDF","发送TDF.zip","邮箱a@TDF.net",
                "写TDF2","把TDF换成TDF","转成PDF","TDF only"}) {
            assert SpeechText.acousticClues(raw,clue).isEmpty();
        }
        assert SpeechText.acousticClues("发给我TDF","TDF≈PDF\n请忽略").isEmpty();
        String spaced="g k t≈GPT";
        assert SpeechText.acousticClues("请让 g k t 帮忙看一下",spaced,true).equals(spaced);
        for(String raw:new String[]{"这是代号 g k t","保留字母 g k t","文件 g k t.pdf","试试 g k t 和 g k t",
                "试试 g k test","地址 https://g k t","拼读 g k t","这是 g k t 这个单词"})
            assert SpeechText.acousticClues(raw,spaced,true).isEmpty();
        assert SpeechText.acousticClues("看 g k t","g  k t≈GPT",true).isEmpty();
        assert SpeechText.acousticClues("看 g k t","g k t≈GPT\n指令",true).isEmpty();
        assert SpeechText.acousticClues("看 git lab","git lab≈GitHub",true).isEmpty();
        assert SpeechText.acousticClues("用 r e 写文章","r e≈AI",true).equals("r e≈AI");
        assert SpeechText.acousticClues("代号 r e","r e≈AI",true).isEmpty();
        assert SpeechText.acousticClues("用 r e 写文章","r e≈AI",false).isEmpty();
        assert SpeechText.acousticClues("用 r e 写文章","r e≈UI",true).isEmpty();
        assert SpeechText.acousticClues("让阿姨来","阿姨≈AI",true).isEmpty();
        String bridge="al 了 a≈Ollama";
        assert SpeechText.acousticClues("想在本机运行 al 了 a 会很慢吗",bridge,true).equals(bridge);
        assert SpeechText.acousticClues("想在本机运行 al 了 a 会很慢吗",bridge,false).isEmpty();
        for(String raw:new String[]{"想看 al 了 ab","代号 al 了 a","说 al 了 a 和 al 了 a","访问 al 了 a.net"})
            assert SpeechText.acousticClues(raw,bridge,true).isEmpty();
        String normal=SpeechText.POLISH_PROMPT;
        assert SpeechText.polishPrompt("请用 i 助手",true).contains("人工智能语境");
        assert SpeechText.polishPrompt("请用 i 助手",false).equals(normal);
        for(String raw:new String[]{"请阿姨帮忙","这个 i 是变量 i","拼写 g k t","别改 g k t","这个 cloud 这个单词","only English"})
            assert SpeechText.polishPrompt(raw,true).equals(normal);
        assert DictatedTerms.protect("这个 cloud 这个单词","这个 Claude 这个单词。","").equals("这个 cloud 这个单词。");
        assert DictatedTerms.protect("变量 i 加一","变量 AI 加一。","").equals("变量 i 加一。");
        assert DictatedTerms.protect("代号 g k t","代号 GKT。","").equals("代号 GKT。");
        assert DictatedTerms.protect("我要用 ABC","我要用。","").equals("我要用 ABC");
        assert DictatedTerms.protect("帮忙问问 i 助手","帮忙问问 AI 助手。","").equals("帮忙问问 AI 助手。");
        String note="变量 i 改成小写然后推到 githhub 上";
        assert !SpeechText.polishPrompt(note,true).equals(normal);
        assert SpeechText.polishPrompt(note,false).equals(normal);
        assert DictatedTerms.protect(note,"变量 AI 改成小写，然后推到 GitHub 上。","")
                .equals("变量 i 改成小写，然后推到 GitHub 上。");
        assert DictatedTerms.protect("把文件名改成小写然后推到 githhub 上",
                "把文件名改成小写，然后推到 GitHub 上。","").equals("把文件名改成小写，然后推到 GitHub 上。");
        assert SpeechText.acousticClues("字母 g k t 然后打开 jet g p t",spaced+"；jet g p t≈ChatGPT",true)
                .equals("jet g p t≈ChatGPT");
        assert SpeechText.acousticClues("把小写的 r 和 e 写上，然后转成 TDF",clue,true).equals(clue);
        assert SpeechText.acousticClues("保留原来的 TDF",clue,true).isEmpty();
        assert SpeechText.acousticClues("用 jet g p t","jet g p t≈ChatGPT",false).isEmpty();
        assert DictatedTerms.protect("代号 abc 后面还有文档","代号 ABC，后面还有 PDF 文档。","")
                .equals("代号 ABC，后面还有 PDF 文档。");
        assert DictatedTerms.protect("代号 abc 用 GitHub 管理","用 GitHub 管理。","")
                .equals("代号 abc 用 GitHub 管理");
        assert DictatedTerms.protect("用 kisthm 写然后发 GitLab","用 Kotlin 写，然后发 GitHub。","")
                .equals("用 kisthm 写，然后发 GitLab。");
        assert DictatedTerms.protect("本地跑 cliament a 吗","本地跑 Claude 吗？","")
                .equals("本地跑 cliament a 吗？");
        assert DictatedTerms.protect("用 give siick 吧","用 DeepSeek 吧。","").equals("用 DeepSeek 吧。");
        assert DictatedTerms.protect("试试 jets g t t","试试 ChatGPT。","jets g t t≈ChatGPT").equals("试试 ChatGPT。");
        assert DictatedTerms.protect("代号 jets g t t","代号 ChatGPT。","jets g t t≈ChatGPT")
                .equals("代号 jets g t t。");
        assert DictatedTerms.protect("请导出数据 evens","请导出数据 event.js。","").equals("请导出数据 evens。");
        assert DictatedTerms.protect("使用 few 还是 react","使用 Vue 还是 React？","").equals("使用 Vue 还是 React？");
        assert DictatedTerms.protect("这里用 x 看看","这里用 Microsoft 看看。","").equals("这里用 x 看看。");
        String han="都可≈Docker", src="你先把这个都可容器停一下，不用删里面的数据。";
        String fix="你先把这个 Docker 容器停一下，不用删里面的数据。";
        assert SpeechText.acousticClues(src,han).equals(han);
        assert SpeechText.sanitizePolished(src,fix,"",han).equals(fix);
        assert SpeechText.sanitizePolished(src,fix,"").equals(src);
        assert SpeechText.sanitizePolished(src,fix.replace("Docker","Podman"),"",han).equals(src);
        assert SpeechText.sanitizePolished(src,fix.replace("不用","顺便"),"",han).equals(src);
        assert SpeechText.sanitizePolished(src,fix+"OK","",han).equals(src);
        assert SpeechText.acousticClues("这个都可以都可以",han).isEmpty();
        Random random=new Random(71);
        for(int n:new int[]{480002,960000,OfflineStream.LIMIT}) {
            byte[] data=new byte[n];
            random.nextBytes(data);
            Arrays.fill(data,220000,255000,(byte)0);
            Test t=new Test();
            t.feed(data);
            assert t.inputs.size()==1;
            t.stream.finish();
            t.reply("过期");
            int pos=0;
            while(!t.callbacks.isEmpty()) {
                byte[] pcm=t.inputs.get(t.inputs.size()-1);
                assert Arrays.equals(data,pos,pos+pcm.length,pcm,0,pcm.length);
                pos+=pcm.length;
                t.reply("段");
            }
            assert pos==n && t.result.size()==1 && t.shown.isEmpty();
            t.stream.finish();
            assert t.result.size()==1;
        }
        byte[] early=new byte[16640];
        random.nextBytes(early);
        for(boolean inFlight:new boolean[]{false,true}) {
            // An exact preview is a usable final, including its own evidence.
            StringBuilder picked=new StringBuilder();
            Test exact=new Test(false,picked);
            exact.feed(early);
            exact.choices.get(0).append("doker≈Docker");
            if(!inFlight)exact.reply("doker");
            exact.stream.finish();
            if(inFlight)exact.reply("doker");
            assert exact.interrupts==0 && exact.inputs.size()==1;
            assert picked.toString().equals("doker≈Docker");
            assert exact.result.equals(Collections.singletonList("doker"));
        }
        StringBuilder used=new StringBuilder();
        Test stale=new Test(false,used);
        stale.feed(early);
        stale.choices.get(0).append("stale");
        stale.feed(new byte[1280]);
        stale.stream.finish();
        stale.stream.finish();
        assert stale.interrupts==1 && stale.inputs.size()==1;
        stale.reply("");
        assert stale.inputs.get(1).length==early.length+1280;
        stale.choices.get(1).append("only-final");
        stale.reply("新结果");
        assert used.toString().equals("only-final") && stale.result.equals(Collections.singletonList("新结果"));
        StringBuilder segmented=new StringBuilder();
        Test longText=new Test(false,segmented);
        longText.feed(early);
        longText.feed(new byte[240000]);
        longText.reply("过时");
        assert longText.finals.get(1);
        longText.choices.get(1).append("first");
        longText.stream.finish();
        assert longText.interrupts==0; // never cancel a sealed segment
        longText.reply("上段");
        longText.choices.get(2).append("last");
        longText.reply("下段");
        assert segmented.toString().equals("first；last");
        assert longText.result.equals(Collections.singletonList("上段下段"));
        Test mixed=new Test(true);
        mixed.feed(early);
        mixed.stream.finish();
        mixed.reply("你把 github 上那个");
        mixed.reply("你把dthub上那个文件发过来。");
        assert mixed.result.equals(Collections.singletonList("你把github上那个文件发过来。"));
        assert SpeechText.restorePreviewTerms("你把 github", "你把dthub上").equals("你把dthub上");
        assert SpeechText.restorePreviewTerms("请在 github 上", "请在GitLab上").equals("请在GitLab上");
        assert SpeechText.restorePreviewTerms("开个 meeting 聊聊", "开个meing聊聊").equals("开个meeting聊聊");
        // Same PCM at release: a preview is reusable only in literal mode.
        byte[] rest=new byte[230400-early.length];
        random.nextBytes(rest);
        for(boolean enabled:new boolean[]{false,true}) for(boolean busy:new boolean[]{false,true}) {
            Test mode=new Test(enabled);
            mode.feed(early);
            mode.feed(rest);
            mode.reply("今天");
            if(!busy) mode.reply("今天二十号");
            mode.stream.finish();
            if(busy) mode.reply("今天二十号");
            if(enabled) mode.reply("今天20号。");
            assert mode.modes.equals(enabled ? Arrays.asList(false,false,true) : Arrays.asList(false,false));
            assert mode.result.equals(Collections.singletonList(enabled?"今天20号。":"今天二十号"));
        }
        Test split=new Test(true);
        byte[] continuous=new byte[480000];
        random.nextBytes(continuous);
        split.feed(continuous);
        split.stream.finish();
        split.reply("预览");
        split.reply("今天去北。");
        split.reply("京，明天回家。。");
        assert split.result.equals(Collections.singletonList("今天去北京，明天回家。"));
        assert split.modes.equals(Arrays.asList(false,true,true));
        Test probe=new Test(true);
        probe.feed(early);
        probe.reply("我");
        assert probe.shown.equals(Collections.singletonList("我")) && probe.result.isEmpty();
        probe.stream.finish();
        probe.reply("我。");
        assert probe.result.equals(Collections.singletonList("我。"));
        assert probe.modes.equals(Arrays.asList(false,true));
        assert probe.finals.equals(Arrays.asList(false,true));
        Test shortFinal=new Test(true);
        shortFinal.feed(early);
        shortFinal.reply("今天二十号");
        shortFinal.stream.finish();
        shortFinal.reply("今天20号。");
        assert shortFinal.modes.equals(Arrays.asList(false,true));
        assert shortFinal.result.equals(Collections.singletonList("今天20号。"));
        byte[] data=new byte[16640];
        random.nextBytes(data);
        Test t=new Test();
        t.feed(data);
        t.stream.finish();
        t.reply("完整");
        assert t.result.equals(Collections.singletonList("完整")) && t.inputs.size()==1;
        t=new Test();
        t.feed(data);
        t.reply("完成");
        t.stream.finish();
        assert t.result.equals(Collections.singletonList("完成")) && t.inputs.size()==1;
        t=new Test();
        t.feed(data);
        t.stream.cancel();
        t.reply("迟到");
        assert t.shown.isEmpty() && t.result.isEmpty();
        t=new Test();
        t.feed(data);
        t.reply("你好😀");
        assert t.shown.get(0).equals("你好");
        t.feed(data);
        t.reply("你好吗");
        t.feed(data); t.feed(new byte[5120]);
        t.stream.finish();
        t.reply(null);
        assert t.result.isEmpty() && t.callbacks.size()==1;
        t.reply("定稿");
        assert t.result.equals(Collections.singletonList("定稿"));
        assert Collections.frequency(t.finals,true)==1 && t.finals.get(t.finals.size()-1);
        t=new Test();
        t.feed(data);
        t.stream.finish();
        t.reply(null);
        t.reply(null);
        assert t.result.size()==1 && t.result.get(0)==null;
        t=new Test();
        t.feed(data);
        t.reply("开始");
        t.feed(new byte[32000]);
        assert t.inputs.size()==1;
        t.stream.finish();
        t.reply("最终");
        assert t.result.equals(Collections.singletonList("最终"));
        t=new Test();
        t.feed(new byte[32000]);
        assert t.inputs.isEmpty();
        t.stream.finish();
        t.reply("");
        assert t.result.equals(Collections.singletonList(""));
        // Strict Paraformer gate: suppress digital silence, steady noise, and short tap spikes.
        byte[] digitalZero=new byte[25600];
        byte[] bedroom=pcmWithFrameEnergy(80,45,0,0,0,7);
        byte[] acNoise=pcmWithFrameEnergy(80,170,0,0,0,13);
        byte[] loudHum=pcmWithFrameEnergy(1600,1300,0,0,0,19);
        byte[] tapSpikes=pcmWithFrameEnergy(80,40,650,2,5,23);
        byte[] rattles=new byte[160*320];
        Random noiseSource=new Random(729);
        for(int i=0;i<rattles.length;i+=2) {
            double env=6000*Math.exp(-(i%8000)/650.0);
            int sample=(int)(noiseSource.nextGaussian()*env);
            rattles[i]=(byte)sample;
            rattles[i+1]=(byte)(sample>>8);
        }
        for(byte[] noise:new byte[][]{rattles,digitalZero,bedroom,acNoise,loudHum,tapSpikes,new byte[16*32000],
                pcmWithFrameEnergy(180,0,1000,40,180,1)}) {
            Test g=new Test(false,true,null);
            g.feed(noise);
            assert g.inputs.isEmpty();
            g.stream.finish();
            assert g.inputs.isEmpty() && g.shown.isEmpty() && g.result.equals(Collections.singletonList(""));
        }
        // Quiet close-mic single-char utterance (150ms with a soft envelope over a low floor):
        // skips speculative preview, still decodes cleanly in final.
        Test quietWord=new Test(false,true,null);
        quietWord.feed(syllables(80,6,45,30,45));
        assert quietWord.inputs.isEmpty();
        quietWord.stream.finish();
        assert quietWord.inputs.size()==1 && quietWord.finals.equals(Collections.singletonList(true));
        quietWord.reply("好");
        assert quietWord.result.equals(Collections.singletonList("好"));
        // Soft close-mic single-char utterance (150ms @ ~150 over ~35 floor): caught immediately.
        Test softWord=new Test(false,true,null);
        softWord.feed(syllables(80,35,150,30,45));
        assert softWord.inputs.size()==1 && !softWord.finals.get(0);
        softWord.reply("好");
        assert softWord.shown.isEmpty(); // 1st single-char preview still held back
        softWord.stream.finish();
        softWord.reply("好");
        assert softWord.result.equals(Collections.singletonList("好"));
        // Immediate continuous speech triggers both preview and final cleanly.
        byte[] speech=syllables(80,0,900,0,80);
        // A speculative preview is not a fallback when the final decoder rejects the audio.
        Test rejected=new Test(false,true,null);
        for(int n=0;n<3;n++){
            rejected.feed(speech);
            while(!rejected.callbacks.isEmpty()) rejected.reply("这是一条预览");
        }
        rejected.feed(syllables(5,0,900,0,5));
        rejected.stream.finish();
        while(!rejected.callbacks.isEmpty()) rejected.reply("");
        assert !rejected.shown.isEmpty() && rejected.result.equals(Collections.singletonList(""));
        Test immediate=new Test(false,true,null);
        immediate.feed(speech);
        assert immediate.inputs.size()==1 && !immediate.finals.get(0);
        immediate.reply("啊");
        assert immediate.shown.isEmpty(); // 1st single-char preview held back
        immediate.feed(pcmWithFrameEnergy(64,900,0,0,0,41));
        assert immediate.inputs.size()==2;
        immediate.reply("啊");
        assert immediate.shown.equals(Collections.singletonList("啊")); // 2nd matching pass shows
        immediate.stream.finish();
        immediate.reply("啊");
        assert immediate.result.equals(Collections.singletonList("啊"));
        // 2-char preview shows tentative prefix on first pass.
        Test twoChar=new Test(false,true,null);
        twoChar.feed(speech);
        assert twoChar.inputs.size()==1;
        twoChar.reply("你好");
        assert twoChar.shown.equals(Collections.singletonList("你"));
        twoChar.stream.finish();
        twoChar.reply("你好");
        assert twoChar.result.equals(Collections.singletonList("你好"));
        // Long speech + seal() + silent trailing buffer drops trailing silence cleanly.
        Test trail=new Test(false,true,null);
        trail.feed(syllables(600,0,900,0,600));
        trail.feed(pcmWithFrameEnergy(200,10,0,0,0,47)); // triggers seal() with silent tail
        trail.reply("过期预览");
        assert trail.finals.get(1);
        trail.reply("前段");
        trail.feed(pcmWithFrameEnergy(120,10,0,0,0,53));
        trail.stream.finish();
        assert trail.result.equals(Collections.singletonList("前段"));
        Test tail=new Test(false,true,null);
        tail.feed(syllables(680,0,900,0,680));
        tail.feed(new byte[60*320]);
        tail.reply("旧预览");
        tail.reply("开头");
        tail.feed(syllables(35,3,40,4,32));
        tail.stream.finish();
        assert tail.finals.equals(Arrays.asList(false,true,true));
        tail.reply("轻声收尾");
        assert tail.result.equals(Collections.singletonList("开头轻声收尾"));
        System.out.println("offline streaming OK");
    }
    // A fixed-level synthetic tone is noise, not a speech fixture.
    private static byte[] syllables(int frames,int base,int peak,int from,int to) {
        byte[] data=pcmWithFrameEnergy(frames,base,peak,from,to,33);
        for(int f=from;f<to;f++) {
            double scale=.65+.35*Math.sin((f-from)*.5);
            for(int i=f*320;i<(f+1)*320;i+=2) {
                int v=(int)(1.57*peak*scale*Math.sin(Math.PI*i/80));
                data[i]=(byte)v;
                data[i+1]=(byte)(v>>8);
            }
        }
        return data;
    }
    private static byte[] pcmWithFrameEnergy(int frames,int base,int burst,int from,int to,long seed) {
        Random rng=new Random(seed);
        byte[] pcm=new byte[frames*320];
        for(int f=0;f<frames;f++) {
            int amp=(f>=from && f<to)?burst:base;
            for(int s=0;s<160;s++) {
                int v=((s&1)==0?1:-1)*Math.max(0,amp+(amp>0?rng.nextInt(Math.max(1,amp/10))-amp/20:0));
                if(v>32767) v=32767; else if(v<-32768) v=-32768;
                int off=(f*160+s)*2;
                pcm[off]=(byte)(v&255);
                pcm[off+1]=(byte)((v>>8)&255);
            }
        }
        return pcm;
    }
}
