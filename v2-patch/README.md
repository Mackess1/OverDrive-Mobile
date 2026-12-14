# 2.0.x patch

OverDrive Remote 2.0.0 was built separately (APK only, no source here). 2.1.0 (Overdrive Mobile) is that APK
patched in place, so every 2.0.0 feature is unchanged:

- **Palette** remapped to CoxyDash × Mobile Monitor (teal-black, `#5EEAD4` accent, `#68DEFF` blue, `#FFC857` amber).
- **`Hooks.java`** (plain Java, added as `classes3.dex`):
  - `rootBg`: living background, three soft glows drifting slowly.
  - `navBar`: floating glass pill nav bar (inset, fully rounded) with a light sheen sweeping across.
  - `navPill`: active tab glows amber and breathes; icon pops and turns gold, gold dot under the label.
- **`Dash1.java`**: the 1.2.1 home dashboard as a 2.0 Page (replaces `HomePage` in `MainActivity.rootFor`):
  car hovering over an underglow, live dot, count-up range/battery, glowing charge gauge, lock/unlock/find/lights,
  quick actions (incl. Charging and Trips), status, Explore (Battery health, Sentry, Charging, Trips) and location.
  - `normalizeUrl`, `tunnelHeaders`, `withTunnel`: any tunnel (zrok, Cloudflare, ngrok, Tailscale,
    localtunnel, pinggy, own domain) or LAN IP; warning-page bypass headers on every request and in the web pages.
- **`Th.java`**: runtime themes. All 288 theme colour loads in the app read `Th` fields (patched `const` → `sget`);
  Settings gets a Theme picker (Coxy Teal, Midnight Blue, Ember, Violet, Graphite) and a Car data refresh.
- Status chip (live dot + Parked / Car on) in the top bar beside the car name; tap to refresh.
- Renamed to Overdrive Mobile (package unchanged so it updates in place).
- New adaptive app icon.

Steps: `apktool d` 2.0.0 → patch smali (MainActivity `onCreate`/`buildNav`/`selectTab`, `Api.open`/`authHeaders`,
`WebFeaturesActivity`, `Prefs$Companion.normalizeUrl`, colour literals) → `apktool b` → add `classes3.dex`
(`javac -source 8` + `dalvik-exchange --min-sdk-version=26`) → `zipalign` → `apksigner`.
