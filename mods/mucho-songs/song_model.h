#ifndef MUCHO_SONG_MODEL_H
#define MUCHO_SONG_MODEL_H
#include <stdint.h>
typedef struct {uint32_t id;unsigned source;} SongRef;
static inline int song_append(SongRef* s,unsigned digit){
    if(digit>9||s->id>(2147483647u-digit)/10u)return 0;
    s->id=s->id*10u+digit;return 1;
}
static inline uint64_t song_key(SongRef s){return ((uint64_t)(s.source+1)<<32)|s.id;}
#endif
