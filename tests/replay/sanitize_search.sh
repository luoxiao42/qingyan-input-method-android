#!/bin/bash
# SPDX-License-Identifier: LicenseRef-MITNC-1.0
set -eu
cd "$(dirname "$0")/../.."
jdk=${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}
c++ -std=c++17 -O1 -g -fno-omit-frame-pointer -fsanitize=address,undefined \
    -Iengine -Ibuild -I"$jdk/include" -I"$jdk/include/darwin" -I"$jdk/include/linux" \
    engine/decoder.cpp engine/lexicon.cpp tests/replay/spell_search_test.cpp -o build/spell_search_test
UBSAN_OPTIONS=halt_on_error=1 build/spell_search_test build/daily/qingyan-large-v25.qyd
