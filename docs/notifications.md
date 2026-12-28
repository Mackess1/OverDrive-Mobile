# Car notifications

Overdrive Mobile can tell you about Sentry events, charging, tyre pressure, a low battery, and a car left unlocked,
even when the app is closed. It can also keep a live card for your car in the notification shade.

Your phone makes these alerts itself: it reads the car's state and notifies you when something changes. It doesn't need
push messages from the car or a Telegram bot.

<p align="center"><img src="images/notifications.png" width="640" alt="Charging and tyre pressure notifications"></p>

## Charging

- **While charging** a notification stays in your shade and updates. Its title says **Car charging**, the battery %
  and **the time to full**, so the lock screen and the compact pill show it at a glance. Next to it a **live
  countdown** ticks down to full. Below: a progress bar, charging power and how much has been added. The time to full
  appears once the battery has gone up a little (about 5 minutes, sometimes more on a slow charger); until then it
  says *Working out time to full…*. It makes a sound once, when charging starts, then updates quietly.

<p align="center"><img src="images/charging-countdown.png" width="560" alt="Car charging · 46% · 1 h 20 min to full, with a countdown"></p>
- **When charging ends** it changes to **Charging complete** (at 100%) or **Charging stopped**, with the final
  battery %, how much was added, how long it took and your range.

## Tyre pressure

- **Low tyre pressure**: a tyre is below your low-pressure limit. You're told once; if it goes back up and drops
  again you're told again.
- **Tyre losing pressure**: a tyre has dropped by 0.2 bar (3 psi) or more since the last reading in the past few
  hours, even if it's still above the limit, which can be an early sign of a puncture. A quick drop to below the limit
  comes as **Low tyre pressure**, or as this one if you turned that off.

Pressures are shown in bar, or in psi if your car is set to miles.

## Left unlocked or window open

<p align="center"><img src="images/reminders.png" width="320" alt="Reminder notifications"></p>

When the car is **parked** and stays **unlocked** for more than 5 minutes, you get a reminder with a **Lock** button:
tap it to lock the car from the notification. A second reminder tells you if a **window is open** while parked.
Each reminder comes once per parking and clears itself when you lock the car or close the window.

## Sentry events

When Sentry or the proximity alert has recorded something new, you're told what it saw and when. Several clips since
the last check come as one notification with the number of events. Sentry has to be on in the car.

## Low battery

You're told once when the battery drops to 20%. It can alert again after the car has charged or gone above 25%.

## Car status card

<p align="center"><img src="images/status-card.png" width="340" alt="Car status card with Unlock and Climate buttons"></p>

Turn on **Car in notifications** (More → Notifications) for a quiet card that stays in the
notification shade. It shows locked or unlocked, battery, range, whether the car is parked or charging, and the
cabin temperature, with two buttons:

- **Lock** or **Unlock** (unlocking asks for your fingerprint or PIN if *Confirm unlocking* is on)
- **Climate on** or **Climate off**

It also shows **how old the reading is**, and **Door open** instead of Locked while a door is open. If the car doesn't say
whether it is locked, the card leaves it out. When the car doesn't answer, the card says **Couldn't reach the car** and what
it last knew, without the climate.

<p align="center"><img src="images/status-unreachable.webp" width="420" alt="The status card with a fresh reading, and when the car could not be reached"></p>

It updates every time the app checks the car. It makes no sound and is off until you turn it on.

## Settings

Open **More → Notifications**:

<p align="center"><img src="images/notifications-page.webp" width="300" alt="The Notifications page"></p>

<p align="center"><img src="images/notification-switches.png" width="620" alt="Drawing of the Notifications page with a switch for each alert, and the thanks on the About page"></p>

<p align="center"><sub>A drawing, not a photo of a phone. The picture above it is from before 5.1.2.</sub></p>

Each alert has its own switch, so you can keep the ones you want and turn off the rest:

- **Charging progress** on / off — the card that stays up while charging
- **Charging finished** on / off — when charging completes or stops
- **Low tyre pressure** on / off
- **Tyre losing pressure** on / off
- **Car in notifications** on / off
- **Left unlocked** on / off
- **Window left open** on / off
- **Sentry events** on / off
- **Low battery** on / off
- **Scheduled climate** on / off — when a scheduled climate start runs
- **Low-pressure limit**: 1.6 to 3.0 bar (23 to 44 psi). The default is 2.2 bar (32 psi). Your car's recommended
  pressure is on the sticker inside the driver's door; a sensible limit is about 0.3 bar (4 psi) below it.

On Android 13 and later the app asks for permission to show notifications the first time you open it.

## Not getting notifications?

Open **More → Notifications** and look at the top:

1. **Notifications** should say *Allowed*. If not, tap it and allow them.
2. **Background checks** should say *Unrestricted*. If it says *Limited*, tap it and set Overdrive Mobile to
   *Unrestricted* or *Not optimized*. Samsung and Xiaomi phones often hold back apps you haven't opened for a while.
3. Tap **Send test notification**. It should pop up right away.
4. **Last checked** shows when the phone last reached the car.

## How often it checks

The app checks your car every **15 minutes** in the background, every **5 minutes** while it's charging, and
every time it refreshes while the app is open. Android may delay background checks a little to save battery,
especially when the phone has been idle for a long time.

### Fast alerts

For quicker alerts, turn on **More → Notifications → Check every 30 seconds**. While it's on, the app:

- looks for new Sentry clips every **30 seconds**, and reads the rest of the car's state every **2 minutes**
- keeps a **Fast alerts** notification in the shade, which Android requires
- uses more phone battery and mobile data, because the phone can't fully sleep
- slows down to every 5 minutes while the car can't be reached

A Sentry alert comes after the car has finished saving the clip. It's off until you turn it on. It starts again after
the phone restarts; if your phone stops it, open the app and set **Background checks** to *Unrestricted*.

Tyre sensors usually only report after the car has been driven for a short while, so tyre alerts come from the
most recent reading the car has.
