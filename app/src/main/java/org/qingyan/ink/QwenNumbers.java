// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local, final-only notation. Never infer missing digits, change scales or round. */
final class QwenNumbers {
    private static final String N = "(?:[零〇一二两三四五六七八九十百0-9]|千(?!瓦|赫兹|字节|米))++";
    // Consume protected expressions before looking for quantities inside them.
    private static final Pattern PART = Pattern.compile(
            "(?:https?://|www\\.)[^\\s，。！？；]+|\u0060[^\u0060\\n]*+\u0060"
            + "|(?:星期|礼拜|周)[一二三四五六日天]|(?:五一|十一)(?:假期|长假|黄金周|放假|国庆)"
            + "|双十一|双十二|三天两头|三年五载|三五成群|四面八方|七上八下|七嘴八舌|二十四节气|一丝一毫|一日三餐|三心二意|一五一十|百里挑一"
            + "|一千零一夜|三十六计|十有八九|五花八门|万一|千万(?![元块美])"
            + "|三三两两|三天打鱼两天晒网|三个臭皮匠|一点一滴|一点一点|一点两点|三点一线|两点一线|三更半夜"
            + "|三七二十一|一分为二|三十而立|四十不惑|五十步笑百步|十万火急|十全十美|十二生肖|十字路口|几[十百千]万?"
            + "|(百分之)?(负)?(" + N + "(?:[点.]" + N + ")*+)");
    private static final Pattern DOT = Pattern.compile("[点.]");
    private static final Pattern CODE = Pattern.compile(
            "(?:编号|订单号|尾号|电话|手机号|号码|验证码|邮编|工号|密码|门牌号|房间号)[是为：: ]{0,2}$");
    private static final Pattern CLOCK = Pattern.compile(
            "凌晨|早上|上午|中午|下午|傍晚|晚上|今晚|明早|明晚|半夜|清晨|早晨");
    private static final Pattern UNIT = Pattern.compile(
            "季度|小时|分钟|秒钟|美元|欧元|人民币|公里|千米|公斤|千克|厘米|毫米|毫升|英寸|平方米"
            + "|[年月日号天秒度元块毛角万亿倍折岁米斤克升键份笔次件台张瓶杯箱套层页单条辆票名种款位支行包场部双级集楼分%]");
    private static final String[][] TECH = {
        {"吉赫兹","GHz"},{"兆赫兹","MHz"},{"千赫兹","kHz"},{"赫兹","Hz"},
        {"吉字节","GB"},{"兆字节","MB"},{"千字节","KB"},{"太字节","TB"},
        {"毫秒","ms"},{"微秒","μs"},{"纳秒","ns"},{"毫安时","mAh"},{"毫瓦","mW"},
        {"千瓦时","kWh"},{"千瓦","kW"},{"瓦特","W"},{"瓦","W"},{"摄氏度","℃"},{"公里","km"},{"千米","km"}
    };
    // Respect casing of pre-existing unit symbols (e.g. Mb vs MB).
    private static final Pattern SYMBOL = Pattern.compile(
            "(?:[kKMG]?Hz|[KMGT]i?[Bb]|[kKMG]bps|ms|mAh|[kKm]?W|km|[GBTMK]|fps|FPS|Hz|℃|°C)(?![a-zA-Z])");

    static String format(String s) {
        Matcher m=PART.matcher(s);
        StringBuilder out=null;
        int last=0;
        while(m.find()){
            String token=m.group(3);
            if(token==null || token.length()>48 || m.start()<last)continue;
            int a=m.start(), b=m.end();
            boolean pct=m.group(1)!=null, negative=m.group(2)!=null;
            if((a>0 && s.charAt(a-1)=='几') || (b<s.length() && "几余".indexOf(s.charAt(b))>=0))continue;
            if(s.startsWith("第",a-1) && !s.startsWith("页",b) && !s.startsWith("集",b))continue;
            int u=b;
            while(u<s.length() && s.charAt(u)==' ')u++;
            String[] unit=null;
            for(String[] pair:TECH)if(s.startsWith(pair[0],u)){unit=pair;break;}
            Matcher symbol=SYMBOL.matcher(s).region(u,s.length());
            boolean tech=unit!=null || symbol.lookingAt();
            boolean time=a>=2 && CLOCK.matcher(s).region(a-2,a).matches();
            boolean code=CODE.matcher(s).region(Math.max(0,a-6),a).find();
            boolean alone=a==0 && (b==s.length() || b==s.length()-1 && "。！？".indexOf(s.charAt(b))>=0);
            String value=number(s,a,b,token,pct||negative,tech,time,code,alone);
            if(value==null)continue;
            if(value.indexOf(':')>=0 && s.startsWith("分",b))b++;
            if(s.startsWith("万",b) && b+1<s.length() && value.indexOf('.')<0){
                // Combine explicit lower places, but never guess what 三万五 means.
                int end=b+1;
                while(end<s.length() && "零一二两三四五六七八九十百千".indexOf(s.charAt(end))>=0)end++;
                if(end>b+1){
                    String tail=s.substring(b+1,end);
                    if(!tail.contains("千") && !tail.startsWith("零"))continue;
                    String remainder=SpeechNumbers.integer(tail,false);
                    if(remainder==null || remainder.length()>4)continue;
                    String fraction="0000".substring(remainder.length())+remainder;
                    int n=4;
                    while(n>0 && fraction.charAt(n-1)=='0')n--;
                    if(n>0)value+="."+fraction.substring(0,n);
                    value+="万";
                    b=end;
                }
            }
            if(negative)value="-"+value;
            if(pct)value+="%";
            if(unit!=null){
                value+=unit[1];
                b=u+unit[0].length();
            }else if(tech && u>b && !token.equals(value)){
                value+=symbol.group();
                b=symbol.end();
            }
            if(b-a==value.length() && s.startsWith(value,a))continue;
            if(out==null)out=new StringBuilder(s.length());
            out.append(s,last,a).append(value);
            last=b;
        }
        return out==null?s:out.append(s,last,s.length()).toString();
    }

