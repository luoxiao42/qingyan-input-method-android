// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntConsumer;
import org.qingyan.offline.VoiceModel;

/** Browsing a mode never changes where a recording is sent. Activate only after save and verification. */
final class VoiceSettings {
    private static final int LIST=0, CLOUD=1, CLEAN=2, LOCAL=3;
    private static final String[] TITLES={"语音输入","实时听写","智能整理","本机听写"};
    private static final String[] ASR={"Whisper","腾讯混元","豆包","豆包极速","腾讯标准"};
    private final MainActivity ui;
    private final LinearLayout body;
    private final SharedPreferences p;
    private final int page;
    private TextView action, status, cancel;
    private ProgressBar progress;
    private Runnable update;
    private boolean sealing, awaitingModel;
    private VoiceModel choice;

    VoiceSettings(MainActivity ui,LinearLayout body){
        this.ui=ui;
        this.body=body;
        p=Cloud.prefs(ui);
        page=page(ui);
    }
    private static int page(MainActivity ui){
        int page=ui.getIntent().getIntExtra("voicePage",LIST);
        return page>=0 && page<TITLES.length?page:LIST;
    }
    static String title(MainActivity ui){return TITLES[page(ui)];}

    private static void openPage(MainActivity ui,int id){
        ui.startActivity(new Intent(ui,MainActivity.class)
                .putExtra("section",MainActivity.SPEAK).putExtra("voicePage",id));
    }

    static TextView offlineShortcut(MainActivity ui){
        TextView link=ui.action("没有密钥？查看本机听写  ›",false,v->{
            openPage(ui,LOCAL);
            // Return to the mode list after setup, without reopening the cloud form.
            ui.finish();
        });
        link.setMinHeight(ui.dp(48));
        return link;
    }

    private static int active(MainActivity ui){
        SharedPreferences p=Cloud.prefs(ui);
        if(!OfflineVoice.enabled(p))return p.contains("voiceSecret")?CLOUD:LIST;
        if(!OfflineVoice.installed(ui) || OfflineVoice.selected(p)==VoiceModel.SENSE)return LIST;
        if(Cloud.Target.dictation(p)!=null)return CLEAN;
        return missingCleanupKey(p)?LIST:LOCAL;
    }
    private static boolean missingCleanupKey(SharedPreferences p){
        return OfflineVoice.selected(p)==VoiceModel.PARA && p.getBoolean("offlinePolish",false)
                && Cloud.Target.dictation(p)==null;
    }
    static String summary(MainActivity ui){
        SharedPreferences p=Cloud.prefs(ui);
        if(!OfflineVoice.enabled(p))
            return p.contains("voiceSecret")?ASR[Math.min(4,Math.max(0,p.getInt("speech",0)))]:"未设置";
        if(!OfflineVoice.installed(ui))return "待安装模型";
        Cloud.Target target=Cloud.Target.dictation(p);
        if(target!=null)return OfflineVoice.selected(p).label+" + "+Cloud.PROVIDERS[target.provider];
        if(missingCleanupKey(p))return "整理密钥待补充";
        if(OfflineVoice.selected(p)==VoiceModel.QWEN17 && Cloud.Target.correction(p)!=null)
            return "Qwen 1.7B + DS 纠错建议";
        return OfflineVoice.selected(p).label+" · 离线";
    }

    LinearLayout build(){
        if(page==CLOUD)return ServiceSettings.build(ui,body,true);
        if(page==LIST){
            list();
            return null;
        }
        if(page==CLEAN)clean();
        else local();
        LinearLayout bar=new LinearLayout(ui);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(ui.cardColor);
        bar.setPadding(body.getPaddingLeft(),ui.dp(10),body.getPaddingRight(),ui.dp(12));
        transfer(bar);
        action.setMinHeight(ui.dp(50));
        bar.addView(action,-1,-2);
        ui.refreshOffline=this::refresh;
        refresh();
        return bar;
    }

