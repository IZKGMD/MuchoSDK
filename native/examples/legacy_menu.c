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
    const Size* (*contentSize)(void*);
    void (*labelColor)(void*,const unsigned char*);
    void* (*slice)(const char*);
    void (*sliceSize)(void*,const Size*);
    void (*sliceColor)(void*,const unsigned char*);
    void* (*sprite)(const char*);
    void* (*frameCache)(void);
    void* (*frameByName)(void*,const char*);
    void* (*frameSprite)(const char*);
    void (*spriteColor)(void*,const unsigned char*);
    void (*scaleX)(void*,float);
    void (*scaleY)(void*,float);
    void* (*extraItem)(void*,void*,void*,Selector);
    void (*opacity)(void*,unsigned char);
    void* sceneTable;
    void* layerTable;
    void* menuTable;
} a;
/* The archive is mapped by bionic with a private linker handle. Looking up
 * RTLD_DEFAULT from the new module need not include the original engine.
 * NOLOAD explicitly forbids mapping a second copy of the engine. */
static void* engine;
#define B(field,name,id) do { a.field=(__typeof__(a.field))dlsym(engine,name); if(!a.field)return -(100+id); } while(0)
static int skinReady,iconReady;
#define OPT(field,name) (a.field=(__typeof__(a.field))dlsym(engine,name))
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
    skinReady=OPT(contentSize,"_ZNK7cocos2d6CCNode14getContentSizeEv")
        && OPT(labelColor,"_ZN7cocos2d13CCLabelBMFont8setColorERKNS_10_ccColor3BE")
        && OPT(slice,"_ZN7cocos2d9extension14CCScale9Sprite6createEPKc")
        && OPT(sliceSize,"_ZN7cocos2d9extension14CCScale9Sprite14setContentSizeERKNS_6CCSizeE")
        && OPT(sliceColor,"_ZN7cocos2d9extension14CCScale9Sprite8setColorERKNS_10_ccColor3BE")
        && OPT(sprite,"_ZN7cocos2d8CCSprite6createEPKc")
        && OPT(spriteColor,"_ZN7cocos2d8CCSprite8setColorERKNS_10_ccColor3BE")
        && OPT(scaleX,"_ZN7cocos2d6CCNode9setScaleXEf")
        && OPT(scaleY,"_ZN7cocos2d6CCNode9setScaleYEf")
        && OPT(extraItem,"_ZN21CCMenuItemSpriteExtra6createEPN7cocos2d6CCNodeES2_PNS0_8CCObjectEMS3_FvS4_E");
    iconReady=skinReady && OPT(frameCache,"_ZN7cocos2d18CCSpriteFrameCache22sharedSpriteFrameCacheEv")
        && OPT(frameByName,"_ZN7cocos2d18CCSpriteFrameCache17spriteFrameByNameEPKc")
        && OPT(frameSprite,"_ZN7cocos2d8CCSprite25createWithSpriteFrameNameEPKc");
    OPT(opacity,"_ZN7cocos2d12CCLayerColor10setOpacityEh");
    return 1;
}
enum { BUTTON=0x4d554348, PANEL=0x4d554349, FADE=0x4d55434a };
static int bound,request,broken,workspace,fadeStep,fadeAction;
static void* panelMenu;
static void* owner;
static void* locked[32];
static unsigned lockedCount;
static int type(void* node,void* table) {return node && *(void**)node==(char*)table+8;}
static void openClick(void* self,void* sender){(void)self;(void)sender;workspace=0;request=1;}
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
/* Same 480x270 design grid and palette as the 2.209 Studio manager.
 * GD 1.81 has square02b_001.png, but not the newer square02b_small/GJ_square07.
 * Use the original neutral nine-slice texture, not modern-only assets. */
typedef struct {unsigned char r,g,b;} RGB;
static const RGB bg={16,16,23},frame={33,25,46},cardA={41,33,54},cardB={33,25,46},
    accent={186,156,238},selected={48,40,62},white={243,240,248},muted={194,187,206},green={159,198,170};
