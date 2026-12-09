# Honor Magic 8 Pro Battery Boost

A quick settings tile for the Honor Magic 8 Pro (MagicOS) that switches two of Honor's battery features together, for gaming while the phone is plugged in:

- **Boost on:** Battery mode → **Performance**, and **battery bypass** (charge separation) on.
- **Boost off:** Battery mode → **Balanced**, and bypass off.

The tile lights up and shows "Performance + bypass" while it is on. It reads the phone's real state, so it stays right if you change the mode elsewhere.

## How it works

- **Bypass** is Honor's secure setting `charge_separation_all_scenarios_switch`. Honor's power manager watches it and engages charge separation itself, so the app writes it directly. That needs `WRITE_SECURE_SETTINGS`, granted once over adb.
- **Battery mode** can't be set by a normal app. The `SmartModeStatus` setting only mirrors the label, and Honor's own switch is limited to its signed system apps. So the tile opens Honor's Battery page, and a small accessibility service taps **Battery mode → Performance/Balanced** and backs out. Honor's own code makes the change, so you get everything a manual switch does. The page flashes up for about a second and doesn't stay in recents.

## Setup

1. Install the APK.
2. From a PC with adb:
   ```
   adb shell pm grant dev.batteryboost android.permission.WRITE_SECURE_SETTINGS
   ```
3. Open Battery Boost once. It turns its own accessibility service on, and **Add Boost tile to quick settings** puts the tile in the panel.

The app stays out of recents, because swiping an app away on Honor force-stops it, and that turns its accessibility service off. If that happens anyway, the tile turns the service back on when you tap it.

## If Honor changes the Battery screen

If the tile can't find what it needs, it shows a toast and saves a report of what was on screen. Open the app and tap **Copy failure report**. Everything that depends on Honor's layout is in `ModeSwitchService.Screen`.

## Build

```
./gradlew assembleRelease
```

Release signing is read from `~/.android/batteryboost-release.properties` (or `$BATTERYBOOST_SIGNING`). Without it the release APK is unsigned.