    private void list(){
        LinearLayout cards=new LinearLayout(ui);
        cards.setOrientation(LinearLayout.VERTICAL);
        transfer(body);
        body.addView(cards);
        LinearLayout common=ui.card(body,"听写习惯");
        ui.toggle(common,"去掉句末标点","trimSpeechEnd",true);
        TextView hold=ui.action("",false,v->ui.open(MainActivity.TOUCH,"space"));
        hold.setMinHeight(ui.dp(48));
        common.addView(hold,-1,-2);
        ui.note(common,"长按空格说话，松手转成文字，上滑松手取消。长段听写可用语音键盘。");
        LinearLayout manage=advanced(ui,body,"管理本机模型");
        LinearLayout models=new LinearLayout(ui);
        models.setOrientation(LinearLayout.VERTICAL);
        manage.addView(models);
        editWords(manage,false);
        String[] previous={null};
        update=()->{
            hold.setText(p.getBoolean("spaceSpeech",true)?"长按空格听写设置  ›":"长按空格听写 · 已关闭  ›");
            boolean para=OfflineVoice.installed(ui,VoiceModel.PARA);
            boolean qwen=OfflineVoice.installed(ui,VoiceModel.QWEN);
            boolean large=OfflineVoice.installed(ui,VoiceModel.QWEN17);
            boolean sense=OfflineVoice.installed(ui,VoiceModel.SENSE);
            int now=active(ui);
            String state=summary(ui)+p.getBoolean(QwenCorrection.ENABLED,false)+now+para+qwen+large+sense+DictionaryStore.downloading();
            if(state.equals(previous[0]))return;
            previous[0]=state;
            cards.removeAllViews();
            if(now==LIST && !OfflineVoice.enabled(p)){
                TextView hint=ui.label("没有密钥？查看本机听写  ›",14,ui.accentColor,true);
                hint.setMinHeight(ui.dp(48));
                hint.setGravity(Gravity.CENTER_VERTICAL);
                hint.setOnClickListener(v->openPage(ui,LOCAL));
                cards.addView(hint,-1,-2);
            }
            String local=QwenService.supported(ui)?"Qwen 0.6B / 1.7B · "+(qwen || large?"已下载":"下载 803 MiB")
                    :"Paraformer · "+(para?"已下载":"下载 232 MiB");
            card(cards,CLOUD,KeyArt.MIC,0x337dbf,"录音发给服务商，支持边说边出字。",
                    "腾讯混元 / 豆包",now);
            card(cards,CLEAN,KeyArt.EDIT,0x10785d,"录音留在手机，文字发给 AI 补标点、理顺长句。",
                    "DeepSeek 等",now);
            card(cards,LOCAL,KeyArt.PRIVACY,0x8552bb,Cloud.Target.correction(p)!=null && QwenService.bundled(ui)
                    ?"1.7B 已开联网纠错建议。0.6B 完全离线。":"默认完全离线，录音和文字都留在手机。",
                    local,now);
            if(now==LIST && OfflineVoice.enabled(p)){
                if(!OfflineVoice.installed(ui))ui.note(cards,"原语音模型不可用，请重新选择听写方式。");
                else if(missingCleanupKey(p))ui.note(cards,"目前只输出手机听写的原稿。请在智能整理中补充密钥。");
                else ui.note(cards,"当前使用 "+summary(ui)+"。切换后将无法再选择旧版。");
            }
            models.removeAllViews();
            if(!para && !sense && !large && !OfflineVoice.hasFile(ui,VoiceModel.QWEN))
                ui.note(models,"还没有下载语音模型。");
            for(VoiceModel model:new VoiceModel[]{VoiceModel.PARA,VoiceModel.QWEN,VoiceModel.QWEN17,VoiceModel.SENSE}){
                if(OfflineVoice.hasFile(ui,model) || OfflineVoice.installed(ui,model))manage(models,model);
            }
        };
        ui.refreshOffline=this::refresh;
        refresh();
    }

