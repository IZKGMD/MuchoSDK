#include <jni.h>
#include "mucho/cocos.h"
extern "C" JNIEXPORT jintArray JNICALL
Java_space_muchogdps_sdk_NativeBridge_probeNative(JNIEnv* env, jclass) {
    mucho_cocos_report report{};
    if (mucho_cocos_probe(&report) != 0) return nullptr;
    jint values[] = {static_cast<jint>(report.abi), static_cast<jint>(report.library_loaded), static_cast<jint>(report.found_mask)};
    jintArray result=env->NewIntArray(3);
    if(result) env->SetIntArrayRegion(result,0,3,values);
    return result;
}
