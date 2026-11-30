# Contributing

Thank you for your help. Obtura is a small app with strict rules: read them before you start.

## Rules

- **No internet, no tracker, no ads, no account.** A pull request that adds a network library, analytics or a proprietary dependency is refused.
- **No new permission** without a strong reason. The CI checks the permission list against [PRIVACY.md](PRIVACY.md).
- **Facts need a source.** Camera facts come from the original Leitz instructions or a reliable reference. Exposure and optics come from standards or textbooks. Add the source to [docs/SOURCES.md](docs/SOURCES.md).
- **Logic in `shared/`** (Kotlin Multiplatform, no `java.*`), with tests.
- **All text in `strings.xml`**, in short and simple English (ASD-STE100 style).

## Build

```sh
./gradlew :shared:jvmTest testDebugUnitTest lintDebug assembleDebug
python3 scripts/check_translations.py
```

You need JDK 17 and the Android SDK (API 36). The app runs on Android 8 and later, with or without Google services.

## Translations

See [docs/TRANSLATING.md](docs/TRANSLATING.md).

## Licence

By contributing, you agree that your work is published under the [EUPL 1.2](LICENSE).
