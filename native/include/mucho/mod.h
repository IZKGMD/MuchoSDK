#ifndef MUCHO_MOD_H
#define MUCHO_MOD_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define MUCHO_MOD_ABI_V1 1u
#define MUCHO_MOD_ENTRY_V1 "mucho_mod_init_v1"

typedef struct mucho_mod_host_v1 {
    uint32_t abi_version;
    uint32_t struct_size;
    uint32_t game_version_code;
    const char* engine_sha256;
    void* engine_context;
    void* (*resolve_engine_symbol)(void* engine_context, const char* name);
} mucho_mod_host_v1;

/* Called once on the render thread after the engine renders its first frame.
   The host and resolved engine symbols are valid for the game process lifetime.
   The mod is responsible for matching the engine ABI and fingerprint. Return 0
   on success. Do not install hooks or register callbacks if returning failure. */
typedef int (*mucho_mod_init_fn_v1)(const mucho_mod_host_v1* host);
__attribute__((visibility("default"))) int mucho_mod_init_v1(const mucho_mod_host_v1* host);

#ifdef __cplusplus
}
#endif
#endif
