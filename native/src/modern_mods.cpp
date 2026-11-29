#include "modern_mods.h"
#include "mucho/mod.h"
#include <algorithm>
#include <cctype>
#include <dirent.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <map>
#include <sys/stat.h>
#include <unistd.h>

namespace mucho {
namespace {
std::string directory,sha;
void* engine=nullptr;
bool attempted=false;
std::map<std::string,std::string> states;
std::vector<void*> handles;
mucho_mod_host_v1 host{};
void* resolve(void* h,const char* name){return h&&name?dlsym(h,name):nullptr;}
bool valid(const std::string& n){
    if(n.size()<4||n.size()>48||n.compare(n.size()-3,3,".so")||n.front()=='.')return false;
    return std::all_of(n.begin(),n.end(),[](unsigned char c){return (c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||c=='.'||c=='_'||c=='-';});
}
bool regular(const std::string& p){struct stat s{};return lstat(p.c_str(),&s)==0&&S_ISREG(s.st_mode);}
std::string path(const std::string& n){return directory+"/"+n;}
}
void configure(const std::string& root,const char* fingerprint,void* h){
    if(engine)return;
    directory=root;sha=fingerprint;engine=h;
    host={MUCHO_MOD_ABI_V1,sizeof(host),42,sha.c_str(),h,resolve};
}
std::vector<Mod> mods(){
    std::vector<Mod> out;
    if(directory.empty())return out;
    DIR* d=opendir(directory.c_str());if(!d)return out;
    while(auto* e=readdir(d)){
        std::string n=e->d_name;if(!valid(n)||!regular(path(n)))continue;
        bool enabled=regular(path(n+".enabled"));
        auto it=states.find(n);
        out.push_back({n,enabled,it==states.end()?(enabled?"NEXT":"OFF"):it->second});
    }
    closedir(d);
    std::sort(out.begin(),out.end(),[](const Mod& a,const Mod& b){return a.name<b.name;});
    return out;
}
bool toggle(const std::string& n){
    if(!valid(n)||!regular(path(n)))return false;
    auto marker=path(n+".enabled");
    if(regular(marker))return unlink(marker.c_str())==0;
    int fd=open(marker.c_str(),O_WRONLY|O_CREAT|O_EXCL|O_NOFOLLOW|O_CLOEXEC,0600);
    if(fd<0)return false;
    close(fd);return true;
}
void load_enabled(void(*log)(const char*)){
    if(attempted||!engine)return;
    attempted=true;
    for(const auto& m:mods()){
        if(!m.enabled)continue;
        auto msg=std::string("MOD_LOAD_BEGIN ")+m.name;log(msg.c_str());
        void* h=dlopen(path(m.name).c_str(),RTLD_NOW|RTLD_LOCAL);
        if(!h){
            const char* error=dlerror();states[m.name]="ERROR";
            msg=std::string("MOD_FAILED ")+m.name+" "+(error?error:"dlopen");log(msg.c_str());continue;
        }
        // Never unload modules during the session, even failed initializers.
        handles.push_back(h);
        auto init=reinterpret_cast<mucho_mod_init_fn_v1>(dlsym(h,"mucho_mod_init_v1"));
        if(!init||init(&host)!=0){states[m.name]="ERROR";msg="MOD_FAILED "+m.name+" missing or failed initializer";}
        else {states[m.name]="ACTIVE";msg="MOD_LOADED "+m.name;}
        log(msg.c_str());
    }
}
}
