// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;

import static org.qingyan.ink.SettingsCatalog.*;

/** Each searchable card has a stable anchor independent of its title or position. */
final class KeyboardSettings {
    private final MainActivity ui;
    private final LinearLayout body;
    private final SharedPreferences p;
    private KeySound sound;
    private KeyPulse pulse;
    private LinearLayout hand;
    private Switch traditional,history;

    // Quick settings are also reachable while trying the keyboard on this page.
    void syncQuickSettings(){
        if(hand!=null)ui.selectSegment(hand,p.getInt("oneHand",0));
        if(traditional!=null)traditional.setChecked(p.getBoolean("traditional",false));
        if(history!=null)history.setChecked(p.getBoolean("clips",false));
    }

    KeyboardSettings(MainActivity ui,LinearLayout body){
        this.ui=ui;
        this.body=body;
        p=Cloud.prefs(ui);
    }
    void build(int page){
        switch(page){
            case LOOK: appearance();break;
            case TOUCH: touch();break;
            case TYPING: typing();break;
            case PRIVACY: privacy();break;
            case MORE: more();break;
            default:throw new IllegalArgumentException("Unknown settings page");
        }
    }
    void release(){if(sound!=null)sound.release();}

    private LinearLayout card(String id,String title){
        LinearLayout box=ui.card(body,title);
        box.setTag(id);
        return box;
    }
    private TextView button(LinearLayout box,String title,View.OnClickListener click){
        TextView v=ui.action(title,false,click);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=ui.dp(8);
        box.addView(v,lp);
        return v;
    }
    private void pick(LinearLayout box,String label,String[] levels,String key,int initial){
        ui.pickerRow(box,label,levels,p.getInt(key,initial),i->p.edit().putInt(key,i).apply());
    }
    private LinearLayout choices(LinearLayout box,String title,String[] values,String key,int initial){
        TextView label=ui.label(title,15,ui.textColor,false);
        label.setPadding(0,ui.dp(10),0,ui.dp(6));
        box.addView(label);
        LinearLayout group=ui.segments(values,initial,i->p.edit().putInt(key,i).apply());
        box.addView(group,-1,-2);
        return group;
    }
    private LinearLayout dependent(LinearLayout box,String label,String key,boolean initial){
        Switch parent=ui.option(box,label,p.getBoolean(key,initial));
        LinearLayout inner=new LinearLayout(ui);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(ui.dp(12),0,0,0);
        box.addView(inner,-1,-2);
        inner.setVisibility(parent.isChecked()?View.VISIBLE:View.GONE);
        parent.setOnCheckedChangeListener((v,on)->{
            p.edit().putBoolean(key,on).apply();
            inner.setVisibility(on?View.VISIBLE:View.GONE);
        });
        return inner;
    }

    private void appearance(){
        LinearLayout layout=card("layout","中文键盘");
        layout.addView(ui.layoutChoice(),-1,-2);
        button(layout,"高度与震动  ›",v->ui.open(TOUCH));
        LinearLayout themes=card("theme","键盘主题");
        ui.addThemeStrip(themes,p);
        LinearLayout font=card("font","文字大小");
        String[] sizes={"偏小","适中","偏大","特大"};
        choices(font,"候选字",sizes,"candidateSize",Keyboard.candidateTier(p));
        choices(font,"键帽字",sizes,"keyFontSize",Keyboard.keyFontTier(p));
        LinearLayout tools=card("tools","工具栏");
        button(tools,"选择常用快捷键",v->ui.showDialog(Appearance.customize(ui)));
        LinearLayout devices=card("device","单手与折叠屏");
        hand=choices(devices,"单手模式",new String[]{"关闭","靠左","靠右"},"oneHand",p.getInt("oneHand",0));
        LinearLayout split=dependent(devices,"展开时分体","splitFold",true);
        ui.toggle(split,"两边都显示 G 和 V","splitDup",true);
        ui.note(split,"仅大屏全拼生效，单手模式除外。");
    }

