// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#pragma once
#include "syllables.h"

namespace ink {
struct Word;
class Dictionary;
Dictionary& builtin();
enum class Layout { Letters, Digits };
constexpr unsigned kFuzzyZh = 1u; // z<->zh, c<->ch, s<->sh
constexpr unsigned kFuzzyNg = 2u; // an<->ang, en<->eng, in<->ing
constexpr unsigned kFuzzyNl = 4u; // n<->l
constexpr unsigned kFuzzyFh = 8u; // f<->h
constexpr int kChoices = 16;
struct Candidate {
    char text[3*kLimit+1];
    char spelling[2*kLimit+1];
    int consumed;
    int score;
};
struct Results {
    int count;
    Candidate items[kChoices];
    bool anchored=false;
    bool common=false;
    unsigned whole=0; // one bit per entry produced from a single dictionary record
};

// A scoring state summarizes all history relevant to the next transition.
// States are independent of candidate ranks. Host context arrives only as a packed seed.
using History = uint64_t;
struct LanguageModel {
    void* data;
    History (*advance)(void*,History,const Word&);
    int (*score)(void*,History,const Word&);
    int (*ending)(void*,History,const Word&)=nullptr;
    const LanguageModel* keypad=nullptr;
    // Negative means an arbitrary model with no proven upper bound.
    int maxGain=-1;
    int (*initial)(void*,const Word&)=nullptr;
    // Optional upper bound on score() for any one-character continuation.
    int (*singleBound)(void*,History)=nullptr;
};

class Decoder {
public:
    explicit Decoder(Layout l=Layout::Letters, const LanguageModel* m=nullptr,
                     const Dictionary& source=builtin()): words(source),primary(m),model(m) { clear(l); }
    void attach(const LanguageModel* m, bool wideBeam=true) { primary=m; wide=wideBeam; clear(layout); }
    const Dictionary& words;
    void clear(Layout l);
    bool push(char key);
    bool pop();
    bool sync(Layout l,const char* s,const char* reading="",History seed=0,unsigned fuzzy=0, bool exactOnly=false);
    int syllables(const char** dest, int capacity,bool segmentOnly=false) const;
    // A proposed replacement is not an explicitly typed standalone word.
    void suggest(Results& output, bool standalone=true) const;
    // Offset counts dictionary hits, not screen slots. A negative next means end.
    int segments(Results& output,int offset,const char* sound=nullptr) const;
    const char* code() const { return keys; }
private:
    static constexpr int normalBeam=20, beam=36, histories=8, repairSlot=beam+histories, mixedBeam=32;
    static_assert(repairSlot<=64,"rank masks use one bit per source");
    struct Path {
        int score;
        unsigned word;
        int16_t prev;
        int8_t rank;
        uint8_t flags=0; // bit 0: mixed, bit 1: predMixed
        History context=0;
        uint64_t fingerprint=0;
        bool isMixed() const { return (flags&1)!=0; }
        bool isPredMixed() const { return (flags&2)!=0; }
        void setMixed(bool pred) { flags=static_cast<uint8_t>(1|(pred?2:0)); }
    };
    static_assert(sizeof(Path)==32,"Path stays compact across all frames");
    struct Frame {
        unsigned suffix[48];
        unsigned node(int span) const { return span>0 && span<=48 ? suffix[span-1] : 0; }
        int count, limit=normalBeam;
        Path paths[repairSlot+1];
        History states[histories];
        int active;
        mutable int lowest=-1;
        int floor() const;
        bool carried;
        int mixedCount=0;
        Path mixed[mixedBeam];
        void insert(Path p);
        void insertMixed(Path p);
        void retain(History state,Path p);
    };
    struct Sources {
        int end;
        int rank[repairSlot],same[repairSlot];
        uint64_t penalized=0,joins=0;
        int limits[repairSlot];
        bool capped=false;
        Sources(const Frame& prefix,bool contextual);
    };
    SyllableGraph graph;
    Frame frames[kLimit+1];
    // One beam per decoder, invalidated by every edit or reset.
    Path fallback[normalBeam];
    int fallbackCount=-1;
    const LanguageModel* primary;
    const LanguageModel* model;
    unsigned fuzzyMask=0;
    bool wide=true;
    // A repair proposal already has a complete reading. Never allow a
    // second speculative edit or a completion to change its score.
    bool exactOnly=false;
    Layout layout;
    int length,locked;
    char lock[kLimit+1];
    bool ends[kLimit];
    bool matches(int start,const Word& w) const;
    char keys[kLimit+1];
    void emit(Path p, Results& out) const;
    void repairs(Frame& out) const;
    void abbreviate(Frame& out) const;
    void extend(Frame& dst,int start,unsigned id,const Word& word,const Sources& src);
    void fuzzyExpand(Frame& frame);
    void mix(Frame& frame);
};
}
