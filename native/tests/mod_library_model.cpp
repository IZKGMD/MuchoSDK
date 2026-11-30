#include "mod_library_model.h"
#include <cassert>
using namespace mucho;
using namespace mucho::library;
int main(){
    std::vector<Mod> v={{"Zeta.so",false,"OFF"},{"Alpha.so",true,"ACTIVE"},{"alpha-debug.so",false,"ERROR"},{"Beta.so",true,"NEXT"}};
    v[0].title="Zeta Test";v[0].author="MuchoSDK";
    assert(select(v,Filter::All,"MuchoSDK",false).size()==1);
    assert(select(v,Filter::All," ALPHA ",false).size()==2);
    assert(select(v,Filter::Enabled,"alpha",false).size()==1);
    assert(select(v,Filter::Issues,"alpha",false).size()==1);
    assert(select(v,Filter::Issues,"zeta",false).empty());
    assert(select(v,Filter::All,"",false).front().name=="alpha-debug.so");
    assert(select(v,Filter::All,"",true).front().name=="Zeta.so");
    assert(cleanQuery("  test\n ")=="test");
    assert(cleanQuery(std::string(100,'a')).size()==48);
    assert(clampPage(9,6,5)==1);
    assert(clampPage(1,0,5)==0);
    assert(clampPage(1,3,0)==0);
}
