# Install Overdrive on your iPhone

Overdrive isn't on the App Store. **AltStore** installs it for free from a Windows PC, then renews it for you before
Apple's 7-day limit runs out.

> **Early version.** Overdrive for iOS 0.1.0 has not been tried on a real iPhone or with a car yet. Start with
> **Demo**, which needs no car.

## What you need

- An iPhone with **iOS 17 or later**, and its USB cable
- A Windows PC that is on regularly, on the **same Wi-Fi** as the iPhone
- An Apple ID. A free one is enough, and a spare one is a good idea because AltStore asks for its password.
- A free GitHub account, to download the app

## 1. Set up your PC

1. Install **iTunes** from the Microsoft Store. Open it and sign in with your Apple ID.
2. Download **AltServer for Windows** from [altstore.io](https://altstore.io). Unzip it and run **Setup.exe**.
3. Search for **AltServer** in the Start menu and choose **Run as administrator**. If Windows asks about network
   access, allow **private networks**.

AltServer has no window. Its icon is at the right end of the taskbar, sometimes behind the **^** arrow.

## 2. Put AltStore on your iPhone

1. Connect the iPhone with the cable, unlock it and tap **Trust**.
2. In iTunes, open your iPhone's page and turn on **Wi-Fi sync**. Automatic renewal needs this.
3. Click the AltServer icon, choose **Install AltStore** and pick your iPhone.
4. Enter your Apple ID and password. AltStore says they are sent only to Apple.
5. Wait for the message that it worked. If AltStore isn't on your Home Screen, restart the iPhone.

## 3. Allow it on your iPhone

1. Open **Settings → General → VPN & Device Management**, tap your Apple ID, then tap **Trust**.
2. Open **Settings → Privacy & Security → Developer Mode** and turn it on. The iPhone restarts.

## 4. Install Overdrive

1. On the iPhone, sign in to GitHub in Safari and open the
   [build page](https://github.com/Mackess1/OverDrive-Mobile/actions/runs/50587669168).
2. Under **Artifacts**, tap **OverdriveMobile-unsigned**. This download is available until 20 March 2027.
3. Open the **Files** app and tap the downloaded zip. It unpacks to **OverdriveMobile-unsigned.ipa**.
4. Open AltStore, go to **My Apps**, tap **+** and choose that file. Stay on the same Wi-Fi as your PC, or keep the
   cable connected.
5. Open **Overdrive** and choose **Demo** to look around, or enter your car's address and access code.

## Keep it working

Overdrive stops opening 7 days after it was last renewed. AltStore tries to renew it in the background when:

- your PC is on and **AltServer is running** (set it to open when Windows starts)
- the iPhone is on the **same Wi-Fi** as the PC, or connected by cable
- **Background Refresh** is on in AltStore's settings

To renew it yourself, open AltStore → **My Apps** → **Refresh All**. Doing this once a week is the safest habit.

## Limits of a free Apple ID

- Only **3** apps installed this way can be active at a time, and AltStore is one of them.
- The Overdrive **widgets** may not work, because they need sharing that a free Apple ID may not allow.

## If something goes wrong

| Problem | Try this |
|---|---|
| Overdrive or AltStore won't open after a week | Connect the iPhone by cable and run **Install AltStore** again from AltServer, without deleting AltStore first. Then open AltStore and tap **Refresh All**. |
| AltStore can't find AltServer | Check that AltServer is running and both are on the same Wi-Fi, or connect the cable. |
| "Untrusted Developer" | Repeat the first step of part 3. |
| AltServer can't sign in or can't see the iPhone | Uninstall the Microsoft Store versions of iTunes and iCloud, and install both from Apple's website. |
| It says there are too many apps | In AltStore's **My Apps**, hold an app you don't need and deactivate it. |

More help: [AltStore's own guide](https://faq.altstore.io/altstore-classic/how-to-install-altstore-windows) and
[troubleshooting page](https://faq.altstore.io/altstore-classic/troubleshooting-guide).
