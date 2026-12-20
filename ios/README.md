# Overdrive for iOS

Version 0.1.0 (1) • iOS 17 or later • Swift 5 mode • SwiftUI and Apple frameworks only

**Status** — not tried on an iPhone or a car yet. The source was prepared on Windows. Neither an Xcode build nor a simulator run has been verified here. This is an unofficial client, not affiliated with BYD.

## Explore

Choose Demo on Connect for a locally simulated car. Changes stay in the sample. Find, boot and flash acknowledge the command without simulating external hardware. Device authentication still applies to unlock, start and turn off. Sign out to leave Demo. For a real connection, enter or scan the OverDrive address and type the car’s access code. The backup must point to the same vehicle. Only enter trusted addresses. Both addresses receive the same session when used. Prefer HTTPS because local HTTP exposes requests to observers on the network.

Home supports Studio, Cabin, Pulse, Glow and Dock. Pull down to refresh. The timestamp belongs to the last successful reading and stays visible offline. Controls includes windows, lights, power, boot and a map with walking directions. Climate includes fan and supported seat functions. Activity contains trip routes, charging sessions, supported charge limits and recent sentry events. More manages appearance, units, connection and widget designs.

Save up to six named designs in More → Widget editor. Change a setting or name to enable Save. Add Overdrive from the widget gallery, then edit the widget to choose a design. Medium displays the first five selected actions and large displays up to eight. To vent, tap the wind button and then the confirmation within 45 seconds. Widget refresh is requested every 30 minutes and scheduled by iOS. Lock Screen families show a compact summary. The reading time and the clock are separate. The clock uses SwiftUI’s time style and redraws are system-controlled.

## Build and test on macOS

Install Xcode 16 or newer and an iOS 17+ simulator runtime. From the repository root run

```sh
brew install xcodegen
cd ios
xcodegen generate
open OverdriveMobile.xcodeproj
```

Select OverdriveMobile, choose an iPhone simulator, and run or use Product → Test. The standalone OverdriveTests target compiles Shared directly and uses injected responses. It needs neither a vehicle nor a network. Regenerate the project after changing project.yml or adding files. Generated Info plists and the Xcode project are ignored.

For Debug screenshots, use a fresh simulator with launch arguments `-demo -style 0 -tab home`. Styles 0–4 follow the order above. Tab values are `home`, `controls`, `climate`, `activity`, `more` and `editor`. The shortcut leaves an existing real session alone. To exercise authentication, configure a passcode or simulated biometrics. Verify QR scanning, permission denials, local networking, Keychain access after reboot, widget actions and Face ID on hardware before relying on this client.

The iOS workflow selects an installed Xcode and an available iPhone, generates the project, runs tests, captures eight Demo screenshots, then builds unsigned Release for generic iOS. It uploads Demo-screenshots and OverdriveMobile-unsigned. The screenshots step uploads existing images even after a capture failure.

## Signing and installation

An unsigned IPA cannot be installed directly. Build and sign with your own Apple ID in Xcode or re-sign the app and embedded extension with a sideloading tool. In Xcode select your team for both targets and use unique bundle identifiers if needed. A free Apple ID signature lasts seven days and may not support App Groups. TestFlight and App Store distribution require the paid Apple Developer Program.

For widget sharing, provision both targets with App Group `group.com.overdrive.remote.ios` and Keychain group `$(AppIdentifierPrefix)com.overdrive.remote.ios.shared`. The signed prefix must match SharedKeychain in both built Info plists. If you change group identifiers, update Shared.entitlements, project.yml and Shared/Storage.swift together. If your profile cannot provide these capabilities, remove unsupported entitlements from both targets when signing. The app falls back to private defaults and its own Keychain. A widget without access displays “Open the app”.

The access code is used only for sign-in. The session uses AfterFirstUnlockThisDeviceOnly. Sign out deletes the session and cached vehicle data. Commands have a 60-second timeout and only fall back on host lookup or connection refusal. If a command times out, check the car before sending another. Reads have a 15-second timeout. Redirects are refused. Apple Maps supplies maps and reverse geocoding. Distance is straight-line distance from the phone, with Apple Maps handling walking directions.

## Outside 0.1

Live camera view, recording playback, automations, notifications and the other “On the car” pages are omitted. Camera access is limited to QR scanning. Vehicle artwork is drawn locally unless you select a photo. Route, seat, charge and location details depend on the data supplied by the vehicle.

