// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#pragma once
#include <algorithm>
#include <array>
#include <vector>
namespace live {
// Decide once per fixed audio prefix. Propose 8 s only on a steady
// non-silent floor; never crop or rescale samples.
inline bool persistentFloor(const std::vector<float>& audio){
    constexpr int hop=320, blocks=400;
    if(audio.size()<size_t(hop*blocks))return false;
    std::array<double,blocks> energy{};
    for(int j=0;j<blocks;j++){
        auto p=audio.data()+j*hop;
        for(int k=0;k<hop;++k)energy[j]+=double(p[k])*p[k];
    }
    // 1st-5th percentile band under 3 dB and even its quiet side
    // clears the natural pause threshold.
    std::nth_element(energy.begin(),energy.begin()+19,energy.end());
    std::nth_element(energy.begin(),energy.begin()+4,energy.begin()+19);
    return energy[4]>hop*(90./32768)*(90./32768) && energy[19]<=2*energy[4];
}
}
