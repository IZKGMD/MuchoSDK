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
#include "main_menu_layout.h"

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
// The two coordinate conversion exports construct CCPoint via x8, just like CCSize.
struct Point {
    float x,y;
    Point(float a,float b):x(a),y(b){}
    Point(const Point& other):x(other.x),y(other.y){}
};
static_assert(sizeof(Point)==8,"CCPoint layout");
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
    void (*labelColor)(void*,const unsigned char*);
    const Size& (*contentSize)(void*);
    void* (*spriteItem)(void*,void*,void*,MemberCallback);
    void* (*frameCache)();
    void* (*frameByName)(void*,const char*);
    void* (*frameSprite)(const char*);
    void* (*extraItem)(void*,void*,void*,MemberCallback);
    float (*x)(void*);
    float (*y)(void*);
    float (*scaleX)(void*);
    bool (*visible)(void*);
    void (*setTag)(void*,int);
    void* extraVtable;
    void* (*fileSprite)(const char*);
    Point (*worldAR)(void*,const Point&);
    Point (*localPoint)(void*,const Point&);
} api{};
bool bound=false,failed=false,managerReady=false,styleReady=false,mainButtonReady=false,geometryReady=false,textureReady=false;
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
bool bindStyle(void* h){
    return sym(h,api.labelColor,"_ZN7cocos2d13CCLabelBMFont8setColorERKNS_10_ccColor3BE")
        &&sym(h,api.contentSize,"_ZNK7cocos2d6CCNode14getContentSizeEv")
        &&sym(h,api.spriteItem,"_ZN7cocos2d16CCMenuItemSprite6createEPNS_6CCNodeES2_PNS_8CCObjectEMS3_FvS4_E");
}
bool bindMainButton(void* h){
    return sym(h,api.ccMenuVtable,"_ZTVN7cocos2d6CCMenuE")
        &&sym(h,api.extraVtable,"_ZTV21CCMenuItemSpriteExtra")
        &&sym(h,api.contentSize,"_ZNK7cocos2d6CCNode14getContentSizeEv")
        &&sym(h,api.frameCache,"_ZN7cocos2d18CCSpriteFrameCache22sharedSpriteFrameCacheEv")
        &&sym(h,api.frameByName,"_ZN7cocos2d18CCSpriteFrameCache17spriteFrameByNameEPKc")
        &&sym(h,api.frameSprite,"_ZN7cocos2d8CCSprite25createWithSpriteFrameNameEPKc")
        &&sym(h,api.extraItem,"_ZN21CCMenuItemSpriteExtra6createEPN7cocos2d6CCNodeES2_PNS0_8CCObjectEMS3_FvS4_E")
        &&sym(h,api.x,"_ZN7cocos2d6CCNode12getPositionXEv")
        &&sym(h,api.y,"_ZN7cocos2d6CCNode12getPositionYEv")
        &&sym(h,api.scaleX,"_ZN7cocos2d6CCNode9getScaleXEv")
        &&sym(h,api.visible,"_ZN7cocos2d6CCNode9isVisibleEv")
        &&sym(h,api.setTag,"_ZN7cocos2d8CCObject6setTagEi");
}
bool bindMainGeometry(void* h){
    return sym(h,api.worldAR,"_ZN7cocos2d6CCNode21convertToWorldSpaceARERKNS_7CCPointE")
        &&sym(h,api.localPoint,"_ZN7cocos2d6CCNode18convertToNodeSpaceERKNS_7CCPointE");
}
enum class Request {None,Open,Close,Refresh};
enum class Filter {All,Enabled,Issues};
Filter filter=Filter::All;
bool restartNeeded=false;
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
        if(ok)restartNeeded=true;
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
bool openClassicManager(void* layer,Size win){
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

struct RGB { unsigned char r,g,b; };
constexpr RGB backdrop{22,17,34}, frame{45,35,65}, border{80,62,112},
    listBG{30,23,45}, cardA{51,40,72}, cardB{46,36,65}, accent{155,122,225},
    selected{113,83,174}, white{248,244,255}, muted{192,180,212},
    green{135,232,162}, amber{250,210,128}, red{250,143,150}, inactive{72,62,92};
void* rect(void* parent,RGB c,float x,float y,float w,float h,int z=0){
    if(w<=0||h<=0)return nullptr;
    const unsigned char rgba[]={c.r,c.g,c.b,255};
    auto* node=api.colorLayer(rgba,w,h);
    if(!node)return nullptr;
    api.position(node,x,y);
    if(parent)api.add(parent,node,z,0);
    return node;
}
bool labelAt(void* parent,const std::string& text,RGB c,float scale,float x,float y,float maxWidth,bool left=false,bool heading=false){
    auto* l=api.label(text.c_str(),heading?"bigFont.fnt":"chatFont.fnt");
    if(!l)return false;
    const Size& size=api.contentSize(l);
    if(!std::isfinite(size.w)||size.w<0||size.w>100000)return false;
    if(size.w*scale>maxWidth&&size.w>0)scale=maxWidth/size.w;
    const unsigned char rgb[]={c.r,c.g,c.b};
    api.labelColor(l,rgb);api.scale(l,scale);
    api.position(l,x+(left?size.w*scale*0.5f:0),y);
    api.add(parent,l,2,0);
    return true;
}
RGB lighter(RGB c){
    auto up=[](unsigned char n){return static_cast<unsigned char>(std::min(255,int(n)+22));};
    return {up(c.r),up(c.g),up(c.b)};
}
void* buttonFace(RGB bg,RGB fg,const std::string& text,float w,float h,float scale){
    auto* node=rect(nullptr,bg,0,0,w,h);
    if(!node)return nullptr;
    if(!rect(node,lighter(bg),0,h-1,w,1,1))return nullptr;
    if(!labelAt(node,text,fg,scale,w/2,h/2,w-6,false,true))return nullptr;
    return node;
}
bool styledButton(void* menu,void* layer,const std::string& text,RGB bg,RGB fg,float x,float y,float w,float h,float scale,Click click){
    auto* normal=buttonFace(bg,fg,text,w,h,scale);
    auto* pressed=buttonFace(lighter(bg),fg,text,w,h,scale);
    if(!normal||!pressed)return false;
    auto* item=api.spriteItem(normal,pressed,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
void allClick(void*,void*){filter=Filter::All;page=0;request=Request::Refresh;}
void enabledClick(void*,void*){filter=Filter::Enabled;page=0;request=Request::Refresh;}
void issuesClick(void*,void*){filter=Filter::Issues;page=0;request=Request::Refresh;}
void reloadClick(void*,void*){request=Request::Refresh;}
void importHelp(void*,void*){
    auto* popup=api.alert(nullptr,"Install Mods",std::string("Open MuchoSDK launcher > Mods.\nImport a trusted ARM64 .so or install the bundled demo.\nEnable it here and restart the hosted game."),"OK",nullptr);
    if(popup)api.show(popup);
}
bool openStyledManager(void* layer,Size win){
    if(!std::isfinite(win.w)||!std::isfinite(win.h)||win.w<160||win.h<100||win.w>10000||win.h>10000)return false;
    auto all=mucho::mods();
    size_t enabledCount=0,errorCount=0,activeCount=0;
    visibleMods.clear();
    for(const auto& m:all){
        enabledCount+=m.enabled;errorCount+=m.status=="ERROR";activeCount+=m.status=="ACTIVE";
        if(filter==Filter::All||(filter==Filter::Enabled&&m.enabled)||(filter==Filter::Issues&&m.status=="ERROR"))visibleMods.push_back(m);
    }
    if(page*pageSize>=visibleMods.size())page=0;
    auto* panel=rect(nullptr,backdrop,0,0,win.w,win.h);
    auto* menu=api.menu();if(!panel||!menu)return false;
    api.position(menu,0,0);
    // Uniform design units, letterboxed for narrow/wide screens.
    float u=std::min(win.w/480.f,win.h/270.f);
    float ox=(win.w-480*u)/2,oy=(win.h-270*u)/2;
    auto R=[&](RGB c,float x,float y,float w,float h,int z=0){return rect(panel,c,ox+x*u,oy+y*u,w*u,h*u,z)!=nullptr;};
    auto L=[&](const std::string& t,RGB c,float scale,float x,float y,float max,bool left=false,bool head=false){
        return labelAt(panel,t,c,scale*u,ox+x*u,oy+y*u,max*u,left,head);
    };
    auto B=[&](const std::string& t,RGB c,RGB fg,float x,float y,float w,float h,float scale,Click cb){
        return styledButton(menu,layer,t,c,fg,ox+x*u,oy+y*u,w*u,h*u,scale*u,cb);
    };
    if(!R(frame,0,222,480,48)||!R(accent,0,221,480,1)
       ||!R(selected,15,233,30,30)||!L("M",white,0.64f,30,248,24,false,true)
       ||!L("MuchoSDK",white,0.63f,54,252,190,true,true)
       ||!L("MOD MANAGER  /  ARM64",muted,0.44f,55,235,210,true)
       ||!B("Help",inactive,white,392,247,52,23,0.32f,importHelp)
       ||!B("X",cardA,white,452,247,27,23,0.45f,closeClick))return false;
    if(!R(border,13,37,111,175)||!R(frame,14,38,109,173)
       ||!L("LIBRARY",muted,0.37f,24,199,90,true)
       ||!B("Installed",filter==Filter::All?selected:cardB,white,68,176,92,24,0.36f,allClick)
       ||!B("Enabled",filter==Filter::Enabled?selected:cardB,white,68,147,92,24,0.36f,enabledClick)
       ||!B("Issues",filter==Filter::Issues?selected:cardB,errorCount?red:white,68,118,92,24,0.36f,issuesClick)
       ||!L(std::to_string(all.size())+" installed",white,0.44f,24,91,92,true)
       ||!L(std::to_string(enabledCount)+" enabled",green,0.41f,24,78,92,true)
       ||!L(std::to_string(activeCount)+" active",muted,0.41f,24,65,92,true)
       ||!B("Refresh",inactive,white,68,49,92,18,0.28f,reloadClick))return false;
    if(!R(border,131,37,336,175)||!R(listBG,132,38,334,173)
       ||!L(filter==Filter::All?"Installed mods":filter==Filter::Enabled?"Enabled mods":"Mod issues",white,0.5f,142,199,222,true,true)
       ||!L(std::to_string(visibleMods.size())+" results",muted,0.4f,414,198,80))return false;
    if(visibleMods.empty()){
        if(!L(filter==Filter::All?"No mods installed":filter==Filter::Enabled?"No enabled mods":"No issues found",white,0.58f,299,132,290,false,true)
          ||!L(filter==Filter::All?"Import a module in the launcher.":"Choose Installed to view your library.",muted,0.50f,299,112,290)
          ||!B(filter==Filter::All?"How to install":"Show all",selected,white,299,86,120,23,0.35f,filter==Filter::All?importHelp:allClick))return false;
    }
    for(size_t i=0;i<pageSize&&page*pageSize+i<visibleMods.size();++i){
        const auto& m=visibleMods[page*pageSize+i];
        float y=155.f-i*28.f;
        RGB state=m.status=="ERROR"?red:(m.status=="ACTIVE"?green:(m.enabled?amber:muted));
        std::string name=m.name.substr(0,m.name.size()-3);
        if(name.size()>35)name=name.substr(0,32)+"...";
        std::string status=m.status=="ERROR"?"Load failed":(m.status=="ACTIVE"?(m.enabled?"Running":"Running - restart to disable"):(m.enabled?"Enabled - restart to load":"Disabled"));
        if(!R(i%2?cardB:cardA,139,y,320,25)
           ||!R(state,139,y,2,25,1)||!R(frame,146,y+3,20,19,1)
           ||!L("M",accent,0.33f,156,y+12.5f,15,false,true)
           ||!L(name,white,0.43f,174,y+16.5f,213,true,true)
           ||!L(status,state,0.38f,174,y+6.5f,210,true)
           ||!B(m.enabled?"ON":"OFF",m.enabled?RGB{45,110,75}:inactive,white,427,y+12.5f,51,19,0.33f,slots[i]))return false;
    }
    size_t pages=std::max<size_t>(1,(visibleMods.size()+pageSize-1)/pageSize);
    if(!R(frame,0,0,480,31)||!R(border,0,31,480,1)
       ||!L(restartNeeded?"Restart required":"Local modules only",restartNeeded?amber:muted,0.43f,15,15,215,true)
       ||!B("<",cardA,white,331,15,26,20,0.40f,prevClick)
       ||!L(std::to_string(page+1)+" / "+std::to_string(pages),white,0.43f,365,15,41)
       ||!B(">",cardA,white,398,15,26,20,0.40f,nextClick)
       ||!B("Close",selected,white,445,15,54,20,0.32f,closeClick))return false;
    api.add(panel,menu,3,0);
    void* children=api.children(layer);
    if(children){unsigned n=api.count(children);for(unsigned i=0;i<n&&i<256;++i){
        auto* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&api.enabled(child)){disabledMenus.push_back(child);api.setEnabled(child,false);}
    }}
    api.add(layer,panel,200,panelTag);managerOwner=layer;log("MOD_MANAGER_STYLED_OPENED");return true;
}
bool openManager(void* layer,Size win){
    if(styleReady){
        if(openStyledManager(layer,win))return true;
        log("MOD_MANAGER_STYLE_FALLBACK");
    }
    return openClassicManager(layer,win);
}
void opened(void*,void*){

    if(managerReady){request=Request::Open;page=0;filter=Filter::All;return;}

    log("NATIVE_MENU_CLICKED");
    auto* popup=api.alert(nullptr,"MuchoSDK",std::string("Independent ARM64 host\nNative Cocos2d interface\nGD 2.209 | Preview 0.5.5\nManager symbols unavailable"),"Close",nullptr);
    if(popup){api.show(popup);log("NATIVE_MENU_OPENED");}
}

bool mainButtonPresent(void* layer){
    if(api.byTag(layer,tag))return true;
    if(!mainButtonReady)return false;
    void* children=api.children(layer);if(!children)return false;
    unsigned n=api.count(children);
    for(unsigned i=0;i<n&&i<256;++i){
        void* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&api.byTag(child,tag))return true;
    }
    return false;
}
struct FoundRow {
    void* menu=nullptr;
    std::vector<void*> nodes;
    std::vector<mucho::RowItem> positions;
    mucho::RowPlan plan;
};
bool finite(Point p){return std::isfinite(p.x)&&std::isfinite(p.y);}
FoundRow findBottomRow(void* layer,Size win){
    FoundRow best;
    if(!geometryReady)return best;
    auto* children=api.children(layer);if(!children)return best;
    for(unsigned i=0;i<api.count(children)&&i<256;++i){
        auto* menu=api.at(children,i);
        if(!exactType(menu,api.ccMenuVtable)||!api.visible(menu))continue;
        auto* items=api.children(menu);if(!items)continue;
        FoundRow candidate;candidate.menu=menu;
        for(unsigned j=0;j<api.count(items)&&j<64;++j){
            auto* item=api.at(items,j);
            if(!exactType(item,api.extraVtable)||!api.visible(item))continue;
            auto center=api.worldAR(item,Point(0,0));
            const Size& sz=api.contentSize(item);
            if(!finite(center)||!std::isfinite(sz.w)||sz.w<=0||sz.w>1024)continue;
            auto edge=api.worldAR(item,Point(sz.w/2,0));
            float width=2*std::abs(edge.x-center.x);
            if(!finite(edge)||!mucho::isStockRowCandidate(center.x,center.y,width,win.w,win.h))continue;
            candidate.nodes.push_back(item);
            candidate.positions.push_back({center.x,center.y,width});
        }
        if(candidate.nodes.size()!=3&&candidate.nodes.size()!=4)continue;
        float middle=0;
        for(auto p:candidate.positions)middle+=p.x;
        middle/=candidate.positions.size();
        if(std::abs(middle-win.w/2)>win.w*0.09f)continue;
        candidate.plan=mucho::planMainRow(candidate.positions,win.w,1.f);
        if(candidate.plan.valid&&candidate.nodes.size()>best.nodes.size())best=std::move(candidate);
    }
    return best;
}
std::string uiTexture(const char* file){
    auto slash=modsDirectory.find_last_of('/');
    if(slash==std::string::npos)return {};
    return modsDirectory.substr(0,slash)+"/mucho-ui-v6.1.0/"+file;
}
void* makeMainButton(void* layer,float desiredWidth){
    if(!std::isfinite(desiredWidth)||desiredWidth<10||desiredWidth>120)return nullptr;
    void* sprite=nullptr;void* logo=nullptr;
    if(textureReady){
        sprite=api.fileSprite(uiTexture("baseCircle_MediumAlt_Green.png").c_str());
        logo=api.fileSprite(uiTexture("geode-logo-outline-gold.png").c_str());
        if(sprite&&logo)log("ORIGINAL_GEODE_BUTTON_TEXTURES_READY");
        else {sprite=nullptr;logo=nullptr;log("ORIGINAL_GEODE_BUTTON_TEXTURES_UNAVAILABLE");}
    }
    if(!sprite||!logo){
        auto* cache=api.frameCache();
        if(!cache||!api.frameByName(cache,"GJ_plainBtn_001.png"))return nullptr;
        sprite=api.frameSprite("GJ_plainBtn_001.png");
        // An existing GD glyph is the offline compatibility fallback, not a custom M.
        if(api.frameByName(cache,"GJ_downloadsIcon_001.png"))
            logo=api.frameSprite("GJ_downloadsIcon_001.png");
        if(!logo)logo=api.label("Mods","bigFont.fnt");
    }
    if(!sprite||!logo)return nullptr;
    const Size& base=api.contentSize(sprite);const Size& glyph=api.contentSize(logo);
    if(!std::isfinite(base.w)||!std::isfinite(base.h)||!std::isfinite(glyph.w)||!std::isfinite(glyph.h)
       ||base.w<8||base.h<8||base.w>1024||base.h>1024||glyph.w<=0||glyph.h<=0)return nullptr;
    // Match the native row width, scaling the sprite before creating the menu item.
    // CCMenuItemSpriteExtra::init uses the sprite's scaled dimensions for its hitbox.
    api.scale(logo,std::min(base.w*0.64f/glyph.w,base.h*0.64f/glyph.h));
    api.position(logo,base.w/2,base.h*0.53f);
    api.add(sprite,logo,2,0);
    api.scale(sprite,desiredWidth/base.w);
    return api.extraItem(sprite,nullptr,layer,{opened,0});
}
bool installMainButton(void* layer,Size win){
    if(!mainButtonReady)return false;
    auto row=findBottomRow(layer,win);
    if(row.plan.valid){
        auto p0=api.worldAR(row.menu,Point(0,0)),p1=api.worldAR(row.menu,Point(1,0));
        float parentScale=std::abs(p1.x-p0.x);
        if(finite(p0)&&finite(p1)&&parentScale>0.1f&&parentScale<3.f){
            auto pos=api.localPoint(row.menu,Point(row.plan.newX,row.plan.y));
            std::vector<Point> old;
            for(size_t i=0;i<row.nodes.size();++i)
                old.push_back(api.localPoint(row.menu,Point(row.plan.oldX[i],row.positions[i].y)));
            if(finite(pos)&&std::all_of(old.begin(),old.end(),finite)){
                auto* button=makeMainButton(layer,row.plan.maxButtonWidth/parentScale);
                if(button){
                    api.position(button,pos.x,pos.y);
                    api.menuAdd(row.menu,button);api.setTag(button,tag);
                    for(size_t i=0;i<row.nodes.size();++i)api.position(row.nodes[i],old[i].x,old[i].y);
                    log("NATIVE_MAIN_ROW_BUTTON_ATTACHED");return true;
                }
            }
        }
    }
    // Device screenshot 1536x709: stock circles are 104px wide, centered at
    // y=99px from bottom, with a 125px center pitch. Use height-normalized
    // proportions, not the old lower-right corner which overlapped News.
    auto fallback=mucho::fallbackMainButton(win.w,win.h);
    auto* button=makeMainButton(layer,fallback.width);
    auto* separate=api.menu();if(!button||!separate)return false;
    auto pos=geometryReady?api.localPoint(layer,Point(fallback.x,fallback.y)):Point(fallback.x,fallback.y);
    if(!finite(pos))return false;
    api.position(separate,pos.x,pos.y);api.menuAdd(separate,button);
    api.add(layer,separate,100,tag);log("NATIVE_MAIN_ALIGNED_FALLBACK");return true;
}
void tick(){
    if(failed)return;
    if(!bound){
        void* h=dlopen("libcocos2dcpp.so",RTLD_NOW|RTLD_NOLOAD);
        if(!h)return;
        if(!bind(h)){failed=true;log("MENU_SYMBOLS_FAILED");return;}
        bound=true;log("ENGINE_SYMBOLS_READY");
        mainButtonReady=bindMainButton(h);log(mainButtonReady?"MAIN_BUTTON_SYMBOLS_READY":"MAIN_BUTTON_SYMBOLS_UNAVAILABLE");
        geometryReady=mainButtonReady&&bindMainGeometry(h);
        textureReady=mainButtonReady&&sym(h,api.fileSprite,"_ZN7cocos2d8CCSprite6createEPKc");
        managerReady=bindManager(h);
        if(managerReady){mucho::configure(modsDirectory,fingerprint,h);log("MOD_MANAGER_SYMBOLS_READY");styleReady=bindStyle(h);log(styleReady?"MOD_MANAGER_STYLE_READY":"MOD_MANAGER_STYLE_UNAVAILABLE");}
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
        if(mainButtonPresent(layer)){
            if(managerReady)mucho::load_enabled(log);
            return;
        }
        log("MENU_LAYER_FOUND");
        log("MENU_GET_WIN_SIZE");
        Size win=api.size(director);
        log("MENU_WIN_SIZE_OK");
        if(!std::isfinite(win.w)||!std::isfinite(win.h)||win.w<100||win.h<100||win.w>10000||win.h>10000)return;
        if(installMainButton(layer,win)){log("NATIVE_MENU_ATTACHED");return;}
        log("MENU_CREATE_LABEL");
        void* label=api.label("MuchoSDK","bigFont.fnt");if(!label)return;
        log("MENU_LABEL_READY");
        api.scale(label,0.45f);
        log("MENU_CREATE_BUTTON");
        void* button=api.item(label,layer,{opened,0});if(!button)return;
        log("MENU_BUTTON_READY");
        void* menu=api.menu();if(!menu)return;
        log("MENU_CONTAINER_READY");
        auto fallback=mucho::fallbackMainButton(win.w,win.h);
        api.position(menu,fallback.x,fallback.y);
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
