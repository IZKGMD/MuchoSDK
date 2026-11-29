#include "legacy_mod_loader.h"

#include <dlfcn.h>
#include <filesystem>
#include <fstream>
#include <iostream>

namespace {
int loaded = 0;
int failed = 0;
void log_mod(bool success, const char* name, const char* message) {
    (success ? loaded : failed)++;
    std::cout << name << " | " << message << '\n';
}
}

int main(int argc, char** argv) {
    if (argc != 4) return 1;
    const char* directory = argv[3];
    if (load_legacy_mods(directory, "test-fingerprint", 21, log_mod)) return 2;

    std::filesystem::create_directories(directory);
    const std::filesystem::path root(directory);
    std::filesystem::copy_file(argv[2], root / "good.so", std::filesystem::copy_options::overwrite_existing);
    std::ofstream(root / "bad.so") << "Invalid ELF";

    void* engine = dlopen(argv[1], RTLD_NOW | RTLD_LOCAL);
    if (!engine) return 3;
    auto calls = static_cast<const int*>(dlsym(engine, "mucho_test_frame_calls"));
    if (!calls) return 4;
    if (!load_legacy_mods(directory, "test-fingerprint", 21, log_mod)) return 5;
    if (!load_legacy_mods(directory, "test-fingerprint", 21, log_mod)) return 6;
    return *calls == 1 && loaded == 1 && failed == 1 ? 0 : 7;
}
