#include "legacy_mod_loader.h"
#include "mucho/mod.h"

#include <algorithm>
#include <dirent.h>
#include <dlfcn.h>
#include <string>
#include <sys/stat.h>
#include <vector>

namespace {
void* resolve_engine_symbol(void* engine, const char* name) {
    return name ? dlsym(engine, name) : nullptr;
}
}

bool load_legacy_mods(const char* directory, const char* engine_sha256, uint32_t game_version, ModLog log) {
    // Keep handles alive for the process lifetime, including mods that decline
    // initialization after their ELF constructors have already run.
    static bool attempted = false;
    if (attempted) return true;
    void* engine = dlopen("libcocos2dcpp.so", RTLD_NOW | RTLD_NOLOAD);
    if (!engine) return false;
    attempted = true;

    static const std::string fingerprint(engine_sha256);
    static const mucho_mod_host_v1 host = {
        MUCHO_MOD_ABI_V1, sizeof(mucho_mod_host_v1), game_version, fingerprint.c_str(), engine,
        resolve_engine_symbol,
    };
    DIR* entries = opendir(directory);
    if (!entries) {
        log(false, directory, "Cannot open mod directory");
        return true;
    }
    std::vector<std::string> names;
    while (const dirent* entry = readdir(entries)) {
        std::string name(entry->d_name);
        if (name.size() > 3 && name.compare(name.size() - 3, 3, ".so") == 0) {
            names.push_back(name);
        }
    }
    closedir(entries);
    std::sort(names.begin(), names.end());

    for (const auto& name : names) {
        const std::string path = std::string(directory) + '/' + name;
        struct stat info{};
        if (lstat(path.c_str(), &info) != 0 || !S_ISREG(info.st_mode)) continue;
        void* mod = dlopen(path.c_str(), RTLD_NOW | RTLD_LOCAL);
        if (!mod) {
            log(false, name.c_str(), dlerror());
            continue;
        }
        auto entry = reinterpret_cast<mucho_mod_init_fn_v1>(dlsym(mod, MUCHO_MOD_ENTRY_V1));
        if (!entry) {
            log(false, name.c_str(), "Missing mucho_mod_init_v1");
            continue;
        }
        if (entry(&host) != 0) {
            log(false, name.c_str(), "Mod declined initialization");
            continue;
        }
        log(true, name.c_str(), "Initialized on the game render thread");
    }
    return true;
}
