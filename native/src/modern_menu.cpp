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
#include <fstream>
#include <set>
#include <chrono>
#include "ui_motion.h"
#include "modern_mods.h"
#include "main_menu_layout.h"
#include "mod_library_layout.h"
#include "mod_library_model.h"

namespace {
constexpr char fingerprint[]="46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1";
constexpr int tag=0x4d554348;
constexpr size_t runningSceneOffset=0x110; // matched drawScene and setNextScene in this exact ELF
std::string report,modsDirectory;
constexpr int panelTag=0x4d554349;
constexpr int fadeTag=0x4d55434a;
void log(const char* text){
    __android_log_print(ANDROID_LOG_INFO,"MuchoSDK.Modern","%s",text);
    if(!report.empty())if(FILE* f=fopen(report.c_str(),"a")){fprintf(f,"%s\n",text);fclose(f);}
}
// CCSize has a non-trivial copy constructor. A trivial 2-float aggregate
// would return in s0/s1 instead of the indirect result buffer in x8.
struct Size {
    float w,h;
    Size(float a,float b):w(a),h(b){}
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
    Point (*worldAR)(void*,const Point&);
    Point (*localPoint)(void*,const Point&);
    void* (*fileSprite)(const char*);
    void* (*sliceFile)(const char*);
    void* (*sliceFrame)(const char*);
    void (*sliceSize)(void*,const Size&);
    void (*sliceColor)(void*,const unsigned char*);
    void (*spriteColor)(void*,const unsigned char*);
    void (*setScaleX)(void*,float);
    void (*setScaleY)(void*,float);
    void (*layerOpacity)(void*,unsigned char);
    void* (*textInput)(float,float,const char*,const char*,int,const char*);
    std::string (*inputString)(void*);
    void (*inputSetString)(void*,std::string);
} api{};
bool bound=false,failed=false,managerReady=false,styleReady=false,mainButtonReady=false,geometryReady=false,skinReady=false,searchReady=false;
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
bool bindSkin(void* h){
    return mainButtonReady
        &&sym(h,api.sliceFile,"_ZN7cocos2d9extension14CCScale9Sprite6createEPKc")
        &&sym(h,api.sliceFrame,"_ZN7cocos2d9extension14CCScale9Sprite25createWithSpriteFrameNameEPKc")
        &&sym(h,api.sliceSize,"_ZN7cocos2d9extension14CCScale9Sprite14setContentSizeERKNS_6CCSizeE")
        &&sym(h,api.sliceColor,"_ZN7cocos2d9extension14CCScale9Sprite8setColorERKNS_10_ccColor3BE")
        &&sym(h,api.fileSprite,"_ZN7cocos2d8CCSprite6createEPKc")
        &&sym(h,api.spriteColor,"_ZN7cocos2d8CCSprite8setColorERKNS_10_ccColor3BE")
        &&sym(h,api.setScaleX,"_ZN7cocos2d6CCNode9setScaleXEf")
        &&sym(h,api.setScaleY,"_ZN7cocos2d6CCNode9setScaleYEf");
}
bool bindSearch(void* h){
    return sym(h,api.textInput,"_ZN15CCTextInputNode6createEffPKcS1_iS1_")
        &&sym(h,api.inputString,"_ZN15CCTextInputNode9getStringEv")
        &&sym(h,api.inputSetString,"_ZN15CCTextInputNode9setStringENSt6__ndk112basic_stringIcNS0_11char_traitsIcEENS0_9allocatorIcEEEE");
}
enum class Request {None,Open,Close,Refresh};
using Filter=mucho::library::Filter;
enum class Workspace {Library,Runtime,Guide,Detail,Search};
Workspace workspace=Workspace::Library;
std::string selectedModule,query;
void* searchField=nullptr;
Filter filter=Filter::All;
bool restartNeeded=false;
Request request=Request::None;
void* managerOwner=nullptr;
void* motionMenu=nullptr;
void* fadeOwner=nullptr;
void* fadeCover=nullptr;
bool fadeSwitched=false,fadeReady=false;
using MotionClock=std::chrono::steady_clock;
MotionClock::time_point motionStart;
Request motionAfter=Request::None;
std::vector<void*> fadeLockedMenus;
void resetMotion(){
    motionMenu=nullptr;fadeOwner=nullptr;fadeCover=nullptr;fadeSwitched=false;
    motionAfter=Request::None;fadeLockedMenus.clear();
}
size_t page=0;
constexpr size_t pageSize=mucho::library_layout::pageSize;
bool descending=false;
std::vector<mucho::Mod> visibleMods;
std::vector<void*> disabledMenus;
void closeManager(void* layer){
    motionMenu=nullptr;searchField=nullptr;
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
void closeClick(void*,void*){
    if(workspace==Workspace::Guide||workspace==Workspace::Detail||workspace==Workspace::Search){workspace=Workspace::Library;request=Request::Refresh;}
    else request=Request::Close;
}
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
constexpr Click slots[]={toggleClick<0>,toggleClick<1>,toggleClick<2>,toggleClick<3>,toggleClick<4>};
struct RGB { unsigned char r,g,b; };
// MuchoCore Studio tokens (public/assets/mucho-design-system.css).
constexpr RGB backdrop{16,16,23}, frame{33,25,46}, border{60,53,74},
    listBG{16,16,23}, cardA{41,33,54}, cardB{33,25,46}, accent{186,156,238},
    selected{48,40,62}, white{243,240,248}, muted{194,187,206},
    green{159,198,170}, amber{231,194,132}, red{238,146,151}, inactive{41,33,54},
    subtle{153,144,168}, ink{23,18,31};
std::set<std::string> fileAssets;
bool assetsRead=false;
void readAssetIndex(){
    if(assetsRead)return;
    assetsRead=true;
    auto slash=report.find_last_of('/');
    if(slash==std::string::npos)return;
    std::ifstream file(report.substr(0,slash)+"/modern-gj-assets.txt");
    for(std::string line;std::getline(file,line);)fileAssets.insert(line);
}
bool hasFrame(const char* name){
    auto* cache=api.frameCache();
    return cache&&api.frameByName(cache,name);
}
bool hasFile(const char* name){
    readAssetIndex();
    return fileAssets.count(name)!=0;
}
void* originalSprite(const char* name){
    if(hasFrame(name))return api.frameSprite(name);
    if(hasFile(name))return api.fileSprite(name);
    return nullptr;
}
void* originalSlice(const char* name){
    if(hasFrame(name))return api.sliceFrame(name);
    if(hasFile(name))return api.sliceFile(name);
    return nullptr;
}
void* firstSlice(const char* const* names,size_t count){
    for(size_t i=0;i<count;++i)if(auto* node=originalSlice(names[i]))return node;
    return nullptr;
}
bool eq(RGB a,RGB b){return a.r==b.r&&a.g==b.g&&a.b==b.b;}
// These assets were visually checked in the exact installed GD 2.209 APK.
// GJ_square01 is brown, GJ_square04 is purple, square02b_001 is white.
// Use original neutral GD textures; never squash the nine-slice caps.
bool fitPanel(void* node,float w,float h){
    const Size source=api.contentSize(node);
    if(!std::isfinite(source.w)||!std::isfinite(source.h)||source.w<=0||source.h<=0)return false;
    float scale=std::min({1.f,w/(source.w*0.85f),h/(source.h*0.85f)});
    if(scale<=0||!std::isfinite(scale))return false;
    api.sliceSize(node,Size(w/scale,h/scale));
    api.scale(node,scale);
    return true;
}
void* skinPanel(void* parent,RGB c,float x,float y,float w,float h,int z=0,bool outer=false){
    if(w<=0||h<=0)return nullptr;
    auto* node=originalSlice(h<50?"square02b_small.png":"square02b_001.png");
    if(!node)node=originalSlice("square02b_001.png");
    if(!node||!fitPanel(node,w,h))return nullptr;
    const unsigned char rgb[]={c.r,c.g,c.b};
    api.sliceColor(node,rgb);
    api.position(node,x+w/2,y+h/2);
    if(parent)api.add(parent,node,z,0);
    if(outer&&parent){
        auto* rim=originalSlice("GJ_square07.png");
        if(rim&&fitPanel(rim,w,h)){
            const unsigned char line[]={159,140,191};
            api.sliceColor(rim,line);
            api.position(rim,x+w/2,y+h/2);
            api.add(parent,rim,z,0);
        }
    }
    return node;
}
void* skinRoot(Size win){
    // The solid base is only the underlay; the visible background is GD art.
    const unsigned char base[]={16,16,23,255};
    auto* panel=api.colorLayer(base,win.w,win.h);
    if(!panel)return nullptr;
    api.position(panel,0,0);
    const char* backgrounds[]={"GJ_gradientBG.png"};
    void* bg=nullptr;
    for(const char* name:backgrounds)if((bg=originalSprite(name)))break;
    if(bg){
        const auto& sz=api.contentSize(bg);
        if(sz.w>0&&sz.h>0&&std::isfinite(sz.w)&&std::isfinite(sz.h)){
            api.setScaleX(bg,win.w/sz.w);api.setScaleY(bg,win.h/sz.h);
            const unsigned char tint[]={42,34,59};api.spriteColor(bg,tint);
            api.position(bg,win.w/2,win.h/2);api.add(panel,bg,0,0);
            return panel;
        }
    }
    return panel; // Flat MuchoCore underlay if the stock gradient is unavailable.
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
void* buttonFace(RGB bg,RGB fg,const std::string& text,float w,float h,float scale){
    const bool primary=eq(bg,accent)||eq(bg,selected);
    const char* names[]={"GJ_button_04.png","GJ_button_05.png","GJ_button_01.png","GJ_button_02.png"};
    auto* node=firstSlice(names,4);
    if(!node)return nullptr;
    api.sliceSize(node,Size(w,h));
    const unsigned char tint[]={static_cast<unsigned char>(primary?165:83),static_cast<unsigned char>(primary?145:76),static_cast<unsigned char>(primary?218:114)};
    api.sliceColor(node,tint);
    // White text survives the original texture's baked shading.
    if(!text.empty()&&!labelAt(node,text,fg.r<80?white:fg,scale,w/2,h/2,w-8,false,true))return nullptr;
    return node;
}
bool styledButton(void* menu,void* layer,const std::string& text,RGB bg,RGB fg,float x,float y,float w,float h,float scale,Click click){
    auto* face=buttonFace(bg,fg,text,w,h,scale);
    if(!face)return false;
    auto* item=api.extraItem(face,nullptr,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
void* gameSprite(const char* name);
void libraryClick(void*,void*){workspace=Workspace::Library;request=Request::Refresh;}
void runtimeClick(void*,void*){workspace=Workspace::Runtime;request=Request::Refresh;}
void guideClick(void*,void*){workspace=Workspace::Guide;request=Request::Refresh;}
void allClick(void*,void*){workspace=Workspace::Library;filter=Filter::All;page=0;request=Request::Refresh;}
void enabledClick(void*,void*){workspace=Workspace::Library;filter=Filter::Enabled;page=0;request=Request::Refresh;}
void issuesClick(void*,void*){workspace=Workspace::Library;filter=Filter::Issues;page=0;request=Request::Refresh;}
void reloadClick(void*,void*){request=Request::Refresh;}
void sortClick(void*,void*){descending=!descending;page=0;request=Request::Refresh;}
void searchClick(void*,void*){if(searchReady){workspace=Workspace::Search;request=Request::Refresh;}}
void applySearch(void*,void*){
    if(searchField&&searchReady)query=mucho::library::cleanQuery(api.inputString(searchField));
    page=0;workspace=Workspace::Library;request=Request::Refresh;
}
void clearSearch(void*,void*){query.clear();page=0;workspace=Workspace::Library;request=Request::Refresh;}
void importHelp(void*,void*){guideClick(nullptr,nullptr);}
template<size_t I> void detailsClick(void*,void*){
    size_t idx=page*pageSize+I;
    if(idx>=visibleMods.size())return;
    selectedModule=visibleMods[idx].name;
    workspace=Workspace::Detail;request=Request::Refresh;
}
void detailToggle(void*,void*){
    if(mucho::toggle(selectedModule)){restartNeeded=true;log("MOD_TOGGLE_SAVED");}
    else log("MOD_TOGGLE_FAILED");
    request=Request::Refresh;
}
constexpr Click detailSlots[]={detailsClick<0>,detailsClick<1>,detailsClick<2>,detailsClick<3>,detailsClick<4>};
bool nativeIcon(void* parent,const char* texture,float x,float y,float width){
    auto* sprite=originalSprite(texture);
    if(!sprite)return false;
    const Size& sz=api.contentSize(sprite);
    if(!std::isfinite(sz.w)||!std::isfinite(sz.h)||sz.w<=0||sz.h<=0)return false;
    api.scale(sprite,width/std::max(sz.w,sz.h));
    api.position(sprite,x,y);api.add(parent,sprite,2,0);return true;
}
bool nativeAction(void* menu,void* layer,const char* texture,float x,float y,float width,Click click){
    auto* sprite=originalSprite(texture);
    if(!sprite)return false;
    const Size& sz=api.contentSize(sprite);
    if(!std::isfinite(sz.w)||!std::isfinite(sz.h)||sz.w<=0||sz.h<=0)return false;
    api.scale(sprite,width/std::max(sz.w,sz.h));
    auto* item=api.extraItem(sprite,nullptr,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
bool iconTab(void* menu,void* layer,const std::string& text,const char* icon,bool current,float x,float y,float w,float h,float u,Click click){
    auto* face=buttonFace(current?selected:inactive,white,"",w,h,0.3f*u);
    if(!face)return false;
    // Consistent icon gutter and text center, based on actual tab width.
    bool hasIcon=nativeIcon(face,icon,12*u,h/2,11*u);
    if(!labelAt(face,text,current?white:muted,0.30f*u,hasIcon?(w+18*u)/2:w/2,h/2,w-(hasIcon?27:8)*u,false,true))return false;
    auto* item=api.extraItem(face,nullptr,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
bool toolbarAction(void* menu,void* layer,const char* icon,const char* fallback,float x,float y,float u,Click click){
    auto* face=buttonFace(inactive,white,"",mucho::library_layout::toolW*u,mucho::library_layout::toolH*u,0.3f*u);
    if(!face)return false;
    if(!nativeIcon(face,icon,mucho::library_layout::toolW*u/2,mucho::library_layout::toolH*u/2,12*u)
       &&!labelAt(face,fallback,white,0.28f*u,mucho::library_layout::toolW*u/2,mucho::library_layout::toolH*u/2,(mucho::library_layout::toolW-5)*u,false,true))return false;
    auto* item=api.extraItem(face,nullptr,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
std::string runtimeState(const mucho::Mod& m){
    if(m.status=="ERROR")return "Load failed";
    if(m.status=="ACTIVE")return m.enabled?"Running":"Running / pending off";
    return m.enabled?"Pending start":"Disabled";
}
RGB runtimeColor(const mucho::Mod& m){
    return m.status=="ERROR"?red:(m.status=="ACTIVE"?green:(m.enabled?amber:subtle));
}
bool roundAction(void* menu,void* layer,const char* icon,const char* fallback,float x,float y,float width,Click click){
    auto* base=originalSprite("GJ_plainBtn_001.png");
    if(!base)return false;
    const auto& sz=api.contentSize(base);
    if(!std::isfinite(sz.w)||!std::isfinite(sz.h)||sz.w<=0||sz.h<=0)return false;
    // Native GD circle with a game glyph; text only if the glyph is unavailable.
    const unsigned char tint[]={186,156,238};api.spriteColor(base,tint);
    auto* glyph=originalSprite(icon);
    if(glyph){
        const auto& gs=api.contentSize(glyph);
        if(!std::isfinite(gs.w)||!std::isfinite(gs.h)||gs.w<=0||gs.h<=0)return false;
        api.scale(glyph,std::min(sz.w*0.58f/gs.w,sz.h*0.58f/gs.h));
        api.position(glyph,sz.w/2,sz.h/2);api.add(base,glyph,1,0);
    }else if(!labelAt(base,fallback,white,0.6f,sz.w/2,sz.h/2,sz.w*0.66f,false,true))return false;
    api.scale(base,width/std::max(sz.w,sz.h));
    auto* item=api.extraItem(base,nullptr,layer,{click,0});
    if(!item)return false;
    api.position(item,x,y);api.menuAdd(menu,item);return true;
}
bool openStyledManager(void* layer,Size win){
    if(!std::isfinite(win.w)||!std::isfinite(win.h)||win.w<160||win.h<100||win.w>10000||win.h>10000)return false;
    using namespace mucho::library_layout;
    auto all=mucho::mods();
    size_t enabledCount=0,errorCount=0,activeCount=0;
    bool pending=false;
    for(const auto& m:all){
        enabledCount+=m.enabled;errorCount+=m.status=="ERROR";activeCount+=m.status=="ACTIVE";
        pending|=(m.status=="ACTIVE"&&!m.enabled)||(m.status=="NEXT"&&m.enabled);
    }
    visibleMods=mucho::library::select(all,filter,query,descending);
    page=mucho::library::clampPage(page,visibleMods.size(),pageSize);
    auto* panel=skinRoot(win);
    auto* menu=api.menu();if(!panel||!menu)return false;
    api.position(menu,0,0);
    float u=std::min(win.w/480.f,win.h/270.f);
    float ox=(win.w-480*u)/2,oy=(win.h-270*u)/2;
    auto R=[&](RGB c,float x,float y,float w,float h,int z=0,bool outer=false){
        return skinPanel(panel,c,ox+x*u,oy+y*u,w*u,h*u,z,outer)!=nullptr;
    };
    auto L=[&](const std::string& t,RGB c,float scale,float x,float y,float max,bool left=false,bool head=false){
        return labelAt(panel,t,c,scale*u,ox+x*u,oy+y*u,max*u,left,head);
    };
    auto B=[&](const std::string& t,RGB c,RGB fg,float x,float y,float w,float h,float scale,Click cb){
        return styledButton(menu,layer,t,c,fg,ox+x*u,oy+y*u,w*u,h*u,scale*u,cb);
    };
    auto A=[&](const char* name,float x,float y,float width,Click cb){
        return nativeAction(menu,layer,name,ox+x*u,oy+y*u,width*u,cb);
    };
    auto C=[&](const char* name,const char* fallback,float x,float y,float width,Click cb){
        return roundAction(menu,layer,name,fallback,ox+x*u,oy+y*u,width*u,cb);
    };
    auto I=[&](const char* name,float x,float y,float width){
        return nativeIcon(panel,name,ox+x*u,oy+y*u,width*u);
    };
    // A central GD-style framed library, with a separate tab strip and side tools.
    // All painted surfaces are locally loaded stock nine-slice textures.
    if(!R(frame,frameX,frameY,frameW,frameH,0,true)
       ||!R(listBG,innerX,innerY,innerW,workspace==Workspace::Library?innerH:pageContentH,1)
       ||!L("MuchoSDK",white,0.44f,240,258,220,false,true))return false;
    if(!(A("GJ_arrow_03_001.png",sideLeft,tabY,24,closeClick)||C("GJ_arrow_03_001.png","<",sideLeft,tabY,24,closeClick)))return false;
    const bool library=workspace==Workspace::Library||workspace==Workspace::Search||workspace==Workspace::Detail;
    auto tab=[&](const std::string& title,const char* icon,bool current,float x,Click cb){
        return iconTab(menu,layer,title,icon,current,ox+x*u,oy+tabY*u,tabW*u,tabH*u,u,cb);
    };
    if(!tab("Installed","GJ_downloadsIcon_001.png",library&&filter==Filter::All,tabX(0),allClick)
       ||!tab("Enabled","GJ_checkOn_001.png",library&&filter==Filter::Enabled,tabX(1),enabledClick)
       ||!tab("Issues","GJ_infoIcon_001.png",library&&filter==Filter::Issues,tabX(2),issuesClick)
       ||!tab("Runtime","GJ_optionsBtn_001.png",workspace==Workspace::Runtime,tabX(3),runtimeClick))return false;
    // Help and refresh are useful on the library, not on every subpage.
    // Empty library already has a contextual install guide button.
    if(workspace==Workspace::Library){
        if(!all.empty()&&!(A("GJ_infoBtn_001.png",sideLeft,sideY(0),sideSize,guideClick)||C("GJ_infoIcon_001.png","?",sideLeft,sideY(0),sideSize,guideClick)))return false;
        if(!A("GJ_updateBtn_001.png",sideRight,sideY(0),sideSize,reloadClick))return false;
    }
    if(workspace==Workspace::Library){
        if(!R(cardB,innerX,toolbarY,innerW,toolbarH,1))return false;
        const bool canSort=visibleMods.size()>1,canClear=!query.empty();
        const std::size_t tools=static_cast<std::size_t>(canSort)+static_cast<std::size_t>(canClear);
        const float sw=compactSearchW(tools),sx=compactSearchX(tools);
        if(searchReady){
            if(!B(query.empty()?"Search mods":query,inactive,white,sx,toolY,sw,toolH,0.30f,searchClick))return false;
        }else if(!L("Local mods",white,0.44f,innerX+9,toolY,sw-12,true))return false;
        std::size_t i=0;
        auto tool=[&](const char* icon,const char* fallback,Click cb){
            return toolbarAction(menu,layer,icon,fallback,ox+compactToolX(tools,i++)*u,oy+toolY*u,u,cb);
        };
        if(canSort&&!tool("GJ_sortIcon_001.png",descending?"Z-A":"A-Z",sortClick))return false;
        if(canClear&&!tool("GJ_deleteIcon_001.png","X",clearSearch))return false;
        if(visibleMods.empty()){
            const bool emptyLibrary=all.empty()&&filter==Filter::All&&query.empty();
            if(!L(!query.empty()?"No matching mods":filter==Filter::All?"No mods installed":filter==Filter::Enabled?"No enabled mods":"No issues found",white,0.36f,240,emptyLibrary?128:116,300,false,true))return false;
            if(emptyLibrary){
                if(!L("Import a module from the launcher.",muted,0.49f,240,111,310)
                   ||!B("Install guide",selected,white,240,87,112,22,0.32f,importHelp))return false;
            }
        }
        for(size_t i=0;i<pageSize&&page*pageSize+i<visibleMods.size();++i){
            const auto& m=visibleMods[page*pageSize+i];
            float y=rowY(i);
            std::string name=m.title.empty()?m.name.substr(0,m.name.size()-3):m.title+" v"+m.version;
            if(!R(i%2?cardB:cardA,innerX+4,y,innerW-8,rowH-1,1)
               ||!L(name,white,0.40f,innerX+35,y+17,220,true,true)
               ||!L((m.author.empty()?"":m.author+" / ")+runtimeState(m),runtimeColor(m),0.43f,innerX+35,y+7,218,true)
               ||!B("View",inactive,white,388,y+rowH/2,49,20,0.32f,detailSlots[i])
               ||!(A(m.enabled?"GJ_checkOn_001.png":"GJ_checkOff_001.png",347,y+rowH/2,18,slots[i])
                    ||B(m.enabled?"On":"Off",m.enabled?selected:inactive,white,347,y+rowH/2,28,20,0.32f,slots[i])))return false;
            if(!I("GJ_downloadsIcon_001.png",innerX+15,y+rowH/2,18)
               &&!L("M",accent,0.44f,innerX+15,y+rowH/2,18,false,true))return false;
        }
        size_t pages=std::max<size_t>(1,(visibleMods.size()+pageSize-1)/pageSize);
        if(!visibleMods.empty()){
            if(!R(cardA,innerX,footerY,innerW,footerH,1)
               ||!L(std::to_string(visibleMods.size())+" mods",muted,0.42f,innerX+10,footerY+footerH/2,164,true))return false;
        }
        if(pages>1){
            if(!B("<",inactive,white,309,footerY+footerH/2,26,17,0.33f,prevClick)
               ||!L(std::to_string(page+1)+" / "+std::to_string(pages),white,0.42f,351,footerY+footerH/2,55)
               ||!B(">",inactive,white,394,footerY+footerH/2,26,17,0.33f,nextClick))return false;
        }
    }else if(workspace==Workspace::Search){
        if(!searchReady)return false;
        if(!L("Search local mods",white,0.44f,240,pageTitleY,300,false,true)
           ||!R(cardA,innerX+18,106,innerW-36,39,1)
           ||!B("Apply",selected,white,240,footerY+footerH/2,90,footerH-2,0.32f,applySearch))return false;
        auto* input=api.textInput(250*u,30*u,"Search Mods","Thonburi",24,"bigFont.fnt");
        if(!input){searchReady=false;workspace=Workspace::Library;return false;}
        api.position(input,ox+240*u,oy+125*u);
        if(!query.empty())api.inputSetString(input,query);
        api.add(panel,input,2,0);
        searchField=input;
    }else if(workspace==Workspace::Runtime){
        if(!L("MuchoSDK 0.7.0",white,0.40f,240,pageTitleY,300,false,true))return false;
        const char* captions[]={"Running","Enabled","Errors"};
        const std::string nums[]={std::to_string(activeCount),std::to_string(enabledCount),std::to_string(errorCount)};
        for(int i=0;i<3;i++){
            float x=statX(i);
            if(!R(cardA,x,statY,statW,statH,1)
               ||!L(nums[i],i==2&&errorCount?red:accent,0.74f,x+statW/2,statY+24,statW-12)
               ||!L(captions[i],white,0.46f,x+statW/2,statY+10,statW-12))return false;
        }
        const char* keys[]={"Game","ABI","Backend","Changes"};
        const std::string values[]={"Geometry Dash 2.209","ARM64 / Mucho ABI v1","Independent Cocos2d",pending||restartNeeded?"Restart required":"No pending changes"};
        for(int i=0;i<4;i++){
            float y=infoY(i);
            if(!R(i%2?cardB:cardA,innerX+pagePad,y,innerW-2*pagePad,infoH,1)
               ||!L(keys[i],muted,0.48f,innerX+pagePad+8,y+infoH/2,110,true)
               ||!L(values[i],i==3&&(pending||restartNeeded)?amber:white,0.49f,innerX+pagePad+120,y+infoH/2,innerW-2*pagePad-130,true))return false;
        }
        // Issues is already a top-level tab.
    }else if(workspace==Workspace::Guide){
        if(!L("Install local mods",white,0.44f,240,pageTitleY,302,false,true))return false;
        const char* titles[]={"Open the launcher","Import a module","Enable and restart"};
        const char* desc[]={"Select Mods in the MuchoSDK app.","Choose a trusted .mucho or ARM64 .so.","Enable it here and restart the hosted game."};
        for(int i=0;i<3;i++){
            float y=guideY(i);
            if(!R(cardA,innerX+pagePad,y,innerW-2*pagePad,guideH,1)
               ||!L(std::to_string(i+1),accent,0.50f,innerX+pagePad+16,y+guideH/2,24,false,true)
               ||!L(titles[i],white,0.37f,innerX+pagePad+35,y+guideH-11,innerW-2*pagePad-45,true,true)
               ||!L(desc[i],muted,0.46f,innerX+pagePad+35,y+10,innerW-2*pagePad-45,true))return false;
        }
        // The top back arrow returns to the library.
    }else{
        auto it=std::find_if(all.begin(),all.end(),[](const mucho::Mod& m){return m.name==selectedModule;});
        if(!L("Module details",white,0.40f,240,pageTitleY,300,false,true))return false;
        if(it==all.end()){
            if(!L("Module no longer installed",white,0.63f,240,128,304,false,true))return false;
        }else{
            const auto& m=*it;
            if(!L(m.title.empty()?m.name:m.title+" v"+m.version,white,0.44f,240,167,300,false,true)
               ||!R(cardA,innerX+4,63,innerW-8,84,1)
               ||!L("Runtime",muted,0.47f,innerX+15,129,102,true)
               ||!L(runtimeState(m),runtimeColor(m),0.50f,innerX+120,129,178,true)
               ||!L("Requested",muted,0.47f,innerX+15,105,102,true)
               ||!L(m.enabled?"Enabled":"Disabled",white,0.50f,innerX+120,105,178,true)
               ||!L(m.author.empty()?"ABI":"Author",muted,0.47f,innerX+15,81,102,true)
               ||!L(m.author.empty()?"ARM64 / Mucho ABI v1":m.author,white,0.50f,innerX+120,81,178,true)
               ||!B(m.enabled?"Disable":"Enable",selected,white,240,footerY+footerH/2,110,footerH-2,0.32f,detailToggle))return false;
        }
    }
    if((pending||restartNeeded)&&!L("Restart required",amber,0.40f,240,8,180))return false;
    api.add(panel,menu,3,0);
    void* children=api.children(layer);
    if(children){unsigned n=api.count(children);for(unsigned i=0;i<n&&i<256;++i){
        auto* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&api.enabled(child)){disabledMenus.push_back(child);api.setEnabled(child,false);}
    }}
    api.add(layer,panel,200,panelTag);
    managerOwner=layer;motionMenu=menu;
    log("MOD_MANAGER_FRAMED_GJ_OPENED");return true;
}
bool openManager(void* layer,Size win){
    if(styleReady&&skinReady&&openStyledManager(layer,win))return true;
    log("MOD_MANAGER_GJ_SKIN_UNAVAILABLE");
    // Never silently switch to the old custom-painted rectangles.
    auto* popup=api.alert(nullptr,"MuchoSDK",std::string("Original GD UI resources could not be loaded.\nUse the launcher Mods tab for now.\nSee Last hosted session report."),"OK",nullptr);
    if(popup)api.show(popup);
    return popup!=nullptr;
}
void lockStockForFade(void* layer){
    auto* children=api.children(layer);if(!children)return;
    for(unsigned i=0;i<api.count(children)&&i<256;++i){
        auto* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&api.enabled(child)){
            fadeLockedMenus.push_back(child);api.setEnabled(child,false);
        }
    }
}
void unlockStockForFade(void* layer){
    auto* children=api.children(layer);
    if(children)for(unsigned i=0;i<api.count(children)&&i<256;++i){
        auto* child=api.at(children,i);
        if(exactType(child,api.ccMenuVtable)&&std::find(fadeLockedMenus.begin(),fadeLockedMenus.end(),child)!=fadeLockedMenus.end())
            api.setEnabled(child,true);
    }
    fadeLockedMenus.clear();
}
bool rebuildManager(void* layer,void* director){
    if(managerOwner==layer)closeManager(layer);
    if(!openManager(layer,api.size(director))){log("MOD_MANAGER_BUILD_FAILED");return false;}
    return managerOwner==layer&&motionMenu;
}
bool startFade(void* layer,void* director,Request action){
    if(!fadeReady||!styleReady||!skinReady)return false;
    const Size win=api.size(director);
    if(!std::isfinite(win.w)||!std::isfinite(win.h)||win.w<100||win.h<100)return false;
    const unsigned char black[]={0,0,0,0};
    auto* cover=api.colorLayer(black,win.w,win.h);
    if(!cover)return false;
    api.position(cover,0,0);
    api.add(layer,cover,300,fadeTag);
    fadeCover=cover;fadeOwner=layer;fadeSwitched=false;motionAfter=action;
    motionStart=MotionClock::now();
    if(motionMenu)api.setEnabled(motionMenu,false);
    lockStockForFade(layer);
    return true;
}
bool handleManagerMotion(void* layer,void* director){
    if(fadeOwner&&fadeOwner!=layer){
        resetMotion();request=Request::None;
    }
    if(managerOwner!=layer){
        managerOwner=nullptr;motionMenu=nullptr;searchField=nullptr;disabledMenus.clear();
    }else if(!api.byTag(layer,panelTag)){
        closeManager(layer);
    }
    if(fadeOwner==layer){
        request=Request::None;
        if(!fadeCover||api.byTag(layer,fadeTag)!=fadeCover){
            unlockStockForFade(layer);
            if(motionMenu)api.setEnabled(motionMenu,true);
            fadeCover=nullptr;fadeOwner=nullptr;motionAfter=Request::None;return true;
        }
        double elapsed=std::chrono::duration<double>(MotionClock::now()-motionStart).count();
        if(!fadeSwitched&&elapsed>=mucho::motion::midpoint){
            api.layerOpacity(fadeCover,255);
            if(motionAfter==Request::Open){
                unlockStockForFade(layer);
                if(rebuildManager(layer,director)&&motionMenu)api.setEnabled(motionMenu,false);
                else lockStockForFade(layer);
            }else{
                if(managerOwner==layer)closeManager(layer);
                lockStockForFade(layer);
            }
            fadeSwitched=true;
            motionStart=MotionClock::now()-std::chrono::duration_cast<MotionClock::duration>(std::chrono::duration<double>(mucho::motion::midpoint));
            return true;
        }
        api.layerOpacity(fadeCover,mucho::motion::opacity(elapsed));
        if(elapsed<mucho::motion::total)return true;
        api.remove(layer,fadeTag,true);fadeCover=nullptr;fadeOwner=nullptr;
        motionAfter=Request::None;fadeSwitched=false;
        unlockStockForFade(layer);
        if(motionMenu)api.setEnabled(motionMenu,true);
        log("MOD_MANAGER_FADE_FINISHED");return true;
    }
    if(request==Request::None)return false;
    auto action=request;request=Request::None;
    if(action==Request::Close){
        if(managerOwner==layer&&!startFade(layer,director,action))closeManager(layer);
        return true;
    }
    if(action==Request::Open&&managerOwner!=layer&&startFade(layer,director,action))return true;
    // Geode switches tabs directly, without sliding or scaling the UI.
    rebuildManager(layer,director);return true;
}
void opened(void*,void*){

    if(managerReady){request=Request::Open;page=0;filter=Filter::All;workspace=Workspace::Library;selectedModule.clear();query.clear();return;}

    log("NATIVE_MENU_CLICKED");
    auto* popup=api.alert(nullptr,"MuchoSDK",std::string("Independent ARM64 host\nNative Cocos2d interface\nGD 2.209 | Preview 0.7.0\nManager symbols unavailable"),"Close",nullptr);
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
void* gameSprite(const char* name){
    if(!mainButtonReady)return nullptr;
    auto* cache=api.frameCache();
    return cache&&api.frameByName(cache,name)?api.frameSprite(name):nullptr;
}
void* makeMainButton(void* layer,float desiredWidth){
    if(!std::isfinite(desiredWidth)||desiredWidth<10||desiredWidth>120)return nullptr;
    auto* sprite=gameSprite("GJ_plainBtn_001.png");
    auto* logo=api.label("M","bigFont.fnt");
    if(!sprite||!logo)return nullptr;
    const Size& base=api.contentSize(sprite);const Size& glyph=api.contentSize(logo);
    if(!std::isfinite(base.w)||!std::isfinite(base.h)||!std::isfinite(glyph.w)||!std::isfinite(glyph.h)
       ||base.w<8||base.h<8||base.w>1024||base.h>1024||glyph.w<=0||glyph.h<=0)return nullptr;
    // Match the native row width, scaling the sprite before creating the menu item.
    // CCMenuItemSpriteExtra::init uses the sprite's scaled dimensions for its hitbox.
    api.scale(logo,std::min(base.w*0.64f/glyph.w,base.h*0.64f/glyph.h));
    api.position(logo,base.w/2,base.h*0.53f);
    if(styleReady){const unsigned char brand[]={186,156,238};api.labelColor(logo,brand);}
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
        managerReady=bindManager(h);
        fadeReady=managerReady&&sym(h,api.layerOpacity,"_ZN7cocos2d12CCLayerColor10setOpacityEh");
        log(fadeReady?"GD_FADE_OPACITY_READY":"GD_FADE_OPACITY_UNAVAILABLE");
        if(managerReady){mucho::configure(modsDirectory,fingerprint,h);log("MOD_MANAGER_SYMBOLS_READY");styleReady=bindStyle(h);log(styleReady?"MOD_MANAGER_STYLE_READY":"MOD_MANAGER_STYLE_UNAVAILABLE");skinReady=styleReady&&bindSkin(h);log(skinReady?"GJ_SKIN_SYMBOLS_READY":"GJ_SKIN_SYMBOLS_UNAVAILABLE");searchReady=skinReady&&bindSearch(h);log(searchReady?"MOD_SEARCH_SYMBOLS_READY":"MOD_SEARCH_SYMBOLS_UNAVAILABLE");}
    }
    void* director=api.director();if(!director)return;
    void* scene=nullptr;memcpy(&scene,static_cast<char*>(director)+runningSceneOffset,sizeof(scene));
    if(!exactType(scene,api.sceneVtable)){
        resetMotion();managerOwner=nullptr;searchField=nullptr;disabledMenus.clear();request=Request::None;return;
    }
    void* children=api.children(scene);if(!children)return;
    unsigned n=api.count(children);if(n>256)return;
    for(unsigned i=0;i<n;++i){
        void* layer=api.at(children,i);
        if(!exactType(layer,api.menuVtable))continue;
        if(managerReady&&handleManagerMotion(layer,director))return;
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
    // A scene without a MenuLayer must never retain pointers into old UI.
    resetMotion();managerOwner=nullptr;searchField=nullptr;disabledMenus.clear();request=Request::None;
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