    private static String number(String s,int a,int b,String token,boolean explicit,boolean tech,
                                 boolean time,boolean code,boolean alone) {
        int dot=token.indexOf('点');
        if(dot<0)dot=token.indexOf('.');
        if(dot>=0){
            String[] pieces=DOT.split(token);
            String integer=SpeechNumbers.integer(pieces[0],false);
            if(integer==null)return null;
            boolean version=pieces.length>2 || s.startsWith("版本",a-2) || s.startsWith("版本号",a-3)
                    || s.startsWith("版本号是",a-4) || s.startsWith("版本是",a-3)
                    || s.startsWith("v",a-1) || s.startsWith("V",a-1);
            if(version){
                StringBuilder out=new StringBuilder(integer);
                for(int j=1;j<pieces.length;j++){
                    String part=SpeechNumbers.integer(pieces[j],true);
                    if(part==null)return null;
                    out.append('.').append(part);
                }
                return out.toString();
            }
            String frac=pieces[1];
            String digits=SpeechNumbers.integer(frac,true);
            if(digits==null)return null;
            boolean clock=!explicit && !tech && token.charAt(dot)=='点'
                    && !s.startsWith("分钟",b) && (time && !UNIT.matcher(s).region(b,s.length()).lookingAt()
                        || s.startsWith("分",b) || s.startsWith("刻",b) || frac.contains("十"));
            if(clock){
                if(integer.length()>2 || Integer.parseInt(integer)>23 || digits.length()>2
                        || Integer.parseInt(digits)>59)return null;
                if(s.startsWith("刻",b))return integer+"点"+frac;
                return integer+":"+(digits.length()==1?"0":"")+digits;
            }
            if(frac.contains("十") || frac.contains("百") || frac.contains("千"))return null;
            return integer+"."+digits;
        }
        boolean hour=s.startsWith("点",b) && !s.startsWith("点点",b);
        boolean date=s.startsWith("月",b) || s.startsWith("号",b)
                || s.startsWith("日",b) && s.startsWith("月",a-1);
        boolean year=s.startsWith("年",b);
        boolean counted=UNIT.matcher(s).region(b,s.length()).lookingAt()
                || s.startsWith("个",b) && !token.equals("两");
        boolean positional=token.indexOf('十')>=0 || token.indexOf('百')>=0 || token.indexOf('千')>=0;
        boolean sequence=code || alone || year && token.length()==4;
        if(a>0 && s.startsWith("两天",a) && "这前过".indexOf(s.charAt(a-1))>=0)return null;
        if(hour){
            if(s.startsWith("点建议",b) || s.startsWith("点看法",b) || s.startsWith("点想法",b) || s.startsWith("点意见",b) || s.startsWith("点要求",b)
                    || s.startsWith("点问题",b) || s.startsWith("点水",b))return null;
            if(token.equals("一") && !time && !s.startsWith("点半",b))return null;
        }
        if(!explicit && !tech && !date && !hour && !alone && !code){
            if(token.equals("一") && !s.startsWith("万",b) && !s.startsWith("亿",b))return null;
            if(token.length()==1 && !counted && !(token.equals("十")
                    && (b==s.length() || "，。？！".indexOf(s.charAt(b))>=0)))return null;
            if(token.equals("十") && s.startsWith("分",b) && !s.startsWith("分钟",b))return null;
            if(!positional && !counted)return null;
            if(positional && !counted && (s.startsWith("多",b) || s.startsWith("来",b)
                    || s.startsWith("出头",b)))return null;
        }
        return SpeechNumbers.integer(token,sequence);
    }
}
