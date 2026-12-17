# Diana

[Español](README.es.md) · **English**

Diana is a Moonlight build for Android focused on two things: **the lowest possible latency** and **coming already tuned for your device**. It is tested on MediaTek Dimensity phones, Android TV, Google TV and Fire TV, with **Apollo** on the PC.

Lineage: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → Artemide → **Diana**. It installs separately (package `com.limelight.diana`), so it can live alongside Moonlight or Artemis.

---

## Install

- **TV, Google TV or Fire TV:** install **Downloader**, allow it to install apps and enter code **8141310**. It always gets the latest TV build (`diana-tv.apk`, which also works on 32-bit systems like the Fire TV 4K Max).
- **Coming from `com.limelight.noirdebug`:** Diana changed its package name to `com.limelight.diana`, so it installs as a new app. The update button does it for you and brings over your paired PCs and settings; then uninstall the old one. Very old builds can't hand them over: pair again, or use *Settings → Other → Export/Import settings* first.
- **Phone:** download `diana-movil.apk` from [Releases](https://github.com/elestopa/moonlight-android/releases/latest).
- **Updating:** Diana tells you when there's a new version and updates from inside the app (**Update** button), keeping settings and pairing. If you come from an old Diana signed with another key, uninstall it once and pair again.

---

## What you should know

- **Use Apollo's virtual display.** The PC renders exactly each device's resolution and fps. Press *Quit* before switching devices and don't change resolution with a game open.
- **Recommended settings.** On first launch Diana detects the device and shows the settings it applies (resolution, codec, bitrate, frame pacing) in a window. Anything you change by hand is kept.
- **Video frame pacing:** *Prefer lowest latency* on most devices. *Balanced* only on Realtek TVs like TCL, where it works better with display sync.
- **The on-screen stats add about 17 ms.** Use them to measure and turn them off to play.
- **Away from home your normal bitrate is used, with no limit.** To cap it, set a value in *Video bitrate away from home*.
- **Waking the PC from outside home:** the reliable way is *Settings → Wake over the Internet: relay URL*, which asks a device that is always on at home (Home Assistant, router, Raspberry Pi) to wake it. Home Assistant example: a `diana-encender` webhook that calls `wake_on_lan.send_magic_packet` with `{{ trigger.json.mac }}`. Forwarding a UDP port on the router can work too, but many routers forget a powered-off PC after a few minutes.
- **Turn off Miracast / "screen mirroring" on the TV** if you don't use it: with it on you may get stutter. If it's running, Diana warns you and takes you to *Force stop*.
- **Anonymous stats: optional and unticked by default.** If you tick the box, each session sends model, chip, versions, settings and measurements, plus at most one note a day that Diana was used (version and device type) to count active installs. Never your IP, PC, games or anything linking two reports. Turn it off in *Settings → Other*. Public summary on the [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) branch; receiver code in [`stats-server/`](stats-server/README.md).

---

## Measured

| Device | Before | With Diana |
|---|---|---|
| Fire TV 4K Max | ~105 ms | ~60 ms (lowest latency) |
| TCL TV (Realtek) | ~77 ms | ~54 ms (Balanced + display sync) |
| Dimensity phone | ~19 ms | ~8 ms |

---

## Shortcuts

**Gamepad**
- **L1 + R1 + Select + Start:** disconnect (the game stays open on the PC).
- **Select + Start:** Guide button (Xbox/PS) if your gamepad has none.
- **Hold Start 1 s:** gamepad as mouse, if *Mouse emulation via gamepad* is on.
- *Next version:* **L1 + Select + Start** opens a shortcuts menu (stats, keyboard, mouse, full menu, help, disconnect, quit the game) and **R1 + Select + Start** shows or hides the stats. The PC doesn't receive these combos. They can be turned off in the gamepad settings.

**Keyboard**
- **Ctrl + Alt + Shift + Q:** disconnect.
- **Ctrl + Alt + Shift + Z:** release or recapture the mouse.
- **Ctrl + Alt + Shift + C:** show or hide the cursor.
- *Next version:* **Ctrl + Alt + Shift + S:** stats, like Moonlight for PC.

**Touchscreen**
- 2 fingers: right click. 3 fingers: system keyboard. 4 fingers: full on-screen keyboard.

In the next version, *Settings → Help: shortcuts and settings* lists them all, with one line for each important setting.

---

## What's new

**Available now**
- Automatic per-device settings with a recommended settings window.
- Diana learns from your sessions and suggests the fastest frame pacing.
- Automatic away-from-home bitrate, uncapped, learned per PC and per network.
- Updates from inside the app, designed for the TV remote.
- Less stutter on Realtek TVs and a visual full-range test.

**In the next version** (being tested)
- Gamepad shortcuts menu and a help screen with every shortcut.
- Automatic reconnect after a short network drop, without going back to the menu.
- The TV home screen shortcut waits for the PC ("Waiting for the PC…") instead of showing a blank screen.
- Lighter one-line stats.
- Automatic 5.1 sound when the TV or soundbar supports it; stereo otherwise.
- *Stable* or *Testing* update channel, with release notes in the update prompt.
- On TV, the selected item gets a violet glow that's easier to see.

Full details in the [changelog](CHANGELOG.md).

---

## Bugs or new devices

*Settings → Other → GitHub report* builds a report with no private data, or open one in [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose). To just say how it runs for you, use [Discussions → Works on my device](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).

## Credits

Moonlight (Cameron Gutman and contributors), Artemis (ClassicOldSong) and Artemide (DerFlacco: RFI and MediaTek keys, LFR and CPU affinity). Licensed under GPLv3, like Moonlight.
