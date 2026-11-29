#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <cstdint>
#include "mucho/cocos.h"

namespace {
constexpr const char* TAG="MuchoSDK.Game";
bool reported=false;
void report_once() {
    if(reported) return;
    mucho_cocos_report r{};
    if(mucho_cocos_probe(&r)!=0 || !r.library_loaded) return;
    reported=true;
    __android_log_print(ANDROID_LOG_INFO,TAG,"GAME_PROCESS_CONNECTED: Cocos2d loaded, export mask=0x%x",r.found_mask);
    for(uint32_t i=0;i<MUCHO_SYMBOL_COUNT;++i) {
        __android_log_print(ANDROID_LOG_INFO,TAG,"%s: %s",mucho_cocos_symbol_name(i),(r.found_mask&(1u<<i))?"FOUND":"MISSING");
    }
}
}
extern "C" JNIEXPORT void JNICALL Java_space_muchogdps_bootstrap_FrameProbe_tick(JNIEnv*,jclass) {
    // Called on the game's render thread, only after nativeRender returns.
    // This first integration test deliberately does not call any engine methods.
    report_once();
}
