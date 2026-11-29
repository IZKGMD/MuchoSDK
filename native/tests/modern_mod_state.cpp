#include "modern_mods.h"
#include <cassert>
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <dlfcn.h>
#include <unistd.h>
int main(){
    char root[]="/tmp/mucho-mods-XXXXXX";assert(mkdtemp(root));
    std::string file=std::string(root)+"/demo.so";
    std::ofstream(file).put('x');
    std::ofstream(std::string(root)+"/invalid name.so").put('x');
    void* engine=dlopen(nullptr,RTLD_NOW);assert(engine);
    mucho::configure(root,"fixture",engine);
    auto m=mucho::mods();assert(m.size()==1&&!m[0].enabled);
    assert(!mucho::toggle("../demo.so"));
    assert(mucho::toggle("demo.so"));assert(mucho::mods()[0].enabled);
    mucho::load_enabled([](const char*){});assert(mucho::mods()[0].status=="ERROR");
    assert(mucho::toggle("demo.so"));assert(!mucho::mods()[0].enabled);
    unlink(file.c_str());unlink((std::string(root)+"/invalid name.so").c_str());rmdir(root);
}
