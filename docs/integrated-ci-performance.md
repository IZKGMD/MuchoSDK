# Integrated ARM32 CI performance

The integrated workflow now uses Gradle's GitHub Actions cache (wrapper distributions, dependencies, and Gradle user-home build cache) and explicitly enables the Gradle build cache. It reuses the runner's Android SDK 36 components when present and only installs missing components.

Test policy:
- Changes exclusively to native/examples/legacy_menu.c or native/examples/legacy_smoke.c run the Legacy* JVM tests.
- Any other change, an unavailable comparison commit, or a manual workflow dispatch runs the entire JVM suite.
- Use a manual workflow dispatch on modern-standalone-host for a full verification before publishing a release. Native compilation, APK assembly, ELF integrity checks, manifest checks, signature checks, alignment, and artifact upload remain mandatory for both scopes.
- TEST_SCOPE.txt records which scope ran, so a fast preview is not confused with a full-suite validation.

The first cache-enabled run populates caches. Cache hits and actual savings must be measured on subsequent runs. No runner SDK directory cache was added: the previous SDK setup took only a few seconds, and restoring an entire SDK would add overhead. Existing native release provenance and hashes remain unchanged.
