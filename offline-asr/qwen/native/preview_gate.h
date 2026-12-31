// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#pragma once
#include <algorithm>
#include <array>
#include <vector>

namespace live {
// A language prompt can turn a flat floor into provisional "嗯". Require
// modulation over several frames before showing the first hypothesis.
// No PCM is trimmed, and the final pass never depends on this heuristic.
inline bool previewReady(const std::vector<float>& samples) {
    constexpr int hop=320, limit=75;
    int n=std::min(limit,int(samples.size()/hop));
    if(n<5)return false;
    std::array<double,limit> powers{};
    for(int j=0;j<n;j++) {
        const float* p=samples.data()+samples.size()-(n-j)*hop;
        for(int i=0;i<hop;i++)powers[j]+=double(p[i])*p[i];
    }
    auto ordered=powers;
    std::nth_element(ordered.begin(),ordered.begin()+n/5,ordered.begin()+n);
    double floor=ordered[n/5];
    // Allow quiet voices above a low floor. A steady hum or isolated taps
    // should not start the language-biased preview.
    double gate=std::max(2.25*floor,hop*(24./32768)*(24./32768));
    unsigned active=0;
    for(int j=0;j<n;j++){
        active=((active<<1)|unsigned(powers[j]>gate))&15;
        if(__builtin_popcount(active)>=3)return true;
    }
    return false;
}
}
