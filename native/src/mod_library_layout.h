#pragma once
#include <cstddef>
namespace mucho { namespace library_layout {
constexpr std::size_t pageSize=5;
constexpr float frameX=48,frameY=19,frameW=384,frameH=225;
constexpr float innerX=58,innerY=43,innerW=364,innerH=175;
constexpr float tabY=232,toolbarY=190,toolbarH=26;
constexpr float rowH=27,rowStep=29,firstRow=161;
constexpr float footerY=21,footerH=21;
constexpr float rowY(std::size_t i){return firstRow-rowStep*static_cast<float>(i);}
static_assert(rowY(pageSize-1)>=innerY,"Last row fits");
static_assert(rowY(0)+rowH<=toolbarY,"No toolbar overlap");
static_assert(footerY+footerH<=innerY,"No footer overlap");
static_assert(innerX>=frameX&&innerX+innerW<=frameX+frameW,"List fits frame");
static_assert(tabY+14<258,"Title and tabs separate");
}}
