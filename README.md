<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" width="112" alt="Obtura icon">

# Obtura

**Light meter, guide and notebook for film cameras. Private, offline, for beginners.**

[![Build & test](https://github.com/0x0SegFault/obtura/actions/workflows/build.yml/badge.svg)](https://github.com/0x0SegFault/obtura/actions/workflows/build.yml)
[![License: EUPL 1.2](https://img.shields.io/badge/license-EUPL--1.2-blue.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84.svg?logo=android&logoColor=white)](#get-the-app)
[![No internet permission](https://img.shields.io/badge/internet%20permission-none-success.svg)](PRIVACY.md)

English · Français

</div>

Many film cameras have no light meter, or one that no longer works. Obtura measures the light with your phone camera and tells you which speed and aperture to set, and how to set them on your camera. For each frame, you save the settings and a sample photo from the phone. When the roll is finished, Obtura reminds you to review it, with the lab scans or by hand: rate each photo, and Obtura tells you what to change next time. It also teaches the camera and the simple physics of photography, with diagrams.

Obtura knows about twenty film cameras, and the Leica IIIf in detail (3D model, original instructions). You can add your own camera, share it as a file, or use Obtura with no camera model at all.

Obtura has no internet access, no account, no ads and no trackers. It works without Google Play Services. The only permission is the camera.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_meter.png" width="16%" alt="Meter: phone camera reading, camera and film">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_steps.png" width="16%" alt="Steps to set the camera">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_camera.png" width="16%" alt="3D model of the IIIf with the top speed dial selected">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_focus.png" width="16%" alt="Depth of field for the Elmar 50 mm">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_review.png" width="16%" alt="Review of a developed roll with a better setting">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_learn.png" width="16%" alt="Learn: depth of field diagram">
</p>

## Get the app

| Source | How |
|---|---|
| [Obtainium](https://github.com/ImranR98/Obtainium) | Add `https://github.com/0x0SegFault/obtura`. You get updates automatically. |
| [GitHub Releases](https://github.com/0x0SegFault/obtura/releases/latest) | Download `obtura-X.Y.Z.apk` on your phone and open it. |

Updates install over the previous version and keep your data. Each release includes a `.sha256` file to check the download.

Signing certificate SHA-256 (check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier) or `apksigner verify --print-certs`):

```
43:EA:6F:8B:CE:3C:1F:EE:23:03:2B:02:25:94:5C:F7:20:4F:F9:7B:84:11:E6:9A:2F:57:AC:FA:0B:D9:A4:A8
```

## Features

- **Light meter.** The phone camera measures the light. Tap a point to measure only that spot (a face, the grass, a grey wall). Hold the reading while you set the camera.
- **Sunny 16.** No camera? Choose the light (sun, clouds, shade, indoors) and get the same advice.
- **Settings for your camera.** Speed and aperture that exist on your camera and lens, with the steps to set the dials (both dials on the IIIf). Other pairs for the same light. Priority: balanced, depth or motion.
- **Cameras.** Search about twenty film cameras (Leica, Pentax, Canon, Nikon, Olympus, Minolta, Zenit, FED, Kiev, Rollei, Yashica, Hasselblad), add your own in a minute, share it as a file, or use no camera model. Ask for a camera to be added for everyone, anonymously or with GitHub.
- **Review after development.** When a roll is finished, Obtura reminds you. Choose: with the lab scans, or by hand. Rate each photo, one per page (good, too dark, too light, blurred, out of focus): Obtura shows a better setting for each photo, gives advice, and can set a meter correction.
- **Focus.** Depth of field, sharp to infinity, and zone focusing for the street, in metres or feet.
- **Camera guide.** Loading, rewinding, what the numbers mean, and care, for any camera. For the Leica IIIf: a 3D model you can turn (tap a part to see what it does) and the original Leitz instructions.
- **Learn.** Exposure, aperture, shutter, ISO, EV, metering, focal length, depth of field, the rangefinder, film latitude, and how to read your negatives. Each topic has a diagram; most move with a slider.
- **Roll notes.** For each frame: speed, aperture, a note, the time and a sample photo from the phone. Took photos without the app? Add them later: tap the speed and aperture, "?" when you do not know, or "same as the previous frame".
- **Scans from the lab.** Import the scans of a developed roll. Obtura puts them in order and pairs each scan with its note, also when a note is missing, the lab added a frame, or the order is reversed. It compares each scan with the phone photo, and you check every pair. It flags scans that look very dark, very light or softer than the rest of the roll. Mark a photo "on purpose" to keep it out of the advice.
- **Private.** Encrypted storage, app lock, hidden content, encrypted backups.

## How it works

1. The phone camera runs in automatic mode. Obtura reads the time, the ISO and the aperture that the phone chose, and turns them into a light level: EV = log₂(N²/t) at ISO 100.
2. It adds your film speed and finds each speed of your camera with the nearest aperture of your lens, halfway marks included (the Elmar iris has no click stops).
3. It chooses a hand-held speed (1/50 or faster with 50 mm), then an aperture near f/8, or your priority. For negative film it prefers a little more light; for slide film a little less.
4. It shows the steps for the dials: fast speeds on the top dial with the front dial on 25; slow speeds with the top dial on 25-1 and the front dial set.

All facts and formulas, with their sources, are in [docs/SOURCES.md](docs/SOURCES.md). The exposure, dial, depth of field, 3D model and review logic is in [`shared/`](shared) (Kotlin Multiplatform) and has unit tests, including the depth of field example from the IIIf manual.

**The phone meter is not a calibrated light meter.** Phones differ. Compare it with Sunny 16 on a sunny day and set a correction in Settings if needed.

## Privacy

| | |
|---|---|
| Data collected by the developer | None |
| Internet permission | None |
| Permissions | Camera (meter and sample photos), fingerprint unlock (optional) |
| Reports | Only when you send one, through a form in your browser (anonymous) or GitHub. See [reports/](reports) |
| Storage | On your phone only, encrypted (AES-256-GCM, key in the Android Keystore) |
| Sample photos | Re-encoded on the phone: no location or other metadata |
| Backups | Only when you make one, encrypted with your password |

Details: [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md).

## Build

```sh
./gradlew :shared:jvmTest testDebugUnitTest lintDebug assembleDebug
```

JDK 17 and the Android SDK (API 36). See [CONTRIBUTING.md](CONTRIBUTING.md) and [docs/TRANSLATING.md](docs/TRANSLATING.md).

## Licence

[EUPL 1.2](LICENSE). The Oswald and Courier Prime fonts are under the SIL Open Font License ([Oswald](LICENSE-font-Oswald.txt), [Courier Prime](LICENSE-font-CourierPrime.txt)).

Obtura was made with the help of AI. Leica, Leitz and Elmar are names of their owners. Obtura is not connected to them.
