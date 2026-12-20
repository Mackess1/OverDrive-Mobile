# Units

<p align="center"><img src="images/units.png" width="340" alt="Units settings: tyre pressure, temperature and distance"></p>

Choose how numbers are shown in **More → App settings → Units**.

| Setting | Choices | Automatic means |
|---|---|---|
| **Tyre pressure** | Automatic · bar · psi · kPa | psi if your car uses miles, otherwise bar |
| **Temperature** | °C · °F | — (°C is the default) |
| **Distance** | Automatic · km · mi | whatever unit your car reports |
| **Range** | Car's reading · Predicted | — (the car's reading is the default) |

## Predicted range

**Predicted** replaces the range your car shows with the one OverDrive works out from your own trips, so it follows
how you really drive. Home, widgets and notifications all use it. It's checked at most once a minute, each time the
app reads the car. Until OverDrive has learned enough from your trips, or if it can't be reached, you see the car's
reading.

On a plug-in hybrid (DM-i) this is the electric range. The fuel bar keeps the car's number.

Your choice applies everywhere the app draws numbers itself:

- every Home style, including the tyre labels on the 3D car
- home-screen widgets
- Quick Settings tiles
- notifications (charging, tyre pressure, the car status card)
- Find my car (walking distance: m/km or ft/mi)
- the low-pressure limit in Car notifications

Widgets and tiles redraw as soon as you change a unit.

**What doesn't change:** the car's own **Controls** and **Climate** pages, which come from OverDrive on the car,
keep the car's units. The climate temperature is still sent to the car in °C; with °F chosen it's only *shown* in °F,
so each step of the +/− buttons is 1 °C (about 2 °F).
