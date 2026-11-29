#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <cstdint>
#include <cstddef>
#include <cstring>
#include <cstdio>
#include <cmath>
#include <string>
#include <vector>
#include <algorithm>
#include "modern_mods.h"

namespace {
constexpr char fingerprint[]="46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1";
constexpr int tag=0x4d554348;
constexpr size_t runningSceneOffset=0x110; // matched drawScene and setNextScene in this exact ELF
std::string report,modsDirectory;
constexpr int panelTag=0x4d554349;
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
    void* (*colorLayer)(const unsigned char*,float,float);
    void (*remove)(void*,int,bool);
    bool (*enabled)(void*);
    void (*setEnabled)(void*,bool);
    void* ccMenuVtable;
} api{};
bool bound=false,failed=false,managerReady=false;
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

bool bindManager(void* h){
    return sym(h,api.colorLayer,"_ZN7cocos2d12CCLayerColor6createERKNS_10_ccColor4BEff")
        &&sym(h,api.remove,"_ZN7cocos2d6CCNode16removeChildByTagEib")
        &&sym(h,api.enabled,"_ZN7cocos2d6CCMenu9isEnabledEv")
        &&sym(h,api.setEnabled,"_ZN7cocos2d6CCMenu10setEnabledEb")
        &&sym(h,api.ccMenuVtable,"_ZTVN7cocos2d6CCMenuE");
}
enum class Request {None,Open,Close,Refresh};
Request request=Request::None;
void* managerOwner=nullptr;
size_t page=0;
constexpr size_t pageSize=4;
std::vector<mucho::Mod> visibleMods;
std::vector<void*> disabledMenus;
void closeManager(void* layer){
    if(api.byTag(layer,panelTag))api.remove(layer,panelTag,true);
    void* children=api.children(layer);
    if(children){
        unsigned n=api.count(children);
        for(unsigned i=0;i<n && i<256;++i){
            void* child=api.at(children,i);
            if(exactType(child,api.ccMenuVtable)&&std::find(disabledMenus.begin(),disabledMenus.end(),child)!=disabledMenus.end())
                api.setEnabled(child,true);
        }
    }
    disabledMenus.clear();managerOwner=nullptr;
}
void closeClick(void*,void*){request=Request::Close;}
void prevClick(void*,void*){if(page>0)--page;request=Request::Refresh;}
void nextClick(void*,void*){if((page+1)*pageSize<visibleMods.size())++page;request=Request::Refresh;}
template<size_t I> void toggleClick(void*,void*){
    size_t n=page*pageSize+I;
    if(n<visibleMods.size()){
        bool ok=mucho::toggle(visibleMods[n].name);
        log(ok?"MOD_TOGGLE_SAVED":"MOD_TOGGLE_FAILED");
        request=Request::Refresh;
    }
}
using Click=void(*)(void*,void*);
constexpr Click slots[]={toggleClick<0>,toggleClick<1>,toggleClick<2>,toggleClick<3>};
bool addLabel(void* panel, const std::string& text,float scale,float x,float y){
    auto* label=api.label(text.c_str(),"bigFont.fnt");if(!label)return false;
    api.scale(label,scale);api.position(label,x,y);api.add(panel,label,1,0);return true;
}
bool addButton(void* menu,void* layer,const std::string& text,float scale,float x,float y,Click click){
    auto* label=api.label(text.c_str(),"bigFont.fnt");if(!label)return false;
    api.scale(label,scale);
    auto* button=api.item(label,layer,{click,0});if(!button)return false;
    api.position(button,x,y);api.menuAdd(menu,button);return true;
}
bool openManager(void* layer,Size win){
    visibleMods=mucho::mods();
    if(page*pageSize>=visibleMods.size())page=0;
    const unsigned char bg[]={12,19,35,248};
    void* panel=api.colorLayer(bg,win.w,win.h);
    void* menu=api.menu();if(!panel||!menu)return false;
    api.position(panel,0,0);api.position(menu,0,0);
    float cx=win.w/2.f;
    if(!addLabel(panel,"MuchoSDK - Mods",0.65f,cx,win.h*0.88f))return false;
    std::string count=std::to_string(visibleMods.size())+" installed   Page "+std::to_string(page+1)+"/"+std::to_string(std::max<size_t>(1,(visibleMods.size()+pageSize-1)/pageSize));
    if(!addLabel(panel,count,0.30f,cx,win.h*0.76f))return false;
    if(visibleMods.empty())addLabel(panel,"Import ARM64 mods in launcher",0.36f,cx,win.h*0.50f);
    for(size_t i=0;i<pageSize&&page*pageSize+i<visibleMods.size();++i){
        const auto& m=visibleMods[page*pageSize+i];
        std::string name=m.name.substr(0,m.name.size()-3);
        if(name.size()>27)name=name.substr(0,24)+"...";
        std::string line=name+"   "+(m.enabled?"ON":"OFF")+" / "+m.status;
        if(!addButton(menu,layer,line,0.36f,cx,win.h*(0.64f-i*0.115f),slots[i]))return false;
    }
    if(!addLabel(panel,"Changes apply after game restart",0.29f,cx,win.h*0.17f))return false;
    if(!addButton(menu,layer,"Prev",0.45f,win.w*0.22f,win.h*0.065f,prevClick)
       ||!addButton(menu,layer,"Close",0.45f,cx,win.h*0.065f,closeClick)
       ||!addButton(menu,layer,"Next",0.45f,win.w*0.78f,win.h*0.065f,nextClick))return false;
    api.add(panel,menu,2,0);
    // Disable existing direct Cocos menus only after the panel has been constructed.
    void* children=api.children(layer);
    if(children){unsigned n=api.count(children);for(unsigned i=0;i<n && i<256;++i){
        auto* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&api.enabled(child)){disabledMenus.push_back(child);api.setEnabled(child,false);}
    }}
    api.add(layer,panel,200,panelTag);managerOwner=layer;log("MOD_MANAGER_OPENED");return true;
}
void opened(void*,void*){
    if(managerReady){request=Request::Open;page=0;return;}

    log("NATIVE_MENU_CLICKED");
    auto* popup=api.alert(nullptr,"MuchoSDK",std::string("Independent ARM64 host\nNative Cocos2d interface\nGD 2.209 | Preview 0.5.2\nManager symbols unavailable"),"Close",nullptr);
    if(popup){api.show(popup);log("NATIVE_MENU_OPENED");}
}
void tick(){
    if(failed)return;
    if(!bound){
        void* h=dlopen("libcocos2dcpp.so",RTLD_NOW|RTLD_NOLOAD);
        if(!h)return;
        if(!bind(h)){failed=true;log("MENU_SYMBOLS_FAILED");return;}
        bound=true;log("ENGINE_SYMBOLS_READY");
        managerReady=bindManager(h);
        if(managerReady){mucho::configure(modsDirectory,fingerprint,h);log("MOD_MANAGER_SYMBOLS_READY");}
    }
    void* director=api.director();if(!director)return;
    void* scene=nullptr;memcpy(&scene,static_cast<char*>(director)+runningSceneOffset,sizeof(scene));
    if(!exactType(scene,api.sceneVtable))return;
    void* children=api.children(scene);if(!children)return;
    unsigned n=api.count(children);if(n>256)return;
    for(unsigned i=0;i<n;++i){
        void* layer=api.at(children,i);
        if(!exactType(layer,api.menuVtable))continue;
        if(managerReady){
            if(managerOwner!=layer){managerOwner=nullptr;disabledMenus.clear();}
            if(request!=Request::None){
                auto action=request;request=Request::None;
                if(managerOwner==layer)closeManager(layer);
                if(action!=Request::Close){
                    if(!openManager(layer,api.size(director)))log("MOD_MANAGER_BUILD_FAILED");
                }
                return;
            }
        }
        if(api.byTag(layer,tag)){
            if(managerReady)mucho::load_enabled(log);
            return;
        }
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
extern "C" JNIEXPORT void JNICALL Java_space_muchogdps_modern_ModernBridge_nativeTick(JNIEnv* env,jclass,jstring sha,jstring path,jstring mods){
    static bool initialized=false;
    if(!initialized){
        if(!sha||!path||!mods){failed=true;return;}
        const char* a=env->GetStringUTFChars(sha,nullptr);const char* b=env->GetStringUTFChars(path,nullptr);
        const char* c=env->GetStringUTFChars(mods,nullptr);
        if(a&&b&&c){report=b;modsDirectory=c;failed=strcmp(a,fingerprint)!=0;}
        else failed=true;
        if(a)env->ReleaseStringUTFChars(sha,a);if(b)env->ReleaseStringUTFChars(path,b);
        if(c)env->ReleaseStringUTFChars(mods,c);
        initialized=true;
        if(failed){log("ENGINE_FINGERPRINT_REJECTED");return;}
    }
    tick();
}
