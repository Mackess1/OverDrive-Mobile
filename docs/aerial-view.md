# Aerial view

<p align="center"><img src="images/aerial-view.jpg" width="640" alt="Illustration of Live view in Aerial mode, and the Adjust panel with the front camera selected"></p>
<p align="center"><sub>Illustration. The ground picture is made by the app's own stitching from sample camera pictures in
the open-source <a href="https://github.com/xixu-me/AVM">AVM project</a> (MIT licence), not from a BYD.</sub></p>

**Live view → Aerial** shows the car from above, like the 360° view on the car's screen. Your phone joins the four
cameras into one picture of the ground around the car and puts your car (the 3D car, with your paint) in the middle.

## How it works

- The car sends its four cameras as one picture, the same as **All**. Your phone does the joining, so it costs the
  car nothing extra.
- Each camera's picture is laid flat onto the ground and blended with its neighbour where they meet.
- **Pinch** to see more or less around the car.
- If the 3D car is off (**More → App settings → Your car**), a plain car shape is shown instead.

## Line it up once

BYD sets up the cameras on each car at the factory, and the app can't read those settings, so it starts from
typical positions for your model. The first time, line it up:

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
5. Tap **Done**. Settings are saved on your phone.

## What to expect

- Things that stand up (walls, kerbs, people, other cars) look **stretched outward**. That's normal for every
  bird's-eye view, BYD's and Tesla's included: only the ground is drawn to scale.
- It's **softer** than the car's own view, because each camera gets a quarter of the streamed picture. **High**
  quality in **Settings → Live view quality** helps.
- Where two cameras meet, a line may not join perfectly at first: adjust the cameras on each side.
- If your phone's graphics can't draw it, you'll see *Aerial view doesn't work on this phone*.

[Back to the user guide](using-the-app.md#live-cameras)