    private void touch(){
        LinearLayout box=card("touch","高度与反馈");
        TextView size=ui.label("",15,ui.textColor,false);
        size.setPadding(0,ui.dp(10),0,0);
        box.addView(size);
        SeekBar height=new SeekBar(ui);
        height.setMax(40);
        height.setContentDescription("键盘高度");
        IntConsumer show=value->size.setText("键盘高度  "+value+"%"+(value==98?" · 默认":""));
        int percent=Math.max(85,Math.min(125,p.getInt("height",98)));
        height.setProgress(percent-85);
        show.accept(percent);
        height.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){
                show.accept(value+85);
                if(user && !bar.isPressed())p.edit().putInt("height",value+85).apply();
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){p.edit().putInt("height",bar.getProgress()+85).apply();}
        });
        box.addView(height,-1,ui.dp(48));
        ui.pickerRow(box,"按键震动",new String[]{"关闭","很轻","轻柔","适中","清脆","硬件清脆","跟随系统"},
                KeyPulse.level(p),i->{
                    p.edit().putInt("pulse",i).putBoolean("pulseV2",true).apply();
                    if(pulse==null)pulse=new KeyPulse(ui);
                    pulse.play(box,i,false,false);
                });
        ui.pickerRow(box,"按键声音",new String[]{"关闭","茶轴","麻将音","水滴"},p.getInt("keySound",0),i->{
            p.edit().putInt("keySound",i).apply();
            if(sound==null)sound=new KeySound(ui);
            sound.preview(i);
        });
        LinearLayout effects=card("feedback","按键效果");
        LinearLayout motion=dependent(effects,"按键回弹动画","motion",true);
        pick(motion,"按下效果",new String[]{"轻微缩小","原尺寸","放大"},"pressStyle",KeyMotion.SHRINK);
        ui.toggle(motion,"打字时优先高刷","typingHighRefresh",true);
        ui.toggle(effects,"字母气泡","bubble",true);
        LinearLayout space=card("space","空格键");
        LinearLayout hold=dependent(space,"长按空格听写","spaceSpeech",true);
        pick(hold,"长按多久开始",new String[]{"快速 · 120 ms","标准 · 220 ms","防误触 · 400 ms"},"holdMode",1);
        ui.toggle(hold,"按下即预录","spacePreRoll",true);
        ui.note(hold,"预录会在按下空格时开麦。短按或横滑即丢弃，不上传。");
        button(space,"选择听写方式  ›",v->ui.open(SPEAK));
    }

    private void typing(){
        LinearLayout predict=card("predict","联想");
        ui.toggle(predict,"联想下一个词","wordAssoc",true);
        ui.toggle(predict,"联想表情","emojiSuggest",true);
        ui.toggle(predict,"联想颜文字","emoticonSuggest",true);
        LinearLayout phrases=card("phrases","快捷短语");
        ui.note(phrases,"dz 或九键 39  →  收货地址");
        button(phrases,"管理快捷短语",v->ui.openPhrasesManager());
        LinearLayout input=card("input","输入习惯");
        traditional=ui.toggle(input,"繁体中文","traditional",false);
        ui.toggle(input,"在输入框预览拼音","inline",false);
        ui.toggle(input,"英文选词后加空格","englishSpace",true);
        ui.toggle(input,"中英、中文与数字间加空格","panguSpace",true);
        ui.toggle(input,"括号、引号成对补删","autoPair",true);
        choices(input,"符号手势",new String[]{"上滑","下滑","关闭"},"symbolSwipe",p.getInt("symbolSwipe",0));
        ui.toggle(input,"显示算式结果和日期","smartCalc",true);
        ui.note(input,"12*3=  →  36　　rq  →  今天的日期");
        LinearLayout fuzzy=dependent(card("fuzzy","全拼纠错"),"允许模糊音","fuzzy",false);
        ui.toggle(fuzzy,"平翘舌 z/zh、c/ch、s/sh","fuzzyZh",true);
        ui.toggle(fuzzy,"前后鼻音 an/ang、en/eng、in/ing","fuzzyNg",true);
        ui.toggle(fuzzy,"不分 n 和 l","fuzzyNl",true);
        ui.toggle(fuzzy,"不分 f 和 h","fuzzyFh",true);
        ui.note(fuzzy,"优先匹配准确拼音。");
    }

    private void privacy(){
        LinearLayout learn=card("learning","个人习惯");
        ui.toggle(learn,"本机选词学习","learn",true);
        ui.toggle(learn,"用光标前 4 字选词","cursorContext",true);
        ui.toggle(learn,"按落指位置校准按键","dynamicHitbox",true);
        ui.note(learn,"长按候选词可忘记学习记录，原词典不变。");
        button(learn,"管理已学词",v->ui.manageLearnedWords());
        LinearLayout clip=card("clip","剪贴板");
        ui.toggle(clip,"提示刚复制的验证码","codes",true);
        ui.toggle(clip,"识别链接、手机号和快递单号","smartClip",false);
        history=ui.toggle(clip,"临时历史（最近 12 条）","clips",false);
        ui.note(clip,"仅存本机内存，进程结束时清空。");
        LinearLayout network=card("online","什么时候会联网？");
        ui.note(network,"普通打字和本机听写默认离线。下载模型需联网。");
        tip(network,"实时听写","上传录音和热词");
        tip(network,"翻译与 AI","发送相关文字");
        tip(network,"Qwen 纠错","开启后发送存疑拼法和附近文字给 DeepSeek");
        button(network,"查看听写方式  ›",v->ui.open(SPEAK));
        button(network,"查看翻译设置  ›",v->ui.open(TRANSLATE));
        LinearLayout clear=card("clear","清理本机数据");
        TextView wipe=button(clear,"清空学习记录",v->ui.showDialog(new AlertDialog.Builder(ui)
                .setTitle("清空学习记录？").setMessage("将删除已学词、按键位置偏好、最近使用的表情和符号。清空后无法恢复。")
                .setNegativeButton("取消",null).setPositiveButton("清空",(dialog,n)->{
                    LearningStore.get(p);
                    LearningStore.deleted(true);
                    Toast.makeText(ui,"已清空学习记录",Toast.LENGTH_SHORT).show();
                }).create()));
        wipe.setTextColor(ui.night?0xffffa69d:0xffaa5049);
        wipe.setBackground(ui.shape(ui.night?0xff422e2c:0xfffcf1ef,14));
    }

    private void tip(LinearLayout box,String key,String value){
        LinearLayout row=new LinearLayout(ui);
        row.setPadding(0,ui.dp(8),0,ui.dp(6));
        row.addView(ui.label(key,14,ui.accentColor,true),new LinearLayout.LayoutParams(0,-2,2));
        row.addView(ui.label(value,14,ui.textColor,false),new LinearLayout.LayoutParams(0,-2,3));
        box.addView(row,-1,-2);
    }

    private void more(){
        LinearLayout help=card("help","使用技巧");
        tip(help,"长按 中/英","切换输入法");
        tip(help,"空格  ↔","移动光标");
        int swipe=p.getInt("symbolSwipe",0);
        tip(help,swipe==0?"逗号  ↑":swipe==1?"逗号  ↓":"长按逗号","输入句号");
        tip(help,"九键数字","候选栏 ↓ 输数字");
        button(help,ui.enabled()?"切换输入法":"去系统设置开启",v->ui.activate());
        LinearLayout profiles=card("profile","分享设置");
        ui.note(profiles,"不含密钥、学习记录和剪贴板。短语和提示词可选。");
        button(profiles,"导入设置",v->ui.importProfile());
        button(profiles,"导出设置",v->ui.exportProfile());
        try{
            String version=ui.getPackageManager().getPackageInfo(ui.getPackageName(),0).versionName;
            TextView about=ui.label("轻言输入法  ·  "+version,13,ui.subtleColor,false);
            about.setPadding(0,ui.dp(22),0,0);
            about.setGravity(android.view.Gravity.CENTER);
            body.addView(about,-1,-2);
        }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
    }
}
