#include "mucho/cocos.h"
#include <dlfcn.h>
#include <cstddef>
#include <initializer_list>
namespace {
struct Symbol { const char* name; const char* mangled; };
constexpr Symbol symbols[] = {
    {"CCDirector.sharedDirector", "_ZN7cocos2d10CCDirector14sharedDirectorEv"},
    {"CCDirector.getRunningScene", "_ZN7cocos2d10CCDirector15getRunningSceneEv"},
    {"CCNode.create", "_ZN7cocos2d6CCNode6createEv"},
    {"CCNode.addChild", "_ZN7cocos2d6CCNode8addChildEPS0_"},
    {"CCScene.create", "_ZN7cocos2d7CCScene6createEv"},
    {"CCMenu.create", "_ZN7cocos2d6CCMenu6createEv"},
    {"CCSprite.create", "_ZN7cocos2d8CCSprite6createEv"}
};
static_assert(sizeof(symbols)/sizeof(symbols[0]) == MUCHO_SYMBOL_COUNT);
}
extern "C" const char* mucho_cocos_symbol_name(uint32_t i) {
    return i<MUCHO_SYMBOL_COUNT ? symbols[i].name : nullptr;
}
extern "C" const char* mucho_cocos_symbol_export(uint32_t i) {
    return i<MUCHO_SYMBOL_COUNT ? symbols[i].mangled : nullptr;
}
extern "C" int mucho_cocos_probe(mucho_cocos_report* out) {
    if (!out) return -1;
    *out = {MUCHO_COCOS_ABI, 0, 0};
    // Never load a new copy of the engine into a different process.
    for (auto name : {"libcocos2dcpp.so", "libcocos2d.so"}) {
        void* h = dlopen(name, RTLD_NOW | RTLD_NOLOAD);
        if (!h) continue;
        out->library_loaded = 1;
        for (uint32_t i=0;i<MUCHO_SYMBOL_COUNT;++i)
            if (dlsym(h, symbols[i].mangled)) out->found_mask |= (1u << i);
        dlclose(h);
    }
    return 0;
}
