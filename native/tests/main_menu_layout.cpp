#include "main_menu_layout.h"
#include <cassert>
#include <cmath>
int main(){
    auto row=mucho::planMainRow({{-60,0,36},{-20,0,36},{20,0,36},{60,0,36}},480,1);
    assert(row.valid&&row.oldX[0]==-80&&row.oldX[3]==40&&row.newX==80);
    assert(row.y==0&&row.maxButtonWidth==36);
    auto reordered=mucho::planMainRow({{20,0,36},{-20,0,36},{60,0,36},{-60,0,36}},480,1);
    assert(reordered.valid&&reordered.oldX[0]==0&&reordered.newX==80);
    assert(!mucho::planMainRow({{0,0,36},{40,20,36},{80,0,36}},480,1).valid);
    assert(!mucho::planMainRow({{0,0,36},{40,0,36},{100,0,36}},480,1).valid);
    assert(!mucho::planMainRow({{-60,0,36},{-20,0,36},{20,0,36},{60,0,36}},200,1).valid);
}
