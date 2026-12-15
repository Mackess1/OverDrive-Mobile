# Install Overdrive Mobile

Overdrive Mobile isn't on the Play Store, so you install the APK file directly. It takes about a minute.

## 1. Download

On your phone, open **[OverdriveMobile-2.10.0.apk](../release/OverdriveMobile-2.10.0.apk)** and tap **Download**
(the ⬇ button at the top right of GitHub's file view).

## 2. Allow the install

When the download finishes, tap the file. Android will ask for permission to install apps from your browser or
file manager:

1. Tap **Settings** in the message.
2. Turn on **Allow from this source**.
3. Go back and tap **Install**.

If Google Play Protect warns that the app is unknown, tap **More details → Install anyway**. It warns because the
app isn't from the Play Store.

## 3. Open and connect

Open **Overdrive Mobile** and follow **[Connect to your car](connecting.md)**.

## Updating

Download the newer APK and install it over the old one. Your login and settings are kept.

> **Coming from a version not built here?** The original 2.0.0 build was signed with a different key. Android
> refuses to install over an app signed with another key, showing *"App not installed"* or *"conflicts with an
> existing package"*. Uninstall the old app first, then install. You'll need to enter your car address and access
> code again.

## Check your download (optional)

Each release has its SHA-256 checksum in [`release/SHA256SUMS.txt`](../release/SHA256SUMS.txt). On a computer:

```
sha256sum OverdriveMobile-2.10.0.apk          # Linux / macOS
certutil -hashfile OverdriveMobile-2.10.0.apk SHA256   # Windows
```

The result should match the line in that file.
