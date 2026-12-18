# Overdrive Mobile 4.0.0-alpha.2

[Download the Android alpha](https://github.com/Mackess1/OverDrive-Mobile/raw/alpha/release/alpha/OverdriveMobile-4.0.0-alpha.2.apk)

Package `com.overdrive.remote`, version code 48. APK SHA-256 `cf1e5231a08718eb80e6d09dd1bfd99526022457b96cfef51e8c271692980064`.

## Changes in alpha.2

Tap a recent Sentry clip to inspect its event timeline and play it in the existing player. Event times and camera names require the car’s recording metadata. Charging shows the reported limit or target. Select a recent trip to explore its charts and scores. Speed interval estimates require consecutive samples at most two seconds apart. Surround shows recent speed, gear and steering when available. The traffic illustration stays in Preview.

## Try the new screens

Tap Sentry on the bottom bar. Scroll the top strip horizontally to reach all 15 layouts. On Sentinel, Pit wall, Thumb, Daylight or Route choose Set home. Reset home returns to your prior dashboard. Preview shows example readings separately. Exit preview to return to car data.

The Android Page hosts packaged HTML, CSS and SVG in a local WebView. It uses the app's existing car connection. The APK does not modify the vehicle software. Commands open existing pages for confirmation. Surround View has no live lane feed. Quick shift is a shortcut, not a direct command. Event sides are inferred only from named recordings. Missing signals remain unavailable. The route is a local trace, not a street map. Savings uses up to 100 loaded trips in the past 30 days and the cost currency of the vehicle. Enter fuel rates in the same currency.

## Build notes

Use the checked-in 3.6.2 APK as input. Work outside the repository with apktool 3.0.3, JDK 17 and Android SDK 36. With the current directory containing the mobile checkout, run these commands in PowerShell. Set ANDROID_HOME and add the JDK and Android build tools to PATH first.

```powershell
apktool d mobile/release/OverdriveMobile-3.6.2.apk -o alphaapp
python mobile/patch/v4build/prepare.py alphaapp
$android = "$env:ANDROID_HOME/platforms/android-36/android.jar"
New-Item -ItemType Directory -Force v4bin,v4dex
$src = Get-ChildItem v4stubs -Recurse -Filter '*.java' | ForEach-Object FullName
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $android -d v4bin $src mobile/patch/MobileFour.java
$classes = Get-ChildItem v4bin/com/overdrive/remote/alive/MobileFour*.class | ForEach-Object FullName
d8.bat --min-api 26 --lib $android --classpath v4bin --output v4dex $classes
Copy-Item v4dex/classes.dex v4dex/classes6.dex
apktool b -f alphaapp -o base4.apk
jar --update --file base4.apk --no-manifest -0 -C v4dex classes6.dex
zipalign -f -p 4 base4.apk aligned4.apk
```

Sign aligned4.apk with apksigner using your own local signing setup. Do not package the generated compile stubs. To smoke-test the artboards install jsdom 26 in the parent folder and run `node mobile/patch/v4build/check.cjs`. These DOM tests do not establish Android or vehicle compatibility.

The existing updater polls main/release/alpha/latest.json. This branch alone does not change that feed.
