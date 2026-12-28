// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

// Same full-spelling and score checks as the IME. No touch repairs or learning.
// Report aggregate counts only. No input text is printed.
final class SemanticReplay {
    public static void main(String[] args) throws Exception {
        assert SentenceRanker.dropsParticle("今天去玩吧","今天去玩把");
        assert !SentenceRanker.dropsParticle("今天去玩把","今天去玩吧");
        assert !SentenceRanker.dropsParticle("今天去玩吧","今天去玩呀");
        assert !SentenceRanker.dropsParticle("今天去玩吧","明天去玩把");
        assert !SentenceRanker.dropsParticle("去玩吧","去玩把");
        // The neural shortlist can skip candidates of another length.
        String[] original={"甲","jia","乙","yi","丙","bing","丁","ding","戊","wu"};
        int[] offsets={0,4,6,8};
        String[] ranked=SentenceRanker.orderCandidates(original,offsets,4,3|(2<<4),0,false);
        assert Arrays.equals(ranked,new String[]{"戊","wu","甲","jia","丙","bing","乙","yi","丁","ding"});
        assert original[0].equals("甲") && original[4].equals("丙");
        assert SentenceRanker.orderCandidates(original,offsets,4,0,0,false)==original;
        String[] spans={"见","jian","件","jian","吉安","ji'an","建","jian"};
        assert SentenceRanker.orderCandidates(spans,new int[]{0,2,6},3,3<<4,0,false)==spans;
        String[] terms={"公示","gong'shi","工时","gong'shi","公式","gong'shi","弓是","gong'shi"};
        int[] places={0,2,4,6};
        assert SentenceRanker.orderCandidates(terms,places,4,4<<4,7,true)==terms;
        assert SentenceRanker.orderCandidates(terms,places,4,4<<4,15,true)[4].equals("弓是");
        int[] shortlist={0,4,6};
        assert SentenceRanker.orderCandidates(terms,shortlist,3,2,7,true)==terms;
        assert SentenceRanker.orderCandidates(terms,shortlist,3,2,7,false)[0].equals("弓是");
        assert SentenceRanker.orderCandidates(terms,shortlist,3,1,7,true)[0].equals("公式");
        short[] ids=new short[65536];
        ByteBuffer.wrap(Files.readAllBytes(Path.of(args[0]))).order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer().get(ids);
        SentenceRanker net=new SentenceRanker(Files.readAllBytes(Path.of(args[1])),ids);
        try(Session s=new Session("build/ink.qyd",args.length>2?args[2]:null)) {
            if(!s.ready()) throw new IllegalStateException("Check dictionary and grammar");
            for(String group:new String[]{"chat100","daily80"}) {
                replay(s,net,group,false);
                replay(s,net,group,true);
            }
        }
    }

    private static void replay(Session s,SentenceRanker net,String group,boolean nine) throws Exception {
        int seen=0,hit=0,ranked=0,wins=0,losses=0,covered=0;
        long[] timing=new long[100];
        String[] suites=group.equals("daily80")?new String[]{group}:new String[]{"chat60","chat40"};
        for(String suite:suites)
        for(String line:Files.readAllLines(Path.of("tests/device/"+suite+".txt"))) {
            String[] row=line.split(" ");
            String code=Revision.code(nine,row[1]);
            String[] items=s.suggest(nine,code,null);
            int[] scores=s.scores();
            boolean anchored=s.anchored();
            int whole=s.wholeMask();
            if(s.request()!=null) {
                items=s.rank(s.request());
                scores=s.request().scores;
                anchored=s.request().anchored;
                whole=s.request().whole;
            }
            String[] before=items.clone();
            int[] saved=scores.clone();
            long start=System.nanoTime();
            String[] result=anchored?items:net.rerank(items,scores,"",code,nine,s.hasModel(),false,whole);
            if(seen==timing.length) timing=Arrays.copyOf(timing,seen*2);
            timing[seen++]=(System.nanoTime()-start)/1000;
            assert anchored || Arrays.equals(result,net.rerank(items,scores,"",code,nine,s.hasModel(),true,whole));
            assert Arrays.equals(saved,scores) && Arrays.equals(before,items);
            assert result==items || Revision.editable(nine,code,result);
            boolean a=items.length>0 && items[0].equals(row[2]);
            boolean b=result.length>0 && result[0].equals(row[2]);
            if(a) hit++;
            if(b) ranked++;
            if(a && !b) losses++;
            if(!a && b) wins++;
            for(int i=0;i<items.length;i+=2)
                if(items[i].equals(row[2])) { covered++; break; }
        }
        net.clearWindows();
        assert seen==(group.equals("daily80")?80:100);
        Arrays.sort(timing,0,seen);
        System.out.printf("%s %d gram=%b count=%d direct=%d neural=%d wins=%d losses=%d covered=%d p95=%dus%n",
            group,nine?9:26,s.hasModel(),seen,hit,ranked,wins,losses,covered,timing[(seen*95-1)/100]);
    }
}
