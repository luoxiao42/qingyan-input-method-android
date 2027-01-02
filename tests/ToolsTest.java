// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

public final class ToolsTest {
    private static void mixedPhrases() throws Exception {
        String last = "";
        int count = 0;
        String[] han = {"用爱","yong'ai","永爱","yong'ai"};
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("data/en_phrases.tsv"))) {
            if (line.startsWith("#") || line.isEmpty()) continue;
            String[] fields = line.split("\t", -1);
            assert fields.length == 3 && fields[2].matches("[01]") : line;
            String key = fields[0], display = fields[1];
            assert last.compareTo(key) < 0 && key.matches("[a-z]{4,36}") : key;
            assert display.matches(".*[A-Za-z].*") && display.matches(".*[一-龥].*") : display;
            assert Mixed.displayTerm(key) == null : key;
            boolean protect = fields[2].equals("1");
            assert Mixed.exactTerm(key) == !protect : key;
            String[] hits = Mixed.add(key, han);
            assert hits[protect ? 2 : 0].equals(display) : line;
            assert hits[protect ? 0 : 2].equals(han[0]) : line;
            assert Mixed.add(key, hits) == hits : key;
            last = key;
            count++;
        }
        assert count > 0;
        assert Mixed.add("aishidai", new String[]{"爱时代","ai'shi'dai"})[0].equals("AI时代");
        assert Mixed.add("yongai", han)[0].equals("用爱");
        assert Mixed.add("yongai", han)[2].equals("用AI");
        assert Mixed.add("nadaooffer", new String[0])[0].equals("拿到offer");
        String[] refresh = Mixed.add("shuax", new String[]{"刷新","shua'xin"});
        assert refresh[0].equals("刷新") && refresh[2].equals("刷X");
        String[] coding = Mixed.add("aixiedaima", new String[]{"爱写代码","ai'xie'dai'ma"});
        assert coding[0].equals("爱写代码") && coding[2].equals("AI写代码");
        assert Mixed.add("douzaiyongai", new String[]{"都在用爱","dou'zai'yong'ai"})[0].equals("都在用AI");
        String[] circle = Mixed.add("aiquan", new String[]{"爱犬","ai'quan"});
        assert circle[0].equals("爱犬") && circle[2].equals("AI圈");
        String[] wifi = Mixed.add("meiyouwifi", new String[]{"没有我的","mei'you'wo'de"});
        assert wifi[0].equals("没有我的") && wifi[2].equals("没有WiFi");
        assert Mixed.add("yongclaudecode", new String[0])[0].equals("用Claude Code");
        assert Mixed.add("meiquappleid", new String[0])[0].equals("美区Apple ID");
        assert !java.util.Arrays.asList(Mixed.add("nadaooff", han)).contains("拿到offer");
        assert !java.util.Arrays.asList(Mixed.addNine("24744324", han)).contains("AI时代");
        Traditional.load(new java.io.FileInputStream("data/zh_s2t.tsv"));
        assert Traditional.convert("搭捷运来台湾").equals("搭捷運來台灣");
        assert Traditional.convert("AI时代").equals("AI時代");
    }

    private static void repairPool() {
        Session.RepairPool p=new Session.RepairPool();
        for(int i=0;i<9;i++) p.offer("w"+i,"r"+i,-i);
        assert p.size==6 && p.pairs[10].equals("w5");
        p.offer("w3","alternate",1);
        assert p.size==6 && p.pairs[0].equals("w3") && p.pairs[1].equals("alternate");
        p.offer("w3","lower",0);
        assert p.scores[0]==1 && p.pairs[1].equals("alternate");
        String[] items={"w3","alternate","literal","reading","w1","r1"};
        String[] out=p.extend(items);
        assert out.length==14 && items.length==6 && items[4].equals("w1");
        assert out[0].equals("w3") && out[2].equals("literal") && out[4].equals("w0");
        assert p.extend(out)==out;
        String[] full=new String[32];
        for(int i=0;i<32;i++) full[i]="a"+i;
        out=p.extend(full);
        assert out.length==32 && out[2].equals("a2") && out[4].equals("w3");
        assert !Session.RepairPool.consensusDrop(0,200) && !Session.RepairPool.consensusDrop(1,41);
        assert Session.RepairPool.consensusDrop(1,42) && !Session.RepairPool.consensusDrop(1,56);
        assert !Session.RepairPool.consensusDrop(2,83) && Session.RepairPool.consensusDrop(2,84);
        assert !Session.RepairPool.consensusDrop(3,300);
        String[] literal={"西安人","xi'an'ren"}, fix={"新人","xin'ren"};
        assert RepairPolicy.merge(false,"xianren",".......",literal,fix,45,false,true)[0].equals("西安人");
        assert RepairPolicy.merge(false,"xianren",".......",literal,fix,45,false,true,true)[0].equals("新人");
        assert RepairPolicy.merge(false,"xianren",".......",literal,fix,45,true,true,true)[0].equals("西安人");
        shortNeighborTests();
    }
    private static void shortNeighborTests() {
        java.util.function.ToIntFunction<String> mock=py->{
            switch(py) {
                case "ke": return (87<<16)|'可';
                case "le": return (102<<16)|'了';
                case "se": return (73<<16)|'色';
                case "de": return (99<<16)|'的';
                case "ye": return (93<<16)|'也';
                case "ge": return (89<<16)|'个';
                case "he": return (96<<16)|'和';
                case "li": return (86<<16)|'里';
                case "ji": return (79<<16)|'及';
                default: return 0;
            }
        };
        // Valid syllable without edge hint: ke inserts 了 at slot #3 (index 4), never moving #1/#2.
        String[] keItems={"可","ke","克","ke","科","ke","课","ke"};
        String[] keOut=RepairPolicy.shortNeighbor("ke","\0\0",keItems,mock);
        assert keOut.length==10 && keOut[0].equals("可") && keOut[2].equals("克")
                && keOut[4].equals("了") && keOut[5].equals("le") && keOut[6].equals("科");
        // True reading prevents Personal.compatible() from learning ke -> 了.
        assert !Personal.compatible("ke","了",keOut);
        // High-frequency syllable (le=102) does not pull in lower-weight neighbor (ke=87) without edge touch.
        String[] leItems={"了","le","乐","le","肋","le"};
        assert RepairPolicy.shortNeighbor("le","\0\0",leItems,mock)==leItems;
        // Explicit physical edge hint on le toward k (weight 87 >= 80) surfaces 可 at slot #3.
        String[] leHint=RepairPolicy.shortNeighbor("le","k\0",leItems,mock);
        assert leHint[0].equals("了") && leHint[2].equals("乐") && leHint[4].equals("可") && leHint[5].equals("ke");
        // Consonant-only shorthand without edge touch (e.g. yw=因为) is untouched.
        String[] ywItems={"因为","yin'wei","以为","yi'wei","原文","yuan'wen"};
        assert RepairPolicy.shortNeighbor("yw","\0\0",ywItems,mock)==ywItems;
        // Invalid vowel-containing short typo (e.g. fe -> de) surfaces 的 at slot #3 without moving #1/#2.
        String[] feItems={"份额","fen'e","反而","fan'er","费","fei"};
        String[] feOut=RepairPolicy.shortNeighbor("fe","\0\0",feItems,mock);
        assert feOut[0].equals("份额") && feOut[2].equals("反而") && feOut[4].equals("的") && feOut[5].equals("de");
        // Duplicate already in list is not inserted again.
        String[] dup={"可","ke","了","le","科","ke"};
        assert RepairPolicy.shortNeighbor("ke","\0\0",dup,mock)==dup;
        // Exact English term (ok) is untouched.
        String[] okItems={"哦看","o'kan","OK",""};
        assert RepairPolicy.shortNeighbor("ok","\0\0",okItems,mock)==okItems;
    }
    private static void contextPairs() {
        String key="426426", before="大家叫";
        String[] items={"好好","hao'hao","憨憨","han'han","干干","gan'gan",
                "汗汗","han'han","浩浩","hao'hao","涵涵","han'han"};
        String[] saved=items.clone();
        Session.Request q=new Session.Request(true,key,null,1,0);
        q.completed=new String[]{"浩浩","hao'hao","干干","gan'gan","好好","hao'hao"};
        q.whole=1; // the beam's first word moved to fifth during reranking
        assert Personal.fillContext(q,items,null,before)==items;
        q.alternatives=new String[]{"憨憨","han'han","好好","hao'hao","皓皓","hao'hao"};
        assert Personal.fillContext(q,items,null,"")==items;
        String[] common=Personal.fillContext(q,items,null,before);
        assert common[6].equals("浩浩") && common[8].equals("皓皓");
        assert common[10].equals("汗汗") && common.length==items.length+2;
        Personal p=new Personal();
        assert p.pin(key,"好好");
        assert p.select(key,"涵涵","叫");
        assert java.util.Arrays.equals(common,Personal.fillContext(q,items,p,before));
        assert p.select(key,"涵涵","叫");
        String snapshot=p.save();
        String[] result=Personal.fillContext(q,p.promote(key,items,before),p,before);
        assert result[6].equals("涵涵") && result[7].equals("han'han") && result[8].equals("浩浩");
        assert result.length==items.length && snapshot.equals(p.save());
        for(int i=0;i<6;i++) assert result[i].equals(items[i]);
        assert java.util.Arrays.equals(common,Personal.fillContext(q,items,p,"大家说"));
        assert p.undo() && java.util.Arrays.equals(common,Personal.fillContext(q,items,p,before));
        p.load(snapshot);
        assert java.util.Arrays.equals(result,Personal.fillContext(q,items,p,before));
        assert p.forgetWord("涵涵");
        assert java.util.Arrays.equals(common,Personal.fillContext(q,items,p,before));
        assert java.util.Arrays.equals(items,saved);
        // No invented pronunciation, even with an established association.
        p.load(">叫 4:小陈\n");
        assert java.util.Arrays.equals(common,Personal.fillContext(q,items,p,before));
        q.alternatives=Session.Request.EMPTY;
        assert Personal.fillContext(q,items,p,before)==items;
        p.load(snapshot);
        assert Personal.fillContext(q,items,p,before)[6].equals("涵涵");
        q.alternatives=new String[]{"皓皓","hao'hao","瀚瀚","han'han"};
        q.whole=0;
        String[] full=java.util.Arrays.copyOf(items,32);
        for(int i=items.length;i<32;i+=2) { full[i]="extra"+i; full[i+1]=""; }
        String[] filled=Personal.fillContext(q,full,null,before);
        assert filled.length==32 && filled[6].equals("皓皓") && filled[8].equals("瀚瀚");
        assert filled[30].equals(full[26]) && full[30].equals("extra30");
    }
    public static void main(String[] args) throws Exception {
        assert !KeyMotion.rapid(0,1) && !KeyMotion.rapid(100,99);
        assert KeyMotion.rapid(100,180) && !KeyMotion.rapid(100,260);
        float normal=KeyMotion.scale(KeyMotion.SHRINK,false,false);
        assert normal>.98f && normal<1 && KeyMotion.scale(KeyMotion.SHRINK,true,false)>normal;
        assert KeyMotion.scale(KeyMotion.SHRINK,false,true)>normal;
        assert KeyMotion.scale(KeyMotion.STILL,true,false)==1;
        assert KeyMotion.scale(KeyMotion.EXPAND,false,false)==1.05f;
        assert KeyMotion.pickRate(0,60)==0 && KeyMotion.pickRate(0,144)==0;
        assert KeyMotion.pickRate(90,119.88f)==119.88f && KeyMotion.pickRate(120,90)==120;

        contextPairs();
        repairPool();
        // While recording canSpeak() is false. UP must still reach the stop logic.
        assert SpaceHold.silent(new byte[32000*60]);
        assert SpaceHold.silent(new byte[]{31,0,-31,-1});
        assert !SpaceHold.silent(new byte[]{0,0,32,0});
        assert !SpaceHold.silent(new byte[]{0,-128});
        assert !SpaceHold.needsSetup(true,false);
        assert !SpaceHold.needsSetup(false,true);
        assert SpaceHold.needsSetup(false,false);
        assert Dictation.panelPreview("com.openai.chatgpt",false,false,-1);
        assert !Dictation.panelPreview("chat",false,false,-1);
        assert Dictation.panelPreview(null,true,false,-1);
        assert Dictation.panelPreview("chat",false,true,-1);
        assert Dictation.panelPreview("chat",false,false,0);
        // Switch from the voice panel back to typing with a saved target.
        for (int saved : new int[]{-1,0,1,2,7}) {
            assert Dictation.outputLanguage(false,false,saved)==saved;
            assert Dictation.outputLanguage(true,false,saved)==-1;
            assert Dictation.outputLanguage(true,true,saved)==-1;
            assert Dictation.outputLanguage(false,true,saved)==-1;
        }
        assert !SpaceHold.finishPanel(false,false,100);
        assert SpaceHold.finishPanel(false,true,100);
        assert SpaceHold.finishPanel(true,false,100);
        assert SpaceHold.finishPanel(true,true,100);
        assert !SpaceHold.finishPanel(false,false,319);
        assert SpaceHold.finishPanel(false,false,320);
        assert SpaceHold.finishPanel(false,false,5000);
        assert SpaceHold.delay(0,1000,0)==120 && SpaceHold.delay(0,1000,601)==320;
        assert SpaceHold.delay(1,1000,600)==220 && SpaceHold.delay(1,1000,999)==380;
        assert SpaceHold.delay(2,1000,0)==400 && SpaceHold.delay(2,1000,601)==500;
        assert Clips.hint("验证码 286492，手机号 13800001111")==null;
        assert Clips.hint("口令 13800001111")==null;
        assert Clips.hint("13800001111 或 13900002222")==null;
        assert Clips.hint("联系 13800001111").values[0].equals("13800001111");
        assert Clips.hint("运单号：SF123456789012").values[0].equals("SF123456789012");
        assert Clips.hint("看这里 https://example.org/a?q=1。").values[0].equals("https://example.org/a?q=1");
        assert Clips.hint("https://user@example.org/")==null;
        assert Clips.hint("2026年会议")==null;
        String exactClip="  工单ABC2026\n联系 13800001111  ";
        assert Clips.hint(exactClip).values[1].equals(exactClip);
        assert Clips.preview("明天\r\n\t 一起去吗？").equals("明天 一起去吗？");
        assert Clips.preview("Hola 👋\u2028你好").equals("Hola 👋 你好");
        SpeechText.Pauses pauses=new SpeechText.Pauses();
        pauses.meter(1600,""); pauses.meter(1400,"");
        for(int i=0;i<10;i++) pauses.meter(40,"我到楼下");
        assert pauses.format("我到楼下等你").equals("我到楼下，等你");
        assert pauses.format("我到楼下，等你").equals("我到楼下，等你");
        assert pauses.format("我在楼下等你").equals("我在楼下等你");
        assert SpeechText.clean("嗯，那个，我们开始吧").equals("我们开始吧");
        assert SpeechText.shouldSkipPolish("好的。");
        assert SpeechText.shouldSkipPolish("收到！");
        assert SpeechText.shouldSkipPolish("嗯");
        assert SpeechText.shouldSkipPolish("啊。");
        assert SpeechText.shouldSkipPolish("嗯嗯");
        assert !SpeechText.shouldSkipPolish("嗯，好");
        assert !SpeechText.shouldSkipPolish("啊对");
        assert !SpeechText.shouldSkipPolish("今天下午去开会");
        assert SpeechNumbers.format("体温三十七点五度，昨天36点八").equals("体温37.5度，昨天36.8");
        assert SpeechNumbers.format("二〇二六年一月一日星期四下午三点零五分").equals("2026年1月1日星期四下午3点05分");
        assert SpeechNumbers.format("两千零二十六年十二月二十六号").equals("2026年12月26号");
        assert SpeechNumbers.format("二零二六年，早上八点半，下午三点一刻").equals("2026年，早上8点半，下午3点一刻");
        assert SpeechNumbers.format("三点二十五分开会").equals("3点25分开会");
        assert SpeechNumbers.format("百分之37.50降到百分之零点零五").equals("37.50%降到0.05%");
        assert SpeechNumbers.format("订单尾号零零七五，再说一遍零零七五").equals("订单尾号0075，再说一遍0075");
        assert SpeechNumbers.format("买两瓶水，房租两千三百块，八十元").equals("买2瓶水，房租2300块，80元");
        assert SpeechNumbers.format("三点五").equals("3.5") && SpeechText.shouldSkipPolish("三点五");
        String spoken="一日三餐，三心二意，一会儿，周三去三亚，一点点，两三天，三年五载，两千八，v1.2.3";
        assert SpeechNumbers.format(spoken).equals(spoken);
        String values=SpeechNumbers.format("刚才说三十七点五不对是三十七点零五");
        String formatted="刚才说37.5，不对，是37.05。";
        assert SpeechNumbers.checked(values,formatted,"","").equals(formatted);
        assert SpeechNumbers.checked(values,"刚才说37.05，不对，是37.5。","","").equals(values);
        assert SpeechNumbers.checked(values,"是37.05。","","").equals(values);
        assert SpeechNumbers.checked("降了0.5%","降了0.5。","","").equals("降了0.5%");
        assert SpeechNumbers.checked("余额-37.50元","余额37.50元。","","").equals("余额-37.50元");
        assert SpeechNumbers.checked("编号0037","编号37。","","").equals("编号0037");
        assert SpeechText.technicalNames("先处理p 0，我用sencevoice加deep seek。").equals("先处理P0，我用SenseVoice加DeepSeek。");
        assert SpeechText.technicalNames("访问github.com或test@github.io").equals("访问github.com或test@github.io");
        assert SpeechText.technicalNames("a deep seek").equals("a deep seek");
        String transcript="先买两瓶水，明天上午10点去医院，别忘了挂号";
        assert SpeechText.sanitizePolished(transcript,"去医院。").equals(transcript);
        assert SpeechText.sanitizePolished(transcript,transcript.replace("10","11")).equals(transcript);
        assert SpeechText.sanitizePolished(transcript,"null").equals(transcript);
        String lostNegation="现在先别给所有人发邮件";
        assert SpeechText.sanitizePolished(lostNegation,"现在先给所有人发邮件。").equals(lostNegation);
        String source="这份文件发到邮箱。";
        assert SpeechText.sanitizePolished(source,"这份 PDF 发到邮箱。").equals(source);
        String expanded="这个 API Key 不要写进 README，也不要上传到 GitHub。";
        assert SpeechText.sanitizePolished("这个APIT不要写进re也不要上传到g。",expanded).equals(expanded);
        assert SpeechText.sanitizePolished("改到第7天，再过2小时","改到第 2 天，再过 7 小时").equals("改到第7天，再过2小时");
        assert SpeechText.sanitizePolished("今天开会，明天出发","今天开会。\n明天出发。").equals("今天开会。\n明天出发。");
        assert SpeechText.sanitizePolished("今天去开会", "  今天去开会。 ").equals("今天去开会。");
        assert SpeechText.sanitizePolished("今天去开会", "").equals("今天去开会");
        assert SpeechText.sanitizePolished("今天去开会", "a".repeat(80)).equals("今天去开会");
        assert SpeechText.sanitizePolished("今天去开会", "今天去开会，然后我们再讨论一下明天的安排吧", "").equals("今天去开会");
        assert SpeechText.sanitizePolished("没问题", "刚才说好的事情没问题。", "刚才说好的事情").equals("没问题。");
        assert SpeechText.clean("那个文件，嗯，发给我").equals("那个文件，发给我");
        assert SpeechText.clean("嗯哼，那个文件").equals("嗯哼，那个文件");
        assert SpeechText.trimEnding("你好。今天，几点到？").equals("你好。今天，几点到");
        assert SpeechText.trimEnding("版本 3.14。").equals("版本 3.14");
        assert SpeechText.trimEnding("好！  ").equals("好  ");
        assert SpeechText.trimEnding("Done...").equals("Done");
        assert SpeechText.trimEnding("我说“好。”").equals("我说“好。”");
        assert SpeechText.trimEnding("。").equals("。");
        assert SpeechText.trimEnding("").isEmpty();
        assert SpeechText.punctuate("收到").equals("收到。");
        assert SpeechText.punctuate("回家了吗").equals("回家了吗？");
        assert SpeechText.punctuate("真的？").equals("真的？");
        assert SpeechText.cycle("好。").equals("好？");
        assert SpeechText.cycle("好，").equals("好");
        assert NextWord.suggest(null,"","","哈哈","哈哈",true,true)[0].equals("😄");
        assert NextWord.suggest(null,"","","笑死","笑死",true,false)[0].equals("🤣");
        assert NextWord.suggest(null,"","","谢谢","谢谢",true,false)[0].equals("🙏");
        assert NextWord.suggest(null,"朋友","","谢谢","谢谢",true,true)[1].equals("🙏");
        assert NextWord.suggest(null,"","","哈哈","哈哈",false,true)[0].equals("(≧ω≦)");
        assert NextWord.suggest(null,"","","哈哈","哈哈",false,false).length==0;
        assert EmojiSuggest.keywordCount()>=400;
        assert EmojiSuggest.afterCommit("谢谢你啦",true,false).equals(EmojiSuggest.afterCommit("谢谢",true,false));
        assert EmojiSuggest.afterCommit("早上好",false,false).isEmpty();
        String[] phrases=RepairPolicy.front(new String[]{"你好","ni'hao","您好","nin'hao"},"您好");
        assert phrases.length==4 && phrases[0].equals("您好") && phrases[2].equals("你好");
        System.out.println("Offline suggestion keys "+EmojiSuggest.keywordCount());
        Mixed.load(new java.io.FileInputStream("data/en_mixed.tsv"),new java.io.FileInputStream("data/en_phrases.tsv"));
        mixedPhrases();
        // Only one wrong digit, with a real edge hint. Never leapfrog a
        // protected reading, a short literal, or an unsupported key.
        String typed="966274265326568942";
        String edgeHint="........4.........";
        String[] rawNine={"我拿钱了按楼下","wo'na'qian'le'an'lou'xia"};
        String[] nearNine={"我马上到楼下","wo'ma'shang'dao'lou'xia"};
        String[] promotedNine=RepairPolicy.merge(true,typed,edgeHint,rawNine,nearNine,141,false);
        assert promotedNine[0].equals(nearNine[0]) && promotedNine[2].equals(rawNine[0]);
        assert RepairPolicy.merge(true,typed,edgeHint,rawNine,nearNine,141,true)[0].equals(rawNine[0]);
        assert RepairPolicy.merge(true,typed,edgeHint,rawNine,nearNine,50,false)[0].equals(rawNine[0]);
        assert RepairPolicy.merge(true,typed,"........6.........",rawNine,nearNine,141,false)[0].equals(rawNine[0]);
        assert !RepairPolicy.strongEdit(true,"64326543",".......2","ni'dao'jia",141,true);
        assert RepairPolicy.strongEdit(true,"46326542","........","ni'dao'jia",80,false);
        assert !RepairPolicy.strongEdit(true,"46326542","........","ni'dao'jia",55,false);
        assert RepairPolicy.strongEdit(true,"73326542","64......","ni'dao'jia",55,false);
        assert !RepairPolicy.strongEdit(true,"73326542","64......","ni'dao'jia",20,false);
        assert !RepairPolicy.strongEdit(true,"73326542","6.......","ni'dao'jia",55,false);
        assert !RepairPolicy.strongEdit(true,"74336542","6..2....","ni'dao'jia",80,false);
        assert English.completion("Hello",true,"").equals("Hello ");
        assert English.completion("can't",true,"").equals("can't ");
        assert English.completion("hello",false,"").equals("hello");
        for(String next:new String[]{null," ",",","a","."})
            assert English.completion("hello",true,next).equals("hello");
        English en=new English(new java.io.FileInputStream("data/en_words.tsv"),
                new java.io.FileInputStream("data/en_shortcuts.tsv"));
        assert Mixed.add(null,en,"chat",new String[0])[0].equals("chat");
        java.util.HashMap<String,String> legacy=new java.util.HashMap<>();
        for(String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("data/en_mixed.tsv"))) {
            if(line.startsWith("#") || line.isEmpty()) continue;
            String[] row=line.split("\t");
            legacy.put(row[0],row[1]);
        }
        String completion=legacy.entrySet().stream().filter(e->e.getKey().startsWith("chat"))
                .min(java.util.Comparator.comparingInt(e->e.getKey().length())).get().getValue();
        assert Mixed.add("chat",new String[0])[0].equals(completion);
        for(String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("data/en_shortcuts.tsv"))) {
            if(line.startsWith("#")) continue;
            String[] fields=line.split("\t");
            assert en.suggest(fields[0])[0].equals(fields[1]):line;
        }
        for(String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("data/en_mixed.tsv"))) {
            if(line.startsWith("#")) continue;
            String[] fields=line.split("\t");
            String[] candidates=Mixed.add(fields[0],new String[]{"中文","zhong'wen"});
            assert candidates[2*Integer.parseInt(fields[2])].equals(fields[1]):line;
        }
        assert en.suggest("github")[0].equals("GitHub");
        assert en.suggest("dont")[0].equals("don't");
        assert en.suggest("IM")[0].equals("I'M");
        assert en.suggest("sensev")[0].equals("SenseVoice");
        assert en.suggest("","Thank")[0].equals("you");
        assert en.suggest("mo","good")[0].equals("morning");
        assert en.suggest("y","see")[0].equals("you");
        assert en.suggest("","unknownword").length==0;
        assert en.suggest("tomorow")[0].equals("tomorrow");
        assert en.suggest("helllo")[0].equals("hello");
        assert en.suggest("githib")[0].equals("GitHub");
        assert en.suggest("g").length==0;
        assert en.suggest("teh")[0].equals("the");
        assert en.suggest("Thnaks")[0].equals("Thanks");
        assert en.suggest("THNAKS")[0].equals("THANKS");
        assert Mixed.add("tui",new String[]{"推","tui"})[0].equals("推");
        assert "6742".equals(CodeHint.find("验证码：6742，请勿转发"));
        assert "08392".equals(CodeHint.find("Your OTP is 08392"));
        assert "901276".equals(CodeHint.find("901276 is your verification code"));
        assert "0478".equals(CodeHint.find(" 0478 "));
        for(String invalid:new String[]{null,"","123","1234567","验证码 1234567","订单 123456",
                "OTP: a1234b","验证码 1234 或 4321","15555555555","code 3456","动态密码"+"1".repeat(450)})
            assert CodeHint.find(invalid)==null;
        for(String[] row:new String[][]{
                {"taiji","太极","tai'ji","台阶","tai'jie"},
                {"fapao","发泡","fa'pao","发票","fa'piao"},
                {"ciwu","此物","ci'wu","财务","cai'wu"},
                {"menka","门卡","men'ka","门吗","men'ma"}}) {
            String[] a={row[1],row[2],row[3],row[4]};
            assert Personal.compatible(row[0],row[1],a);
            assert !Personal.compatible(row[0],row[3],a);
            Personal stale=new Personal();
            stale.load(row[0]+" 5:"+row[3]+"\n");
            assert stale.promote(row[0],a)==a;
            assert stale.pin(row[0],row[3]) && stale.promote(row[0],a)[0].equals(row[3]);
        }
        assert Personal.compatible("celue","策略",new String[]{"策略","ce'lve"});
        assert Personal.compatible("xvexi","学习",new String[]{"学习","xue'xi"});
        assert Personal.compatible("xx","学习",new String[]{"学习","xue'xi"});
        assert Personal.compatible("xuex","学习",new String[]{"学习","xue'xi"});
        assert Personal.compatible("linmo","林默",new String[]{"林默",""});
        assert Personal.compatible("54666","林默",new String[]{"林默","lin'mo"});
        Personal personal=new Personal();
        String[] bare={"这些","zhe'xie","谢谢","xie'xie"};
        assert !personal.select("1234","密码","");
        assert !personal.select("xx","secret","");
        assert personal.select("943943","谢谢","好的");
        assert personal.promote("943943",bare)==bare;
        String once=personal.save();
        assert once.isEmpty() && !personal.persistentEdit() && personal.words().length==0;
        assert personal.select("943943","谢谢","好的");
        assert personal.persistentEdit() && personal.lookup(">好的").equals("谢谢");
        assert personal.promote("943943",bare)[1].equals("xie'xie");
        assert bare[0].equals("这些");
        assert personal.promote("xiexie",bare)==bare;
        Personal pairs=new Personal();
        pairs.load(">好的 2:谢谢\n943943 2:这些\n");
        assert pairs.promote("943943",bare,"说好的")[0].equals("谢谢");
        assert pairs.promote("943943",bare,"看看")[0].equals("这些");
        assert pairs.promote("xiexie",bare,"好的")[0].equals("谢谢");
        assert pairs.promote("zhexie",bare,"好的")[0].equals("这些");
        assert pairs.promote("943",bare,"好的")==bare;
        // 26-key initial and mixed-pinyin pair promotion, without hijacking exact full pinyin.
        String[] mixedPair={"学习","xue'xi","谢谢","xie'xie"};
        assert pairs.promote("xx",mixedPair,"好的")[0].equals("谢谢");
        assert pairs.promote("xiex",mixedPair,"好的")[0].equals("谢谢");
        assert pairs.promote("xxie",mixedPair,"好的")[0].equals("谢谢");
        assert pairs.promote("xie",mixedPair,"好的")==mixedPair;
        Personal guard=new Personal();
        guard.load(">保 2:平安\n");
        String[] fullVsMixed={"怕","pa","平安","ping'an"};
        assert guard.promote("pa",fullVsMixed,"保")==fullVsMixed;
        String[] mixedOnly={"偏爱","pian'ai","平安","ping'an"};
        assert guard.promote("pinga",mixedOnly,"保")[0].equals("平安");
        assert !pairs.save().contains("说好的");
        assert pairs.pin("943943","这些");
        assert pairs.promote("943943",bare,"好的")[0].equals("这些");
        assert personal.undo() && !personal.undo() && personal.save().equals(once);
        assert personal.lookup(">好的").isEmpty();
        personal.load("");
        assert personal.save().isEmpty();
        // Single-char code taps must never hijack high-frequency #1 characters (e.g. 得 over 的).
        Personal singleGuard=new Personal();
        String[] deList={"的","de","得","de"};
        assert singleGuard.select("de","得","");
        assert singleGuard.select("de","得","");
        assert singleGuard.promote("de",deList)==deList;
        assert singleGuard.select("33","得","");
        assert singleGuard.select("33","得","");
        assert singleGuard.promote("33",deList)==deList;
        singleGuard.load("de 2:得\n33 2:得\n>说 2:得\n");
        assert singleGuard.promote("de",deList)==deList;
        assert singleGuard.promote("33",deList)==deList;
        assert singleGuard.promote("de",deList,"说")[0].equals("得");
        assert singleGuard.pin("de","得");
        assert singleGuard.promote("de",deList)[0].equals("得");
        for(String prefix:new String[]{"","😀","这是较长的语音识别前文".repeat(8)}) {
            for(String[] revision:new String[][]{
                    {"打开微信","打开了微信"},{"打开了微信","打开微信"},
                    {"去公司开会","去公司，开会"},{"发给小明","发给小明"}}) {
                Dictation live=new Dictation();
                String before=prefix+revision[0],after=prefix+revision[1];
                live.revise(before);
                live.edit("，");
                assert live.revise(after+"然后登录").equals(before+"，然后登录");
                live.edit("。");
                assert live.revise(after+"然后登录明天见").equals(before+"，然后登录。明天见");
            }
        }
        Dictation speech=new Dictation();
        assert speech.revise("今天😀").equals("今天😀");
        assert speech.edit(null).equals("今天");
        assert speech.edit("，").equals("今天，");
        assert speech.revise("今天啊很好").equals("今天，很好");
        assert speech.edit("\n").equals("今天，很好\n");
        assert speech.revise("今天").equals("今天，很好\n");
        assert speech.revise("今天啊很好明天").equals("今天，很好\n明天");
        Clips history=new Clips();
        for(String ignored:new String[]{"123456","验证码 1234 或 4321","OTP: 654321",
                "密码：word","Bearer abc","login code 4231","口令 123","密钥 xxx"," ".repeat(8),"a".repeat(1025)}) history.add(ignored);
        assert history.list().length==0;
        for(int i=0;i<15;i++) history.add("项目"+i);
        history.add("项目5");
        assert history.list().length==12 && history.list()[0].equals("项目5");
        history.clear();
        for(String text:new String[]{"2026年方案","端口8080","房价1999","https://github.com/xx/issues/12345"})
            history.add(text);
        assert history.list().length==4;
        history.pin("端口8080");
        for(int i=0;i<20;i++) history.add("正文"+i);
        assert history.list()[0].equals("端口8080");
        history.remove("端口8080");
        assert !history.pinned("端口8080") && history.list().length==11;
        history.clear();
        assert Hotwords.offline("望舒书店，望舒书店、 轻言输入法,松桥公园").equals("望舒书店,松桥公园");
        assert Hotwords.offline(" ，").isEmpty();
        short[] sounds=new short[VoiceHints.SIZE];
        sounds['轻'-VoiceHints.BASE]=sounds['青'-VoiceHints.BASE]=1;
        sounds['言'-VoiceHints.BASE]=sounds['盐'-VoiceHints.BASE]=2;
        String rules=VoiceHints.normalize("轻言，轻言、会员 ＝ 混元,D C=DeepSeek");
        assert rules.equals("轻言,会员=混元,D C=DeepSeek");
        assert VoiceHints.find("打开青盐",rules,sounds).result.equals("打开轻言");
        assert VoiceHints.find("打开轻言",rules,sounds)==null;
        assert VoiceHints.find("会员和会员",rules,sounds)==null;
        assert VoiceHints.find("青盐会员",rules,sounds)==null;
        assert VoiceHints.find("听到青盐",rules,null)==null;
        assert VoiceHints.find("听到青盐","",sounds)==null;
        assert VoiceHints.find("会员","会员=混元,会员=会圆",sounds)==null;
        assert VoiceHints.find("用 d c 试试",rules,null).result.equals("用 DeepSeek 试试");
        assert VoiceHints.find("and cat",rules,null)==null;
        assert VoiceHints.find("甲乙","丙丁",sounds)==null;
        for(String value:new String[]{"新","a=","==","甲乙=丙=丁","会员=甲乙丙丁甲乙丙丁甲"}) {
            try { VoiceHints.normalize(value); throw new AssertionError(); }
            catch(IllegalArgumentException expected) {}
        }
        assert Hotwords.offline("GitHub，github,青岚小学,OpenAI").equals("GitHub,青岚小学,OpenAI");
        for(String value:new String[]{"小王","AI","a-b","abc123","abcdefghijklmnopq","一二三四五六七八九十一"}) {
            try {Hotwords.offline(value);throw new AssertionError();}
            catch(IllegalArgumentException expected) {}
        }
        String words=Hotwords.normalize(" 轻言输入法，A  B,轻言输入法\r\n甲|乙, 丙｜9, | ,",true);
        assert Hotwords.tencent(words).equals("轻言输入法|5,A B|5,甲乙|5,丙|5");
        assert Hotwords.tencent(Hotwords.normalize(" ， ,\n|",true)).isEmpty();
        assert Hotwords.normalize("12345678901,ok",false).equals("ok");
        try { Hotwords.normalize("12345678901",true); throw new AssertionError(); }
        catch(IllegalArgumentException expected) {}
        String detail=ErrorText.clean("模型错误\nBearer aaa sk-bbb https://example.invalid/?key=ccc");
        assert detail.startsWith("模型错误 ") && !detail.matches(".*(aaa|bbb|ccc).*");
        assert ErrorText.clean("🙂".repeat(100)).equals("🙂".repeat(95)+"…");
        assert history.list().length==0;
        String[] original={"爱","ai","哎","ai"};
        assert Mixed.add("nihao",original)==original;
        String[] chinese={"爱","ai","唉","ai"};
        assert Mixed.addNine("24",chinese)[4].equals("AI");
        assert Mixed.addNine("9434",chinese)[4].equals("WiFi");
        assert Mixed.addNine("24",chinese)[0].equals("爱");
        String[] homophones={"先","xian","县","xian","现","xian"};
        String[] nearby={"西南","xi'nan"};
        assert Revision.editCost("bai","bai","...")==0;
        assert Revision.editCost("baaai","baai",".....")==16;
        assert Revision.editCost("bai","ban","..n")==16;
        assert Revision.editCost("bai","bao","...")==28;
        assert Revision.editCost("bain","bian","....")==28;
        assert Revision.editCost("ban","bian","...")==28;
        assert Revision.editCost("bai","maiang","...")==0;
        assert Revision.editCost("bai","nan","...")==56;
        String[] stable=RepairPolicy.merge(false,"xian","....",homophones,nearby,0,true);
        assert stable[4].equals("现") && stable[6].equals("西南");
        assert RepairPolicy.merge(false,"xian","....",homophones,nearby,0,false)[2].equals("西南");
        String[] literal={"你好","ni'hao","拟好","ni'hao"};
        assert RepairPolicy.merge(false,"nihao",".....",literal,new String[]{"您好","nin'hao"},200,false)[0].equals("你好");
        String[] originalPhrase={"行李箱","xing'li'xiang"};
        String[] alternative={"心里想","xin'li'xiang"};
        assert RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,89,false)[0].equals("行李箱");
        assert RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,150,true)[0].equals("行李箱");
        assert RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,55,false,true)[0].equals("行李箱");
        assert RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,56,true,true)[0].equals("行李箱");
        String[] promoted=RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,56,false,true);
        assert promoted[0].equals(alternative[0]) && promoted[2].equals(originalPhrase[0]);
        String[] pair=RepairPolicy.merge(false,"xinglixiang","...........",originalPhrase,alternative,100,false);
        assert pair[0].equals(alternative[0]) && pair[2].equals(originalPhrase[0]);
        assert RepairPolicy.merge(false,"nijiuh","......",new String[]{"你就好","ni'jiu'hao"},
                new String[]{"你就","ni'jiu"},20,false,true)[0].equals("你就好");
        assert Revision.syllableGap("走末","zou'mo","周末","zhou'mo");
        assert !Revision.syllableGap("走吗","zou'ma","周末","zhou'mo");
        assert !Revision.syllableGap("走末","zou'mo","周末","zou'mou");
        assert !Revision.syllableGap("压","ya","呀","yan");
        assert !Revision.syllableGap("马上","ma'shang","门上","man'shang");
        assert Revision.shorthand("zhh","zhong'hua");
        assert Revision.shorthand("zh","zhong'hua");
        assert Revision.shorthand("shanghaih","shang'hai'hua");
        assert !Revision.shorthand("shangj","shang'hai'hua");
        assert !Revision.shorthand("niha","ni'hao");
        String[] times={"时间","shi'jian","事件","shi'jian","实践","shi'jian"};
        String[] clock=SmartCandidate.injectDateTime("shijian",times);
        assert clock[2].equals("事件") && clock[4].equals("实践") && clock[6].contains(":");
        assert SmartCandidate.injectDateTime("sj",times)[2].contains(":");
        String[] reactions=EmojiSuggest.inject(new String[]{"哈哈","ha'ha","蛤蛤","ha'ha","哈啊","ha'a"},true,false);
        assert reactions[4].equals("哈啊") && reactions[6].equals("😄");
        String[] hello={"你好","ni'hao"};
        assert RepairPolicy.merge(false,"nihoa",".....",new String[]{"你","ni"},hello)[0].equals("你好");
        assert Revision.swapped("woxinagni","woxiangni");
        assert !Revision.swapped("nihao","nihao");
        assert !Revision.swapped("nihao","inoah");
        assert RepairPolicy.merge(false,"nohao",".i...",new String[]{"嗯哦好","n'o'hao"},hello)[0].equals("你好");
        assert RepairPolicy.merge(false,"niao","....",new String[]{"鸟","niao"},hello)[0].equals("鸟");
        assert RepairPolicy.merge(false,"nijhao","......",new String[]{"您好","nin'hao"},hello)[0].equals("你好");
        assert RepairPolicy.merge(false,"beijng","......",new String[]{"北京南个","bei'jing'nan'ge"},new String[]{"北京","bei'jing"})[0].equals("北京");
        assert RepairPolicy.merge(false,"xx","..",new String[]{"谢谢","xie'xie"},hello)[0].equals("谢谢");
        assert Mixed.add("ai",original)[0].equals("爱");
        assert Mixed.add("ai",original)[2].equals("AI");
        assert Mixed.add("okde",original)[0].equals("ok的");
        assert Mixed.add("wifimima",original)[0].equals("WiFi密码");
        assert Mixed.add("dakaiapp",original)[0].equals("打开App");
        assert Mixed.add("app",new String[0])[0].equals("App");
        for(String code:new String[]{"ps","pm","pc","bug","yes","bye"})
            assert Mixed.add(code,original)[0].equals(original[0]);
        assert Mixed.add("codex",original)[0].equals("Codex");
        assert Mixed.add("claudemoxing",original)[0].equals("Claude模型");
        // Arbitrary Han prefix/suffix via lookup callback, compound full-Han collision guard, & English prefix completion
        assert Mixed.add(py->"shiyong".equals(py)?"使用":null,"shiyongclaude",original)[0].equals("使用Claude");
        assert Mixed.add(py->"geini".equals(py)?"给你":null,"fagepdfgeini",original)[0].equals("发个PDF给你");
        assert Mixed.add(py->"ding".equals(py)?"定":null,"guiding",new String[]{"规定","gui'ding"})[0].equals("规定");
        assert Mixed.add(py->"kuan".equals(py)?"款":null,"tuikuan",new String[]{"退款","tui'kuan"})[0].equals("退款");
        assert Mixed.add(py->"tai".equals(py)?"太":null,"taigui",new String[]{"太贵","tai'gui"})[0].equals("太贵");
        assert Mixed.add("claud",new String[0])[0].equals("Claude");
        // 18k built-in English dictionary mixed input with Chinese anti-hijack guard
        assert Mixed.add(null,en,"hello",new String[0])[0].equals("hello");
        assert Mixed.add(null,en,"coffee",new String[0])[0].equals("coffee");
        assert Mixed.add(null,en,"docker",new String[0])[0].equals("Docker");
        assert Mixed.add(null,en,"meeting",new String[0])[0].equals("meeting");
        assert Mixed.add(null,en,"make",new String[]{"马科","ma'ke"})[0].equals("马科");
        assert Mixed.add(null,en,"make",new String[]{"马科","ma'ke"})[2].equals("make");
        assert Mixed.add(null,en,"name",new String[]{"那么","na'me"})[0].equals("那么");
        assert Mixed.add(null,en,"name",new String[]{"那么","na'me"})[2].equals("name");
        assert Mixed.add(null,en,"like",new String[]{"立刻","li'ke"})[0].equals("立刻");
        assert Mixed.add(null,en,"like",new String[]{"立刻","li'ke"})[2].equals("like");
        assert Mixed.add(null,en,"kanxiareview",new String[0])[0].equals("看下review");
        assert Mixed.add(null,en,"fageemail",new String[0])[0].equals("发个email");
        assert Mixed.add(null,en,"meetin",new String[0])[0].equals("meeting");
        // Realistic non-empty decoder pairs (mixed-pinyin gibberish & single-syllable collisions)
        assert Mixed.add(null,en,"hello",new String[]{"核力量哦","he'li'liang'o"})[0].equals("hello");
        assert Mixed.add(null,en,"coffee",new String[]{"从哦方法恶恶","cong'o'fang'fa'e'e"})[0].equals("coffee");
        assert Mixed.add(null,en,"email",new String[]{"鄂脉络","e'mai'luo"})[0].equals("email");
        assert Mixed.add(null,en,"meeting",new String[]{"么鄂听","me'e'ting"})[2].equals("meeting");
        assert Mixed.add(null,en,"fageemail",new String[]{"发个鄂脉络","fa'ge'e'mai'luo"})[0].equals("发个email");
        assert Mixed.add(null,en,"meetin",new String[]{"么鄂体内","me'e'ti'nei"})[2].equals("meeting");
        String[] keyPair=Mixed.add(null,en,"key",new String[]{"可以","ke'yi"});
        assert keyPair[0].equals("可以") && keyPair[2].equals("key");
        String[] youPairs=Mixed.add(null,en,"you",new String[]{"有","you","又","you","由","you","右","you"});
        assert youPairs[0].equals("有") && youPairs[2].equals("又")
                && youPairs[4].equals("由") && youPairs[6].equals("you");
        String[] danIn={"但","dan","单","dan","蛋","dan"};
        assert Mixed.add(null,en,"dan",danIn).length==6;
        String[] strip={"一","二","三","四","五",null,null};
        String[] gramWords={"可以","不知道"};
        assert NextWord.appendModel(strip,5,gramWords,"","")==6 && strip[5].equals("不知道");
        assert NextWord.appendModel(strip,5,gramWords,"","不知道")==6 && strip[5].equals("可以");
        assert NextWord.appendModel(strip,0,gramWords,"","")==2 && strip[0].equals("可以");
        // Old counts remain readable. Multi-character segments still need confirmation.
        Personal dyn=new Personal();
        dyn.load("nihao 2你好\n");
        assert dyn.lookup("nihao").equals("你好");
        assert dyn.select("linmo","林默","");
        assert dyn.lookup("linmo").isEmpty() && !dyn.save().contains("林默");
        assert dyn.select("linmo","林默","");
        assert dyn.lookup("linmo").equals("林默");
        assert dyn.undo() && dyn.lookup("linmo").isEmpty();
        assert !dyn.select("abcdefgh","这是一次性长句","");

        // Same code, independent words, ties defer to the decoder.
        dyn.load("943943 2:谢谢\n");
        assert dyn.select("943943","这些","");
        assert dyn.lookup("943943").equals("谢谢");
        assert dyn.select("943943","这些","");
        assert dyn.promote("943943",bare)==bare;
        assert dyn.pin("943943","谢谢");
        for(int i=0;i<6;i++) dyn.select("943943","这些","好的");
        assert dyn.promote("943943",bare,"好的")[0].equals("谢谢");
        dyn.load(dyn.save());
        assert dyn.pinned("943943","谢谢");
        dyn.unpin("943943");
        assert dyn.lookup("943943").equals("这些");
        assert dyn.pin("xiexie","谢谢");
        assert dyn.select("nihao","你好","谢谢");
        assert dyn.select("943943","谢谢","好的");
        Personal frozen=dyn.snapshot();
        assert dyn.forgetWord("谢谢");
        assert !dyn.undo() && !dyn.known("谢谢");
        assert frozen.known("谢谢") && frozen.pinned("xiexie","谢谢");
        dyn.load(dyn.save());
        assert !dyn.save().contains("谢谢");
        assert dyn.lookup("943943").equals("这些");
        assert dyn.lookup(">好的").equals("这些");
        assert dyn.forgetWords(new java.util.HashSet<>(java.util.Arrays.asList("你好","好的")));
        assert !dyn.known("你好") && !dyn.known("好的") && dyn.known("这些");
        assert dyn.words().length==1;
        dyn.load(">好的 2:谢谢\n943943 2:谢谢\nxiexie 2:谢谢\n>星桥 2:墨雀\n");
        assert NextWord.suggest(null,NextWord.learned(dyn,true,"星桥"),"星桥","星桥","星桥",false,false)[0].equals("墨雀");
        assert !java.util.Arrays.asList(NextWord.suggest(null,NextWord.learned(dyn,false,"星桥"),"星桥","星桥","星桥",false,false)).contains("墨雀");
        assert dyn.forgetWord("墨雀");
        assert !java.util.Arrays.asList(NextWord.suggest(null,NextWord.learned(dyn,true,"星桥"),"星桥","星桥","星桥",false,false)).contains("墨雀");
        assert dyn.pin("943943","谢谢") && dyn.forgetWord("谢谢");
        assert dyn.save().isEmpty() && dyn.promote("943943",bare,"好的")==bare;
        assert dyn.pin("linmo","林默");
        for(int i=0;i<1400;i++) {
            String code="a"+(char)(97+i/676)+(char)(97+i/26%26)+(char)(97+i%26);
            dyn.select(code,"测试","");
            dyn.select(code,"测试","");
        }
        assert dyn.pinned("linmo","林默");
        assert dyn.save().split("\n").length==1025;
        assert dyn.lookup("aaaa").isEmpty();
        dyn.load("");
        assert dyn.select("linmo","林默","");
        assert dyn.undo() && dyn.select("linmo","林默","");
        assert dyn.save().isEmpty();
        dyn.clearTrials();
        assert dyn.select("linmo","林默","") && dyn.save().isEmpty();
        assert dyn.select("linmo","林默","");
        String[] list={"临摹","lin'mo","林某","lin'mou"};
        assert dyn.promote("linmo",list)[2].equals("林默");
        assert dyn.select("linmo","林默","");
        assert dyn.promote("linmo",list)[0].equals("林默");
        for(String code:new String[]{"linmo","54666"}) {
            dyn.load("");
            assert dyn.select(code,"林默","介绍",1) && dyn.persistentEdit();
            assert dyn.lookup(">介绍").isEmpty();
            assert dyn.promote(code,new String[]{"临摹","lin'mo"})[2].equals("林默");
            assert dyn.undo() && dyn.save().isEmpty();
            assert dyn.select(code,"林默","介绍",1);
            dyn.load(dyn.save());
            assert dyn.promote(code,list)[2].equals("林默");
            assert dyn.select(code,"林默","");
            assert dyn.promote(code,list)[0].equals("林默");
            assert dyn.forgetWord("林默") && !dyn.undo() && dyn.save().isEmpty();
        }
        assert dyn.select("linmoran","林默然","",1) && dyn.save().isEmpty();
        assert dyn.select("jintianqunaer","今天去哪儿","",4) && dyn.save().isEmpty();
        assert dyn.select("linmoran","林默然","",2) && dyn.lookup("linmoran").equals("林默然");
        assert new PackDownload("https://localhost/m.safetensors","").neural;
        PackDownload dictionary=new PackDownload("https://localhost/d.qyd","");
        PackDownload model=new PackDownload("https://localhost/m.gram","");
        dictionary.next=model;
        dictionary.cancel();
        assert model.cancelled() && dictionary.cancelled();
        System.out.println("Clipboard code and batch cancellation OK");
    }
}
