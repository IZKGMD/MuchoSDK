/* GD 1.81 ARMv7 native UI, bound only for the audited build20 engine.
 * Runs on guest GL thread. No ARM64 pointers, engine writes or inline hooks. */
#include <stdint.h>
#include <dlfcn.h>
typedef struct {float w,h;} Size;
typedef struct {void (*fn)(void*,void*); uint32_t adjustment;} Selector;
_Static_assert(sizeof(void*)==4 && sizeof(Selector)==8,"ARM EABI member pointer");
static struct {
    void* (*director)(void);
    void (*size)(Size*,void*); /* nontrivial C++ CCSize: hidden result in r0 */
    void* (*children)(void*);
    unsigned (*count)(void*);
    void* (*at)(void*,unsigned);
    void* (*byTag)(void*,int);
    void* (*label)(const char*,const char*);
    void* (*item)(void*,void*,Selector);
    void* (*menu)(void);
    void (*menuAdd)(void*,void*);
    void (*scale)(void*,float);
    void (*position)(void*,float,float);
    void (*add)(void*,void*,int,int);
    void* (*color)(const unsigned char*,float,float);
    void (*remove)(void*,int,_Bool);
    _Bool (*enabled)(void*);
    void (*enable)(void*,_Bool);
    void* sceneTable;
    void* layerTable;
    void* menuTable;
} a;
/* The archive is mapped by bionic with a private linker handle. Looking up
 * RTLD_DEFAULT from the new module need not include the original engine.
 * NOLOAD explicitly forbids mapping a second copy of the engine. */
