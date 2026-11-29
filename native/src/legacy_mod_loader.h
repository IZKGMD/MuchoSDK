#ifndef MUCHO_LEGACY_MOD_LOADER_H
#define MUCHO_LEGACY_MOD_LOADER_H

#include <cstdint>

// Returns false if the engine is not yet visible from this linker namespace.
using ModLog = void (*)(bool success, const char* name, const char* message);
bool load_legacy_mods(const char* directory, const char* engine_sha256, uint32_t game_version, ModLog log);

#endif
