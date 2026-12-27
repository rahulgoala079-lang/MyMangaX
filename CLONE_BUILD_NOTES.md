# MyManga — Kotatsu clone build

This folder is the Kotatsu source (devel branch, version 9.4.1) turned into an
independent clone app.

## What was changed

| File | Change |
|---|---|
| `app/build.gradle` | `applicationId` is now `com.my.mangaclone` (was `org.koitharu.kotatsu`). The debug build type no longer adds the `.debug` suffix, so `assembleDebug` produces an APK with the plain `com.my.mangaclone` id. `namespace` is left as `org.koitharu.kotatsu` on purpose: it is the Kotlin package name of every source file (`R`, `BuildConfig` imports), not the app id. |
| `app/src/main/res/values/strings.xml` | `app_name` → `MyManga` |
| `app/src/debug/res/values/strings.xml` | `app_name` → `MyManga` (the debug source set overrode it with "Kotatsu Dev") |
| `app/src/debug/res/values/constants.xml` | sync authorities and account type → `com.my.mangaclone.*` (they were `org.koitharu.kotatsu.debug.*`, which would collide with an installed official debug build) |
| `app/src/main/res/values/constants.xml` | sync authorities and account type → `com.my.mangaclone.*` (same reason, for release builds) |
| `.github/workflows/build_clone.yml` | new workflow: JDK 17, Android SDK 36 + build-tools 35.0.0, `./gradlew assembleDebug`, uploads `app-debug.apk` as artifact `MyManga-Clone-APK` |

## Build it on GitHub (no PC needed)

1. Create a new empty repository on GitHub.
2. Upload this folder to it (Add file → Upload files, drag the whole folder, commit).
3. Open the **Actions** tab → **Build MyManga Clone APK** → **Run workflow**.
4. After ~10–20 minutes open the finished run and download the artifact
   **MyManga-Clone-APK** (a zip that contains `app-debug.apk`).
5. On the phone: allow "install unknown apps" for your browser/file manager and
   open the APK.

The APK installs next to the official Kotatsu app because the package id is
`com.my.mangaclone`.
