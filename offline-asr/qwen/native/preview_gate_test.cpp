// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#include "preview_gate.h"
#include <cassert>
#include <cmath>
#include <cstdio>
int main(){
    using namespace live;
    constexpr int step=320;
    for(int n=0;n<8*step;++n)assert(!previewReady(std::vector<float>(n)));
    std::vector<float> x(16000*5);
    for(size_t j=0;j<x.size();++j)x[j]=.004*std::sin(2*3.14159265*100*j/16000.);
    assert(!previewReady(x)); // steady hum
    for(size_t j=0;j<x.size();j+=8000)x[j]=.4f;
    assert(!previewReady(x)); // sparse ticks
    x.assign(x.size(),0);
    for(int j=0;j<step*2;++j)x[x.size()-j-1]=.01f;
    assert(!previewReady(x));
    for(int j=step*3;j<step*4;++j)x[x.size()-j-1]=.007f;
    const auto untouched=x;
    assert(previewReady(x) && x==untouched); // 3 active frames in 4
    x.resize(x.size()+16000*2,0);
    assert(!previewReady(x)); // stale sound
    puts("Preview noise gate OK");
}
