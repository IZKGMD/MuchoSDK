#include "song_model.h"
#include <assert.h>
int main(void){
    SongRef s={0,0};assert(song_append(&s,1));assert(song_append(&s,2));assert(s.id==12);
    uint64_t ng=song_key(s);s.source=1;assert(song_key(s)!=ng);
    s.id=214748364;assert(song_append(&s,7));assert(s.id==2147483647u);assert(!song_append(&s,1));assert(!song_append(&s,10));
    return 0;
}
