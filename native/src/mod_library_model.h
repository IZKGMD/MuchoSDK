#pragma once
#include "modern_mods.h"
#include <algorithm>
#include <cstddef>
#include <string>
#include <vector>
namespace mucho { namespace library {
enum class Filter {All,Enabled,Issues};
inline std::string fold(std::string s){
    for(auto& c:s)if(c>='A'&&c<='Z')c=char(c-'A'+'a');
    return s;
}
inline std::string cleanQuery(std::string s){
    std::string result;
    for(unsigned char c:s){
        if(c>=32&&c<=126)result.push_back(char(c));
        if(result.size()>=48)break;
    }
    auto a=result.find_first_not_of(' ');
    if(a==std::string::npos)return {};
    return result.substr(a,result.find_last_not_of(' ')-a+1);
}
inline std::vector<Mod> select(const std::vector<Mod>& mods,Filter filter,const std::string& query,bool descending){
    std::vector<Mod> out;
    auto key=fold(cleanQuery(query));
    for(const auto& m:mods){
        if(filter==Filter::Enabled&&!m.enabled)continue;
        if(filter==Filter::Issues&&m.status!="ERROR")continue;
        if(!key.empty()&&fold(m.name+" "+m.title+" "+m.author+" "+m.description).find(key)==std::string::npos)continue;
        out.push_back(m);
    }
    std::sort(out.begin(),out.end(),[descending](const Mod& a,const Mod& b){
        auto x=fold(a.title.empty()?a.name:a.title),y=fold(b.title.empty()?b.name:b.title);
        if(x==y)return descending?a.name>b.name:a.name<b.name;
        return descending?x>y:x<y;
    });
    return out;
}
inline std::size_t clampPage(std::size_t page,std::size_t count,std::size_t pageSize){
    return count&&pageSize?std::min(page,(count-1)/pageSize):0;
}
}}
