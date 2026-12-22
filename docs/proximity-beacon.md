# Phone signal for proximity

**Status:** merged into OverDrive on 21 December 2026 ([pull request 2535](https://github.com/yash-srivastava/Overdrive-release/pull/2535)),
after release 73.1. You need a newer OverDrive release for it to do anything. The reconnect hasn't been tried on a car yet.

## Why

OverDrive's proximity works through the phone's **Bluetooth pairing** with the car: the car reconnects to approved
paired phones while parked and reads the strength of that connection. Before it can see you walking up, the car has
to reconnect to your phone, which can be slow.

With this signal, Overdrive Mobile keeps sending a small Bluetooth Low Energy (BLE) signal. The car can notice it
without connecting, as soon as the phone is in range.

**The signal only tells the car to check.** It does not unlock the car by itself. When the car sees a valid signal
from an approved phone, it should start reconnecting to that phone's pairing straight away, and keep its current
rules for unlocking.

This matters because anyone with suitable hardware can pick up a Bluetooth signal and repeat it nearby (a relay
attack). The rotating code below stops copies being reused later, but not a live relay. The pairing check keeps
unlocking as safe as it is today, and the signal only makes the car react sooner.

## The signal

Overdrive Mobile sends BLE advertisements that nobody can connect to.

| Part | Value |
|---|---|
| Advertisement | 128-bit service UUID `d2385d27-3e07-4624-8fda-e4710b95776c` (no device name) |
| Scan response | Manufacturer data, company ID `0xFFFF` (test ID until there is a real one), 17-byte payload |
| Rate | Android's *balanced* mode, about 4 per second |
| Phone's own address | Random and changing, as Android always does. Don't use it to identify the phone. |

The UUID is enough for OverDrive's existing **BLE probe** on the car screen to see the phone. The code is in the
scan response, so the car has to scan actively (Android's default) to read it.

### The 17-byte payload

| Bytes | Field | Meaning |
|---|---|---|
| 0 | version | `1` |
| 1–4 | phone ID | Random, fixed for this phone's registration, big-endian |
| 5–8 | window | `floor(unix time in seconds / 30)`, big-endian |
| 9–16 | code | First 8 bytes of `HMAC-SHA256(key, bytes 0–8)` |

The code changes every 30 seconds. The car should accept a window within ±1 of its own clock, and only a window
newer than the last one it accepted for that phone. It should compare codes in constant time.

## Registering the phone

The car needs each phone's ID and key. The phone creates both: the ID is random, and the key is 32 random bytes kept
in the app's private storage.

Proposed request, sent with the app's normal signed-in session:

```
POST /api/remote-access/beacon
{ "phoneId": 305419896, "key": "<base64, 32 bytes>", "name": "Pixel 8", "address": "AA:BB:CC:DD:EE:FF" }
```

- `address` is the paired phone the user picks from the car's approved phones (`/api/remote-access/devices`). This
  links the signal to the pairing that unlocking already depends on.
- A reply of `{ "success": true }` means the car stored it. Any other answer (including 404 on OverDrive versions
  that don't support it) means the car doesn't use the signal. The app says so and keeps sending, so the probe still
  works.
- Sending again with the same `address` replaces the old ID and key. A matching `DELETE` with `{ "address": ... }`
  removes it.

The key travels over the same connection as the access code and session. Over plain HTTP on a local network, others
on that network can read it, so HTTPS should be used here as it is for the rest of the app.

## Suggested car behaviour

1. While proximity is on and the car is parked and locked, scan for the UUID.
2. For each result, read the payload. Ignore it if the phone ID is unknown, the code is wrong, or the window is old
   or reused.
3. On a valid signal, start reconnecting to that phone's pairing at once, and count it as presence for that phone.
4. Unlock only on the same evidence as today. The signal may make that evidence come sooner, but doesn't replace it.
5. Signal strength can feed the existing Near/Away filters as extra readings. It's relative, like the connection's,
   not a distance.

## Trying it today

1. In Overdrive Mobile, open *More → Proximity unlock → Phone signal* and turn on **Send phone signal**.
2. On the car's screen, open Remote access and turn proximity monitoring off (the probe needs that).
3. Enter the UUID above in the **BLE probe** and scan. It should report the phone's signal strength.
