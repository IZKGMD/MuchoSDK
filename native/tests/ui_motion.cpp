#include "ui_motion.h"
#include <cassert>
using namespace mucho::motion;
int main(){
    assert(opacity(-1)==0&&opacity(0)==0);
    assert(opacity(.125)==128&&opacity(midpoint)==255);
    assert(opacity(.375)==128&&opacity(total)==0&&opacity(1)==0);
    for(int i=0;i<250;++i){
        assert(opacity(i/1000.)<=opacity((i+1)/1000.));
        assert(opacity(.25+i/1000.)>=opacity(.25+(i+1)/1000.));
    }
}
