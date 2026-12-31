// SPDX-License-Identifier: LicenseRef-MITNC-1.0
#pragma once
#include "acoustic.h"
#include "noise_floor.h"
#include "backend.h"
#include "qwen3-asr/recognizer.h"
#include <chrono>
#include <utility>
#include <string>
#include <algorithm>
#include <stdexcept>
#include <cstring>
namespace live {
using namespace qwen3_asr;
using namespace std;
inline double clockMs(){return chrono::duration<double,milli>(chrono::steady_clock::now().time_since_epoch()).count();}
struct Result {
    string text, evidence;
    vector<int32_t> ids;
    double enc=0,pre=0,dec=0;
    int reused=0,kv=0,kept=0,conv=0;
    bool cut=false;
};
class Inference {
    Recognizer model;
    Qwen3Decoder stack;
    ggml_tensor* vocab;
    vector<int32_t> eos, draft, zh;
    struct Window {vector<float> features,projected;};
    vector<Window> windows, chunks, whole;
    Frontend::FrameCache head, tail;
    vector<float> encodeWindow(const vector<float>& f,size_t firstChunk,Result& r,const function<bool()>& stop) {
        auto& enc=model.encoder();
        size_t samples=enc.chunk_frames()*model.frontend().mels();
        vector<float> state;
        for(size_t start=0;start<f.size();start+=samples){
            auto n=min(samples,f.size()-start);
            size_t k=firstChunk+start/samples;
            if(k>=chunks.size())chunks.resize(k+1);
            auto& cached=chunks[k];
            if(cached.features.size()==n&&!memcmp(cached.features.data(),f.data()+start,n*sizeof(float))){
                r.conv+=int(n/model.frontend().mels());
            }else{
                vector<float> features(f.begin()+start,f.begin()+start+n);
                auto proj=enc.live_convolve(features);
                cached={std::move(features),std::move(proj)};
            }
            if(stop())return {};
            state.insert(state.end(),cached.projected.begin(),cached.projected.end());
        }
        return enc.live_attend(std::move(state),stop);
    }
    vector<float> previous;
    bool started=false;
    Result reference(const vector<float>& input,const function<bool()>& stop){
        Result r;
        vector<PartReport> parts;
        auto res=model.recognize(input,{},[&](double){return !stop();},&parts);
        if(res.limited)throw runtime_error("reference token limit");
        r.cut=stop();
        if(!r.cut) {
            r.text=res.text;
            for(auto& p:parts){
                r.ids.insert(r.ids.end(),p.ids.begin(),p.ids.end());
                r.enc+=1000*(p.frontend+p.encoder);r.pre+=1000*p.prefill;r.dec+=1000*p.decode;
            }
        }
        return r;
    }
    // Only an exactly unchanged embedding prefix may keep its K/V positions.
    bool prime(vector<float> rows,Result& result,const function<bool()>& stop){
        int64_t h=stack.shape().hidden,n=rows.size()/h;
        if(!started){stack.start(stack.max_positions(),n);started=true;}
        if(n+model.decoder().max_new_tokens()>stack.max_positions())throw runtime_error("too long");
        int64_t common=0,limit=min({n-1,stack.n_past(),int64_t(previous.size()/h)});
        while(common<limit&&!memcmp(rows.data()+common*h,previous.data()+common*h,h*sizeof(float)))++common;
        result.kv=int(common);
        stack.rewind(common);
        previous=std::move(rows);
        for(int64_t from=common;from<n;){
            int64_t count=min<int64_t>(n-from,large()?64:48);
            stack.run(count,[&](Graph& g,int64_t offset,int64_t len){
                auto first=previous.begin()+h*(from+offset);
                return g.input(vector<float>(first,first+h*len),h,len);
            },from+count==n?vocab:nullptr);
            from+=count;
            if(stop())return false;
        }
        return true;
    }
    // Only a completed Latin token needs alternatives. Keep token boundaries
    // but never export a Chinese token or a logits tensor from the decoder.
    string latin(int id) {
        string token=model.tokenizer().decode(vector<int32_t>{id});
        if(token.size()>25 || token.find_first_not_of(
            " abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ")!=string::npos)return "#";
        return token;
    }
    void note(Result& r,int id,const float* scores) {
        if(r.evidence.size()>32000)return;
        auto token=latin(id);
        r.evidence+=token;
        if(token!="#" && !token.empty() && token!=" "){
            int second=-1,third=-1;
            for(int i=0;i<vocab->ne[1];++i){
                if(i==id || !(scores[i]>=scores[id]-3.51f))continue;
                if(second<0 || scores[i]>scores[second]){third=second;second=i;}
                else if(third<0 || scores[i]>scores[third])third=i;
            }
            for(int k:{second,third})if(k>=0){
                auto other=latin(k);
                if(other!="#" && !other.empty())
                    r.evidence+=","+other+":"+to_string(lround((scores[id]-scores[k])*100));
            }
        }
        r.evidence+=';';
    }
    // Verify a previous hypothesis. Never append unverified tokens to the output.
    bool generate(Result& result,bool final,int width,const function<bool()>& stop){
        auto& ids=result.ids;
        size_t cursor=0;
        const bool collect=final && stack.readback()==Qwen3Readback::Logits;
        auto pick=[&](){
            if(stack.readback()==Qwen3Readback::Pick)return stack.pick();
            const auto& scores=stack.logits();
            auto id=int32_t(max_element(scores.begin(),scores.end())-scores.begin());
            if(collect)note(result,id,scores.data());
            return id;
        };
        int32_t id=pick();
        vector<float> scores;
        auto old=std::move(draft);
        const size_t maxLen=size_t(model.decoder().max_new_tokens());
        while(ids.size()<maxLen){
            if(stop()){if(ids.size()>old.size()/2)draft=ids;else draft=std::move(old);return false;}
            ids.push_back(id);
            if(find(eos.begin(),eos.end(),id)!=eos.end()){
                draft=ids;
                draft.pop_back();
                return true;
            }
            if(cursor<old.size()&&old[cursor]==id)++cursor;
            else {
                cursor=old.size();
                if(ids.size()>=2)for(size_t j=1;j<old.size();j++){
                    if(old[j]==id&&old[j-1]==ids[ids.size()-2]){cursor=j+1;break;}
                }
            }
            size_t ahead=min({size_t(width),old.size()-cursor,maxLen-ids.size()});
            if(ahead<2){
                stack.step(id,vocab,vocab);
                id=pick();continue;
            }
            vector<int32_t> block{id};
            block.insert(block.end(),old.begin()+cursor,old.begin()+cursor+ahead);
            auto past=stack.n_past();
            auto picks=stack.verify(block,vocab,vocab,collect?&scores:nullptr);
            size_t ok=0;
            while(ok<ahead&&picks[ok]==block[ok+1])++ok;
            if(collect)for(size_t j=0;j<=ok;++j)note(result,picks[j],scores.data()+j*vocab->ne[1]);
            stack.rewind(past+1+ok);
            ids.insert(ids.end(),block.begin()+1,block.begin()+1+ok);
            cursor+=ok;
            result.kept+=int(ok);
            id=picks[ok];
        }
        throw runtime_error("decoder token limit");
    }
public:
    Inference(ggml_backend_t b,const string& path,bool suggestions=false):model(path,b),
        stack(model.model(),b,"dec",read_qwen3_shape(model.model(),"qwen3-asr.decoder"),
              model.model().u32("qwen3-asr.decoder.max_position_embeddings"),kCacheType,suggestions?Qwen3Readback::Logits:Qwen3Readback::Pick),
        vocab(model.model().tensor("dec.token_embd")),eos(model.model().i32_array("qwen3-asr.generation.eos_ids")){
        if(!large())return;
        auto langs=model.model().str_array("general.languages");
        auto it=find(langs.begin(),langs.end(),"zh");
        if(it==langs.end())return;
        auto plain=model.prompt().ids("",nullopt,1).ids;
        auto local=model.prompt().ids("",size_t(it-langs.begin()),1).ids;
        if(local.size()>plain.size() && equal(plain.begin(),plain.end(),local.begin()))
            zh.assign(local.begin()+plain.size(),local.end());
    }
    // The full mel computation still runs on final audio and must compare
    // byte for byte. No rolling intensity approximation or reused logits.
    bool continuation=false;
    int splitAt(const vector<float>& pcm)const{
        return large() && continuation?0:acousticBreak(pcm,large());
    }
    bool large()const{return vocab->ne[0]==2048;}
    void prepare(const vector<float>& input,const function<bool()>& stop,bool original=false){
        auto& enc=model.encoder();
        auto& fe=model.frontend();
        int at=original?0:splitAt(input);
        if(large())head.window_frames=tail.window_frames=400;
        if(at && int(input.size())<at+16320)return;
        auto features=at?fe.live_features(vector<float>(input.begin()+at,input.end()),tail):fe.live_features(input,head);
        size_t skip=at?(fe.frames(at)+enc.chunk_frames()-1)/enc.chunk_frames():0;
        size_t m=fe.mels(), stride=m*enc.chunk_frames();
        // The split suffix has its own block origin. Preserve it while
        // preparing the original eight-second window in otherwise idle time.
        auto& bank=original?whole:chunks;
        for(size_t pos=0;pos+stride+2*m<=features.size()&&!stop();pos+=stride){
            size_t k=skip+pos/stride;
            if(k>=bank.size())bank.resize(k+1);
            auto& c=bank[k];
            if(original && k<chunks.size()){
                const auto& old=chunks[k];
                if(old.features.size()==stride&&!memcmp(old.features.data(),features.data()+pos,stride*sizeof(float)))continue;
            }
            if(c.features.size()==stride&&!memcmp(c.features.data(),features.data()+pos,stride*sizeof(float))) continue;
            vector<float> f(features.begin()+pos,features.begin()+pos+stride);
            auto v=enc.live_convolve(f);
            c={std::move(f),std::move(v)};
        }
    }
    void reset(){continuation=false;head={};tail={};windows.clear();chunks.clear();whole.clear();draft.clear();previous.clear();started=false;}
    Result pass(const vector<float>& input,int mode,bool final,const function<bool()>& stop){
        if(mode<=1)return reference(input,stop);
        Result result;
        double when=clockMs();
        const auto& fe=model.frontend();
        const int m=fe.mels();
        auto& enc=model.encoder();
        const int at=splitAt(input);
        const bool wide=large() && !at && fe.frames(input.size())>820 && persistentFloor(input);
        if(large())head.window_frames=tail.window_frames=wide?800:400;
        auto planFor=[&](int64_t frames){
            if(!large())return enc.windows(frames);
            vector<EncoderWindow> out;
            const int64_t width=wide?800:400;
            for(int64_t first=0;first<frames;first+=width){
                int64_t end=min(frames,first+width);
                out.push_back({first,end-first,enc.tokens(first),enc.tokens(end)-enc.tokens(first)});
            }
            return out;
        };
        if(!at && !whole.empty()){
            if(chunks.size()<whole.size())chunks.resize(whole.size());
            for(size_t k=0;k<whole.size();++k)if(!whole[k].features.empty())chunks[k]=std::move(whole[k]);
            whole.clear();
        }
        auto mel=at?fe.live_features(vector<float>(input.begin(),input.begin()+at),head):fe.live_features(input,head);
        const int frames=int(mel.size()/m);
        auto plan=planFor(frames);
        // The partial convolution at a pause has its own round-up. Count
        // projected audio tokens independently, including partial seconds.
        int tokens=enc.tokens(frames);
        if(at){
            auto more=fe.live_features(vector<float>(input.begin()+at,input.end()),tail);
            auto next=planFor(more.size()/m);
            for(auto w:next){w.first_frame+=frames; plan.push_back(w);}
            tokens+=enc.tokens(more.size()/m);
            mel.insert(mel.end(),more.begin(),more.end());
        }
        windows.resize(plan.size());
        vector<float> joined;
        for(size_t j=0;j<plan.size();j++){
            const auto& w=plan[j];
            auto& entry=windows[j];
            auto begin=mel.begin()+m*w.first_frame;
            const size_t size=w.frames*m;
            if(entry.features.size()==size&&!memcmp(&*begin,entry.features.data(),size*sizeof(float))){
                result.reused+=w.frames;
            }else{
                vector<float> f(begin,begin+size);
                auto y=mode>=3?encodeWindow(f,(w.first_frame+enc.chunk_frames()-1)/enc.chunk_frames(),result,stop):enc.encode(f).value();
                if(y.empty()){result.cut=true;return result;}
                entry={std::move(f),std::move(y)};
            }
            if(stop()){result.cut=true;return result;}
            joined.insert(joined.end(),entry.projected.begin(),entry.projected.end());
        }
        result.enc=clockMs()-when;
        if(joined.size()!=size_t(tokens)*enc.output_dim())throw runtime_error("audio token count");
        auto p=model.prompt().ids("",nullopt,tokens);
        // The short preview can skip language detection. Always rewind to
        // the unforced prompt and verify all IDs, including language, on final.
        bool early=!final && !zh.empty() && input.size()<48000;
        vector<int32_t> saved;
        if(early){
            saved=draft;
            p.ids.insert(p.ids.end(),zh.begin(),zh.end());
            if(draft.size()>=zh.size() && equal(zh.begin(),zh.end(),draft.begin()))
                draft.erase(draft.begin(),draft.begin()+zh.size());
            else draft.clear();
        }else if(draft.empty())draft=zh;
        if(!prime(model.decoder().embeddings(p,joined),result,stop)){if(early)draft=std::move(saved);result.cut=true;return result;}
        result.pre=clockMs()-when-result.enc;
        if(!generate(result,final,mode>=4?(large()?7:11):7,stop)){
            if(early)draft=std::move(saved);
            result.cut=true;return result;
        }
        if(early){
            result.ids.insert(result.ids.begin(),zh.begin(),zh.end());
            draft.insert(draft.begin(),zh.begin(),zh.end());
        }
        result.dec=clockMs()-when-result.enc-result.pre;
        result.text=model.transcript().parse(model.tokenizer().decode(result.ids),nullopt).text;
        return result;
    }
};
}
