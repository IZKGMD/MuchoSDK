/* Independent native Custom Songs tab for GD 1.81. No original audio hooks,
 * stock IDs, game data writes, or access to Newgrounds in this preview. */
#include "mucho/mod.h"
#include "song_model.h"
#include "mucho/song_service.h"
#include <limits.h>
typedef struct {float w,h;} Size;
typedef struct {void(*fn)(void*,void*);uint32_t adjustment;} Selector;
_Static_assert(sizeof(void*)==4&&sizeof(Selector)==8,"ARM EABI");
static struct {
    void*(*director)(void);void(*size)(Size*,void*);
    void*(*children)(void*);unsigned(*count)(void*);void*(*at)(void*,unsigned);
    void*(*byTag)(void*,int);void(*add)(void*,void*,int,int);void(*remove)(void*,int,_Bool);
    void(*pos)(void*,float,float);void(*scale)(void*,float);
    void*(*label)(const char*,const char*);void(*string)(void*,const char*);
    void*(*menu)(void);void(*menuAdd)(void*,void*);void*(*item)(void*,void*,Selector);
    void*(*extra)(void*,void*,void*,Selector);
    void*(*color)(const unsigned char*,float,float);
    void*(*slice)(const char*);void(*sliceSize)(void*,const Size*);void(*sliceColor)(void*,const unsigned char*);
    void(*priority)(void*,int);_Bool(*enabled)(void*);void(*enable)(void*,_Bool);
    void*(*dispatcher)(void*);void*(*handler)(void*,void*);int(*handlerPriority)(void*);
    void*(*editor)(void*);void*(*getLevel)(void*);int(*mid)(void*);
    void *scene,*settings,*editorTable,*levelTable,*menuTable;
} a;
#define B(field,name) do{a.field=(__typeof__(a.field))host->resolve_engine_symbol(host->engine_context,name);if(!a.field)return -1;}while(0)
__attribute__((visibility("default"))) int mucho_mod_init_v1(const mucho_mod_host_v1* host){
    if(!host||host->abi_version!=1||host->struct_size<sizeof(*host)||host->game_version_code!=20||!host->resolve_engine_symbol)return -1;
    B(director,"_ZN7cocos2d10CCDirector14sharedDirectorEv");B(size,"_ZN7cocos2d10CCDirector10getWinSizeEv");
    B(children,"_ZN7cocos2d6CCNode11getChildrenEv");B(count,"_ZNK7cocos2d7CCArray5countEv");B(at,"_ZN7cocos2d7CCArray13objectAtIndexEj");
    B(byTag,"_ZN7cocos2d6CCNode13getChildByTagEi");B(add,"_ZN7cocos2d6CCNode8addChildEPS0_ii");B(remove,"_ZN7cocos2d6CCNode16removeChildByTagEib");
    B(pos,"_ZN7cocos2d6CCNode11setPositionEff");B(scale,"_ZN7cocos2d6CCNode8setScaleEf");
    B(label,"_ZN7cocos2d13CCLabelBMFont6createEPKcS2_");B(string,"_ZN7cocos2d13CCLabelBMFont9setStringEPKc");
    B(menu,"_ZN7cocos2d6CCMenu6createEv");B(menuAdd,"_ZN7cocos2d6CCMenu8addChildEPNS_6CCNodeE");
    B(item,"_ZN7cocos2d15CCMenuItemLabel6createEPNS_6CCNodeEPNS_8CCObjectEMS3_FvS4_E");
    B(extra,"_ZN21CCMenuItemSpriteExtra6createEPN7cocos2d6CCNodeES2_PNS0_8CCObjectEMS3_FvS4_E");
    B(color,"_ZN7cocos2d12CCLayerColor6createERKNS_10_ccColor4BEff");
    B(slice,"_ZN7cocos2d9extension14CCScale9Sprite6createEPKc");
    B(sliceSize,"_ZN7cocos2d9extension14CCScale9Sprite14setContentSizeERKNS_6CCSizeE");
    B(sliceColor,"_ZN7cocos2d9extension14CCScale9Sprite8setColorERKNS_10_ccColor3BE");
    B(priority,"_ZN7cocos2d6CCMenu18setHandlerPriorityEi");B(enabled,"_ZN7cocos2d6CCMenu9isEnabledEv");B(enable,"_ZN7cocos2d6CCMenu10setEnabledEb");
    B(dispatcher,"_ZN7cocos2d10CCDirector18getTouchDispatcherEv");B(handler,"_ZN7cocos2d17CCTouchDispatcher11findHandlerEPNS_15CCTouchDelegateE");B(handlerPriority,"_ZN7cocos2d14CCTouchHandler11getPriorityEv");
    B(editor,"_ZNK18LevelSettingsLayer14getEditorLayerEv");B(getLevel,"_ZNK16LevelEditorLayer8getLevelEv");B(mid,"_ZNK11GJGameLevel7getM_IDEv");
    B(scene,"_ZTVN7cocos2d7CCSceneE");B(settings,"_ZTV18LevelSettingsLayer");B(editorTable,"_ZTV16LevelEditorLayer");
    B(levelTable,"_ZTV11GJGameLevel");B(menuTable,"_ZTVN7cocos2d6CCMenuE");
    return 0;
}
enum{TAB=0x4d534f4e,PANEL=0x4d534f50};
static int request,levelId;static SongRef draft;
static uint32_t token,queued;static int found;static SongRef lookup;
static void *owner,*idLabel,*sourceLabel,*statusLabel,*panelMenu;
static void* locks[64];static unsigned nlocked;
static struct {int id;SongRef song;} choices[64];
static unsigned choiceCount;
static int exact(void* n,void* v){return n&&*(void**)n==(char*)v+8;}
/* GD 1.81 build 20: FLAlertLayer registers at INT_MIN+1 and swallows
 * every touch. CCMenu CCTouchDelegate is at +0xe8, verified in its
 * registerWithTouchDispatcher and setHandlerPriority implementations.
 * Do not call setHandlerPriority until its delegate is registered. */
