// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace qy {
// Paraformer already gives us a token position per output, not CTC frames.
// Compare complete equal-length phrases on the original logits. Neither the
// model nor a later request retains personal terms.
struct ParaBias {
    static constexpr int vocab=8404;
    const uint16_t* reading;
    int possessive;

    bool same(int x,int y) const {
        return x==y || (reading[x]!=0 && reading[x]==reading[y]);
    }
    // Packed as length followed by token IDs. Keep the product name separate
    // so the setting does not consume any of the user's 20 slots.
    void apply(std::vector<int>& ids,const std::vector<const float*>& rows,
               const int* packed,int size,const int* builtin=nullptr) const {
        const int n=int(ids.size());
        if(n<3 || n>512 || ids.size()!=rows.size() || size<0 || size>220)return;
        auto valid=[](int id){return id>2 && id<vocab-1;};
        if(!std::all_of(ids.begin(),ids.end(),valid))return;
        const int* terms[21];
        int count=0;
        if(builtin && builtin[0]>=3 && builtin[0]<=10 &&
           std::all_of(builtin+1,builtin+1+builtin[0],valid))terms[count++]=builtin;
        for(int p=0;packed && p<size;) {
            int len=packed[p];
            if(len<3 || len>10 || p+len>=size || count>=21)return;
            if(std::all_of(packed+p+1,packed+p+1+len,valid))terms[count++]=packed+p;
            p+=len+1;
        }
        if(!count)return;
        // Mark collisions before applying anything. No chaining across
        // overlapping names, no winner selected by the order of the list.
        struct Span {int at; const int* term;};
        std::vector<Span> candidates;
        uint8_t hits[512]={};
        for(int i=0;i<n-2;i++)for(int k=0;k<count;k++) {
            const int* term=terms[k];
            const int len=term[0];
            if(i+len>n || !same(ids[i],term[1]))continue;
            int edits=0;
            float cost=0;
            bool ok=true;
            for(int j=0;j<len;j++) {
                const int token=term[j+1], raw=ids[i+j];
                if(token==raw)continue;
                if(!same(raw,token)){ok=false;break;}
                const float* row=rows[i+j];
                float gap=row[raw]-row[token];
                // At either boundary, only one side anchors the reading.
                // Require odds within about 10:1 there, even for longer terms.
                const bool edge=j==0 || j+1==len;
                if(!std::isfinite(gap) || gap<0 || gap>(edge?2.3f:5.5f)){ok=false;break;}
                cost+=gap;
                ++edits;
            }
            if(!ok || edits>2 || len-edits<2 || cost>7.f)continue;
            // An exact term also owns its span, vetoing a conflicting overlap.
            if(!edits) {
                for(int j=i;j<i+len;j++)++hits[j];
                continue;
            }
            bool conflict=false;
            for(int h=0;h<count;h++) {
                const int* other=terms[h];
                if(other[0]!=len || std::equal(term+1,term+1+len,other+1))continue;
                if(std::equal(term+1,term+1+len,other+1,[this](int a,int b){return same(a,b);}))
                    conflict=true;
            }
            // An explicit clarification such as “佳人的佳” wins over bias.
            for(int j=i;j<i+len;j++)if(ids[j]!=term[1+j-i])
                for(int t=i+len;t<std::min(n,i+len+10);t++)
                    if(ids[t-1]==possessive && ids[t]==ids[j])conflict=true;
            if(conflict)continue;
            candidates.push_back({i,term});
            for(int j=i;j<i+len;j++)++hits[j];
        }
        for(const auto& span:candidates) {
            int i=span.at,len=span.term[0];
            if(std::all_of(hits+i,hits+i+len,[](int h){return h==1;}))
                std::copy_n(span.term+1,len,ids.begin()+i);
        }
    }
};
}
