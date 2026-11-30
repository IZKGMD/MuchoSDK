#include "ui_motion.h"
#include <cassert>
#include <cmath>
using namespace mucho::motion;
bool near(float a,float b){return std::abs(a-b)<0.0001f;}
int main(){
    auto start=sample(Phase::Enter,0,0),end=sample(Phase::Enter,duration(Phase::Enter),0);
    assert(near(start.scale,.94f)&&near(start.y,-10));
    assert(near(end.scale,1)&&near(end.x,0)&&near(end.y,0));
    auto mid=sample(Phase::Enter,.11,0);assert(mid.scale>start.scale&&mid.scale<1);
    auto exit=sample(Phase::Exit,1,0);assert(near(exit.scale,.94f)&&near(exit.y,-10));
    for(int d=-1;d<=1;++d){
        auto a=sample(Phase::PageOut,0,d),b=sample(Phase::PageOut,1,d);
        auto c=sample(Phase::PageIn,0,d),e=sample(Phase::PageIn,1,d);
        assert(near(a.scale,1)&&near(a.x,0)&&near(a.y,0));
        assert(near(b.scale,c.scale)&&near(b.x,-c.x)&&near(b.y,-c.y));
        assert(near(e.scale,1)&&near(e.x,0)&&near(e.y,0));
        assert(near(sample(Phase::PageIn,-1,d).scale,c.scale));
        for(int i=0;i<=100;i++){
            auto q=sample(Phase::PageIn,duration(Phase::PageIn)*i/100,d);
            assert(std::isfinite(q.x)&&std::isfinite(q.y)&&q.scale>=.987f&&q.scale<=1.001f);
        }
    }
    assert(near(sample(Phase::Idle,10,1).scale,1));
}
