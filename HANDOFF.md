# TV Home – instructions for Claude in VS Code

This is a custom home screen (launcher) for a Philips 65" 4K Google TV. It was designed and written in a
claude.ai chat, without an Android compiler, so the first build may need small fixes.
The owner is not a programmer: explain each step in plain words and ask before anything that
changes the TV.

**Your job:** put this project in the owner's GitHub repository `tv-home` (public), set up signing, get the
GitHub Actions build green, and install the app on the TV over the home Wi-Fi.

## What the app is
- Native Kotlin, plain Android views, **no libraries, no INTERNET permission, no ads or tracking**.
  Keep it that way: speed and a tiny install are the top priority.
- `MainActivity`: the home screen. Clock, 3 round buttons (Play Store, Settings, All apps), big app name +
  one-line description, a row of up to 5 apps + an "Edit row" tile. Background takes on the selected app's color.
  - Edit row: OK on an app picks it up → Move left / Move right / Replace / Remove / Cancel. "Add an app"
    shows only in edit mode when the row has fewer than 5. "Done" saves (also saved on every change).
  - Long-press Settings → "Go back to Google TV home" instructions.
- `AllAppsActivity`: 6-column grid of every installed app.
- `HomeButtonService`: accessibility service that makes the remote's Home button open TV Home.
- `Brands.kt`: hand-set colors and descriptions; other apps get a color from their own logo (`ColorExtractor`).
- The "frosted" buttons are drawn as translucent fills (looks the same over the smooth color background and
  costs nothing). System fonts are used (no font files).

## 1. Push to GitHub
1. `git init`, add everything, commit, set the remote to the owner's **public** repo `tv-home`, branch `main`.
   (Public so the TV's Downloader app can fetch the download without a login.)
2. Check `.gitignore` is in place. **Never commit** `*.jks`, `keystore.properties` or `local.properties`.

## 2. Signing key (do this once, before the first build)
Every build must be signed with the same key, or updates fail on the TV with "App not installed".
1. Create the key **outside** the project folder, e.g. in the user's Documents (needs a JDK; Android Studio
   ships one):
   `keytool -genkeypair -v -keystore tv-home-release.jks -alias tvhome -keyalg RSA -keysize 2048 -validity 10000`
   Pick a strong password; you can use the same one for store and key.
2. Tell the owner to **back up** `tv-home-release.jks` and the password (e.g. a password manager).
3. Add 4 repository secrets (GitHub CLI, `gh secret set NAME`), PowerShell example:
   `[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\path\tv-home-release.jks")) | gh secret set KEYSTORE_BASE64`
   then `KEYSTORE_PASSWORD`, `KEY_ALIAS` (= `tvhome`), `KEY_PASSWORD`.
4. For local builds, create `keystore.properties` in the project root (git-ignored):
   ```
   storeFile=C:/full/path/tv-home-release.jks
   storePassword=...
   keyAlias=tvhome
   keyPassword=...
   ```

## 3. Get the build green
- Push → the "Build TV Home" workflow builds `tv-home.apk` and attaches it to a GitHub Release.
- If it fails, read the log and fix the code. Keep fixes minimal and don't add libraries.
  (Optional: build locally with Android Studio's Gradle or `gradle :app:assembleRelease`; the workflow uses
  Gradle 8.9, AGP 8.5.2, Kotlin 1.9.24, JDK 17. There is no Gradle wrapper jar in the repo. Generate one
  with `gradle wrapper --gradle-version 8.9` if you want it.)
- The permanent download link for the newest build is:
  `https://github.com/<owner>/tv-home/releases/latest/download/tv-home.apk`
  (The owner may want a short link for typing it on the TV remote.)

## 4. Install on the TV (laptop on the same Wi-Fi)
Ask the owner to do the TV steps with the remote and read you anything shown on screen.
1. TV: Settings › System › About › press OK on "Android TV OS build" 7 times (turns on Developer options).
2. TV: Settings › System › Developer options › turn on **USB debugging** (and **Wireless debugging** if listed).
3. Find the TV's IP: Settings › Network & Internet › the Wi-Fi network.
4. Connect: if Wireless debugging shows a pairing code, `adb pair <ip>:<pair-port>` then `adb connect <ip>:<port>`.
   Otherwise `adb connect <ip>:5555` and the owner presses **Allow** on the TV.
5. `adb install -r tv-home.apk` (the release-signed build, so later Downloader updates install over it).
6. Turn on the Home-button helper. First check what's already enabled:
   `adb shell settings get secure enabled_accessibility_services`
   If that's `null` or empty:
   `adb shell settings put secure enabled_accessibility_services com.tvhome.launcher/com.tvhome.launcher.HomeButtonService`
   Otherwise append it with `:` between entries. Then:
   `adb shell settings put secure accessibility_enabled 1`
   (Doing this over ADB also avoids Android 13+'s "restricted setting" block for sideloaded apps. If the owner
   turns it on by hand and the switch is greyed out, run
   `adb shell appops set com.tvhome.launcher ACCESS_RESTRICTED_SETTINGS allow`.)
7. Press Home on the remote to test, then go through the checklist below.

**Don't** disable the Google TV launcher unless the helper fails after a Google update. If it does, and only
with the owner's OK:
`adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx`
`adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith`

## Test checklist
- Home from inside Netflix/YouTube/Plex returns to TV Home. Back from an app's main screen returns to TV Home.
- TV off/on lands on TV Home (within a few seconds).
- Remote's SOURCES/input button, voice/Assistant button, Ambilight and Philips menu buttons still work.
- Moving across the row is smooth and the screen appears right away after Home.
- Edit row: move, replace, remove, add, Done; the row survives a TV restart.
- Install a new app from the Play Store: it shows up in All apps with a logo tile and a color.
- Colors marked "~" in the project's deployment plan (Prime Video, Disney+, Peacock, Pluto TV, Tubi, Apple TV,
  Play Store) look right next to their real logo tiles; adjust in `Brands.kt` if not.

## Going back to the normal Google TV home
- Settings › Accessibility › turn off "TV Home – Home button" (or
  `adb shell settings put secure enabled_accessibility_services ""` if nothing else was enabled).
- If the Google TV launcher was disabled, re-enable it **before** uninstalling TV Home:
  `adb shell pm enable com.google.android.apps.tv.launcherx`
  `adb shell pm enable com.google.android.tungsten.setupwraith`
- Uninstall: `adb uninstall com.tvhome.launcher` (or Settings › Apps › TV Home › Uninstall).
