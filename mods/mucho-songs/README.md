# Mucho Songs 0.1.0
Independent .mucho plugin for GD 1.81 build20 ARMv7, native ABI 1 with optional per-frame extension required by this legacy loader. Install the standalone .mucho package in Mods > Import ARM32 .mucho, enable, fully close/relaunch legacy host, open the editor's level settings and tap Custom Songs. Normal music selection remains unchanged. The native screen switches Newgrounds and Custom namespaces, accepts positive numeric IDs and saves an independent level selection in memory for the current session. No original music assets, stock audio fields, or existing music methods are changed. The API, cache, persistent level metadata, preview/playback, song offset and level upload integration are **not implemented** in this selector preview. The UI explicitly says API not connected. No third-party audio is included.

## Proposed API (server not implemented)
GET /v1/songs/ng/{id}
GET /v1/songs/custom/{id}
Return source, id, title, artist, audio_url, size, sha256. IDs independent and positive 32-bit; server exposes only audio it is authorized to distribute. Next step: independent player with exact editor/play lifecycle and synchronization, not redirection of stock song IDs. Physical test needed for modal placement, touch priority, plugin linking and level identity.
