# MuchoNewgrounds API v1

Source snapshot of the live PHP 8.2+ module from [MuchoCore commit 9f32a54089108bf8b4f6887c32890f2978a65b4e](https://github.com/IZKGMD/GMDmucho-core/commit/9f32a54089108bf8b4f6887c32890f2978a65b4e). MIT license. No credentials, databases, audio files or server configuration included.

Live endpoint: https://muchogdps.space/api/v2/newgrounds.php

- `?op=health`: service status.
- `?id=123`: resolve original Newgrounds ID.
- `?op=resolve&id=123`: equivalent lookup.
- 400 invalid ID; 404 missing approved recording; 503 unavailable catalog.

## Integration

This is a MuchoCore server module, not a standalone PHP server. The deployed route requires MuchoCore's existing `public/api/v2/bootstrap.php`, Composer autoloader, database and environment classes. Copy the files under their matching paths in a compatible MuchoCore checkout, back up its database, run its standard migration procedure, and configure its existing music storage and HTTPS routes. Do not overwrite an independently modified installation without reviewing the diff. Use MuchoCore dashboard to upload authorized MP3s and associate an original NG ID; administrator approval is required. The SDK still uses the compatible music-library.php route; switching the client to newgrounds.php is a separate change.

## Tests

```sh
php server/mucho-newgrounds/tests/application/newgrounds-api-contract.php
```

No database is required for the resolver contract test. Live integration requires MuchoCore. The provider currently resolves only approved local recordings; external Newgrounds requests from the VPS returned 403. This is not a mirror of the entire Newgrounds catalog.

The source snapshot is pinned to the source revision above. Future server changes must be synchronized intentionally; no automatic deployment is configured.

## External metadata adapter (1.1)
Configure an authorized HTTPS JSON provider using MUCHO_NG_PROVIDER_URL and optional MUCHO_NG_PROVIDER_TOKEN. The provider must explicitly grant metadata use and caching and return id, title, artist, metadata_allowed=true. The server checks the ID, applies bounded caching and outbound rate limits, refuses redirects, and exposes GET ?op=metadata&id=42. Metadata-only tracks are not playable. No live provider has been authorized or configured. No audio extraction, no change to the native plugin.

## Verified metadata index
GET ?op=metadata&id=576668 returns real metadata verified from the public page. Records under resources/newgrounds are operator-maintained; no automated full catalog import or audio rights are implied. A metadata-only result is not playable.

## Version 1.2
GD wire protocol metadata parser and optional automatic MP3 import from an authorized JSON provider. Both newgrounds.php and music-library.php now share the same resolver. See [server configuration and provider contract](https://github.com/IZKGMD/GMDmucho-core/blob/9f32a54089108bf8b4f6887c32890f2978a65b4e/docs/MUCHO_NEWGROUNDS_API.md). Auto import is disabled by default; no external provider is configured on the public server. Integration tests require PHP PDO SQLite and mbstring, use injected local transport, and never fetch third-party music.

1.9 GDPS web metadata compatibility: the documented /gdapi/v2/songs/{id} endpoint returned actual data for 803223. Enable the gdps19 provider only after coordinating with its operators; this metadata provider does not grant audio redistribution rights.