static void prioritize(void* menu){
    if(!exact(menu,a.menuTable))return;
    void* director=a.director();if(!director)return;
    void* dispatcher=a.dispatcher(director);if(!dispatcher)return;
    void* handler=a.handler(dispatcher,(char*)menu+0xe8);
    if(handler&&a.handlerPriority(handler)!=INT_MIN)a.priority(menu,INT_MIN);
}
static void* find(void* n,void* table,unsigned depth,unsigned* budget){
    if(!n||!*budget)return 0;
    --*budget;if(exact(n,table))return n;if(!depth)return 0;
    void* kids=a.children(n);unsigned count=kids?a.count(kids):0;if(count>256)return 0;
    for(unsigned i=0;i<count&&*budget;i++){void* r=find(a.at(kids,i),table,depth-1,budget);if(r)return r;}
    return 0;
}
static void* text(void* parent,const char* msg,float x,float y,float scale){
    void* n=a.label(msg,"bigFont.fnt");if(!n)return 0;a.scale(n,scale);a.pos(n,x,y);a.add(parent,n,2,0);return n;
}
typedef void(*Click)(void*,void*);
static int button(void* menu,void* target,const char* msg,float x,float y,float w,float h,float u,Click cb){
    void* face=a.slice("GJ_button_04.png"),*item=0;Selector sel={cb,0};
    if(face){
        Size z={w*u,h*u};const unsigned char tint[]={133,106,178};
        a.sliceSize(face,&z);a.sliceColor(face,tint);
        if(text(face,msg,z.w/2,z.h/2,0.30f*u))item=a.extra(face,0,target,sel);
    }
    if(!item){void* l=a.label(msg,"goldFont.fnt");if(!l)return 0;a.scale(l,0.34f*u);item=a.item(l,target,sel);}
    if(!item)return 0;
    a.pos(item,x,y);a.menuAdd(menu,item);return 1;
}
static void showId(void){
    char out[16];unsigned n=0;uint32_t v=draft.id;
    do{out[n++]=(char)('0'+v%10);v/=10;}while(v);
    for(unsigned i=0;i<n/2;i++){char c=out[i];out[i]=out[n-1-i];out[n-1-i]=c;}out[n]=0;
    if(idLabel)a.string(idLabel,draft.id?out:"Enter song ID");
    if(sourceLabel)a.string(sourceLabel,draft.source?"Custom ID":"Newgrounds ID");
    queued=0;found=0;++token;if(!token)++token;
    if(statusLabel)a.string(statusLabel,"Find song by ID");
}
#define CB(name,body) static void name(void* self,void* sender){(void)self;(void)sender;body;}
CB(openTab,request=1)
CB(normalTab,request=2)
CB(ng,draft.source=0;draft.id=0;showId())
CB(custom,draft.source=1;draft.id=0;showId())
CB(del,draft.id/=10;showId())
CB(clear,draft.id=0;showId())
CB(apply,if(draft.id&&found)request=3)
CB(search,if(draft.id){++token;if(!token)++token;queued=token;lookup=draft;found=0;if(statusLabel)a.string(statusLabel,"Looking up song...");})
#define DIGIT(n) CB(d##n,if(song_append(&draft,n))showId())
DIGIT(0) DIGIT(1) DIGIT(2) DIGIT(3) DIGIT(4)
DIGIT(5) DIGIT(6) DIGIT(7) DIGIT(8) DIGIT(9)
static Click digits[]={d0,d1,d2,d3,d4,d5,d6,d7,d8,d9};
static int collect(void* n,unsigned depth,unsigned* budget){
    if(!n||!*budget)return 1;
    --*budget;
    if(exact(n,a.menuTable)&&a.enabled(n)){if(nlocked==64)return 0;locks[nlocked++]=n;}
    if(!depth)return 1;
    void* kids=a.children(n);unsigned count=kids?a.count(kids):0;if(count>256)return 0;
    for(unsigned i=0;i<count;i++)if(!collect(a.at(kids,i),depth-1,budget))return 0;
    return 1;
}
static void restore(void* n,unsigned depth,unsigned* budget){
    if(!n||!*budget)return;--*budget;
    if(exact(n,a.menuTable))for(unsigned i=0;i<nlocked;i++)if(n==locks[i])a.enable(n,1);
    if(!depth)return;
    void* kids=a.children(n);unsigned count=kids?a.count(kids):0;if(count>256)return;
    for(unsigned i=0;i<count;i++)restore(a.at(kids,i),depth-1,budget);
}
static void closePanel(void* layer){
    if(a.byTag(layer,PANEL))a.remove(layer,PANEL,1);
    unsigned budget=512;restore(layer,5,&budget);nlocked=0;idLabel=sourceLabel=statusLabel=panelMenu=0;queued=0;found=0;++token;
}
static int openPanel(void* layer,Size win){
    float u=win.w/480<win.h/270?win.w/480:win.h/270;
    float ox=(win.w-480*u)/2,oy=(win.h-270*u)/2;
    const unsigned char bg[]={16,16,23,255},tint[]={48,40,62};
    void* panel=a.color(bg,win.w,win.h),*card=a.slice("square02b_001.png"),*menu=a.menu();
    if(!panel||!card||!menu)return 0;
    a.pos(panel,0,0);a.pos(menu,0,0);Size z={384*u,232*u};
    a.sliceSize(card,&z);a.sliceColor(card,tint);a.pos(card,win.w/2,win.h/2);a.add(panel,card,1,0);
#define X(v) (ox+(v)*u)
#define Y(v) (oy+(v)*u)
#define BTN(s,x,y,w,h,c) button(menu,layer,s,X(x),Y(y),w,h,u,c)
    if(!text(panel,"Custom Songs",X(240),Y(242),0.50f*u)||
       !BTN("Normal",99,215,86,22,normalTab)||!BTN("Newgrounds",237,215,111,22,ng)||!BTN("Custom",370,215,90,22,custom))return 0;
    sourceLabel=text(panel,"",X(240),Y(186),0.33f*u);
    idLabel=text(panel,"",X(240),Y(163),0.47f*u);
    statusLabel=text(panel,"",X(240),Y(62),0.29f*u);
    if(!sourceLabel||!idLabel||!statusLabel)return 0;
    for(unsigned i=0;i<10;i++){
        char digit[2]={(char)('0'+i),0};
        if(!BTN(digit,112+(i%5)*64,134-(i/5)*27,49,22,digits[i]))return 0;
    }
    if(!BTN("Clear",105,80,76,19,clear)||!BTN("Delete",375,80,76,19,del)||
       !BTN("Close",105,40,76,23,normalTab)||!BTN("Find",240,40,95,23,search)||!BTN("Save ID",375,40,95,23,apply))return 0;
    a.add(panel,menu,3,0);
    nlocked=0;unsigned budget=512;if(!collect(layer,5,&budget)){nlocked=0;return 0;}
    for(unsigned i=0;i<nlocked;i++)a.enable(locks[i],0);
    a.add(layer,panel,1001,PANEL);panelMenu=menu;prioritize(menu);
    showId();return 1;
#undef BTN
#undef X
#undef Y
}
static int attach(void* layer,Size win){
    void* menu=a.menu();if(!menu)return 0;
    float u=win.w/480<win.h/270?win.w/480:win.h/270;
    a.pos(menu,0,0);
    /* Adjacent to OK, not over it. Leave the stock arrows and toggles clear. */
    if(!button(menu,layer,"Custom Songs",win.w/2+86*u,win.h*0.105f,94,20,u,openTab))return 0;
    a.add(layer,menu,1000,TAB);prioritize(menu);return 1;
}
static void loadChoice(int id){
    draft=(SongRef){0,0};
    for(unsigned i=0;i<choiceCount;i++)if(choices[i].id==id){draft=choices[i].song;return;}
}
static int saveChoice(void){
    if(levelId<=0||!draft.id)return 0;
    for(unsigned i=0;i<choiceCount;i++)if(choices[i].id==levelId){choices[i].song=draft;return 1;}
    if(choiceCount==64)return 0;
    choices[choiceCount].id=levelId;choices[choiceCount++].song=draft;return 1;
}
__attribute__((visibility("default"))) int mucho_mod_tick_v1(void){
    void* d=a.director();if(!d)return 0;
    void* scene=*(void**)((char*)d+0xa0);unsigned budget=512;
    void* layer=exact(scene,a.scene)?find(scene,a.settings,5,&budget):0;
    if(layer!=owner){owner=layer;request=0;nlocked=0;idLabel=sourceLabel=statusLabel=panelMenu=0;levelId=0;queued=0;found=0;++token;
        if(layer){void* e=a.editor(layer);if(exact(e,a.editorTable)){void* level=a.getLevel(e);if(exact(level,a.levelTable))levelId=a.mid(level);}loadChoice(levelId);}
    }
    if(!layer)return 0;
    Size win;a.size(&win,d);
    if(!(win.w>=200&&win.w<=4096&&win.h>=100&&win.h<=4096))return 0;
    if(!a.byTag(layer,TAB)){if(!attach(layer,win))return -1;}
    prioritize(a.byTag(layer,TAB));
    if(a.byTag(layer,PANEL)){prioritize(panelMenu);}else if(panelMenu){panelMenu=idLabel=sourceLabel=statusLabel=0;queued=0;found=0;++token;}
    if(request==1){request=0;if(!a.byTag(layer,PANEL)&&!openPanel(layer,win)){closePanel(layer);return -1;}}
    else if(request==2){request=0;closePanel(layer);}
    else if(request==3){request=0;if(statusLabel)a.string(statusLabel,saveChoice()?"ID saved for this session":"Selection unavailable");}
    return 0;
}

__attribute__((visibility("default"))) int mucho_song_request_v1(uint32_t* out,int* source,int* id){
    if(!queued||!out||!source||!id)return 0;
    *out=queued;*source=(int)lookup.source;*id=(int)lookup.id;queued=0;return 1;
}
__attribute__((visibility("default"))) void mucho_song_response_v1(uint32_t response,int status,const char* msg){
    if(response!=token||!statusLabel||!owner||!a.byTag(owner,PANEL)||song_key(lookup)!=song_key(draft))return;
    found=status==0;
    a.string(statusLabel,msg?msg:"Invalid API response");
}
