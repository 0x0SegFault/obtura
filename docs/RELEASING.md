# Releasing Obtura

This page is for maintainers.

## How a release works

A tag `vX.Y.Z` starts the [release workflow](../.github/workflows/release.yml). It:

1. checks that the tag matches `versionName`,
2. runs the tests and builds the release APK,
3. signs it with the release key (GitHub environment `release`),
4. fails if the APK asks for the `INTERNET` permission,
5. publishes `obtura-X.Y.Z.apk`, its `.sha256` file, `obtura-X.Y.Z.aab` and the changelog as a GitHub release.

## Make a new release

1. In `app/build.gradle.kts`, increase `versionCode` by 1 and set `versionName`.
2. Add `fastlane/metadata/android/<lang>/changelogs/<versionCode>.txt` for each language (500 characters max).
3. Add the version to [CHANGELOG.md](../CHANGELOG.md).
4. Commit, push, then tag:
   ```sh
   git tag -a vX.Y.Z -m "Obtura X.Y.Z" && git push origin vX.Y.Z
   ```
5. Check the run in the **Actions** tab.

## Signing key

- The release key is `obtura-release.jks`, alias `obtura`, certificate `CN=Obtura`.
- SHA-256 of the certificate: `43:EA:6F:8B:CE:3C:1F:EE:23:03:2B:02:25:94:5C:F7:20:4F:F9:7B:84:11:E6:9A:2F:57:AC:FA:0B:D9:A4:A8`
- `keystore.properties` (git-ignored) holds the passwords for local release builds:
  ```properties
  storeFile=obtura-release.jks
  storePassword=...
  keyAlias=obtura
  keyPassword=...
  ```
- GitHub environment `release` holds the same values as secrets: `KEYSTORE_BASE64` (`base64 -w0 obtura-release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- Keep a backup of the key and its password outside the project. **If the key is lost, no update can ever be installed over existing installs.**

## Reproducible builds

Anyone can build the app from source and compare the result with the signed GitHub APK. To keep builds reproducible, the release build has no VCS info and no ART baseline profile (see `app/build.gradle.kts`).

To check a release by hand:

```sh
git clone --branch vX.Y.Z https://github.com/0x0SegFault/obtura.git && cd obtura
./gradlew assembleRelease            # without keystore.properties: unsigned APK
apksigcopier compare obtura-X.Y.Z.apk --unsigned app/build/outputs/apk/release/app-release-unsigned.apk
```

## Known notices

Lint (Android Gradle plugin 8.13) reads Kotlin metadata up to 2.2. With Kotlin 2.4 it prints "Module was compiled with an incompatible version of Kotlin". This is harmless: lint still runs. It goes away with the Android Gradle plugin 9 migration. Release builds skip lint (`checkReleaseBuilds = false`); CI runs it.

## Dependencies

Dependabot proposes updates once a month. It skips versions that need Android Gradle plugin 9 or Gradle 9.6+, because these need a planned migration. Kotlin plugins and libraries must use the same version: update them together.
