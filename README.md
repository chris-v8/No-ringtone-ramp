# No ringtone ramp

An LSPosed / Vector module for **ColorOS** that lets incoming calls ring at your
set ring volume straight away.

## The problem

On ColorOS, every incoming call starts its ringtone quietly and raises it to the
ring volume over a few seconds. At ring volume 9 or higher (out of 16) it starts
at about 6 % and takes about 4.5 seconds; at volume 2 to 8 it takes about 1.5
seconds. There is no setting for this. Android's own "ramping ringer" setting
(`apply_ramping_ringer`) is a different feature and is already off; ColorOS fades
the ringtone in with its own code in the phone's call service.

## What the module does

It has one switch, **Module status**, on a Material 3 settings screen opened
by tapping the module in Vector's module list (the app has no launcher icon):

- **On** (the default): calls ring at your set ring volume from the first ring.
- **Off**: the ringtone fades in, as without the module.

Flipping the switch applies from the next incoming call, without a restart.
Nothing else about ringing changes: vibration, silent and vibrate modes, VIP
contacts, Do Not Disturb and the ring volume itself work as before.

## Requirements

- ColorOS 12. Tested on a realme RMX3363 running ColorOS 12 / Android 12
  (RMX3363_11.C.15). Other ColorOS versions may use different code; if the
  module can't find what it needs, it logs an error and the ringtone keeps
  fading in.
- Root and an LSPosed-compatible framework that supports the modern Xposed API
  (API 102 or later), for example [Vector](https://github.com/JingMatrix/Vector).

## Installing

1. Install the APK.
2. In the LSPosed / Vector manager, enable **No ringtone ramp**. Its scope is
   preset to **System Framework**.
3. Reboot.

To undo, turn **Module status** off, or disable the module and reboot.

### If the phone doesn't boot

The module runs inside Android's system process. It is written so that any error
falls back to ColorOS's normal behaviour, but if the phone ever gets stuck
restarting:

- With a computer and ADB, disable the module through Vector's command line
  tool, then reboot:
  `adb shell su -c "/data/adb/lspd/cli modules disable io.github.chris_v8.noringtoneramp"`
- Or boot your root solution's safe mode, which turns off all root modules
  (including Vector) for one boot. For APatch: hold power until the screen
  turns on, then keep pressing and releasing volume down until the first screen
  appears. Disable or uninstall the module, then reboot normally.

## Building

You need JDK 17 or newer and the Android SDK (platform 37, build tools 36).
Point `local.properties` at the SDK (`sdk.dir=C:/path/to/android-sdk`), then run:

```
gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

To build a signed release, create a `keystore.properties` file in the project
root with `storeFile`, `storePassword`, `keyAlias` and `keyPassword` and run
`gradlew assembleRelease`. The build also accepts the environment variables
`NRR_KEYSTORE_FILE`, `NRR_KEYSTORE_PASSWORD`, `NRR_KEY_ALIAS` and
`NRR_KEY_PASSWORD`. Keystores and `keystore.properties` are excluded from git.

## How it works (technical)

ColorOS's Telecom (`TelecomQcom.apk`, package `com.android.server.telecom`)
runs inside system server. Its ringtone player,
`com.android.server.telecom.AbstractAsyncRingtonePlayer`, starts the ringtone in
`handleRepeat(Ringtone, Handler, boolean)`. The first time that runs for a call,
while `mFadeUpUsed` is false and the ring stream volume is above 1 (or the
caller is a VIP contact), it calls `Ringtone.setVolume(0)`, sets `mFadeUpUsed`
and posts `EVENT_FADEUP`. `handleFadeUp` then raises the ringtone's volume every
500 ms through a fixed table (10 steps from 0.0625 above ring volume 8, 4 steps
from 0.06 otherwise). Stopping the ringer clears `mFadeUpUsed` again.

The module is scoped to `system`. Vector reports every package loaded in that
process, so the module waits for `com.android.server.telecom` in
`onPackageReady` and hooks `handleRepeat` with the `PROTECTIVE` exception mode.
While the switch is on, the hook sets `mFadeUpUsed` before ColorOS's
method runs, so the fade-in never starts and the ringtone keeps its normal
volume (1.0 of the ring stream volume). The rest of the method runs unchanged.

The settings screen saves the choice as a one-byte Vector remote file
(`ramp_off`: `1` or `0`), and the hook reads it on every incoming call, so a
change applies to the next call. Until the settings screen has saved a choice,
the switch's default (on) applies; if Vector can't be asked, the ringtone keeps
fading in. A remote file is used rather than Vector's remote preferences:
system server reads those once, and Vector v2.2 stops sending it changes after
it refreshes its module list during boot. Messages
appear in the Vector module log, prefixed with the module's package name.

## Licence

Copyright (C) 2026 Chris (chris-v8)

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free Software
Foundation, either version 3 of the License, or (at your option) any later
version. See [LICENSE](LICENSE).
