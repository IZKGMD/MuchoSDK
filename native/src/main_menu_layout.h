#pragma once
#include <vector>
#include <algorithm>
#include <cmath>
namespace mucho {
struct RowItem{float x,y,width;};
inline bool isStockRowCandidate(float x,float y,float width,float w,float h){
    return std::isfinite(x)&&std::isfinite(y)&&std::isfinite(width)&&w>0&&h>0&&
        x>w*0.24f&&x<w*0.76f&&y>h*0.07f&&y<h*0.23f&&
        width>h*0.09f&&width<h*0.21f;
}
inline RowItem fallbackMainButton(float w,float h){
    float width=std::min(h*0.147f,w*0.095f);
    float x=std::min(w*0.76f,w*0.5f+h*0.44f);
    return {x,h*0.14f,width};
}
struct RowPlan{
    bool valid=false;
    std::vector<float> oldX;
    float newX=0,y=0,maxButtonWidth=0;
};
// Preserve the original row's center and vertical alignment, and use its
// observed spacing. Refuse unfamiliar rows instead of moving unrelated nodes.
inline RowPlan planMainRow(const std::vector<RowItem>& items,float viewport,float menuScale){
    RowPlan p;
    if((items.size()!=3&&items.size()!=4)||!std::isfinite(viewport)||viewport<100||
       !std::isfinite(menuScale)||menuScale<0.1f||menuScale>3.f)return p;
    std::vector<float> xs;
    float maxWidth=0;
    for(auto i:items){
        if(!std::isfinite(i.x)||!std::isfinite(i.y)||!std::isfinite(i.width)||
           i.width<5||i.width>150||std::abs(i.y-items.front().y)>2)return p;
        xs.push_back(i.x);maxWidth=std::max(maxWidth,i.width);
    }
    std::sort(xs.begin(),xs.end());
    float step=(xs.back()-xs.front())/(xs.size()-1);
    if(step<10||step>160||step<maxWidth*0.75f)return p;
    for(size_t i=1;i<xs.size();++i)if(std::abs((xs[i]-xs[i-1])-step)>step*0.15f)return p;
    if((step*items.size()+maxWidth)*menuScale>viewport*0.66f)return p;
    for(auto i:items)p.oldX.push_back(i.x-step/2);
    p.newX=xs.back()+step/2;p.y=items.front().y;
    p.maxButtonWidth=std::min(maxWidth,step*0.95f);p.valid=true;return p;
}
}
