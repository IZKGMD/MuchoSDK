/* Generic guest ARMv7 plugin dispatcher. Host Java stages trusted packages
 * into private session storage and loads them through Armbat first. */
#include <jni.h>
#include <dlfcn.h>
#include "mucho/mod.h"
#include "mucho/song_service.h"

typedef int (*Tick)(void);
static Tick ticks[16];
static mucho_song_request_fn requests[16];
static mucho_song_response_fn responses[16];
static void* handles[16];
static unsigned count;
static void* resolve(void* engine,const char* name){return dlsym(engine,name);}
static mucho_mod_host_v1 host={MUCHO_MOD_ABI_V1,sizeof(mucho_mod_host_v1),20,
    "1be5bda845ee019844cc9c2994204f103d89d5106c04532faef38157e2033739",0,resolve};
JNIEXPORT jint JNICALL Java_space_muchogdps_legacy_GuestUi_registerMod(JNIEnv* env,jclass cls,jstring path){
    (void)cls;
    if(!path||count>=16)return -1;
    const char* p=(*env)->GetStringUTFChars(env,path,0);
    if(!p)return -2;
    void* h=dlopen(p,RTLD_NOW|RTLD_NOLOAD);
    (*env)->ReleaseStringUTFChars(env,path,p);
    if(!h)return -3;
    for(unsigned i=0;i<count;i++)if(handles[i]==h)return -4;
    host.engine_context=dlopen("libcocos2dcpp.so",RTLD_NOW|RTLD_NOLOAD);
    if(!host.engine_context)return -5;
    mucho_mod_init_fn_v1 init=(mucho_mod_init_fn_v1)dlsym(h,"mucho_mod_init_v1");
    Tick tick=(Tick)dlsym(h,"mucho_mod_tick_v1");
    if(!init||!tick)return -6;
    if(init(&host)!=0)return -7;
    requests[count]=(mucho_song_request_fn)dlsym(h,"mucho_song_request_v1");
    responses[count]=(mucho_song_response_fn)dlsym(h,"mucho_song_response_v1");
    handles[count]=h;ticks[count++]=tick;return 0;
}
JNIEXPORT jint JNICALL Java_space_muchogdps_legacy_GuestUi_tickMods(JNIEnv* env,jclass cls){
    (void)env;(void)cls;
    int failed=0;
    for(unsigned i=0;i<count;i++)if(ticks[i]&&ticks[i]()<0){ticks[i]=0;failed|=1u<<i;}
    return failed;
}

static char* number(char* out,uint32_t n){
    char rev[10];unsigned len=0;
    do{rev[len++]=(char)('0'+n%10);n/=10;}while(n);
    while(len)*out++=rev[--len];return out;
}
JNIEXPORT jstring JNICALL Java_space_muchogdps_legacy_GuestUi_pollSong(JNIEnv* env,jclass cls){
    (void)cls;
    for(unsigned i=0;i<count;i++){
        uint32_t token=0;int source=-1,id=0;
        if(!ticks[i]||!requests[i]||!responses[i]||!requests[i](&token,&source,&id))continue;
        if(!token||(source!=0&&source!=1)||id<=0)continue;
        char out[80];
        char* p=number(out,i);*p++=':';p=number(p,token);*p++=':';
        p=number(p,(uint32_t)source);*p++=':';p=number(p,(uint32_t)id);*p=0;
        return (*env)->NewStringUTF(env,out);
    }
    return 0;
}
JNIEXPORT void JNICALL Java_space_muchogdps_legacy_GuestUi_songResult(JNIEnv* env,jclass cls,jint slot,jint token,jint status,jstring text){
    (void)cls;
    if(slot<0||(unsigned)slot>=count||!ticks[slot]||!responses[slot]||!text)return;
    const char* msg=(*env)->GetStringUTFChars(env,text,0);
    if(!msg)return;
    responses[slot]((uint32_t)token,status,msg);
    (*env)->ReleaseStringUTFChars(env,text,msg);
}