static float minf(float x,float y){return x<y?x:y;}
static float maxf(float x,float y){return x>y?x:y;}
static int validSize(const Size* z){return z&&z->w>0&&z->w<10000&&z->h>0&&z->h<10000;}
static void* surface(RGB c,float w,float h){
    if(w<=0||h<=0)return 0;
    if(skinReady){
        void* n=a.slice("square02b_001.png");
        if(n){
            const Size* z=a.contentSize(n);
            if(validSize(z)){
                float scale=minf(1,minf(w/(z->w*0.85f),h/(z->h*0.85f)));
                Size size={w/scale,h/scale};
                a.sliceSize(n,&size);a.sliceColor(n,(const unsigned char*)&c);a.scale(n,scale);
                return n;
            }
        }
    }
    return 0;
}
typedef struct {void* panel;void* menu;void* layer;float u,ox,oy;} Layout;
static int rect(Layout* l,RGB c,float x,float y,float w,float h,int z){
    void* n=surface(c,w*l->u,h*l->u);
    if(n)a.position(n,l->ox+(x+w/2)*l->u,l->oy+(y+h/2)*l->u);
    else{
        unsigned char rgba[]={c.r,c.g,c.b,255};n=a.color(rgba,w*l->u,h*l->u);
        if(!n)return 0;
        a.position(n,l->ox+x*l->u,l->oy+y*l->u);
    }
    a.add(l->panel,n,z,0);return 1;
}
static int textAt(void* parent,const char* msg,RGB c,float x,float y,float scale,float maxWidth,int left,int heading){
    void* n=a.label(msg,heading?"bigFont.fnt":"chatFont.fnt");
    if(!n)return 0;
    if(skinReady){
        const Size* z=a.contentSize(n);
        if(validSize(z)){scale=minf(scale,maxWidth/z->w);if(left)x+=z->w*scale/2;}
        a.labelColor(n,(const unsigned char*)&c);
    }
    a.scale(n,scale);a.position(n,x,y);a.add(parent,n,2,0);return 1;
}
static int txt(Layout* l,const char* msg,RGB c,float x,float y,float scale,float maxWidth,int left,int heading){
    return textAt(l->panel,msg,c,l->ox+x*l->u,l->oy+y*l->u,scale*l->u,maxWidth*l->u,left,heading);
}
typedef void(*Click)(void*,void*);
static int control(Layout* l,const char* caption,RGB tint,float x,float y,float w,float h,Click cb){
    Selector sel={cb,0};void* item=0;
    if(skinReady){
        void* face=a.slice("GJ_button_04.png");
        if(face){
            Size z={w*l->u,h*l->u};
            a.sliceSize(face,&z);a.sliceColor(face,(const unsigned char*)&tint);
            if(textAt(face,caption,white,z.w/2,z.h/2,0.32f*l->u,z.w-6*l->u,0,1))
                item=a.extraItem(face,0,l->layer,sel);
        }
    }
    if(!item){
        void* n=a.label(caption,"goldFont.fnt");if(!n)return 0;
        a.scale(n,0.30f*l->u);item=a.item(n,l->layer,sel);
        if(!item)return 0;
    }
    a.position(item,l->ox+x*l->u,l->oy+y*l->u);a.menuAdd(l->menu,item);return 1;
}
static void* frameSprite(const char* name){
    if(!iconReady)return 0;
    void* cache=a.frameCache();
    return cache&&a.frameByName(cache,name)?a.frameSprite(name):0;
}
static int iconControl(Layout* l,const char* name,const char* fallback,float x,float y,float width,Click cb){
    void* sprite=frameSprite(name);
    if(sprite){
        const Size* z=a.contentSize(sprite);
        if(validSize(z)){
            a.scale(sprite,width*l->u/maxf(z->w,z->h));
            Selector sel={cb,0};void* item=a.extraItem(sprite,0,l->layer,sel);
            if(item){a.position(item,l->ox+x*l->u,l->oy+y*l->u);a.menuAdd(l->menu,item);return 1;}
        }
    }
    return control(l,fallback,selected,x,y,width,width,cb);
}
static void page0(void* a0,void* b0){(void)a0;(void)b0;workspace=0;request=3;}
static void page1(void* a0,void* b0){(void)a0;(void)b0;workspace=1;request=3;}
static void page2(void* a0,void* b0){(void)a0;(void)b0;workspace=2;request=3;}
static void page3(void* a0,void* b0){(void)a0;(void)b0;workspace=3;request=3;}
static void guide(void* a0,void* b0){(void)a0;(void)b0;workspace=4;request=3;}
static void back(void* a0,void* b0){(void)a0;(void)b0;if(workspace==4){workspace=0;request=3;}else request=2;}
static void refresh(void* a0,void* b0){(void)a0;(void)b0;request=3;}
static int lockStock(void* layer){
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
    return 1;
}
static int openPanel(void* layer,Size win){
    const unsigned char background[]={16,16,23,255};
    void* panel=a.color(background,win.w,win.h),* menu=a.menu();
    if(!panel||!menu)return 0;
    a.position(panel,0,0);a.position(menu,0,0);
    float u=minf(win.w/480,win.h/270);
    Layout l={panel,menu,layer,u,(win.w-480*u)/2,(win.h-270*u)/2};
    if(skinReady){
        void* gradient=a.sprite("GJ_gradientBG.png");
        if(gradient){
            const Size* z=a.contentSize(gradient);
            if(validSize(z)){
                const unsigned char tint[]={42,34,59};
                a.scaleX(gradient,win.w/z->w);a.scaleY(gradient,win.h/z->h);
                a.spriteColor(gradient,tint);a.position(gradient,win.w/2,win.h/2);a.add(panel,gradient,0,0);
            }
        }
    }
    if(!rect(&l,frame,48,14,384,232,1)||!rect(&l,bg,57,45,366,workspace<3?141:170,2)
       ||!txt(&l,"MuchoSDK",white,240,258,0.44f,220,0,1))return 0;
    const char* tabs[]={"Installed","Enabled","Issues","Runtime"};
    Click clicks[]={page0,page1,page2,page3};
    for(int i=0;i<4;i++)
        if(!control(&l,tabs[i],workspace==i?accent:cardA,103.125f+i*90.25f,227.5f,87.25f,17,clicks[i]))return 0;
    if(!iconControl(&l,"GJ_arrow_03_001.png","<",24,227.5f,24,back))return 0;
    if(workspace<3){
        const char* empty[]={"No mods installed","No enabled mods","No mod issues"};
        if(!rect(&l,cardB,57,190,366,25,2)
           ||!txt(&l,"Local mods",white,240,202.5f,0.44f,330,0,1)
           ||!txt(&l,empty[workspace],white,240,128,0.36f,300,0,1))return 0;
        if(workspace==0){
            if(!txt(&l,"ARM32 package loader not available yet.",muted,240,111,0.49f,310,0,0)
                ||!control(&l,"Guide",selected,240,87,112,22,guide))return 0;
        }
        if(!iconControl(&l,"GJ_updateBtn_001.png","R",456,32,25,refresh))return 0;
    }else if(workspace==3){
        if(!txt(&l,"MuchoSDK 0.9.2",white,240,201,0.40f,300,0,1))return 0;
        const char* captions[]={"Runtime","Native UI","Mod loader"};
        const char* values[]={"ARM32","Active","Preview"};
        for(int i=0;i<3;i++){
            float x=65+i*118.0f;
            if(!rect(&l,cardA,x,151,112,35,2)||!txt(&l,values[i],i==1?green:accent,x+56,175,0.44f,100,0,1)
               ||!txt(&l,captions[i],white,x+56,161,0.46f,100,0,0))return 0;
        }
        const char* keys[]={"Game","ABI","Backend","Engine"};
        const char* data[]={"Geometry Dash 1.81","ARMv7 / 32-bit guest","Integrated Armbat","Cocos2d-x 2.2.3"};
        for(int i=0;i<4;i++){
            float y=123-i*23.0f;
            if(!rect(&l,i%2?cardB:cardA,65,y,350,20,2)
               ||!txt(&l,keys[i],muted,73,y+10,0.48f,104,1,0)
               ||!txt(&l,data[i],white,185,y+10,0.49f,220,1,0))return 0;
        }
    }else{
        if(!txt(&l,"Legacy mod support",white,240,201,0.44f,302,0,1))return 0;
        const char* titles[]={"Native runtime","Separate ARM32 ABI","Local packages"};
        const char* desc[]={"Game and native UI are running.","ARM64 mods cannot run in this guest.","ARM32 package import is not available yet."};
        for(int i=0;i<3;i++){
            float y=145-i*44.0f;
            if(!rect(&l,cardA,65,y,350,38,2)||!txt(&l,titles[i],white,83,y+26,0.37f,314,1,1)
               ||!txt(&l,desc[i],muted,83,y+10,0.46f,314,1,0))return 0;
        }
    }
    a.add(panel,menu,4,0);
    if(!lockStock(layer))return 0;
    a.add(layer,panel,1001,PANEL);panelMenu=menu;
    return 1;
}
static void closePanel(void* layer){
    if(a.byTag(layer,PANEL))a.remove(layer,PANEL,1);
    void* kids=a.children(layer);unsigned n=kids?a.count(kids):0;
    if(n<=128)for(unsigned i=0;i<n;i++){
        void* c=a.at(kids,i);
        for(unsigned k=0;k<lockedCount;k++)if(c==locked[k]&&type(c,a.menuTable))a.enable(c,1);
    }
    lockedCount=0;panelMenu=0;
}
static void* mainMenu(void* layer,Size win){
    void* base=frameSprite("d_circle_02_001.png");
    if(base){
        const Size* z=a.contentSize(base);
        if(validSize(z)){
            void* logo=a.label("M","goldFont.fnt");
            if(logo){
                const Size* g=a.contentSize(logo);
                if(validSize(g)){
                    const unsigned char greenTint[]={121,194,58};
                    a.spriteColor(base,greenTint);
                    void* rim=frameSprite("d_circle_01_001.png");
                    if(rim){
                        const Size* r=a.contentSize(rim);
                        if(validSize(r)){a.scale(rim,z->w/r->w);a.position(rim,z->w/2,z->h/2);a.add(base,rim,1,0);}
                    }
                    a.scale(logo,minf(z->w*0.64f/g->w,z->h*0.64f/g->h));
                    a.position(logo,z->w/2,z->h*0.53f);a.add(base,logo,2,0);
                    a.scale(base,minf(win.h*0.147f,win.w*0.095f)/z->w);
                    Selector sel={openClick,0};void* item=a.extraItem(base,0,layer,sel),* menu=a.menu();
                    if(item&&menu){
                        a.position(item,minf(win.w*0.76f,win.w*0.5f+win.h*0.44f),win.h*0.14f);
                        a.position(menu,0,0);a.menuAdd(menu,item);return menu;
                    }
                }
            }
        }
    }
    return button(layer,"MuchoSDK",win.w-63,win.h-22,0.42f,openClick);
}
/* 30 rendered ticks at 60 Hz, half black before swapping. The host calls
 * every render callback for this version. No wall-clock dependency. */
