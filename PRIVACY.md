# Privacy

Obtura does not collect, send or share any data. It has no internet permission.

## Your data

| | |
|---|---|
| Collected by the developer | Nothing |
| Shared with others | Nothing |
| Tracking, ads, analytics | None |
| Account | None |
| Where data is stored | Only on your phone, encrypted with a key held by the Android Keystore |
| Android cloud backup | Excluded |
| Delete your data | Settings → Erase all data, or uninstall the app |

Your data is your rolls, the notes for each frame, the sample photos you take with Note frame, and your settings.

Sample photos are small JPEG images (1600 pixels maximum). Obtura makes a new image from the camera picture, so it keeps no metadata: no location, no phone model, no time stamp in the file. Each photo is encrypted like the rest of your data.

Backups exist only when you create one. They are encrypted with your password, and you choose where they go.

## Permissions

The release APK requests these permissions and no others. CI fails if this list changes.

| Permission | What it is for | When it is used |
|---|---|---|
| `CAMERA` | The light meter and the sample photos | Only while the meter screen is open. Android asks you first. Without it, use the Sunny 16 guide. |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | Unlocks Obtura with fingerprint or face | Only if the app lock is on. Obtura never sees your fingerprint or face: Android only answers yes or no. `USE_FINGERPRINT` is for Android 8. |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by the AndroidX library. Keeps Obtura's internal messages private from other apps | Internal. It gives access to nothing. |

Obtura never requests internet, location, contacts, microphone, phone, storage or account access. Files open only through the Android file picker, and only the file you choose.

## Links

Two buttons open a web page in your browser: the original camera manual and the source code. Obtura itself sends nothing; your browser opens the page.
