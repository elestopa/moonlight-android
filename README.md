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
- **Away from home, bitrate is automatic with no cap of its own:** it climbs to your normal bitrate if the connection holds and drops if not. Tailscale or ZeroTier are the easiest way to connect.
- **Turn off Miracast / "screen mirroring" on the TV** if you don't use it: with it on you may get stutter. If it's running, Diana warns you and takes you to *Force stop*.
- **Anonymous stats: optional and unticked by default.** If you tick the box, each session sends model, chip, versions, settings and measurements. Never your IP, PC, games or anything linking two reports. Turn it off in *Settings → Other*. Public summary on the [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) branch; receiver code in [`stats-server/`](stats-server/README.md).

---

## Measured

| Device | Before | With Diana |
|---|---|---|
| Fire TV 4K Max | ~105 ms | ~60 ms (lowest latency) |
| TCL TV (Realtek) | ~77 ms | ~54 ms (Balanced + display sync) |
| Dimensity phone | ~19 ms | ~8 ms |

---

## What's new

- Automatic per-device settings with a recommended settings window.
- Diana learns from your sessions and suggests the fastest frame pacing.
- Automatic away-from-home bitrate, uncapped, learned per PC and per network.
- Updates from inside the app, designed for the TV remote.
- Less stutter on Realtek TVs and a visual full-range test.

Full details in the [changelog](CHANGELOG.md).

---

## Bugs or new devices

*Settings → Other → GitHub report* builds a report with no private data, or open one in [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose).

## Credits

Moonlight (Cameron Gutman and contributors), Artemis (ClassicOldSong) and Artemide (DerFlacco: RFI and MediaTek keys, LFR and CPU affinity). Licensed under GPLv3, like Moonlight.
