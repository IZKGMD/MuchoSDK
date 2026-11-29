#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <cstdint>
#include <cstddef>
#include <cstring>
#include <cstdio>
#include <cmath>
#include <string>

namespace {
constexpr char fingerprint[]="46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1";
constexpr int tag=0x4d554348;
constexpr size_t runningSceneOffset=0x110; // matched drawScene and setNextScene in this exact ELF
std::string report;
void log(const char* text){
    __android_log_print(ANDROID_LOG_INFO,"MuchoSDK.Modern","%s",text);
    if(!report.empty())if(FILE* f=fopen(report.c_str(),"a")){fprintf(f,"%s\n",text);fclose(f);}
}
// CCSize has a non-trivial copy constructor. A trivial 2-float aggregate
// would return in s0/s1 instead of the indirect result buffer in x8.
struct Size {
    float w,h;
    Size(const Size& other):w(other.w),h(other.h){}
};
static_assert(sizeof(Size)==8,"CCSize layout");
struct MemberCallback {void(*fn)(void*,void*);uintptr_t adjustment;};
static_assert(sizeof(MemberCallback)==16,"AArch64 member callback ABI");
struct API {
    void* (*director)();
    Size (*size)(void*);
    void* (*children)(void*);
    unsigned (*count)(void*);
    void* (*at)(void*,unsigned);
    void* (*byTag)(void*,int);
    void* (*label)(const char*,const char*);
    void* (*item)(void*,void*,MemberCallback);
    void* (*menu)();
    void (*menuAdd)(void*,void*);
    void (*scale)(void*,float);
    void (*position)(void*,float,float);
    void (*add)(void*,void*,int,int);
    void* (*alert)(void*,const char*,std::string,const char*,const char*);
    void (*show)(void*);
    void* menuVtable;
    void* sceneVtable;
} api{};
bool bound=false,failed=false;
template<class T> bool sym(void* engine,T& out,const char* name){
    out=reinterpret_cast<T>(dlsym(engine,name));
    if(!out){log(name);return false;}return true;
}
bool bind(void* h){
    return sym(h,api.director,"_ZN7cocos2d10CCDirector14sharedDirectorEv")
        &&sym(h,api.size,"_ZN7cocos2d10CCDirector10getWinSizeEv")
        &&sym(h,api.children,"_ZN7cocos2d6CCNode11getChildrenEv")
        &&sym(h,api.count,"_ZNK7cocos2d7CCArray5countEv")
        &&sym(h,api.at,"_ZN7cocos2d7CCArray13objectAtIndexEj")
        &&sym(h,api.byTag,"_ZN7cocos2d6CCNode13getChildByTagEi")
        &&sym(h,api.label,"_ZN7cocos2d13CCLabelBMFont6createEPKcS2_")
        &&sym(h,api.item,"_ZN7cocos2d15CCMenuItemLabel6createEPNS_6CCNodeEPNS_8CCObjectEMS3_FvS4_E")
        &&sym(h,api.menu,"_ZN7cocos2d6CCMenu6createEv")
        &&sym(h,api.menuAdd,"_ZN7cocos2d6CCMenu8addChildEPNS_6CCNodeE")
        &&sym(h,api.scale,"_ZN7cocos2d6CCNode8setScaleEf")
        &&sym(h,api.position,"_ZN7cocos2d6CCNode11setPositionEff")
        &&sym(h,api.add,"_ZN7cocos2d6CCNode8addChildEPS0_ii")
        &&sym(h,api.alert,"_ZN12FLAlertLayer6createEP20FLAlertLayerProtocolPKcNSt6__ndk112basic_stringIcNS4_11char_traitsIcEENS4_9allocatorIcEEEES3_S3_")
        &&sym(h,api.show,"_ZN12FLAlertLayer4showEv")
        &&sym(h,api.menuVtable,"_ZTV9MenuLayer")
        &&sym(h,api.sceneVtable,"_ZTVN7cocos2d7CCSceneE");
}
bool exactType(void* object,void* table){
    if(!object||!table)return false;void* vptr=nullptr;
    memcpy(&vptr,object,sizeof(vptr));return vptr==static_cast<char*>(table)+2*sizeof(void*);
}
void opened(void*,void*){
    log("NATIVE_MENU_CLICKED");
    auto* popup=api.alert(nullptr,"MuchoSDK",std::string("Independent ARM64 host\nNative Cocos2d interface\nGD 2.209 | Preview 0.5.1\nMod manager not yet implemented"),"Close",nullptr);
    if(popup){api.show(popup);log("NATIVE_MENU_OPENED");}
}
void tick(){
    if(failed)return;
    if(!bound){
        void* h=dlopen("libcocos2dcpp.so",RTLD_NOW|RTLD_NOLOAD);
        if(!h)return;
        if(!bind(h)){failed=true;log("MENU_SYMBOLS_FAILED");return;}
        bound=true;log("ENGINE_SYMBOLS_READY");
    }
    void* director=api.director();if(!director)return;
    void* scene=nullptr;memcpy(&scene,static_cast<char*>(director)+runningSceneOffset,sizeof(scene));
    if(!exactType(scene,api.sceneVtable))return;
    void* children=api.children(scene);if(!children)return;
    unsigned n=api.count(children);if(n>256)return;
    for(unsigned i=0;i<n;++i){
        void* layer=api.at(children,i);
        if(!exactType(layer,api.menuVtable))continue;
        if(api.byTag(layer,tag))return;
        log("MENU_LAYER_FOUND");
        log("MENU_GET_WIN_SIZE");
        Size win=api.size(director);
        log("MENU_WIN_SIZE_OK");
        if(!std::isfinite(win.w)||!std::isfinite(win.h)||win.w<100||win.h<100||win.w>10000||win.h>10000)return;
        log("MENU_CREATE_LABEL");
        void* label=api.label("MuchoSDK","bigFont.fnt");if(!label)return;
        log("MENU_LABEL_READY");
        api.scale(label,0.45f);
        log("MENU_CREATE_BUTTON");
        void* button=api.item(label,layer,{opened,0});if(!button)return;
        log("MENU_BUTTON_READY");
        void* menu=api.menu();if(!menu)return;
        log("MENU_CONTAINER_READY");
        api.position(menu,win.w-48.f,16.f);
        log("MENU_ADD_BUTTON");
        api.menuAdd(menu,button);
        log("MENU_ATTACH_TO_LAYER");
        api.add(layer,menu,100,tag);
        log("NATIVE_MENU_ATTACHED");return;
    }
}
}
extern "C" JNIEXPORT void JNICALL Java_space_muchogdps_modern_ModernBridge_nativeTick(JNIEnv* env,jclass,jstring sha,jstring path){
    static bool initialized=false;
    if(!initialized){
        if(!sha||!path){failed=true;return;}
        const char* a=env->GetStringUTFChars(sha,nullptr);const char* b=env->GetStringUTFChars(path,nullptr);
        if(a&&b){report=b;failed=strcmp(a,fingerprint)!=0;}
        else failed=true;
        if(a)env->ReleaseStringUTFChars(sha,a);if(b)env->ReleaseStringUTFChars(path,b);
        initialized=true;
        if(failed){log("ENGINE_FINGERPRINT_REJECTED");return;}
    }
    tick();
}
