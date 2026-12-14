# Connect to your car

The app needs two things: an **address** where your phone can reach OverDrive on the car, and your **access code**.

## The address

OverDrive's web server runs on the car on port **8080**. Your phone can reach it in one of two ways.

### Away from the car: a tunnel

A tunnel gives the car a web address that works from anywhere. Use whichever one you set up in OverDrive
(**OverDrive → Remote access**):

| Tunnel | Example address |
|---|---|
| zrok | `https://abc123.share.zrok.io` |
| Cloudflare Tunnel | `https://word-word-word.trycloudflare.com` or your own domain |
| ngrok | `https://1a2b-3c4d.ngrok-free.app` |
| Tailscale | `https://mycar.tail1234.ts.net` or the car's `100.x.y.z` address |
| localtunnel | `https://mytunnel.loca.lt` |
| pinggy | `https://xyz.a.pinggy.link` |
| Your own domain | `https://car.example.com` |

You can paste the address with or without `https://`. The app adds it for you.

Some tunnel services show a "you're visiting a tunnel" warning page to browsers. The app automatically skips the ones
from zrok, ngrok, localtunnel and pinggy.

### Near the car: Wi-Fi

If your phone and the car's head unit are on the same Wi-Fi, use the car's IP address, for example `192.168.1.50`.
The app adds `http://` and port `:8080` automatically. You can find the IP in OverDrive or in your router.

### Scan instead of typing

On the setup screen, tap **Scan car QR code** and point your camera at the QR code under **Remote access** in
OverDrive. That fills in the address; you still type the access code.

### Backup address

In **Settings → Backup address**, you can add a second address, usually the Wi-Fi one. If the main address doesn't
answer, the app tries the backup.

## The access code

This is the same code you type into the OverDrive web login. You'll find it under **Remote access** on the car.

The app reads the car's device ID, combines it with your code and swaps the result for a **sign-in session that
lasts a year**. The code itself isn't stored on your phone.

## Connect

1. Open Overdrive Mobile.
2. Enter or scan the **car address**.
3. Enter the **access code**.
4. Tap **Connect**.

If the car is asleep or offline you may see *"Signed in. The car didn't answer yet"*. That's fine: the app will
fill in as soon as the car is reachable.

## Changing it later

- **Settings → Connection**: change the main or backup address.
- **Settings → Sign out**: removes the session from your phone. You'll need the access code to connect again.
- **Settings → Signed-in devices**: see and revoke sessions on the car, for example a lost phone.
