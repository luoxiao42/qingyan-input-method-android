// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.io.FileInputStream;

public final class QwenCorrectionTest {
    static English dictionary;
    static QwenCorrection find(String text,String evidence){
        return QwenCorrection.find(text,evidence,Mixed::displayTerm,k->dictionary.exactWord(k)!=null);
    }
    public static void main(String[] args)throws Exception {
        Mixed.load(new FileInputStream("data/en_mixed.tsv"));
        dictionary=new English(new FileInputStream("data/en_words.tsv"),new FileInputStream("data/en_shortcuts.tsv"));
        String trace="#;Jet, Jet:215, Git:302;Lab, Lab:121,lab:182;#;";
        String text="我在JetLab建了一个空仓库。";
        QwenCorrection q=find(text,trace);
        assert q!=null && q.original.equals("JetLab") && q.replacement.equals("GitLab");
        assert q.label().equals("JetLab → GitLab");
        assert q.applyTo(text).equals("我在GitLab建了一个空仓库。");
        assert q.applyTo("改过的文字").equals("改过的文字");
        assert q.question.equals("我在【？】建了一个空仓库。\nA JetLab\nB GitLab");
        assert q.accepted(" B\n");
        for(String invalid:new String[]{null,"","A","b","?","B。","B\n改成别的词","GitLab"})
            assert !q.accepted(invalid);
        for(String prefix:new String[]{"密码","URL=https://","我说的是字母","请保持原样","版本3","变量","a@b","不要改名","文件名","验证码"})
            assert find(prefix+text,trace)==null;
        assert find(text,trace+trace)==null;
        assert find(text+text,trace)==null;
        assert find(text,null)==null;
        assert find("今天出去玩",trace)==null;
        assert find(text,"Jet,Git:NaN;Lab;")==null;
        assert find(text,"Jet,Git:410;Lab;")==null;
        assert find(text,"Jet,Jet:1;Lab;")==null;
        assert find(text,"Jet,Unknown:1;Lab;")==null;
        assert find("仓库里这个react", "react,README:220;")==null;
        assert find("仓库里这个react", "react,README:95;").replacement.equals("README");
        assert find("发我i p k","i,a:159; p; k;").replacement.equals("APK");
        assert find(text+"发我i p k",trace+"i,a:159; p; k;")==null;
        String padding="长".repeat(80);
        q=find("左"+padding+text+padding+"右",trace);
        assert q!=null && !q.question.contains("左") && !q.question.contains("右");
        System.out.println("Qwen spelling evidence, limited context, ambiguity and strict response tests passed");
    }
}
