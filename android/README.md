# CleanFrame for Android TV

Open CleanFrame from the Android TV app list or select it as the Android TV Home
app where the box supports that setting. The app uses the packaged CleanFrame
interface and public fonts. The default Home order is YouTube, Spotify, Netflix and
Stremio. Selecting a shortcut whose Android TV app is missing shows a message.
All apps lists the installed Android TV apps. The original CleanFrame Settings and
Apps on Home editor use the same preference storage and navigation as the browser.

## Build locally on macOS

Use JDK 17 or newer, Android SDK Build Tools 34 and the SDK's API 32 platform JAR.
Keep a local signing keystore and password file in ignored `.local/` with private
permissions. Reuse the same key for updates so Android can preserve app data.

```sh
python3 scripts/build-android.py \
  --java-home /path/to/jdk/Contents/Home \
  --build-tools /path/to/android-sdk/build-tools/34.0.0 \
  --platform-jar /path/to/android-sdk/platforms/android-32/android.jar \
  --keystore .local/android/cleanframe.p12 \
  --password-file .local/android/cleanframe-password
```

The script verifies the signed APK and saves it to `dist/CleanFrame-Android-TV.apk`.
To test on an authorized Android TV device, select the serial shown by
`adb devices` and install with
`adb -s SERIAL install --no-incremental -r dist/CleanFrame-Android-TV.apk`.

## Restore Altibox as the Home app

If CleanFrame is the current Home app, restore Altibox before uninstalling.
Open **Settings → Apps → Default apps → Home app** and select **Altibox TV**
if your box shows this menu. The **Open Altibox** action in CleanFrame's Back
dialog also opens Altibox TV directly.

On the Modell A with the original Home package `no.altibox.stb`, you can use ADB
to restore it while debugging is still available:

```sh
adb -s SERIAL shell cmd package set-home-activity --user 0 no.altibox.stb
adb -s SERIAL shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
```

Check that the last line starts with `no.altibox.stb/`, then press Home on the
remote and confirm the Altibox screen opens.

## Remove CleanFrame from the Altibox

Restore the original Home app first if you selected CleanFrame as the default.

1. On the Altibox, open **Settings → Apps → See all apps → CleanFrame →
   Uninstall**. This removes the app and its saved layout and preferences.
2. If you installed **CleanFrame Install Test**, uninstall it from the same
   Apps menu.
3. If you enabled debugging for this setup, open **Developer options**. To
   remove previously approved computers, choose **Revoke USB debugging
   authorizations** if available. This revokes access for every approved
   computer. Then turn off the debugging option you enabled. On the Modell A,
   **USB debugging** can also control ADB access over Wi-Fi.

If you prefer to uninstall from the Mac, do this before turning off debugging.
Use `adb devices` to find the connected Altibox serial and substitute it for
`SERIAL`. Run the second uninstall only if you installed the test app.

```sh
adb -s SERIAL uninstall local.cleanframe.tv
adb -s SERIAL uninstall local.cleanframe.installtest
```
