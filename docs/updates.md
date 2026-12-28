# Updates

Overdrive Mobile checks this GitHub repo for new versions and tells you when there's one. You choose when to
install it.

## New update? You'll know when you open the app

Every time you open the app (at most every 10 minutes) it checks this repo. If there's a newer version, it shows
what's new with an **Update now** button. It also checks once a day in the background and sends a notification.

You can also check straight away: **More → About → Check for updates**. **What's new** on the same
page opens the [list of every version and what changed](../CHANGELOG.md).

## Installing it

1. Tap **Update now**. The app downloads the new version and shows the progress.
2. The first time, Android asks you to **allow Overdrive Mobile to install apps**. The app opens that setting for you;
   switch it on, go back and tap **Update now** again.
3. Android shows its **Update** screen: tap **Update**. On Android 12 and newer, once the app has updated itself one
   time, Android may skip this screen.

Nothing installs until you tap **Update now**. There is no automatic install.

Your car address, login, theme, widgets and language are kept.

On 3.4.4 and 3.5.0, **Download** opened the new version in your browser instead. 3.5.1 brings back the in-app install,
so the update *to* 3.5.1 still goes through the browser once.

## Stable or Alpha

**More → App settings → Updates → Update channel** picks which versions you get:

- **Stable** (the default): versions that have already been tried on Alpha.
- **Alpha**: every new version as soon as it's out, before it's checked. It may have bugs. If Stable ever has a
  newer version than Alpha, you get that one.

Changing the channel checks for updates straight away. Going back from Alpha to Stable doesn't take you back to
an older version; you stay on the one you have until Stable catches up.

The app reads [`release/latest.json`](../release/latest.json) for Stable and
[`release/alpha/latest.json`](../release/alpha/latest.json) for Alpha.

## Is it safe?

- The app reads [`release/latest.json`](../release/latest.json) from this repo to see the newest version.
- The APK comes from the [release folder](../release) of this repo. The app checks its SHA-256 against
  `latest.json` and won't install it if they don't match. Its SHA-256 is in
  [`SHA256SUMS.txt`](../release/SHA256SUMS.txt) if you want to check it.
- Android only installs an update signed with the same key as the app you have, so nobody else can push an update
  over it.

## If it doesn't work

- *Couldn't check for updates*: the phone has no internet, or GitHub isn't reachable. It tries again tomorrow, or
  tap **Check for updates**.
- *App not installed* / *Update failed*: you installed a build signed with another key (for example the original
  2.0.0). Uninstall it once and install the latest APK from the [release folder](../release). See
  [Install](install.md).
- You can always update by hand: download the newest APK from the [release folder](../release) and open it.

## Updating OverDrive on the car

<p align="center"><img src="images/car-update.png" width="640" alt="OverDrive update offer and install progress"></p>

Overdrive Mobile can also update **the OverDrive app on your car**, the same way OverDrive's own web page does.

- **More → App settings → Updates → Check car for updates** asks the car if a newer OverDrive is out. The line above
  the button shows the version on the car.
- The app also checks the car **twice a day** when you open it, and offers each new version once.

When there's an update you see the version change, the release notes and what to expect:

- the car's OverDrive restarts and is **offline for a few minutes** (the car says how long);
- if you use a **free tunnel whose link changes** (for example a Cloudflare quick tunnel), the link may be different
  afterwards: update it in **Settings → Connection**;
- if OverDrive suggests **updating from the car screen**, you'll see that too;
- don't turn the car off while it installs.

Tap **Install on car** to start. A progress card shows *Downloading*, *Checking the download*, *Stopping OverDrive*
and *Installing*, then waits for the car to come back and shows **OverDrive updated**. You can hide the card; the
update carries on in the car.

Things that can stop it:

- **OverDrive's security lock** (car-screen approval) is on: approve it on the car, or update from the car.
- **Public sharing mode** is on in OverDrive: OverDrive refuses remote installs then, for safety.
- Your car is on OverDrive's **Alpha channel**: you pick a version from a list there, so choose it on the car or on
  OverDrive's web page.
