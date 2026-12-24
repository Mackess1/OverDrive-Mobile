# Troubleshooting

## "App not installed" / "conflicts with an existing package"

You have a copy signed with a different key, usually the original 2.0.0 build. Uninstall it, then install the new
APK. See [Install](install.md#updating).

## Google Play Protect blocks the install

Tap **More details → Install anyway**. It warns because the app isn't from the Play Store.

## Can't connect / "Can't find the car's address"

- Check the address in **Settings → Connection**. Open it in your phone's browser: you should see the OverDrive login
  page.
- Make sure the tunnel is running in OverDrive (**Remote access**). Free tunnel addresses (zrok public shares,
  trycloudflare, ngrok free) can **change** when the car restarts; copy the new one.
- Using Wi-Fi? Phone and car must be on the same network, and the address needs no `https://`, for example
  `192.168.1.50`.

## "The car didn't answer in time" / Offline

The car may be asleep, out of signal, or the head unit may be off. The app keeps trying and fills in when the car is
reachable. Waking the car (unlocking it or turning it on) usually helps.

## "Session expired - sign in again"

The year-long session ended or was revoked on the car. Go to **Settings → Sign out** and connect again with your
access code.

## Lock, unlock or find car fails

These commands go through BYD's cloud, which OverDrive must have set up (**More → Connectivity → BYD cloud**). They
can take 10 to 20 seconds. Check that your car has mobile signal.

## Widgets don't update

1. **Settings → Widget refresh** shouldn't be **Off**.
2. Allow background activity: **Android Settings → Apps → Overdrive Mobile → Battery → Unrestricted**.
3. Tap **Refresh widgets now** in the app.
4. Still stuck? Remove the widget and add it again.

## Widget says "Not synced"

Open the app and sign in. Widgets fill in after the first successful refresh.

## Live view stays black

Tap **Reconnect** if it's showing. Pick **Low** quality in Settings and try again; mobile data or slow tunnels struggle with High. Make sure the car's
cameras are running (OverDrive needs the car awake).

## Clips won't play

Very large clips over slow tunnels can take a while to start. Try on Wi-Fi, or check the clip plays in the OverDrive
web page.

## The app closes straight away

Update to the latest release. If it still happens, report it (below) and say which screen you were on.

## Reporting a problem

Open an issue on GitHub with:

- the app version (**Settings**, at the bottom)
- your phone model and Android version
- what you did and what happened, ideally with a **screenshot**
- your connection type (zrok, Cloudflare, Wi-Fi…)

**Never post your access code, tunnel address or session details.**
