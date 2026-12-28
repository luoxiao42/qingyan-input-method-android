// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Offline counter for mine_spoken.py. Its only inputs are pinned, prepared training splits.
#include <cstdint>
#include <stdexcept>
// Exact 2..5 gram scan. Packed key = 11-bit shard + 4 high bits + 4*15 bits.
#include <algorithm>
#include <array>
#include <cassert>
#include <cmath>
#include <fstream>
#include <iostream>
#include <thread>
#include <unordered_map>
#include <vector>
#include <string>
#include <atomic>
using namespace std;
using U=uint64_t;
using C=uint16_t;
constexpr unsigned S=2048, MASK=32767, FLOOR=40;
vector<C> stream;
unsigned sourceStart[3];
unsigned uni[32768]={};
U total;
struct Info{
 unsigned count=0,df=0,last=0,alone=0,edge=0,split=0,by[3]={};
 unsigned offset=0,seen=0;
};
using Group=array<unordered_map<U,Info>,S>;
Group groups;
void read(int src,const string& file){
 sourceStart[src]=stream.size();
 ifstream in(file);if(!in)throw runtime_error(file);
 string line;
 while(getline(in,line)){
  unsigned first=stream.size();bool space=false,bad=false;
  auto close=[&](){
   // A whole standalone reply may contain surrounding punctuation only.
   if(stream.size()>first && !stream.back())stream.pop_back();
   if(stream.size()>first){
    if(!bad && stream.size()-first<=5 && find(stream.begin()+first,stream.end(),0)==stream.end())
        stream[first]|=0x8000;
    else stream[first]&=MASK;
   }
   stream.push_back(1);first=stream.size();space=bad=false;
  };
  for(unsigned j=0;j<line.size();){
   unsigned ch=(unsigned char)line[j++];
   if(ch>=128){
    int len=ch<224?1:ch<240?2:3;ch &= 127>>(len+1);
    if (j+len>line.size()) throw runtime_error("Incomplete UTF-8");
    while(len--)ch=(ch<<6)|((unsigned char)line[j++]&63);
   }
   if(ch==9){close();continue;}
   if(ch==32||ch==0x3000||ch==160){space=true;continue;}
   if(ch>=0x3400&&ch<=0x9fff && !(ch>=0x4dc0&&ch<0x4e00)){
    C c=ch-0x3400+8;
    stream.push_back(c|((space&&stream.size()>first&&stream.back())?0x8000:0));++uni[c];++total;
   }else{
    if(!((ch<128&&ispunct(ch))||(ch>=0x2000&&ch<=0x206f)||(ch>=0x3000&&ch<=0x303f)||
         ch==0xff01||ch==0xff0c||ch==0xff1f||ch==0xff1a||ch==0xff1b||ch==0xff5e)) bad=true;
    if(stream.size()>first&&stream.back())stream.push_back(0);
   }
   space=false;
  }
  close();stream.back()=2;
 }
 if (in.bad()) throw runtime_error("Read failed");
}
inline U build(C* s,int n){
 U k=0;
 for(int i=1;i<n;++i) k=(k<<15)|(s[i]&MASK);
 return ((U(s[0]&MASK)>>11)<<60)|k;
}
unsigned countOf(C* s,int n){
 if(n==1)return uni[*s&MASK];
 return groups[*s&(S-1)].at(build(s,n)).count;
}
struct Moments{double h;unsigned max,edge;};
Moments entropy(unsigned* data,unsigned n,unsigned shift){
 static unsigned inc[32768]={};
 static C touched[32768];
 unsigned m=0;
 for(unsigned j=0;j<n;j++){
  C k=(data[j]>>shift)&MASK;if(!inc[k]++)touched[m++]=k;
 }
 double h=0;unsigned mx=0,edge=0;
 for(unsigned i=0;i<m;i++){
  auto k=touched[i];unsigned c=inc[k];inc[k]=0;
  double p=double(c)/n;h-=p*log2(p);if(k)mx=max(mx,c);else edge=c;
 }
 return {h,mx,edge};
}
int main(){
 stream.reserve(300000000);
 read(0,"work/lccc.turns");read(1,"work/cross.turns");read(2,"work/kd.turns");
 cout<<"characters "<<total<<" symbols "<<stream.size()<<endl;
 C* data=stream.data();
 ofstream tally("work/scan.tsv");
 ofstream o("work/stats.tsv");o.precision(10);
 o.exceptions(ios::badbit | ios::failbit);
 tally.exceptions(ios::badbit | ios::failbit);
 o<<"word\ttotal\tdf\tstandalone\tedge\tleftH\trightH\tpmi\tsuper\tbos\teos\tsplit\tlccc\tcross\tkd\n";
 for(int n=2;n<=5;n++){

  // Each bucket stores one exact integer per occurrence. No hashed counts.
  array<vector<U>,S> shard;
  for(unsigned i=0;i<S;i++){
   U cap=0;for(unsigned c=i;c<32768;c+=S)cap+=uni[c];shard[i].reserve(cap);
  }
  int size=0;
  for(size_t i=0;i<stream.size();++i){
   if((data[i]&MASK)<8){size=0;continue;}
   if(++size<n)continue;
   C* p=data+i+1-n;shard[*p&(S-1)].push_back(build(p,n));
  }
  atomic<unsigned> next{0};
  atomic<U> unique{0},occ{0},kept{0};
  auto worker=[&]{
   for(unsigned j=next++;j<S;j=next++){
    auto& a=shard[j];sort(a.begin(),a.end());occ+=a.size();
    unsigned u=0,k=0;
    for(unsigned i=0,e;i<a.size();i=e){
     for(e=i+1;e<a.size()&&a[i]==a[e];++e){}
     ++u;if(e-i>=FLOOR){groups[j][a[i]].count=e-i;++k;}
    }
    unique+=u;kept+=k;
    vector<U>().swap(a);
   }
  };
  thread t(worker),b(worker),c(worker);worker();t.join();b.join();c.join();
  cout<<n<<" occ "<<occ<<" unique "<<unique<<" kept "<<kept<<endl;
  tally<<n<<'\t'<<occ<<'\t'<<unique<<'\t'<<kept<<endl;

 // All n-grams of this length are already counted. Only one length's
 // adjacent pairs need to be resident. Observation order preserves DF.
 unsigned size2=0;
 auto length=[](U key){
  int n=1;for(U x=key&((U(1)<<60)-1);x;x>>=15)n++;
  return n;
 };
 for(auto &g:groups)for(auto& [k,r]:g)if(length(k)==n){r.offset=size2;size2+=r.count;}
 vector<unsigned> pair(size2);
 unsigned dlg=1,src=0;
 for(unsigned i=0;i<stream.size();){
  while(src<2&&i>=sourceStart[src+1])++src;
  if(data[i]==2)++dlg;
  if((data[i]&MASK)<8){++i;continue;}
  unsigned end=i;while(end<stream.size()&&(data[end]&MASK)>=8)++end;
  for(unsigned p=i;p+n<=end;++p){
   auto& b=groups[data[p]&(S-1)];
   auto it=b.find(build(&data[p],n));if(it==b.end())continue;
   Info&r=it->second;++r.by[src];if(r.last!=dlg){++r.df;r.last=dlg;}
   if(!src)for(int j=1;j<n;j++)if(data[p+j]>>15){++r.split;break;}
   r.edge+=(p==i||p+n==end);r.alone+=(p==i&&p+n==end&&(data[i]>>15));
   unsigned left=p==i?0:data[p-1]&MASK,right=p+n==end?0:data[p+n]&MASK;
   pair[r.offset+r.seen++]=(right<<15)|left;
  }
  i=end;
 }
 for(unsigned j=0;j<S;j++){
  vector<U> keys;for(auto& entry:groups[j])if(length(entry.first)==n)keys.push_back(entry.first);
  sort(keys.begin(),keys.end());
  for(U key:keys){
   Info& r=groups[j].at(key);
   assert(r.count==r.by[0]+r.by[1]+r.by[2]);
   C z[5]={C((key>>60)*S+j)};int n=1;
   for(int i=45;i>=0;i-=15)if(auto x=(key>>i)&MASK)z[n++]=x;
   double pmi=1e9;
   for(int i=1;i<n;i++)pmi=min(pmi,log2(double(total)*r.count/countOf(z,i)/countOf(z+i,n-i)));
   assert(r.seen==r.count);auto a=entropy(pair.data()+r.offset,r.count,0),b=entropy(pair.data()+r.offset,r.count,15);
   for(int i=0;i<n;i++){
    unsigned c=z[i]+0x3400-8;
    o<<char(224|(c>>12))<<char(128|((c>>6)&63))<<char(128|(c&63));
   }
   o<<'\t'<<r.count<<'\t'<<r.df<<'\t'<<r.alone<<'\t'<<r.edge<<'\t'<<a.h<<'\t'<<b.h<<'\t'<<pmi<<'\t'<<max(a.max,b.max)<<'\t'<<a.edge<<'\t'<<b.edge<<'\t'<<r.split;
   for(auto v:r.by)o<<'\t'<<v;
   o<<'\n';
  }
 }
}
 o.close();
 tally.close();
}
