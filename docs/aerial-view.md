# Aerial view

<p align="center"><img src="images/aerial-view.jpg" width="640" alt="Illustration of Live view in Aerial mode, and the Adjust panel with the front camera selected"></p>
<p align="center"><sub>Illustration. The ground picture is made by the app's own stitching from sample camera pictures in
the open-source <a href="https://github.com/xixu-me/AVM">AVM project</a> (MIT licence), not from a BYD.</sub></p>

**Live view → Aerial** shows the car from above, like the 360° view on the car's screen. Your phone joins the four
cameras into one picture of the ground around the car and puts your car (the 3D car, with your paint) in the middle.

## How it works

- The car sends its four cameras as one picture, the same as **All**. Your phone does the joining, so it costs the
  car nothing extra.
- Each camera's picture is laid flat onto the ground and blended with its neighbour where they meet. On the Atto 3 the
  joins are at the angles BYD uses.
- The cameras don't expose or colour the picture alike, so your phone compares them on the ground both can see, beside
  each corner of the car, and matches them. It leaves a corner mostly alone when the two see different things there,
  such as a kerb.
- **No camera sees under the car.** The app darkens that area like a shadow. It isn't a live picture of the ground
  there. The car's own screen can fill it in from what the cameras saw while driving; the app can't.
- **Pinch** to see more or less around the car.
- If the 3D car is off (**More → App settings → Your car**), a plain car shape is shown instead.

## Atto 3: factory calibration built in

On the **Atto 3 (and Atto 3 EVO)** the aerial view starts from **BYD's own factory calibration** for the four
cameras: the exact lens (an equidistant fisheye), angle and position of each one, taken from the car's own 360
view app. It should line up without any adjusting. If a line is slightly off where two cameras join, tap
**Adjust**, pick that camera and nudge it: **Tilt**, **Turn** and **Lean** move it by up to 15°, **Height**,
**Forward / back** and **Sideways** by up to 30 cm. **Reset** goes back to the factory values.

Each car is measured on its own at the factory, and those exact values aren't readable without root, so the
model's standard values are used. They're very close.

## Use BYD's settings

On other models, the app can use BYD's own camera settings if the car's 360 app carries them. It needs an **OverDrive
release newer than 73.1**, and the car must be awake.

1. Open **Live view → Aerial**, tap **Adjust**, scroll down and tap **Use BYD's settings**.
2. If it asks for the **car type number**: in OverDrive on the car, open **Diagnostics → ADB Console**, run
   `getprop persist.sys.car.type`, and enter the number it shows. Newer OverDrive
   releases will send it by themselves.

This works only on cars whose 360 app is `com.byd.avc`. Some models use another one, `com.byd.avm`, which the app can't
read yet. On those, [line it up yourself](#other-models-line-it-up-once).

They're the standard values for the model, not your own car's. Only some models have them, and this has only been
checked against BYD's files, not on those cars. If it looks worse, tap **Adjust → Remove BYD's settings**.

## Sealion 7: set up for you

If your car in the app is a **Sealion 7**, Aerial view and 3D use BYD camera settings that are built in. There is nothing to
tap. The **BYD Sealion 7 Performance, 2025** button from 4.2.14 is gone, and the values it set are no longer used.

The Sealion 7's own 360 app doesn't carry its camera settings. These come from another BYD car app and are for a car of
almost the same size. BYD doesn't say which model it is, so this is a guess, and it hasn't been confirmed live in a car. If a
line is slightly off, nudge that camera with **Adjust**. If the picture doesn't line up at all, try another camera set.

## Try another camera set

<p align="center"><img src="images/camera-sets.webp" width="640" alt="Adjust with the Camera set button, and the list of camera sets with the car each is probably for"></p>

For the Sealion 7, and any other model except the Atto 3, which has its own:

1. Park on flat ground with straight lines, for example in a parking bay.
2. Open **Live view → Aerial → Adjust** and tap **Camera set**.
3. Pick one, tap **Done**, and see whether the lines are straight and meet where the cameras join.
4. If not, go back and try the next. The sets for a car nearest yours in size are at the top.

Each set shows BYD's project code, the car it's probably for in brackets, and that car's size. **A question mark means it's a
guess from the size**: BYD doesn't name the cars. Codes joined with a slash are the same settings. The view only draws the
picture, so trying them can't change anything on the car. Picking a set clears your own small corrections.

Found one that lines up? Send your model, year and the code with **Send feedback**, so it can be set up for everyone.

## Other models: line it up once

The app starts from typical positions for your model. The first time, line it up:

1. Park beside straight lines, for example in a parking bay, or next to floor tiles.
2. Open **Live view → Aerial** and tap **Adjust**.
3. Pick a camera (**Front**, **Right**, **Rear** or **Left**). The other cameras go darker so you can see which part
   you're changing.
4. Move the sliders until the lines in that part are straight and meet the lines from the cameras next to it:
   - **Tilt**: how far the camera points down. Usually the main one to change.
   - **Height**, **Forward / back**, **Sideways**: where the camera is on the car.
   - **Turn** and **Lean**: small corrections if the picture is twisted.
   - **Field of view** and **Fisheye**: the lens. Change these if straight lines curve.
   - **Picture shift**: if the lens centre isn't in the middle of the picture.
   - **Turn picture** and **Mirror**: if a camera's picture comes upside down, sideways or mirrored.
   - **Reset** puts that camera back to the starting values.

   To set an exact value, tap the number above a slider and type it. That's handy if someone with the same model gives
   you theirs.
5. Tap **Done**. Settings are saved on your phone.

## What to expect

- Things that stand up (walls, kerbs, people, other cars) look **stretched outward**. That's normal for every
  bird's-eye view, BYD's and Tesla's included: only the ground is drawn to scale.
- It's **softer** than the car's own view, because each camera gets a quarter of the streamed picture. **High**
  quality in **Settings → Live view quality** helps.
- Where two cameras meet, a line may not join perfectly at first: adjust the cameras on each side. A raised kerb can
  still look broken there, because the app treats everything as flat ground.
- If your phone's graphics can't draw it, you'll see *Aerial view doesn't work on this phone*.

## 3D (beta)

<p align="center"><img src="images/3d-view.jpg" width="640" alt="Illustration of the 3D view: the car seen from behind and from the front left, with the camera pictures around it"></p>
<p align="center"><sub>Illustration from the app's own drawing code, using a test pattern instead of real camera pictures.</sub></p>

**Live view → 3D beta** puts the same four cameras on a bowl around your 3D car, so you can look at it from any
side, like the 3D view in BYD and Tesla cars.

- **Drag** to go around the car or look from higher or lower. **Pinch** to come closer or move away.
- The ground is flat for 5 m around the car, then the picture curves up like a bowl, so things further away
  stand up instead of being stretched across the ground.
- It starts from the same height, distance and lens angle as BYD's own 3D view.
- It uses the same camera settings as **Aerial**, so **Adjust** works here too.
- It's experimental. Under the car there's no picture (no camera sees it), and things near the car that stand up
  can look bent. Tell us how it looks on your phone in [Feedback](feedback.md).

[Back to the user guide](using-the-app.md#live-cameras)
