#pragma once
#include <string>
#include <vector>
namespace mucho {
struct Mod {std::string name; bool enabled; std::string status; std::string title{},version{},author{},description{};};
void configure(const std::string& root,const char* fingerprint,void* engine);
std::vector<Mod> mods();
bool toggle(const std::string& name);
void load_enabled(void(*log)(const char*));
}
