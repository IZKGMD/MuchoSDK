#include "mucho/mod.h"
#include <cstring>

int mucho_mod_init_v1(const mucho_mod_host_v1* host) {
    if (!host || host->abi_version != MUCHO_MOD_ABI_V1 || host->struct_size < sizeof(*host) ||
        host->game_version_code != 21 || std::strcmp(host->engine_sha256, "test-fingerprint") != 0) return 1;
    using SharedDirector = void* (*)();
    auto director = reinterpret_cast<SharedDirector>(host->resolve_engine_symbol(
        host->engine_context, "_ZN7cocos2d10CCDirector14sharedDirectorEv"));
    return director && director() ? 0 : 1;
}
