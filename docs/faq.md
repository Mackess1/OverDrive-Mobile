# FAQ

**Is this the official OverDrive app?**
No. Overdrive Mobile is a community phone app for OverDrive. It isn't affiliated with BYD or the OverDrive project.

**Does it change anything on my car?**
No. It uses the same API as the OverDrive web page. Commands you send (lock, climate and so on) do what the web page
would do.

**Do I still need OverDrive on the car?**
Yes. The app is a remote for OverDrive; it can't talk to the car without it.

**Does it work with my BYD model?**
If your car runs OverDrive, yes. Controls the car doesn't support are marked *Not supported on this car*.

**Why isn't it on the Play Store?**
It's a personal project shared for OverDrive users, so it's installed from the APK. See [Install](install.md).

**Is my data sent anywhere?**
Only to your car, at the address you enter. There are no accounts, ads, analytics or servers.

**Which tunnel should I use?**
Whichever you already use for OverDrive. For an address that never changes, Cloudflare Tunnel with your own domain
or Tailscale are the most reliable. Free zrok, trycloudflare and ngrok addresses can change when the car restarts.

**Can more than one phone use it?**
Yes. Each phone signs in with the access code, and you can see and revoke them in **Settings → Signed-in devices**.

**Why does unlocking ask me first?**
So an accidental tap, especially on a widget, can't open the car. You can turn it off in Settings.

**How do I get updates?**
The app checks once a day by itself and tells you when there's a new version. Tap **Download**, then open the file
to install it over the old one. Your settings stay. See [Updates](updates.md).
On older versions, download the newest APK from the [release folder](../release) and install it over the old one.

**Can I use the app in my language?**
English, Spanish, French and Arabic are built in: **More → App settings → Language**. See [Languages](languages.md).

**How much battery or data does it use?**
Very little. Widgets refresh at most every 15 minutes (30 by default), and Home refreshes only while it's open. Live
video uses the most data; choose Low quality on mobile data.


## Why does Google Play Protect say the app is harmful?

Overdrive Mobile isn't from the Play Store, so Play Protect doesn't know it. It is installed from a file, signed by
this project rather than a known Play developer. Older versions (up to 3.4.3) could also **install their own updates**
(the *install unknown apps* permission), which Play Protect is cautious about; 3.4.4 and later no longer have it. Together that can trigger a warning
or an "unsafe/harmful app" message, even though the app only talks to your own car.

- When installing, tap **More details → Install anyway**.
- If Play Protect offers to scan the app, letting it scan usually helps.
- The full source of every change is in [`patch/`](../patch), and the APK's SHA-256 is in
  [`release/SHA256SUMS.txt`](../release/SHA256SUMS.txt), so you can check you have the real file.
- Only install the APK from this repo.
