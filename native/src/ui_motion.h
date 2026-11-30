#pragma once
#include <algorithm>
#include <cmath>
namespace mucho { namespace motion {
constexpr double total=.5;
constexpr double midpoint=total/2;
inline unsigned char opacity(double elapsed){
    double t=std::clamp(elapsed,0.,total);
    double level=t<=midpoint?t/midpoint:(total-t)/midpoint;
    return static_cast<unsigned char>(std::lround(std::clamp(level,0.,1.)*255));
}
}}
