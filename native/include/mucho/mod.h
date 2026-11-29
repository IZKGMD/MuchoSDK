#ifndef MUCHO_MOD_H
#define MUCHO_MOD_H
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define MUCHO_MOD_ABI_V1 1u
typedef struct mucho_mod_host_v1 {
    uint32_t abi_version;
    uint32_t struct_size;
    uint32_t game_version_code;
    const char* engine_sha256;
    void* engine_context;
    void* (*resolve_engine_symbol)(void*,const char*);
} mucho_mod_host_v1;
typedef int (*mucho_mod_init_fn_v1)(const mucho_mod_host_v1*);
__attribute__((visibility("default"))) int mucho_mod_init_v1(const mucho_mod_host_v1*);
#ifdef __cplusplus
}
#endif
#endif
