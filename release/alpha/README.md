# Overdrive Mobile 4.0.0-alpha.3

[Download the Android alpha](https://github.com/Mackess1/OverDrive-Mobile/raw/alpha/release/alpha/OverdriveMobile-4.0.0-alpha.3.apk)

Package `com.overdrive.remote`, version code 49. APK SHA-256 `c365316dc59bd257b15b678335ece0ba71e543e4c6d922c64d4994f6ac2a447c`.

## Home styles

In More → Theme & style → Home style, tap Watch, Command Centre, One Hand, Daylight or Map. Preview the layout with your car data, then choose Use as home. Reopen the active layout to restore the previous home. Existing themes remain available. Map draws the latest recorded GPS trace on a grid. Find my car opens the native map.

## Features

Sentry sits immediately before More. Select a recording for its thumbnail, event timeline and playback. More → All features includes battery, charging, trips, scores, savings, ADAS, command wheel and automations. Related screens also have shortcuts. Command wheel opens existing controls. The packaged local WebView renders the layouts inside Android pages.

ADAS polls the car's widget service while visible. Speed, power, pedals and blind-spot events depend on vehicle support, the car's monitoring configuration and matching clocks. Alerts expire after three seconds. No alert may also mean the vehicle is not reporting. The display is for reviewing data only. Lane and traffic tracks exist only in Demo. This APK does not change the car's software.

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
