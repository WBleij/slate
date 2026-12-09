# Release prep (draft, to check by the owner)

## Before every build
1. Bump `APP_BUILD` in index.html (visible at the bottom of More) and `versionName` / `versionCode` in `app/android/app/build.gradle` (APP_VER must equal versionName).
2. Copy index.html to `app/www/index.html` and `app/android/app/src/main/assets/public/index.html` (or `npm run sync` in `app/`).
3. `git pull`, Run on two phones: Link (Bluetooth and Wi-Fi), derived clock (one phone without a lock), mark list, volume slider.
4. Check the About page: version, build, privacy link, feedback mail.

## Before the first store release
- Replace the test Bluetooth manufacturer id 0xFFFF (MainActivity.java and the JS) with a registered one.
- Privacy policy on a stable URL (now https://bleijenbergsound.com, needs a direct page).
- App name, icon, price, countries: open decisions.
- Target API: the app targets 35. Android 17 (target 37) needs the `ACCESS_LOCAL_NETWORK` permission for the Wi-Fi link, plan it when the target goes up.
- Data safety form (Play Console): the app collects nothing and sends nothing to a server. Marks stay on the phone.

## Permissions and why (for the store listing and the privacy text)
| Permission | Why |
| --- | --- |
| Bluetooth scan, connect, advertise | talk to TC devices and to other phones |
| Location (precise) | Android needs it for Bluetooth scanning on Android 11 and older |
| Microphone | read timecode from a cable (LTC) |
| Internet, Wi-Fi state, multicast | phone to phone messages over the local network |

## Store listing (English, draft)
**Short:** A film slate with frame-accurate timecode, linked across phones.
**Long:** Slate shows a big timecode slate, flashes and beeps on every mark and logs the timecode of each take. It reads timecode from a TC device over Bluetooth or a cable, checks the accuracy while you work and warns when it is not reliable. Link phones over Bluetooth or Wi-Fi so one mark flashes on every camera. A phone without a TC device can follow another phone, shown as derived with its error. Export the marks as CSV or as markers for the edit.

## Privacy text (draft)
The app does not collect, store on a server or share personal data. Marks, notes and settings stay on your phone. Bluetooth and Wi-Fi are used only to talk to your TC devices and to the other phones in your link. The microphone is used only to read timecode from a cable and is never recorded. Contact: info@bleijenbergsound.com. Bleijenberg Sound, the Netherlands.