static void* engine;
#define B(field,name,id) do { a.field=(__typeof__(a.field))dlsym(engine,name); if(!a.field)return -(100+id); } while(0)
static int bind(void) {
    engine=dlopen("libcocos2dcpp.so",RTLD_NOW|RTLD_NOLOAD);
    if(!engine)return -100;
    B(director,"_ZN7cocos2d10CCDirector14sharedDirectorEv",1);
    B(size,"_ZN7cocos2d10CCDirector10getWinSizeEv",2);
    B(children,"_ZN7cocos2d6CCNode11getChildrenEv",3);
    B(count,"_ZNK7cocos2d7CCArray5countEv",4);
    B(at,"_ZN7cocos2d7CCArray13objectAtIndexEj",5);
    B(byTag,"_ZN7cocos2d6CCNode13getChildByTagEi",6);
    B(label,"_ZN7cocos2d13CCLabelBMFont6createEPKcS2_",7);
    B(item,"_ZN7cocos2d15CCMenuItemLabel6createEPNS_6CCNodeEPNS_8CCObjectEMS3_FvS4_E",8);
    B(menu,"_ZN7cocos2d6CCMenu6createEv",9);
    B(menuAdd,"_ZN7cocos2d6CCMenu8addChildEPNS_6CCNodeE",10);
    B(scale,"_ZN7cocos2d6CCNode8setScaleEf",11);
    B(position,"_ZN7cocos2d6CCNode11setPositionEff",12);
    B(add,"_ZN7cocos2d6CCNode8addChildEPS0_ii",13);
    B(color,"_ZN7cocos2d12CCLayerColor6createERKNS_10_ccColor4BEff",14);
    B(remove,"_ZN7cocos2d6CCNode16removeChildByTagEib",15);
    B(enabled,"_ZN7cocos2d6CCMenu9isEnabledEv",16);
    B(enable,"_ZN7cocos2d6CCMenu10setEnabledEb",17);
    B(sceneTable,"_ZTVN7cocos2d7CCSceneE",18);
    B(layerTable,"_ZTV9MenuLayer",19);
    B(menuTable,"_ZTVN7cocos2d6CCMenuE",20);
    return 1;
}
enum { BUTTON=0x4d554348, PANEL=0x4d554349 };
static int bound,request,broken;
static void* owner;
static void* locked[32];
static unsigned lockedCount;
static int type(void* node,void* table) {return node && *(void**)node==(char*)table+8;}
static void openClick(void* self,void* sender){(void)self;(void)sender;request=1;}
static void closeClick(void* self,void* sender){(void)self;(void)sender;request=2;}
static void* menuLayer(void* dir) {
    /* build20: setNextScene stores next scene at +0xa4 into +0xa0;
     * drawScene visits the scene at +0xa0. No other engine fingerprint allowed. */
    void* scene=*(void**)((char*)dir+0xa0);
    if(!type(scene,a.sceneTable))return 0;
    void* kids=a.children(scene);
    if(!kids)return 0;
    unsigned n=a.count(kids);
    if(n>128)return 0;
    for(unsigned i=0;i<n;i++){void* child=a.at(kids,i);if(type(child,a.layerTable))return child;}
    return 0;
}
static void* button(void* target,const char* caption,float x,float y,float scale,void(*click)(void*,void*)){
    void* label=a.label(caption,"goldFont.fnt");
    if(!label)return 0;
    Selector selector={click,0};
    void* item=a.item(label,target,selector);
    if(!item)return 0;
    void* menu=a.menu();
    if(!menu)return 0;
    a.scale(item,scale);
    a.position(item,x,y);
    a.position(menu,0,0);
    a.menuAdd(menu,item);
    return menu;
}
static int label(void* parent,const char* msg,float x,float y,float scale){
    void* l=a.label(msg,"bigFont.fnt");
    if(!l)return 0;
    a.scale(l,scale);a.position(l,x,y);a.add(parent,l,1,0);return 1;
}
static int openPanel(void* layer,Size win){
    static const unsigned char background[]={16,16,23,255},surface[]={33,25,46,255};
    void* panel=a.color(background,win.w,win.h);
    void* card=a.color(surface,win.w*0.78f,win.h*0.76f);
    if(!panel||!card)return 0;
    a.position(panel,0,0);a.position(card,win.w*0.11f,win.h*0.12f);
    a.add(panel,card,0,0);
    if(!label(panel,"MuchoSDK",win.w*0.5f,win.h*0.75f,0.8f)||
       !label(panel,"ARM32 Runtime",win.w*0.5f,win.h*0.58f,0.5f)||
       !label(panel,"GD 1.81  |  Native UI preview",win.w*0.5f,win.h*0.43f,0.35f)||
       !label(panel,"Mod library coming next",win.w*0.5f,win.h*0.33f,0.35f))return 0;
    void* close=button(layer,"Close",win.w*0.5f,win.h*0.20f,0.55f,closeClick);
    if(!close)return 0;
    a.add(panel,close,2,0);
    /* Bound the number of menus before disabling any. */
    void* kids=a.children(layer);unsigned n=kids?a.count(kids):0;
    if(n>128)return 0;
    lockedCount=0;
    for(unsigned i=0;i<n;i++){
        void* c=a.at(kids,i);
        if(type(c,a.menuTable)&&a.enabled(c)){
            if(lockedCount==32){lockedCount=0;return 0;}
            locked[lockedCount++]=c;
        }
    }
    for(unsigned i=0;i<lockedCount;i++)a.enable(locked[i],0);
    a.add(layer,panel,1001,PANEL);
    return 1;
}
static void closePanel(void* layer){
    if(a.byTag(layer,PANEL))a.remove(layer,PANEL,1);
    void* kids=a.children(layer);unsigned n=kids?a.count(kids):0;
    if(n<=128)for(unsigned i=0;i<n;i++){
        void* c=a.at(kids,i);
        for(unsigned k=0;k<lockedCount;k++)if(c==locked[k]&&type(c,a.menuTable))a.enable(c,1);
    }
    lockedCount=0;
}
__attribute__((visibility("default"))) int JNI_OnLoad(void* vm,void* reserved){
    (void)vm;(void)reserved;return 0x00010006;
}
/* Java bridge is defined only in the guest's staged DEX. Armbat registers it
 * after dynamic loading. Return codes are captured by the host diagnostics. */
__attribute__((visibility("default"))) int Java_space_muchogdps_legacy_GuestUi_tick(void* env,void* cls){
    (void)env;(void)cls;
    if(broken)return -1;
    if(!bound){int result=bind();if(result!=1){broken=1;return result;}bound=1;}
    void* dir=a.director();if(!dir)return 0;
    void* layer=menuLayer(dir);
    if(layer!=owner){owner=layer;request=0;lockedCount=0;}
    if(!layer)return 0;
    Size win;a.size(&win,dir);
    if(!(win.w>=200&&win.w<=4096&&win.h>=100&&win.h<=4096))return 0;
    if(!a.byTag(layer,BUTTON)){
        void* menu=button(layer,"MuchoSDK",win.w-63,win.h-22,0.42f,openClick);
        if(!menu){broken=1;return -2;}
        a.add(layer,menu,1000,BUTTON);return 1;
    }
    if(request==1){request=0;if(!a.byTag(layer,PANEL))return openPanel(layer,win)?2:-3;}
    if(request==2){request=0;closePanel(layer);return 3;}
    return 0;
}
