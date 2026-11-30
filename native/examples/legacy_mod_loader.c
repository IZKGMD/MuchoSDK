/* Generic guest ARMv7 plugin dispatcher. Host Java stages trusted packages
 * into private session storage and loads them through Armbat first. */
#include <jni.h>
#include <dlfcn.h>
#include "mucho/mod.h"
typedef int (*Tick)(void);
static Tick ticks[16];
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
    handles[count]=h;ticks[count++]=tick;return 0;
}
JNIEXPORT jint JNICALL Java_space_muchogdps_legacy_GuestUi_tickMods(JNIEnv* env,jclass cls){
    (void)env;(void)cls;
    int failed=0;
    for(unsigned i=0;i<count;i++)if(ticks[i]&&ticks[i]()<0){ticks[i]=0;failed|=1u<<i;}
    return failed;
}
