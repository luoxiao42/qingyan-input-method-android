// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Host-only sanitizer harness for the implementation compiled into the IME.
#include "../../app/src/main/cpp/session.cpp"
#include <cassert>
#include <cstdio>
#include <random>
#include <string>
int main(int argc,char** argv) {
    Dictionary dict;
    assert(argc==2 && dict.load(argv[1]));
    auto search=[&](const std::string& raw,const std::string& hints,bool weak=false) {
        assert(raw.size()<=SpellPath::limit && raw.size()==hints.size());
        SpellSearch s{dict,dict.dictionary(Layout::Letters),raw.c_str(),hints.c_str(),int(raw.size()),{}};
        auto b=s.run(weak);
        assert(b.count>=0 && b.count<=SpellBeam::width);
        for(int i=0;i<b.count;i++) {
            const auto& p=b.paths[i];
            assert(strlen(p.code)+1>=raw.size() && strlen(p.code)<=raw.size()+1);
            assert(p.cost>0 && p.cost<=2*SpellSearch::cost);
            if(i) assert(b.paths[i-1].score>=p.score);
            for(int j=0;j<i;j++) assert(strcmp(b.paths[j].code,p.code));
        }
        if(const auto* extra=s.supplemental(b)) {
            assert(b.count>0 && strlen(extra->code)==raw.size()+1);
            for(int i=0;i<b.count;i++) assert(strcmp(extra->code,b.paths[i].code));
        }
        return b;
    };
    // The Java caller now permits weak legal literals. Only edited paths
    // belong in this list even when the input is itself a valid spelling.
    assert(!search("nihao",".....").count);
    auto legal=search("nihao",".....",true);
    for(int i=0;i<legal.count;i++) assert(strcmp(legal.paths[i].code,"nihao"));
    Decoder probe(Layout::Letters,nullptr,dict);
    for(int i=0;i<20;i++) {
        bool edited=i%2;
        assert(probe.sync(Layout::Letters,"nihao","",0,0,edited));
        Results out;
        probe.suggest(out,!edited);
        assert(out.count>0);
        if(edited) {
            assert(out.count>1 && out.count<=6);
            assert(!strcmp(out.items[0].text,"你好"));
            for(int j=0;j<out.count;j++) {
                std::string spelling;
                for(auto c:out.items[j].spelling) {
                    if(!c) break;
                    if(c!=39) spelling+=c;
                }
                assert(spelling=="nihao");
                for(int k=0;k<j;k++) assert(strcmp(out.items[j].text,out.items[k].text));
            }
        }
        else assert(out.count>1);
    }
    std::mt19937 random(1230);
    int hits=0;
    for(int t=0;t<3000;t++) {
        std::string raw,hints;
        int n=t%2?SpellPath::limit:4+random()%(SpellPath::limit-3);
        for(int i=0;i<n;i++) {
            raw+=t%3 ? char('a'+random()%26) : "womenyaoqubeijing"[i%17];
            hints+=char('a'+random()%26);
        }
        raw[random()%n]='v';
        hits+=search(raw,hints).count>0;
    }
    assert(hits>0);
    printf("3000 searches, %d returned alternatives\n",hits);
}
