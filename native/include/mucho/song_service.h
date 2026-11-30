#ifndef MUCHO_SONG_SERVICE_H
#define MUCHO_SONG_SERVICE_H
#include <stdint.h>
/* Optional ABI 1 service extension. All calls on guest render thread.
 * One pending request per plugin; tokens identify the current UI selection.
 * source: 0 Newgrounds, 1 MuchoCore; status 0 success, 1 unconfigured,
 * 2 not found, 3 unavailable, 4 invalid response. Text valid during callback. */
typedef int (*mucho_song_request_fn)(uint32_t* token,int* source,int* id);
typedef void (*mucho_song_response_fn)(uint32_t token,int status,const char* text);
#endif
