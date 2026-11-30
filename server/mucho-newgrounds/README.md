# MuchoNewgrounds API v1

Source snapshot of the live PHP 8.2+ module from [MuchoCore commit bcb5060100c21e8e1ae244c5b2e2af7a17385ca7](https://github.com/IZKGMD/GMDmucho-core/commit/bcb5060100c21e8e1ae244c5b2e2af7a17385ca7). MIT license. No credentials, databases, audio files or server configuration included.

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

The source snapshot is pinned to the production-tested revision above. Future server changes must be synchronized intentionally; no automatic deployment is configured.
