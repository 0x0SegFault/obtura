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

Your data is your rolls, the notes and ratings for each frame, the sample photos you take with Note frame, the scans you import, the cameras you add, and your settings.

Sample photos are small JPEG images (1600 pixels maximum). Obtura makes a new image from the camera picture, so it keeps no metadata: no location, no phone model, no time stamp in the file. Each photo is encrypted like the rest of your data.

Scans: you choose the files with the Android photo or file picker. Obtura reads only the files you choose, and needs no storage permission. It copies each one as a new JPEG (1600 pixels maximum, no metadata) and encrypts it. Your original files are not changed. The comparison with the sample photos happens on the phone.

Backups exist only when you create one. They are encrypted with your password, and you choose where they go.

## Permissions

The release APK requests these permissions and no others. CI fails if this list changes.

| Permission | What it is for | When it is used |
|---|---|---|
| `CAMERA` | The light meter and the sample photos | Only while the meter screen is open. Android asks you first. Without it, use the Sunny 16 guide. |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | Unlocks Obtura with fingerprint or face | Only if the app lock is on. Obtura never sees your fingerprint or face: Android only answers yes or no. `USE_FINGERPRINT` is for Android 8. |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by the AndroidX library. Keeps Obtura's internal messages private from other apps | Internal. It gives access to nothing. |

Obtura never requests internet, location, contacts, microphone, phone, storage or account access. Files open only through the Android file picker, and only the file you choose.

## Reports and camera requests

Obtura has no crash reporter and sends nothing by itself.

- **Settings → Help and requests** (and **Cameras → Ask to add a camera for everyone**) let you choose how to send a report. You see what it will contain first.
  - **Anonymous form**: opens a page in your browser. No account and no email. The service (Scaleway, Paris) keeps nothing about you: not your IP address, not a cookie, no identifier. See [reports/README.md](reports/README.md).
  - **GitHub**: with your GitHub account; the report is public.
  - The app version and phone model are filled in; you can delete them.
- **After a crash**, Obtura saves the technical error on the phone (no notes, no photos). On the next start it offers to report it. You choose to include it; Obtura keeps only error types and code lines. "Dismiss" deletes it.
- **Follow-up**: for the anonymous form, Obtura keeps a random code on the phone (Settings → My reports). The report holds only a hash of it.

## Camera files

**Share this camera** creates a small text file with the camera's name, speeds and lens. It contains nothing else. You choose where it goes.

## Links

Buttons open a web page in your browser: the original camera manual, the manuals site, the source code, and the report form. Obtura itself sends nothing; your browser opens the page.
