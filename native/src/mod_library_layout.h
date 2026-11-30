#pragma once
#include <cstddef>
namespace mucho { namespace library_layout {
constexpr std::size_t pageSize=5;
constexpr float frameX=48,frameY=14,frameW=384,frameH=232;
constexpr float inset=9;
constexpr float innerX=frameX+inset,innerW=frameW-2*inset;
constexpr float footerY=frameY+inset,footerH=18;
constexpr float innerY=footerY+footerH+4,innerH=141;
constexpr float toolbarY=190,toolbarH=25;
constexpr float tabStripY=218,tabStripH=19; // exact inner bounds
constexpr float tabGap=3,tabW=(innerW-2*3-3*tabGap)/4,tabH=17,tabY=tabStripY+tabStripH/2;
constexpr float tabX(std::size_t i){return innerX+3+tabW/2+i*(tabW+tabGap);}
constexpr float toolW=28,toolH=19,toolGap=4,toolY=toolbarY+toolbarH/2;
constexpr float toolX(std::size_t i){return innerX+innerW-4-toolW/2-(2-i)*(toolW+toolGap);}
constexpr float searchW=innerW-8-3*toolW-3*toolGap;
constexpr float searchX=innerX+4+searchW/2;
constexpr float rowH=25,rowStep=27,firstRow=157;
constexpr float rowY(std::size_t i){return firstRow-rowStep*static_cast<float>(i);}
constexpr float sideLeft=24,sideRight=480-sideLeft,sideSize=25;
constexpr float sideY(std::size_t i){return footerY+footerH/2+37*i;}
static_assert(rowY(pageSize-1)>=innerY,"Last row fits");
static_assert(rowY(0)+rowH<=innerY+innerH,"First row fits");
static_assert(innerY+innerH<toolbarY,"Content and toolbar gap");
static_assert(footerY+footerH<innerY,"Footer gap");
static_assert(toolbarY+toolbarH<tabStripY,"Toolbar and tabs gap");
static_assert(tabStripY+tabStripH<=frameY+frameH-inset,"Tabs inset");
static_assert(tabX(0)-tabW/2>=innerX,"First tab fits");
static_assert(tabX(3)+tabW/2<=innerX+innerW,"Last tab fits");
static_assert(searchX+searchW/2<toolX(0)-toolW/2,"Search separated from tools");
static_assert(toolX(2)+toolW/2<innerX+innerW,"Last tool inset");
static_assert(sideLeft+sideSize/2<frameX,"Side tools separate");
static_assert(sideRight-sideSize/2>frameX+frameW,"Refresh separate");
}}
