#include <jni.h>
#include <android/log.h>
#include <cstdint>
#include "mucho/cocos.h"
#include "legacy_mod_loader.h"

namespace {
constexpr const char* TAG="MuchoSDK.Game";
bool reported=false;
unsigned attempts=0;
void report_once() {
    if(reported || attempts>=120) return;
    if(attempts++==0) __android_log_print(ANDROID_LOG_INFO,TAG,"FRAME_CALLBACK_ENTERED: native render thread callback active");
    mucho_cocos_report r{};
    if(mucho_cocos_probe(&r)!=0 || !r.library_loaded) {
        if(attempts==120) __android_log_print(ANDROID_LOG_WARN,TAG,"COCOS_NOT_VISIBLE: no engine handle after 120 frames");
        return;
    }
    reported=true;
    __android_log_print(ANDROID_LOG_INFO,TAG,"GAME_PROCESS_CONNECTED: Cocos2d loaded, export mask=0x%x",r.found_mask);
    for(uint32_t i=0;i<MUCHO_SYMBOL_COUNT;++i) {
        __android_log_print(ANDROID_LOG_INFO,TAG,"%s: %s",mucho_cocos_symbol_name(i),(r.found_mask&(1u<<i))?"FOUND":"MISSING");
    }
}
void report_mod(bool success, const char* name, const char* message) {
    __android_log_print(success ? ANDROID_LOG_INFO : ANDROID_LOG_ERROR, TAG,
        "%s %s: %s", success ? "MOD_LOADED" : "MOD_FAILED", name,
        message ? message : "Unknown linker error");
}
}
extern "C" JNIEXPORT void JNICALL Java_space_muchogdps_bootstrap_FrameProbe_tick(JNIEnv*, jclass) {
    report_once();
}

extern "C" JNIEXPORT void JNICALL Java_space_muchogdps_bootstrap_FrameProbe_tickHosted(
        JNIEnv* env, jclass, jstring modDirectory, jstring engineFingerprint, jint versionCode) {
    report_once();
    static bool modsProcessed = false;
    if (!reported || modsProcessed || !modDirectory || !engineFingerprint) return;

    const char* directory = env->GetStringUTFChars(modDirectory, nullptr);
    if (!directory) return;
    const char* fingerprint = env->GetStringUTFChars(engineFingerprint, nullptr);
    if (fingerprint) {
        modsProcessed = load_legacy_mods(directory, fingerprint, static_cast<uint32_t>(versionCode), report_mod);
        env->ReleaseStringUTFChars(engineFingerprint, fingerprint);
    }
    env->ReleaseStringUTFChars(modDirectory, directory);
}
