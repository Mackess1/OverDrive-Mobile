# Updates

From **2.2.0**, Overdrive Mobile can update itself from this GitHub repo.

## Check now

1. Open **More → App settings → Updates**. It shows the version you have.
2. Tap **Check for updates**.
3. If there's a newer version you'll see **what's new**. Tap **Update now**.
4. The download shows its progress. When it finishes, Android's install screen opens: tap **Update**.

Your car address, login, theme and language are kept.

## Automatic check

With **Check automatically** on (the default), the app looks once a day when you open it. It stays quiet unless
there's something new. Turn the switch off to check only when you tap the button.

## First update: allow installs

The first time, Android asks you to allow Overdrive Mobile to install apps. The app opens that setting for you:
turn on **Allow from this source**, go back and tap **Update now** again.

## Is it safe?

- The app reads [`release/latest.json`](../release/latest.json) from this repo to see the newest version.
- It downloads the APK from the same repo and checks its **SHA-256** against that file. If they don't match, it
  doesn't install.
- Android itself only installs an update signed with the **same key** as the app you have, so nobody else can push
  an update to you.
- Nothing is installed without you confirming on Android's install screen.

## If it doesn't work

- *Couldn't check for updates*: the phone has no internet, or GitHub isn't reachable. Try again later.
- *App not installed*: you installed a build signed with another key (for example the original 2.0.0). Uninstall it
  once and install the latest APK from the [release folder](../release). See [Install](install.md).
- You can always update by hand: download the newest APK from the [release folder](../release) and open it.
