// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#include "../offline-asr/para_bias.h"
#include <cassert>
#include <limits>

int main() {
    using Ids=std::vector<int>;
    constexpr int n=qy::ParaBias::vocab;
    std::vector<uint16_t> py(n);
    py[4]=py[5]=py[6]=1;
    py[7]=py[8]=2;
    std::vector<float> scores(n,-50);
    scores[4]=scores[7]=0;
    scores[5]=-4;
    scores[6]=-2;
    scores[8]=-1;
    qy::ParaBias model{py.data(),12};
    auto run=[&](Ids ids,Ids terms,const int* name=nullptr) {
        std::vector<const float*> rows(ids.size(),scores.data());
        model.apply(ids,rows,terms.data(),int(terms.size()),name);
        return ids;
    };
    const Ids raw{3,4,7}, wanted{3,5,7}, name{3,3,5,7};
    assert(run(raw,name)==wanted);
    assert(run(raw,{},name.data())==wanted);
    assert(run(raw,{})==raw);
    assert(run(raw,{3,3,6,7,3,3,5,7})==raw);
    assert(run(raw,{3,3,5,7,3,3,4,7})==raw);
    assert(run(raw,{3,3,5,8})==raw); // only one anchor
    assert(run(raw,{3,3,7,7})==raw);
    assert(run(raw,{3,3,n,7})==raw);
    assert(run(raw,{3,3,5})==raw);
    assert(run(raw,{2,3,5})==raw);
    assert(run({3,4,7,9,12,4},name)==Ids({3,4,7,9,12,4}));
    assert(run({3,4,7,9,3,4,7},name)==Ids({3,5,7,9,3,5,7}));
    assert(run({3,4,7,9},{3,3,5,7,3,4,7,9})==Ids({3,4,7,9}));
    assert(run({3,4,7,9},{4,3,5,8,9})==Ids({3,5,8,9}));
    assert(run({3,7,4},{3,3,7,5})==Ids({3,7,4})); // no right anchor
    assert(run({3,7,4},{3,3,7,6})==Ids({3,7,6}));
    scores[5]=-10;
    assert(run(raw,name)==raw);
    scores[5]=std::numeric_limits<float>::quiet_NaN();
    assert(run(raw,name)==raw);
    assert(run({3,n,7},name)==Ids({3,n,7}));
}