static int motion(void* layer,Size win){
    if(fadeStep){
        request=0;
        void* cover=a.byTag(layer,FADE);
        if(!cover){fadeStep=0;fadeAction=0;if(panelMenu)a.enable(panelMenu,1);else closePanel(layer);return 0;}
        int k=fadeStep++;
        if(k<=15)a.opacity(cover,(unsigned char)(255*k/15));
        if(k==15){
            int rc=0;
            if(fadeAction==1){
                closePanel(layer);
                rc=openPanel(layer,win)?2:-3;
                if(rc<0){a.remove(layer,FADE,1);fadeStep=0;fadeAction=0;closePanel(layer);return rc;}
                if(panelMenu)a.enable(panelMenu,0);
            }else{closePanel(layer);rc=3;}
            if(fadeAction==2)lockStock(layer);
            return rc;
        }
        if(k>15)a.opacity(cover,(unsigned char)(k>=30?0:255*(30-k)/15));
        if(k>=30){
            a.remove(layer,FADE,1);fadeStep=0;fadeAction=0;
            if(panelMenu)a.enable(panelMenu,1);
            else closePanel(layer);
        }
        return 0;
    }
    if(request==3){
        request=0;closePanel(layer);return openPanel(layer,win)?4:-3;
    }
    if(request==1||request==2){
        int action=request;request=0;
        if(a.opacity){
            const unsigned char black[]={0,0,0,0};
            void* cover=a.color(black,win.w,win.h);
            if(cover){
                if(panelMenu)a.enable(panelMenu,0);else lockStock(layer);
                a.position(cover,0,0);a.add(layer,cover,1002,FADE);
                fadeStep=1;fadeAction=action;return 0;
            }
        }
        closePanel(layer);
        return action==1?(openPanel(layer,win)?2:-3):3;
    }
    return 0;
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
    if(layer!=owner){owner=layer;request=0;lockedCount=0;panelMenu=0;fadeStep=0;fadeAction=0;}
    if(!layer)return 0;
    Size win;a.size(&win,dir);
    if(!(win.w>=200&&win.w<=4096&&win.h>=100&&win.h<=4096))return 0;
    if(!a.byTag(layer,BUTTON)){
        void* menu=mainMenu(layer,win);
        if(!menu){broken=1;return -2;}
        a.add(layer,menu,1000,BUTTON);return 1;
    }
    return motion(layer,win);
}
