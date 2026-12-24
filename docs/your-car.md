# Your car: 3D, paint, nickname and picture

<p align="center"><img src="images/your-car.png" width="320" alt="Your car settings"></p>

**More → App settings → Your car**

## 3D or static

Turn on **3D car on Home** to show the model selected by your car. Tap a colour swatch, then return to Home and drag the car sideways to rotate it. The check mark identifies your saved paint. Switching back to a still picture keeps your choice.

![Settings illustration with the 3D switch on and off and Ruby red selected](images/home-mode.png)

If you already have a custom photo, Home starts in static mode until you enable 3D. Otherwise, 3D is on by default. Widgets, Find my car and style thumbnails keep their existing artwork. Camera angle and paint only affect the dashboard.

### Light that follows the clock

In the **Hero** style, the 3D car is lit for the time of day on your phone: bright by day, warm around sunrise and sunset, and
cooler and darker at night. The times are fixed (about 5:30 to 7:30 and 16:30 to 18:30), not the real sunset where you are.
Widgets, Live view and the cabin always use daylight.

<p align="center"><img src="images/hero-light.webp" width="900" alt="An Atto 3 Evo by day, in the evening and at night"></p>
<p align="center"><sub>Drawn by the app's own 3D car page on a computer.</sub></p>

While the 3D car loads, Home shows a still of it, then fades into the 3D one. There's no still the first time, after
you change the paint, or while a door or the boot is open.

### Supported models

Atto 2, Atto 3, Atto 3 Evo, Dolphin, Han, King GS / Destroyer 05, M6, Seagull, Seal, Seal 6 GT, Seal U, Seal U DM-i, Sealion 7 and Tang.

The app uses your connected model ID. If it cannot match that ID or your Android WebView cannot render the model, the original image stays in place. For a missing 3D view, check the selected car in OverDrive and update Android System WebView.

### Paint colours

![Eight paint options rendered on an Atto 3 Evo](images/home-paints.png)

#### Your own colour

If your paint isn't one of the eight, tap **Custom colour** under the swatches and type its colour code, for example
`#2C5D8A`. The box below the code shows the colour as you type. Tap **Save**, and the 3D car and the widgets
use that colour. BYD doesn't publish exact codes, so use the closest match you can find, and tap
**Custom colour** again to adjust it.

### Coxnificent Black

On the **Atto 3 Evo**, turn on **3D car on Home** and tap **Coxnificent Black** below the eight standard colours. Rotate the car to see the wolf on both sides, the bonnet and headlight graphics, and the tailgate lettering. Tap the plain black swatch to remove the graphics.

<p align="center"><img src="images/evo-home.png" width="45%" alt="Evo with wolf and bonnet decals"> <img src="images/evo-rear.png" width="45%" alt="Coxnificent lettering on the tailgate"></p>

*3D viewer previews with a simulated Home background.*

### Dashboard indicators

An unlocked car shows a red light at the front left handle. A yellow tyre ring marks a low reading using your configured warning threshold. The display also responds to reported window positions, climate, charging and sentry status. Check the native status readings for details. A missing ring does not confirm a normal reading.

![Hero layout illustration with a rear left tyre warning and the unlocked handle](images/hero-tyre.png)

*Renderer preview with a simulated low reading on the rear left tyre.*

If only one side reports a low tyre or open door, the viewer turns to that side. Drag to inspect the opposite wheels. When both sides have warnings, the far side can be hidden by the body.

On supported head units, Home follows the physical door and trunk sensors separately from the locks. A reported window percentage sets the opening. A small gap represents an open window when only a yes/no reading is available. With no sensor report the viewer uses the closed pose, which does not confirm closure. Check the vehicle directly if a reading is missing.

[Model sources and credits](../patch/assets/garage/MODELS.md) · Atto 3 Evo artwork by [Ddiaz Design](https://sketchfab.com/ddiaz-design), adapted under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/).

### Tyre pressure by each wheel

<p align="center"><img src="images/tyre-labels.png" width="760" alt="Tyre pressure labels beside each wheel"></p>

With the 3D car on, each tyre's pressure sits beside its wheel: under the wheels on the side facing you, and above the
roof (smaller) for the far side. They follow the wheels as you turn the car. A low tyre turns **amber**, a very low one
**red**, and the car turns to show it. Pressures are in bar, or psi if your car uses miles.

## Nickname

Type a name for your car (for example *Coxy*). It's used on Home, in the top bar, in the Sport style's greeting and
on every widget. Leave it empty to go back to the car's own name.

## Your own car picture

The app has a built-in picture for the BYD Atto 3 Evo. You can use a photo of **your** car instead; it shows in static mode on Home,
Find my car and all widgets.

The picture looks best as a **PNG with a transparent background**. The easiest way to make one:

1. Take a photo of your car from the front corner, in good light, with the whole car in frame.
2. Open **ChatGPT**, upload the photo and ask: *"Remove the background and give me a transparent PNG."*
3. Download the PNG it gives you to your phone.
4. In the app, tap **Choose car picture** and pick the PNG.

The app trims any empty space around the car so it sits nicely in every style. Tap **Use the built-in picture** to
go back.