    private void card(LinearLayout parent,int id,int glyph,int rgb,String description,String caption,int now){
        boolean selected=id==now;
        LinearLayout box=new LinearLayout(ui);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.dp(17),ui.dp(16),ui.dp(17),ui.dp(15));
        box.setBackground(DialogStyle.pill(ui.cardColor,ui.tintColor,ui.dp(20),
                selected?ui.accentColor:ui.lineColor,ui.dp(1)));
        LinearLayout top=new LinearLayout(ui);
        top.setGravity(Gravity.CENTER_VERTICAL);
        int tint=ui.night?ui.accentColor:0xff000000|rgb;
        View icon=ui.icon(glyph,tint);
        icon.setBackground(DialogStyle.round(0x18000000|rgb,ui.dp(12),0,0));
        top.addView(icon,ui.dp(38),ui.dp(38));
        TextView name=ui.label(TITLES[id],17,ui.textColor,true);
        name.setPadding(ui.dp(10),0,ui.dp(4),0);
        top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        if(selected || (id==LOCAL && now==LIST)){
            TextView tag=ui.label(selected?"使用中":"免密钥",12,ui.accentColor,true);
            tag.setBackground(DialogStyle.round(ui.tintColor,ui.dp(9),0,0));
            tag.setPadding(ui.dp(9),ui.dp(4),ui.dp(9),ui.dp(4));
            top.addView(tag);
        }
        TextView arrow=ui.label("›",22,ui.subtleColor,false);
        arrow.setPadding(ui.dp(10),0,0,0);
        top.addView(arrow);
        box.addView(top);
        TextView desc=ui.label(description,14,ui.subtleColor,false);
        desc.setLineSpacing(ui.dp(2),1);
        desc.setPadding(0,ui.dp(10),0,ui.dp(8));
        box.addView(desc);
        String cost=id==LOCAL?"本机识别免费":"需密钥 · 可能收费";
        box.addView(ui.label(cost+"  ·  "+(selected?summary(ui):caption),13,
                selected?ui.accentColor:ui.subtleColor,true));
        box.setOnClickListener(v->openPage(ui,id));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=ui.dp(12);
        parent.addView(box,lp);
    }

    static LinearLayout advanced(MainActivity ui,LinearLayout parent,String label){
        LinearLayout inner=new LinearLayout(ui);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setVisibility(View.GONE);
        TextView button=ui.action(label+"  ﹀",false,v->{
            boolean open=inner.getVisibility()!=View.VISIBLE;
            inner.setVisibility(open?View.VISIBLE:View.GONE);
            ((TextView)v).setText(label+(open?"  ︿":"  ﹀"));
        });
        button.setMinHeight(ui.dp(48));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=ui.dp(12);
        parent.addView(button,lp);
        parent.addView(inner,-1,-2);
        return inner;
    }

    private void clean(){
        choice=VoiceModel.PARA;
        LinearLayout card=ui.card(body,"用哪个 AI 整理？");
        int[] order={1,0,2};
        String[] labels={ui.compact()?"DeepSeek Flash":"DeepSeek Flash · 推荐","Gemini Flash","OpenAI / 兼容接口"};
        int initial=p.getInt("polishProvider",active(ui)==CLEAN?p.getInt("provider",1):1);
        Spinner pick=ui.options(card,labels,initial==0?1:initial==2?2:0);
        TextView billing=ui.label("",13,ui.subtleColor,false);
        billing.setPadding(0,ui.dp(8),0,0);
        card.addView(billing);
        TextView guide=KeyGuide.link(ui);
        card.addView(guide,-1,-2);
        EditText key=ui.field("密钥（API Key）",InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field(card,key);
        TextView offline=offlineShortcut(ui);
        LinearLayout.LayoutParams linkParams=new LinearLayout.LayoutParams(-1,-2);
        linkParams.topMargin=ui.dp(8);
        card.addView(offline,linkParams);
        TextView source=ui.label("",13,ui.subtleColor,false);
        source.setPadding(0,ui.dp(8),0,0);
        LinearLayout more=advanced(ui,card,"接口与模型");
        card.addView(source,card.indexOfChild(guide),new LinearLayout.LayoutParams(-1,-2));
        EditText base=ui.field("HTTPS 基础地址",InputType.TYPE_TEXT_VARIATION_URI);
        EditText model=ui.field("模型名称",0);
        field(more,base);
        field(more,model);
        TextView clear=ui.action("清除整理密钥",false,v->{});
        more.addView(clear,-1,ui.dp(46));
        int[] current={-1};
        IntConsumer show=i->{
            current[0]=i;
            Cloud.Target target=Cloud.Target.saved(p,i);
            boolean own=p.contains("polish."+i+".secret");
            guide.setVisibility(target.ready()?View.GONE:View.VISIBLE);
            guide.setOnClickListener(v->KeyGuide.show(ui,false,i,base.getText().toString()));
            key.setText("");
            key.setError(null);
            base.setError(null);
            model.setError(null);
            key.setHint(own?"已加密保存 · 留空保留":target.ready()?"留空使用翻译密钥":"密钥（API Key）");
            billing.setText(!own && target.ready()?"留空会使用翻译密钥，服务商可能向同一账号收费。"
                    :"使用 AI 整理时，服务商可能按用量收费。");
            offline.setVisibility(target.ready()?View.GONE:View.VISIBLE);
            base.setText(target.base);
            model.setText(target.model);
            clear.setVisibility(own?View.VISIBLE:View.GONE);
        };
        android.text.TextWatcher destination=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence t,int start,int count,int after){}
            public void onTextChanged(CharSequence t,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable ignored){
                String host=android.net.Uri.parse(base.getText().toString().trim()).getHost();
                source.setVisibility(Cloud.BASES[current[0]].equals(base.getText().toString().trim())?View.GONE:View.VISIBLE);
                source.setText(host==null?"请检查接口地址":"自定义接口 · "+host+"，请确认你信任该服务。");
            }
        };
        base.addTextChangedListener(destination);
        show.accept(order[pick.getSelectedItemPosition()]);
        ui.select(pick,index->{if(order[index]!=current[0])show.accept(order[index]);});
        clear.setOnClickListener(v->{
            int i=current[0];
            ui.showDialog(new AlertDialog.Builder(ui).setTitle("清除整理密钥？")
                .setMessage("翻译密钥会保留。缺少整理密钥时只输出本机原稿。")
                .setPositiveButton("清除",(d,w)->{
                    p.edit().remove("polish."+i+".secret").putBoolean("polish."+i+".shared",false).apply();
                    show.accept(i);
                }).setNegativeButton("取消",null).create());
        });
        TextView pack=ui.label("",15,ui.textColor,true);
        pack.setPadding(0,ui.dp(18),0,ui.dp(3));
        card.addView(pack);
        ui.note(card,"录音留在手机。整理时会把听写文字和整理热词发给 AI。失败时使用原稿。");
        Switch context=ui.option(card,"用光标前文辅助整理",p.getBoolean("polishContext",false));
        context.setSingleLine(false);
        ui.note(card,"保存后生效。开启时，AI 还会收到光标前最多 24 个字符。");
        LinearLayout extras=advanced(ui,body,"整理偏好与热词");
        ui.toggle(extras,"短句直接上屏","offlinePolishSkipShort",true);
        ui.toggle(extras,"本机优先识别整理热词","paraBias",true);
        ui.toggle(extras,"优先识别「轻言输入法」","offlineName",true);
        editWords(extras,true);
        action=ui.action("",true,v->{
            int i=order[pick.getSelectedItemPosition()];
            if(i!=current[0] || sealing || DictionaryStore.downloading())return;
            String url;
            try{url=Cloud.endpoint(base.getText().toString());}
            catch(Exception invalid){more.setVisibility(View.VISIBLE);error(base,"请输入 HTTPS 基础地址");return;}
            String name=model.getText().toString().trim();
            if(name.isEmpty() || name.contains("\n") || name.contains("\r") ||
                    (i==0 && !name.matches("[A-Za-z0-9._-]+"))){
                more.setVisibility(View.VISIBLE);error(model,"请检查模型名称");return;
            }
            String token=key.getText().toString().trim();
            Cloud.Target old=Cloud.Target.saved(p,i);
            if(token.isEmpty() && (!old.ready() || !url.equals(old.base))){
                error(key,"请填写这个接口的 API Key");return;
            }
            if(!token.isEmpty() && !token.matches("[!-~]+")){error(key,"请检查 API Key");return;}
            String prefix="polish."+i+".";
            SharedPreferences.Editor edit=p.edit().putInt("polishProvider",i)
                    .putBoolean("polishContext",context.isChecked())
                    .putString(prefix+"base",url).putString(prefix+"model",name);
            if(token.isEmpty()){
                if(!p.contains(prefix+"secret"))edit.putBoolean(prefix+"shared",true);
                enable(edit);
                return;
            }
            sealing=true;
            refresh();
            new Thread(()->{
                String encrypted;
                try{encrypted=Cloud.seal(token,url);}catch(Exception e){encrypted=null;}
                final String sealed=encrypted;
                ui.runOnUiThread(()->{
                    if(ui.isFinishing() || ui.isDestroyed())return;
                    sealing=false;
                    refresh();
                    if(sealed==null){error(key,"无法加密密钥，请重试");return;}
                    enable(edit.putString(prefix+"secret",sealed).putBoolean(prefix+"shared",false));
                });
            },"voice-key").start();
        });
        update=()->{
            boolean ready=OfflineVoice.installed(ui,choice);
            pack.setText(ready?"Paraformer 已就绪":"首次使用需下载 Paraformer · 232 MiB");
            action.setText(ready?"保存并启用智能整理":"下载并启用智能整理");
            for(View view:new View[]{key,pick,base,model,clear,context,offline})
                view.setEnabled(!sealing && !DictionaryStore.downloading());
        };
    }

    private void local(){
        boolean supported=QwenService.supported(ui);
        choice=!supported?VoiceModel.PARA:OfflineVoice.selected(p)==VoiceModel.QWEN17
                ?VoiceModel.QWEN17:VoiceModel.QWEN;
        LinearLayout card=ui.card(body,supported?"Qwen3-ASR · 中英版":"Paraformer · 轻量版");
        TextView quick=ui.action("",false,v->{choice=VoiceModel.QWEN;refresh();});
        TextView precise=ui.action("",false,v->{choice=VoiceModel.QWEN17;refresh();});
        LinearLayout checks=new LinearLayout(ui);
        checks.setOrientation(LinearLayout.VERTICAL);
        if(supported){
            card.addView(quick,-1,ui.dp(48));
            card.addView(precise,-1,ui.dp(48));
            ui.toggle(card,"智能数字格式","qwenNumbers",true);
            ui.note(card,"两档 Qwen 共用。松手后在本机转换日期、时间、版本号和单位，可点「原稿」还原。");
        }else{
            ui.note(card,(QwenService.bundled(ui)?"这台设备不支持 Qwen。":"当前安装包未包含 Qwen 引擎。")
                    +"可用 Paraformer 离线听写，直接输出原稿，不做 AI 整理。");
        }
        TextView size=ui.label("",14,ui.accentColor,true);
        size.setPadding(0,ui.dp(14),0,0);
        card.addView(size);
        if(!supported)ui.note(card,"完全离线，不用密钥。");
        if(supported){
            card.addView(checks,-1,-2);
            correctionSettings(checks);
        }
        TextView alternate=ui.action("备用线路与本地导入",false,v->qwenSources());
        alternate.setMinHeight(ui.dp(48));
        if(supported)card.addView(alternate,-1,-2);
        LinearLayout help=ui.card(body,"启用后怎么说？");
        ui.note(help,"点开聊天输入框，按住轻言的空格键说话，松手转成文字。检查后自己点发送。");
        ui.note(help,"第一次使用时需要麦克风权限。允许后，请再长按一次。");
        TextView inactive=ui.action("长按空格已关闭，去开启  ›",false,v->ui.open(MainActivity.TOUCH,"space"));
        help.addView(inactive,-1,-2);
        action=ui.action("",true,v->{
            if(choice==VoiceModel.QWEN17 && !OfflineVoice.installed(ui,choice)){
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try{ui.startActivityForResult(pick,MainActivity.PICK_QWEN17);}
                catch(ActivityNotFoundException e){toast("找不到系统文件选择器");}
            }else enable(p.edit());
        });
        update=()->{
            boolean large=choice==VoiceModel.QWEN17;
            checks.setVisibility(large?View.VISIBLE:View.GONE);
            quick.setText((large?"":"✓  ")+"0.6B  ·  轻快省电");
            precise.setText((large?"✓  ":"")+"1.7B  ·  中英混说与长句");
            quick.setSelected(!large);precise.setSelected(large);
            quick.setEnabled(!DictionaryStore.downloading());
            precise.setEnabled(!DictionaryStore.downloading());
            boolean ready=OfflineVoice.installed(ui,choice);
            inactive.setVisibility(p.getBoolean("spaceSpeech",true)?View.GONE:View.VISIBLE);
            alternate.setVisibility(!large && !ready && !DictionaryStore.downloading()?View.VISIBLE:View.GONE);
            if(large){
                size.setText((ready?"已导入 · 1.47 GiB":"需导入轻言专用 1.7B 中英精简包（1.47 GiB，GGUF）")
                        +"。适合高性能手机，连续听写更耗电。");
                action.setText(ready?"启用 Qwen 1.7B":"导入并启用 1.7B");
                return;
            }
            size.setText(ready?"已下载  ·  "+choice.mib+" MiB"
                    :(supported?"下载 803 MiB，安装后约占 719 MiB":"下载 232 MiB")+"，建议使用 Wi-Fi。"+(supported?"下载失败会自动换线路。":""));
            action.setText(ready?"启用离线听写":"下载并启用离线听写");
        };
    }

    private void correctionSettings(LinearLayout panel){
        Switch check=ui.option(panel,"DeepSeek 智能纠错",Cloud.Target.correction(p)!=null);
        ui.note(panel,"默认关闭，完全离线。开启后，先上屏，点建议才替换。仅将存疑的英文拼法和附近的听写文字发给 DeepSeek，不发录音，可能收费。");
        boolean dedicated=p.contains("qwenCheckSecret");
        if(Cloud.Target.deepSeek(p)!=null){
            ui.note(panel,dedicated?"使用纠错专用密钥。":"使用已保存的 DeepSeek 官方接口密钥。");
            check.setOnCheckedChangeListener((button,on)->p.edit().putBoolean(QwenCorrection.ENABLED,on).apply());
            if(dedicated)panel.addView(ui.action("移除纠错专用密钥",false,v->{
                p.edit().remove("qwenCheckSecret").putBoolean(QwenCorrection.ENABLED,false).apply();
                panel.removeAllViews();
                correctionSettings(panel);
            }),-1,ui.dp(48));
            return;
        }
        check.setOnCheckedChangeListener((button,on)->{
            if(!on){p.edit().putBoolean(QwenCorrection.ENABLED,false).apply();return;}
            button.setChecked(false);
            EditText key=ui.field("DeepSeek API Key",InputType.TYPE_TEXT_VARIATION_PASSWORD);
            key.setSaveEnabled(false);
            AlertDialog dialog=new AlertDialog.Builder(ui).setTitle("启用纠错建议")
                    .setMessage("仅用于 DeepSeek 官方接口，密钥加密保存在本机。")
                    .setView(key).setNegativeButton("取消",null).setPositiveButton("保存并开启",null).create();
            ui.showDialog(dialog);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                String token=key.getText().toString().trim();
                if(!token.matches("[!-~]+")){error(key,"请检查 API Key");return;}
                v.setEnabled(false);
                new Thread(()->{
                    String encrypted;
                    try{encrypted=Cloud.seal(token,Cloud.BASES[1]);}catch(Exception e){encrypted=null;}
                    final String sealed=encrypted;
                    ui.runOnUiThread(()->{
                        if(ui.isFinishing() || ui.isDestroyed() || !dialog.isShowing())return;
                        v.setEnabled(true);
                        if(sealed==null){error(key,"无法加密密钥，请重试");return;}
                        p.edit().putString("qwenCheckSecret",sealed).putBoolean(QwenCorrection.ENABLED,true).apply();
                        dialog.dismiss();
                        panel.removeAllViews();
                        correctionSettings(panel);
                    });
                },"qy-check-key").start();
            });
        });
    }

    private void qwenSources(){
        String[] urls=PackSources.QWEN.urlsForMirror(PackSources.mirror(ui));
        String[] options=new String[urls.length+1];
        for(int i=0;i<urls.length;i++){
            String host=Uri.parse(urls[i]).getHost();
            options[i]=("huggingface.co".equals(host)?"原站":"镜像")+"  ·  "+host;
        }
        options[urls.length]="导入本地 Q8_0 原件（.gguf）";
        ui.showDialog(DialogStyle.menu(ui,"选择线路，下载并启用 Qwen",options,index->{
            if(index==urls.length){
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try{ui.startActivityForResult(pick,MainActivity.PICK_QWEN);}
                catch(ActivityNotFoundException e){toast("找不到系统文件选择器");}
            }else{
                // Prefer this endpoint once. Keep the other two as fallbacks.
                String first=urls[index];
                System.arraycopy(urls,0,urls,1,index);
                urls[0]=first;
                enable(p.edit(),urls,null);
            }
        }));
    }

    void importQwen(Uri file,boolean large){
        if(page!=LOCAL || !QwenService.supported(ui))return;
        choice=large?VoiceModel.QWEN17:VoiceModel.QWEN;
        if(file==null || !"content".equals(file.getScheme())){toast("请选择本地 GGUF 原件");return;}
        ContentResolver resolver=ui.getApplicationContext().getContentResolver();
        enable(p.edit(),null,()->resolver.openInputStream(file));
    }

    private void enable(SharedPreferences.Editor edit){
        enable(edit,null,null);
    }

    private void enable(SharedPreferences.Editor edit,String[] urls,PackDownload.LocalSource local){
        if(DictionaryStore.downloading()){toast("请先完成或取消当前任务");return;}
        OfflineVoice.select(edit,choice,page==CLEAN);
        if(OfflineVoice.installed(ui,choice)){
            edit.apply();
            toast("已启用"+TITLES[page]);
            ui.finish();
            return;
        }
        try{
            PackSources source=choice==VoiceModel.QWEN?PackSources.QWEN:PackSources.PARA;
            QwenPack qwen=null;
            if(choice==VoiceModel.QWEN){
                try(InputStream rows=ui.getAssets().open("qwen.rows")){qwen=new QwenPack(rows);}
            }
            PackDownload job=choice==VoiceModel.QWEN17?new PackDownload(local):local!=null?new PackDownload(qwen,local):
                    new PackDownload(urls!=null?urls:source.urlsForMirror(PackSources.mirror(ui)),source.sha256,qwen);
            awaitingModel=DictionaryStore.download(ui,job,edit);
            if(!awaitingModel)toast("正在准备，请稍后重试");
        }catch(IOException error){toast("无法准备语音模型，请检查安装包");}
    }

    private void transfer(LinearLayout panel){
        status=ui.label("",14,ui.accentColor,true);
        status.setPadding(0,ui.dp(14),0,ui.dp(4));
        panel.addView(status);
        progress=new ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal);
        panel.addView(progress,-1,ui.dp(12));
        cancel=ui.action("取消下载",false,v->DictionaryStore.cancel());
        panel.addView(cancel,-1,ui.dp(46));
    }
    private void refresh(){
        boolean busy=DictionaryStore.downloading();
        if(awaitingModel && !busy){
            awaitingModel=false;
            if(OfflineVoice.installed(ui,choice) && active(ui)==page && OfflineVoice.selected(p)==choice){
                ui.finish();
                return;
            }
        }
        update.run();
        for(View v:new View[]{status,progress,cancel})v.setVisibility(busy?View.VISIBLE:View.GONE);
        if(busy){
            status.setText(DictionaryStore.progress());
            cancel.setText(DictionaryStore.importing()?"取消导入":"取消下载");
            int percent=DictionaryStore.percent();
            progress.setIndeterminate(percent<0);
            if(percent>=0)progress.setProgress(percent);
            cancel.setEnabled(DictionaryStore.cancellable());
        }
        if(action!=null){
            action.setVisibility(busy?View.GONE:View.VISIBLE);
            action.setEnabled(!sealing && !busy);
            action.setAlpha(action.isEnabled()?1:.5f);
        }
    }

    private void manage(LinearLayout parent,VoiceModel model){
        LinearLayout panel=ui.card(parent,model.label+(model==VoiceModel.SENSE?" · 旧版":"")+"  "+model.mib+" MiB");
        boolean busy=DictionaryStore.downloading();
        boolean current=OfflineVoice.enabled(p) && OfflineVoice.selected(p)==model;
        if(!current && model.qwen() && OfflineVoice.installed(ui,model)){
            TextView select=ui.action("切换到 "+model.label+" 本机听写",false,v->{
                if(DictionaryStore.downloading() || !OfflineVoice.installed(ui,model))return;
                OfflineVoice.select(p.edit(),model,false).apply();
                refresh();
            });
            select.setEnabled(!busy);
            panel.addView(select,-1,ui.dp(46));
        }
        if(current && OfflineVoice.installed(ui,model)){
            TextView test=ui.action("离线自检",false,v->{
                v.setEnabled(false);
                OfflineVoice.probe(ui,result->{v.setEnabled(true);toast(result);});
            });
            panel.addView(test,-1,ui.dp(46));
        }
        if(model==VoiceModel.SENSE && current){
            ui.toggle(panel,"自动标点与数字规整","offlineItn",true);
            ui.toggle(panel,"优先识别「轻言输入法」","offlineName",true);
        }
        if(OfflineVoice.hasFile(ui,model)){
            TextView remove=ui.action("移除模型",false,v->{
                if(DictionaryStore.downloading())return;
                ui.showDialog(new AlertDialog.Builder(ui).setTitle("移除 "+model.label+"？")
                    .setMessage("只删除模型文件。不会自动切换到云端。"+(model==VoiceModel.SENSE?"旧版不再提供下载。":""))
                    .setNegativeButton("取消",null).setPositiveButton("移除",(d,w)->{
                        if(!DictionaryStore.downloading() && OfflineVoice.removeLocalModel(ui,model)) ui.recreate();
                        else toast("暂时无法移除");
                    }).create());
            });
            remove.setEnabled(!busy);
            panel.addView(remove,-1,ui.dp(46));
        }
    }

    private void editWords(LinearLayout panel,boolean terms){
        String name=terms?"整理热词":"点选改词";
        String key=terms?"offlineTerms":"offlineChoices";
        EditText input=ui.field(terms?"公司名、地名等，用逗号分隔":"例如 轻言，会员=混元",0);
        input.setText(p.getString(key,""));
        field(panel,input);
        ui.note(panel,terms?"最多 20 个词，每个 3–10 个汉字或 3–16 个英文字母。中文可用于本机听写，英文可给 DeepSeek 提供拼写备选。关闭本机优先后，AI 整理仍会收到热词。":"听写后点选才替换。可填两字专名，或用等号指定替换。");
        panel.addView(ui.action("保存"+name,false,v->{
            try{
                String value=terms?Hotwords.offline(input.getText().toString()):VoiceHints.normalize(input.getText().toString());
                p.edit().putString(key,value).apply();
                input.setText(value);
                toast("已保存"+name);
            }catch(IllegalArgumentException invalid){error(input,invalid.getMessage());}
        }),-1,ui.dp(46));
    }
    private void field(LinearLayout card,EditText text){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        text.setMinHeight(ui.dp(50));
        lp.topMargin=ui.dp(9);
        card.addView(text,lp);
    }
    private void error(EditText input,String message){input.requestFocus();input.setError(message);}
    private void toast(String message){Toast.makeText(ui,message,Toast.LENGTH_SHORT).show();}
}
