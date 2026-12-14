# 2.0.1 patch

OverDrive Remote 2.0.0 was built separately (APK only, no source here). 2.0.1 is that APK
patched in place, so every 2.0.0 feature is unchanged:

- **Palette** remapped to CoxyDash × Mobile Monitor (teal-black, `#5EEAD4` accent, `#68DEFF` blue, `#FFC857` amber).
- **`Hooks.java`** (plain Java, added as `classes3.dex`):
  - `rootBg`: living background, three soft glows drifting slowly.
  - `navBar`: frosted glass nav bar with a light sheen sweeping across.
  - `navPill`: active tab glows amber and breathes; active icon and label turn gold.
  - `normalizeUrl`, `tunnelHeaders`, `withTunnel`: any tunnel (zrok, Cloudflare, ngrok, Tailscale,
    localtunnel, pinggy, own domain) or LAN IP; warning-page bypass headers on every request and in the web pages.
- New adaptive app icon.

Steps: `apktool d` 2.0.0 → patch smali (MainActivity `onCreate`/`buildNav`/`selectTab`, `Api.open`/`authHeaders`,
`WebFeaturesActivity`, `Prefs$Companion.normalizeUrl`, colour literals) → `apktool b` → add `classes3.dex`
(`javac -source 8` + `dalvik-exchange --min-sdk-version=26`) → `zipalign` → `apksigner`.
