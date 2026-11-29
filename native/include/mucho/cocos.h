#ifndef MUCHO_COCOS_H
#define MUCHO_COCOS_H
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
/* Stable discovery API. Presence is not proof of callable ABI. No engine calls. */
enum mucho_cocos_symbol {
    MUCHO_DIRECTOR = 0, MUCHO_RUNNING_SCENE, MUCHO_NODE_CREATE,
    MUCHO_NODE_ADD_CHILD, MUCHO_SCENE_CREATE, MUCHO_MENU_CREATE,
    MUCHO_SPRITE_CREATE, MUCHO_SYMBOL_COUNT
};
#define MUCHO_COCOS_ABI 1u
typedef struct mucho_cocos_report {
    uint32_t abi;
    uint32_t found_mask;
    uint32_t library_loaded;
} mucho_cocos_report;
/* Returns 0 for a valid report (even if no engine is loaded), -1 on bad input.
   Only searches an already-loaded engine in the caller's linker namespace. */
int mucho_cocos_probe(mucho_cocos_report* out);
const char* mucho_cocos_symbol_name(uint32_t index);
const char* mucho_cocos_symbol_export(uint32_t index);
#ifdef __cplusplus
}
#endif
#endif
