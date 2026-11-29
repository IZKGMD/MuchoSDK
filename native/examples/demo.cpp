#include "mucho/mod.h"
#include <android/log.h>
extern "C" int mucho_mod_init_v1(const mucho_mod_host_v1* host){
    if(!host||host->abi_version!=MUCHO_MOD_ABI_V1||host->struct_size<sizeof(*host)||host->game_version_code!=42||!host->resolve_engine_symbol)return 1;
    auto* director=host->resolve_engine_symbol(host->engine_context,"_ZN7cocos2d10CCDirector14sharedDirectorEv");
    if(!director)return 2;
    __android_log_print(ANDROID_LOG_INFO,"MuchoSDK.Demo","Demo initializer executed inside GD; director export resolved");
    return 0;
}
