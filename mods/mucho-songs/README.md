# Mucho Songs 0.1.0
Independent .mucho plugin for GD 1.81 build20 ARMv7, native ABI 1 with optional per-frame extension required by this legacy loader. Install the standalone .mucho package in Mods > Import ARM32 .mucho, enable, fully close/relaunch legacy host, open the editor's level settings and tap Custom Songs. Normal music selection remains unchanged. The native screen switches Newgrounds and Custom namespaces, accepts positive numeric IDs and saves an independent level selection in memory for the current session. No original music assets, stock audio fields, or existing music methods are changed. The API, cache, persistent level metadata, preview/playback, song offset and level upload integration are **not implemented** in this selector preview. The UI explicitly says API not connected. No third-party audio is included.

## Proposed API (server not implemented)
GET /v1/songs/ng/{id}
GET /v1/songs/custom/{id}
Return source, id, title, artist, audio_url, size, sha256. IDs independent and positive 32-bit; server exposes only audio it is authorized to distribute. Next step: independent player with exact editor/play lifecycle and synchronization, not redirection of stock song IDs. Physical test needed for modal placement, touch priority, plugin linking and level identity.

## 0.2.0 — actual metadata lookup
Requires MuchoSDK 0.10.1. In launcher Mods > Configure music API enter your HTTPS endpoint, e.g. https://your-server/api/v2/music-library.php, then restart the guest. Find uses op=newgrounds or op=muchocore with id. The API returns version 1, track.id/title/artist/bytes/url/sha256/source. The host validates source/ID, MP3 path, size and hash shape; requests run off the GL thread; stale responses are ignored. Existing MuchoCore main resolves only verified locally hosted tracks associated with the Newgrounds ID, not every track on Newgrounds. No Newgrounds scraping or stock song substitution. No download or playback yet. Selection persists only in memory for positive level IDs; unsaved levels can look up metadata but cannot save a binding. User must provide a deployed compatible endpoint.

## Central music service
The 0.10.2 host defaults to https://muchogdps.space/api/v2/music-library.php (operator must deploy the compatible PHP8 service). An explicitly empty setting disables lookups. Launcher Mods > Find song by YouTube link looks up approved audio associated with a video and returns its Custom ID; Upload audio file opens the configured server's dashboard. No media extraction; use a file the uploader has permission to redistribute. Plugin binary remains 0.2.0 and retains numeric Newgrounds/Custom input. Production deployment and phone integration not yet confirmed.

## 0.2.1 touch hotfix
Physical screenshot confirmed plugin loading and tab drawing on GD 1.81 but taps were swallowed. Audited FLAlertLayer::registerWithTouchDispatcher at 0x19c1d0: priority 0x80000001 (INT_MIN+1), swallow=true. Both plugin menus now use INT_MIN, after confirming their registered touch handler. CCMenu::setHandlerPriority at 0x254396 and registerWithTouchDispatcher at 0x254112 use the CCTouchDelegate subobject at +0xe8. The Custom Songs tab is now to the right of OK. No APK change required: remove old 0.2.0 from launcher Mods, install 0.2.1, enable, and restart guest. Touch behavior must be re-tested physically. No playback changes.

## Newgrounds server source

The production-tested [MuchoNewgrounds API module](../../server/mucho-newgrounds/) is maintained separately from this native plugin. The current client continues to use the compatible music-library.php endpoint.
