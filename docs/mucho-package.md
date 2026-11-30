# Mucho package format 1

A .mucho file is a ZIP with exactly two file entries (no directory entries): mod.json and lib/arm64-v8a/mod.so. The native library exports mucho_mod_init_v1, ABI 1, targets the exact GD 2.209 ARM64 fingerprint, and uses 16 KiB LOAD alignment. Metadata: id (lowercase ASCII, max 40), name, version (major.minor.patch), author, description (printable ASCII for GD bitmap fonts), format=1, abi=1, game=2.209, arch=arm64-v8a, engine_sha256. Import validates sizes, entry names, duplicates, compatibility and ELF before publishing the private read-only library and metadata sidecar. It never enables a module automatically. Legacy .so imports remain supported. Duplicate IDs are rejected. Packages are executable code, not sandboxed or authenticated by metadata. Icons, resource directories, dependencies, settings and automatic updates are reserved for a later format; nonempty dependencies are rejected. Restart host to load. The original archive is not retained.

Example manifest:
```json
{
  "format": 1,
  "abi": 1,
  "id": "mucho.smoke",
  "name": "Smoke Test",
  "version": "1.0.0",
  "author": "MuchoSDK",
  "description": "Native test",
  "game": "2.209",
  "arch": "arm64-v8a",
  "engine_sha256": "46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1"
}
```
