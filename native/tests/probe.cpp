#include "mucho/cocos.h"
#include <dlfcn.h>
#include <cstdio>
#define CHECK(x) do { if (!(x)) { std::fprintf(stderr, "Failed: %s\n", #x); return 1; } } while(0)
int main(int argc, char** argv) {
    CHECK(argc==2);
    CHECK(mucho_cocos_probe(nullptr)==-1);
    mucho_cocos_report r{};
    CHECK(mucho_cocos_probe(&r)==0);
    CHECK(r.abi==1 && !r.library_loaded && !r.found_mask);
    CHECK(mucho_cocos_symbol_name(MUCHO_SYMBOL_COUNT)==nullptr);
    void* fixture=dlopen(argv[1],RTLD_NOW|RTLD_LOCAL);
    CHECK(fixture);
    CHECK(mucho_cocos_probe(&r)==0);
    CHECK(r.library_loaded);
    CHECK(r.found_mask==((1u<<MUCHO_DIRECTOR)|(1u<<MUCHO_NODE_CREATE)|(1u<<MUCHO_NODE_ADD_CHILD)|(1u<<MUCHO_SCENE_CREATE)));
    dlclose(fixture);
    CHECK(mucho_cocos_probe(&r)==0 && !r.library_loaded && !r.found_mask);
    return 0;
}
