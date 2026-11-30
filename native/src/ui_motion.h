#pragma once
#include <algorithm>
#include <cmath>
namespace mucho { namespace motion {
enum class Phase {Idle,Enter,Exit,PageOut,PageIn};
struct Pose {float scale,x,y;};
constexpr double duration(Phase p){
    switch(p){
        case Phase::Enter:return .22;
        case Phase::Exit:return .16;
        case Phase::PageOut:return .09;
        case Phase::PageIn:return .15;
        default:return 0;
    }
}
inline Pose sample(Phase p,double elapsed,int direction){
    if(p==Phase::Idle)return {1,0,0};
    float t=static_cast<float>(std::clamp(elapsed/duration(p),0.0,1.0));
    float out=1-(1-t)*(1-t)*(1-t);
    float in=t*t;
    float d=direction<0?-1.f:direction>0?1.f:0.f;
    switch(p){
        case Phase::Enter:return {.94f+.06f*out,0,-10*(1-out)};
        case Phase::Exit:return {1-.06f*in,0,-10*in};
        case Phase::PageOut:return {1-.012f*in,-d*10*in,d==0?-5*in:0};
        case Phase::PageIn:return {.988f+.012f*out,d*10*(1-out),d==0?5*(1-out):0};
        default:return {1,0,0};
    }
}
}}
