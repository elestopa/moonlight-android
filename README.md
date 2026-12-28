<div align="center">

<img src="store-assets/banner.svg" width="100%" alt="Lunimbo. Streaming time. Your PC games on your phone and TV, with the lowest latency">

<a href="https://github.com/elestopa/moonlight-android/releases/latest"><img src="store-assets/btn-download.svg" height="40" alt="Download the latest version"></a>
<a href="CHANGELOG.md"><img src="store-assets/btn-changelog.svg" height="40" alt="Changelog"></a>
<a href="#bugs-reports-and-stats"><img src="store-assets/btn-report.svg" height="40" alt="Report a bug"></a>

[Español](README.es.md) · **English**

</div>

Lunimbo is a Moonlight build for Android focused on two things: **the lowest possible latency** and **coming already tuned for your device**. It is tested on MediaTek Dimensity phones, Android TV, Google TV and Fire TV, with **Apollo** on the PC.

Lineage: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → [Artemide](https://github.com/derflacco/moonlight-android) → **Lunimbo**. It installs separately (package `com.limelight.lunimbo`), so it can live alongside Moonlight or Artemis.

> [!IMPORTANT]
> ### Running an old version, or Diana?
> - **Old Lunimbo:** *Settings → Misc → Advanced → Software Update*, or download [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) and install it over the old one, without uninstalling.
> - **Diana:** to Android it's a different app. Install Lunimbo, open it so it brings over your PCs and settings, and remove Diana afterwards if you like. Very old Dianas can't do this with their *Update* button, and you may have to pair again.
> - **On a TV:** *Downloader* app, code **8141310**.
>
> **[Download the latest version](https://github.com/elestopa/moonlight-android/releases/latest)**

## Get started in 4 steps

1. **Get your PC ready.** Install [Apollo](https://github.com/ClassicOldSong/Apollo) (recommended) or [Sunshine](https://github.com/LizardByte/Sunshine) on it, and [Lunimbo](#install) on your phone or TV, on the same network. When the PC shows up in Lunimbo, choose it and type the PIN you see into Apollo's web page. If it doesn't show up, add it with the **+** button.
2. **Play without changing anything.** Lunimbo already picks the settings for your device.
3. **Play for a bit, even if it runs badly.** Half a minute is enough for Lunimbo to tell you something when you leave; a couple of minutes is much better. If something fails, it tells you what it may be and what to try.
4. **Running badly, or want more out of it?** *Settings → Recommend settings → Measure this device*. It tests your device without using the PC, takes 2 minutes at most and suggests a resolution, frame rate and codec.

This guide is also in the app, under the book button.

## Contents

1. [Install](#install)
2. [Key settings](#key-settings)
3. [Network and router: if it stutters](#network-and-router-if-it-stutters)
4. [Playing away from home](#playing-away-from-home)
5. [120 fps on 60 Hz screens](#120-fps-on-60-hz-screens)
6. [Honor tablets at 120 Hz (experimental)](#honor-tablets-at-120-hz-experimental)
7. [Shortcuts](#shortcuts)
8. [Measured](#measured)
9. [MediaTek and TCL TVs](#mediatek-and-tcl-tvs)
10. [What's new](#whats-new)
11. [Bugs, reports and stats](#bugs-reports-and-stats)
12. [Credits](#credits)
13. [Support Lunimbo](#support-lunimbo)

> **Lunimbo gets better with your data.** I make it on my own, not for profit, and I can only test it on my own devices. Turning on the [anonymous stats](#bugs-reports-and-stats) helps me tune it for your phone or TV. They are optional; it works the same without them.

---

## Install

**What you need**

- Android 5.0 or later.
- On the PC, **[Apollo](https://github.com/ClassicOldSong/Apollo)** (recommended): it's what I test with, it has a virtual display and is light on the GPU. It also works with [Sunshine](https://github.com/LizardByte/Sunshine), without a virtual display, and [Vibepollo](https://github.com/Nonary/Vibepollo), a fork of Apollo that had the same latency on my PC but used more GPU.

**How to install it**

- **One APK for everything:** `lunimbo.apk` works on phones, tablets, Android TV, Google TV and Fire TV (32 and 64 bits, including 32-bit systems like the Fire TV 4K Max).
- **TV, Google TV or Fire TV:** install **Downloader**, allow it to install apps and enter code **8141310**. It always gets the latest version.
- **Phone or tablet:** download [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) (or get it from [Releases](https://github.com/elestopa/moonlight-android/releases/latest)).

  <img src="store-assets/qr-lunimbo.png" width="200" alt="QR code to download lunimbo.apk">

  Scan it with your phone's camera to download the latest version.

- **Updating:** Lunimbo tells you when there's a new version and updates from inside the app (**Update** button), keeping settings and pairing. Leave the channel on **Stable** (the default). The *Testing* channel is only for those who want to help try fixes before they're released: it may break.
- **Playing on a TV and no notice?** Up to 454, Lunimbo only checked at startup and every 6 hours, and TVs keep it open. Go to **Settings → Misc → Advanced → Software Update**, or force stop Lunimbo in the TV's settings (or restart the TV) and open it again. You only need to do it once: later versions also check when you come back to the app.
- **Coming from Diana?** Lunimbo is its new name. It installs as a separate app (package `com.limelight.lunimbo`) and, when you open it, brings over your paired PCs and settings; then you can uninstall Diana. If the *Update* button in your Diana doesn't install it, download it as explained above. If your Diana was too old to hand them over, pair again.

Then have a look at the [key settings](#key-settings).

[↑ Contents](#contents)

---

## Key settings

- **Use Apollo's virtual display.** The PC renders exactly each device's resolution and fps. Press *Quit* before switching devices and don't change resolution with a game open.
- **Recommended settings.** On first launch Lunimbo detects the device and picks the settings (resolution, codec, bitrate, frame pacing). You can see them with the book button on the main screen, under *More help*. Anything you change by hand is kept.
- **Video frame pacing:** *Prefer lowest latency* on most devices. *Balanced* on Realtek TVs like TCL, where it works better with display sync, or if you see stutter with lowest latency.
- **Is your TV or monitor 60 Hz? Try asking for [120 fps](#120-fps-on-60-hz-screens).** It won't look smoother, but it can cut latency a lot (on a Fire TV 4K Max, from ~60 to ~34 ms). On other devices it goes up: on a TCL G10, from ~51 to ~246 ms. If that's yours, stay at 60.
- **The on-screen stats add some latency** (the full ones, about 17 ms on a Fire TV; Lite mode and other devices, not measured). Use them to measure and turn them off to play. See what was [measured](#measured) on each device.
- **If you play on a TV, check its picture settings.** When you play, Lunimbo asks it to turn off picture processing, but the TV decides. On a TCL G10 it's confirmed that it turns on its low latency mode by itself; other brands are untested. With Lunimbo open, choose *Game* mode. If the TV won't let you, turn off motion smoothing (MEMC), AI enhancements, noise reduction and dynamic contrast: they can add delay to your controller, and Lunimbo can't turn them off for you. How much you gain hasn't been measured.
- **Turn off Miracast / "screen mirroring" on the TV** if you don't use it: with it on you may get stutter. If it's running, Lunimbo warns you and takes you to *Force stop*.
- **Is the sound too quiet?** Set *Steam Streaming Speakers* to 100% in Windows: with a game streaming, turn the PC's volume all the way up. The sound gets here with that volume already applied. Windows usually remembers it, so from then on change the volume on your phone or TV, not on the PC.

Still stuttering? It's almost always the Wi‑Fi: see [Network and router](#network-and-router-if-it-stutters).

[↑ Contents](#contents)

---

## Network and router: if it stutters

If the picture freezes now and then (gaps of 100 ms or more with no frames) even though ping looks fine, the router is usually to blame. On a Wi‑Fi 6 router (tested with a TP-Link AX3000) this fixed it:

- **Turn off TWT (Target Wake Time), OFDMA and Airtime Fairness.** They are power-saving and airtime-sharing features meant for many devices, and they add pauses to the video. With them off:

  | Measure | Before | After |
  |---|---|---|
  | Gaps over 30 ms | ~16/min | ~3/min |
  | Max ping to the router | 45 ms | 6 ms |
  | Delay measured by Lunimbo | 8.3 ms | 5.1 ms |

- **A fixed 5 GHz channel** (not automatic), so the router doesn't switch channels mid-game.
- **WMM on** (it prioritises game and video traffic).
- **Smart Connect / band steering off**, so the TV or phone doesn't jump between 2.4 and 5 GHz.
- **To rule out Wi‑Fi**, try a network cable or USB tethering. If the stutter goes away, the Wi‑Fi is the problem.

Names vary by brand; they're usually under the advanced or "professional" Wi‑Fi settings.

[↑ Contents](#contents)

---

## Playing away from home

- **It works for playing away from home, on mobile data too.** On a Poco X6 Pro over 5G (test builds), with good coverage it was smooth, with the odd hitch; on an uneven network it came in bursts.
- **Bitrate:** away from home on Wi‑Fi your normal bitrate is used, with no limit. On mobile data or a hotspot it uses ¼ of the bitrate (*Bitrate on mobile data*). If the connection is weak, lower *Video bitrate* by hand and raise it again at home.
- **On phones and tablets, the resolution on mobile data drops to the pixels per inch (PPI) you can tell apart** on your screen, and the bitrate to match (*Resolution by PPI (mobile data)*). On the X6 Pro, from 2592x1220 to 1872x880 and from 11.8 to 8.5 Mbps (5.3 to 3.8 GB/h). The trade-off: at 8.5 Mbps the picture is blurrier, especially in motion; if you have data to spare, raise the mobile data bitrate. Not used on TVs, and not tested on tablets.
- **Internet latency adds on top** of the home latency: don't expect the same numbers as on the [couch](#measured).
- **The Wi‑Fi where you are** may have the same TWT issue described in [Network and router](#network-and-router-if-it-stutters), and you can't always change it.
- **VPN:** WireGuard adds 1-2 ms. If you get odd drops, check the MTU (try 1280).
- **Waking the PC from outside home:** the reliable way is *Settings → PC and virtual display → Wake over the Internet: relay URL*, which asks a device that is always on at home (Home Assistant, router, Raspberry Pi) to wake it. Home Assistant example: a `lunimbo-encender` webhook that calls `wake_on_lan.send_magic_packet` with `{{ trigger.json.mac }}`. Adding the PC by DDNS or public IP and forwarding UDP port 9 to it on the router can work too, but many routers forget a powered-off PC after a few minutes.

[↑ Contents](#contents)

---

## 120 fps on 60 Hz screens

You can ask for 120 fps even if your TV or monitor is 60 Hz. The screen still shows 60 pictures per second, so **it doesn't look smoother: it lowers the latency**, because each picture arrives fresher. You need a powerful PC and a device that can decode 120 fps. **Try it, and if you get stutter or the latency goes up, go back to 60.**

| Where | Setting |
|---|---|
| Lunimbo | *Unlock all possible frame rates* → **120 fps**, *Prefer lowest latency* |
| Apollo | *Virtual Desktop* (virtual display) |
| Game | 120 fps cap, Reflex on and the GPU below 95 % |
| If it can't reach 120 | Lower the graphics or DLSS, or try 2x frame generation (FG) |

- **Occasional micro-stutters at 120 fps, on any screen?** Cap the game at 120 fps on the PC, for example with RTSS. On a Honor tablet at 120 Hz they went away.
- **2x FG** fills the 120, but only half of the frames are real and it adds latency inside the game. Fine for slower games; for fast reactions, better without FG.
- **If you can't hold a steady 120, stay at 60.** Raising only the game's cap, with Lunimbo at 60, loads the GPU and doesn't lower the latency.
- **Can your device do it? Measure it:** *Settings → Recommend settings → Measure this device*. Without using the PC, it compares 60 and 120 fps and tells you whether 120 is worth it and why. The final word is playing for a while: if your TV does worse at 120, Lunimbo tells you when you leave.
- **It doesn't work on every device.** On a TCL G10 (Realtek chip, 4K 60 Hz panel) it runs badly: at 1080p120 latency goes up to ~246 ms and frames are lost, because the decoder can't keep up; the same happens at 1440p120. HEVC 1440p at 60 in *Balanced* works well there: ~51 ms.
- **Change the fps with the game and the session closed.** With a game open, Lunimbo keeps the fps it started with.

Measured at the developer's home, on a single device of each kind: a Fire TV 4K Max with HEVC and *Avatar: Frontiers of Pandora* at 1080p Ultra (RTX 5070, Ryzen 7 5700X, 32 GB at 3600):

| Lunimbo | Game | Arrival → display | GPU |
|---|---|---|---|
| 60 fps | 60 cap | ~60 ms | 82 % |
| 60 fps | 120 cap | ~62 ms | 99 % |
| **120 fps** | **120 cap + 2x FG** | **~34 ms** | 97 % |

On that same Fire TV, AV1 gave 71 ms: use HEVC. This is one PC and one game, and it doesn't include the latency FG adds. Try it with your gamepad and keep whatever feels more direct.

[↑ Contents](#contents)

---

## Honor tablets at 120 Hz (experimental)

On the Honor Pad X9a, Honor keeps its own list of apps allowed above 60-90 Hz. Lunimbo isn't on it, so the screen stays at 60 Hz even if you ask for 120 fps. **Lunimbo 120** is a separate download that does reach 120 Hz: the same app under the package name of an Android sample app that is on that list (`com.example.android.apis`).

**[Download Lunimbo 120 and read the warnings](https://github.com/elestopa/moonlight-android/releases/tag/lunimbo-120)**

- **Only for Honor tablets that stay at 60 Hz.** Tested on a single one, the Honor Pad X9a. To check yours: *Settings → Recommend settings → Measure this device*.
- **It installs separately** and copies the PCs and settings from your Lunimbo the first time. It updates on its own and is removed like any app.
- **It's experimental:** it can't be installed if you already have the sample app (*API Demos*), Android may warn about it or block it (Google Play Protect may ask to scan it), and it will stop reaching 120 Hz if Honor changes its list.

[↑ Contents](#contents)

---

## Shortcuts

**Gamepad**
- **L1 + R1 + Select + Start:** disconnect (the game stays open on the PC).
- **L1 + Select + Start** opens a shortcuts menu (stats, keyboard, gamepad as mouse, full menu, help, disconnect, quit the game). Hold L1, then Select, press Start and let go of all three.
- **R1 + Select + Start:** show or hide the stats.
- **Select + Start:** Guide button (Xbox/PS) if your gamepad has none.
- **Hold Start 1 s:** gamepad as mouse, if *Gamepad mouse emulation* is on. Stick moves, A clicks, B right-clicks.
- **Double-tap Start, holding the second press:** full menu, if the Back menu is on.
- **Gamepads without Select:** Start + L1 is Select and Start + R1 is Guide.
- **Gamepad emulated as PlayStation:** Select + L1 is the touchpad click.

The PC doesn't receive the two shortcut combos with L1 or R1 + Select + Start. They can be turned off in the gamepad settings.

**TV remote**
- **Back:** full menu, if the Back menu is on. Otherwise it leaves the game.

**Physical keyboard**

Handled by Lunimbo:

| Keys | Action |
|---|---|
| **Ctrl + Alt + Shift + Q** | Disconnect |
| **Ctrl + Alt + Shift + S** | Show or hide the stats |
| **Ctrl + Alt + Shift + Z** | Release or recapture the mouse |
| **Ctrl + Alt + Shift + C** | Show or hide the local cursor |

The other keys and combos go to the PC, for example **Ctrl + Alt + Shift + F1…F12** to switch monitor (the PC handles it). If Android keeps some of them (Windows key, Alt + Tab), turn on Lunimbo's accessibility service in Android's settings.

**No keyboard? Send them from the menu** (*Advanced menu → Send special keys*): Esc, F11, Alt + F4, Alt + Enter, Ctrl + V, Win, Win + D, Win + G (Game Bar), Win + Alt + B (HDR), Ctrl + Alt + Tab, Shift + Tab (Steam overlay), Win + Shift + Left (move the window to another screen) and Ctrl + Alt + Shift + F1 / F12 (monitor). The advanced menu also opens the Windows Task Manager.

**Touchscreen**
- **2-finger tap:** right click (mouse and trackpad modes).
- **3 fingers:** system keyboard. **4 fingers:** full on-screen keyboard. **5 fingers:** full menu, if the Back menu is on.
- In the default *multi-touch* mode your touches go to the PC as they are: turn on *Enable multi-touch gestures* to use the 3, 4 and 5-finger taps.
- **Floating button:** opens the menu (turn it on in the interface settings).

*Settings → Help: shortcuts and settings* lists them all, with one line for each important setting.

[↑ Contents](#contents)

---

## Measured

Latencies from the moment the picture arrives at the device, not counting the PC or the network.

> **Don't compare phones and tablets with TVs.** On the TVs tested, the figure includes the wait for the screen. On many phones and tablets Android only says when it was handed the frame, so the real delay is higher. On the Poco X6 Pro at 120 Hz, add about 30 ms to the ~8 ms Lunimbo shows, going by what Android records (not checked with a camera).

### Tested by the developer

| Device | What works best | Result |
|---|---|---|
| Poco X6 Pro (Dimensity 8300) | AV1 2592x1220 at 120 fps, lowest latency, ultra low latency | ~117 fps, 6-7 ms decoding |
| Fire TV 4K Max (1080p TV) | HEVC 1080p at 120 fps, lowest latency, 28 Mbps | [~34 ms arrival → screen](#120-fps-on-60-hz-screens) (with FG 2x) |
| TCL G10 TV (Realtek) | HEVC 1440p at 60 fps, Balanced, 51 Mbps | ~55 ms arrival → screen |
| Honor Pad X9a (Snapdragon 685) | HEVC 1080p at 60 fps, Balanced, 50 Mbps | 42-48 ms, without the wait for the screen |

On the Honor, *lowest latency* goes down to ~12 ms, measured the same way, but with the screen at 60 Hz it skips frames in bursts. Measured on a single tablet.

### With data from other people

Taken from the [anonymous statistics](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md), as of 24 December 2026 (the summary at that link is updated on Mondays). Few sessions so far: treat them as a guide.

| Device | Settings used | Sessions | Delay, without the wait for the screen |
|---|---|---|---|
| Poco X7 (Dimensity 7300) | HEVC 2712x1220, 60 and 120 fps, lowest latency | 19 | ~11 ms |
| Lenovo Tab P11 Pro 2nd gen (Kompanio 1300T) | HEVC 1080p at 120 fps, lowest latency | 3 | ~6 ms |

[↑ Contents](#contents)

---

## MediaTek and TCL TVs

What Lunimbo does, where it comes from and how far it has been checked. Latency figures are under [Measured](#measured).

### MediaTek (Dimensity, Kompanio, Fire TV 4K Max)

| What it does | Where it comes from |
|---|---|
| Asks the decoder for MediaTek's own low-latency mode (`vdec-lowlatency`) | [Moonlight](https://github.com/moonlight-stream/moonlight-android) |
| Vendor keys so it decodes sooner and the chip doesn't lower its clocks. Lunimbo fixes the names of several that did nothing on the Dimensity 8300 | [alonsojr1980](https://github.com/alonsojr1980/moonlight-android-turbo) and [DerFlacco](https://github.com/derflacco/moonlight-android), via Artemis |
| *Ultra low latency* decoder mode, on by default on Dimensity | The setting is from [Artemis](https://github.com/ClassicOldSong/moonlight-android); turning it on by default is Lunimbo's |
| Tells the system how long each frame takes so it raises the CPU clocks (ADPF, Android 12 or later). Pinning to the fast cores is optional and off by default | DerFlacco; Lunimbo fixed bugs |
| After packet loss, recovers the video without asking for a full frame (RFI) | Moonlight and DerFlacco |
| No HEVC RFI with a PowerVR GE8xxx GPU (Helio P22 to G35), because it hangs the decoder | Found by Moonlight |
| On Fire TV with AV1, doesn't send the queue keys, which give wrong colors | Seen by [Nightjar](https://github.com/RamazanKara/nightjar) |
| MediaTek TVs: *decoder game mode*, off by default, only for those showing half the frame rate | Lunimbo |

**Checked:**
- **Poco X6 Pro (Dimensity 8300), AV1:** decoding went from 11.9 to 7.0 ms and stutter from 27% to 2%. That was the first version, with several of these changes at once: I don't know how much each one adds.
- **Fire TV 4K Max:** tested with HEVC.
- **Not tested:** TVs with a MediaTek chip (such as the TCL C6K to C8K), the PowerVR rule, the Fire TV AV1 rule and the decoder game mode.

### TCL TVs

The ones I have tested use a **Realtek** chip, not MediaTek. The Realtek work is Lunimbo's:

- On the TCL G10 it doesn't ask for low latency: with it, HEVC got stuck at the start.
- *Balanced* schedules each frame for its own refresh. On the G10, repeated frames went from 11% to under 3% and latency from about 77 to 54 ms.
- It doesn't recommend HEVC below 1440p, because it smears colors.
- When you start playing it asks the TV for its low latency mode. The G10 turns it on by itself, and off when you leave.
- *Lowest latency* isn't worth it on the G10: it goes from 58 to 39 ms, but shows about 56 of 60 fps and looks jumpy.

### Ideas brought from other projects

The code is Lunimbo's; the ideas are from others. The report part has been used on a Poco X6 Pro and a TCL G10. **The huge frame and TCL G15 parts haven't been tested on any device:**

| What | Idea from |
|---|---|
| A huge frame no longer ends the session | [Moonlight TCL](https://github.com/pabragin/moonlight-tcl) (Pavel Bragin) and [Moonlight V+](https://github.com/qiin2333/moonlight-vplus) (qiin2333) |
| On Realtek G15 TCLs without the update, don't ask for game mode above 1080p (it corrupts the picture) | Bug found by [Moonlight TCL](https://github.com/pabragin/moonlight-tcl/issues/2) |
| The report says whether a hitch starts on the PC or later | [Nova](https://github.com/papi-ux/nova) (papi), building on [Nonary](https://github.com/Nonary/moonlight-qt)'s work |

[↑ Contents](#contents)

---

## What's new

All of this is in the [latest stable version](https://github.com/elestopa/moonlight-android/releases/latest).

**Latest**
- Tidier settings: *Video settings* goes from 28 options to 9, and what does nothing on your device doesn't show up.
- On mobile data it only asks for the resolution your screen can make use of, to use less data. You can turn it off.
- The report and the (optional) stats say whether a pause was already there on the PC or came with network loss.
- When you leave a session that went badly, it tells you what failed (the network, the PC, the device or the screen) and what you can do. If the numbers aren't enough, it says it isn't clear.
- *Measure this device* tells you whether 120 fps is worth it for you, on a 60 Hz TV too.
- If the device can't keep up with the chosen fps, it says so instead of blaming the network, and offers to go back to 60 with one press.
- When you leave a session it tells you if the network was uneven or if a phone is playing at 4K for nothing. One notice a day at most.
- If a session stuttered, it offers to send a report. It is never sent on its own.
- The screen's Hz are measured during the session: the stats no longer say 120 fps on a screen running at 60 Hz.
- Fewer frozen pictures after a network hiccup and fewer crashes when leaving early.
- Two-press reports from the main screen, with no account, and you see the text before sending.
- Ultra low latency on by default on every device whose decoder benefits from it, not just Dimensity.
- One bitrate at home and away (see [Playing away from home](#playing-away-from-home)).
- The first time you play, on leaving it tells you whether it runs well or where the problem is (network, PC, screen or device).
- A warning if the PC sends fewer fps than Lunimbo asks for.

**For playing**
- Per-game settings: long-press a game to change its resolution, fps, bitrate, codec and frame pacing.
- Recommend settings: measures what your device can do, no PC needed, and you see what changes before applying it.
- Lunimbo learns from your sessions and suggests the fastest frame pacing.
- Automatic reconnect after a short network drop, without going back to the menu.
- Gamepad shortcuts menu and a help screen with every [shortcut](#shortcuts).
- Lighter one-line stats.
- Automatic 5.1 sound with a soundbar or receiver that supports it; stereo otherwise.

**On the TV**
- Your last 5 games on the home screen, one click away.
- Less stutter on Realtek TVs and a visual full-range test.
- The selected item is outlined in violet, easier to see.
- Updates from inside the app, also with the remote.

Full details in the [changelog](CHANGELOG.md).

[↑ Contents](#contents)

---

## Bugs, reports and stats

**Lunimbo is free and non-profit, and it gets better with help from the people who use it.** A report shows what went wrong on your device so it can be fixed, for you and for everyone else. You decide what is sent.

**Something wrong?** *Settings → Your sessions → Send a report* (or the speech-bubble button on the main screen, which first tells you how your last session went). A few presses, no account: you see the whole text before sending it, and you get a code.

**Want to say how it runs or ask something?** Use [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device) (needs a GitHub account).

**Want to help improve it?** Turn on *Settings → Your sessions → Send anonymous stats to improve Lunimbo* and play as usual, ideally for 10 minutes or more.

What is sent in each case:

- **Stats** (optional, unticked by default): model, chip, versions, update channel, settings and measurements of each session (latency, fps, frames lost, pauses (how many, the longest and where they come from), network delay, length, whether it ran over Wi-Fi, cable or mobile data, and whether you were away from home; about "One frame per refresh", how many frames collide without it, how much delay it adds and, if you try it, whether you keep it or turn it off; about *Balanced*, how many frames wait one more refresh and how many are skipped), plus at most one note a day that Lunimbo was used (version and device type) to count active installs. Never your PC, games or anything linking two reports; your IP is neither read nor stored. Turn them off in *Settings → Your sessions*. The [summary is public](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) and the receiver code is in [`stats-server/`](stats-server/README.md).
- **Reports** (only if you press *Send*): model, settings, measurements of your latest sessions (for the last one, also when its pauses happened), a short code for that report and, if something is wrong, the app's errors. Lunimbo takes out IPs, the names and addresses of your PCs, e-mails and keys. They are not public: the developer reads them, with help from Claude (an AI), only to improve Lunimbo, and they are deleted after 90 days.

[↑ Contents](#contents)

---

## Credits

Lunimbo exists thanks to the work of many people. Its code comes, in this order, from:

| Project | Authors | What it brings |
|---|---|---|
| [Moonlight for Android](https://github.com/moonlight-stream/moonlight-android) (originally *Limelight*) | Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy and the [Moonlight contributors](https://github.com/moonlight-stream/moonlight-android/graphs/contributors) | The foundation: streaming protocol, decoding, controllers, pairing |
| [Artemis](https://github.com/ClassicOldSong/moonlight-android) (`noir` branch) | [ClassicOldSong](https://github.com/ClassicOldSong) (Yukino Song), with contributions from [Janyger](https://github.com/Janyger), [tobitege](https://github.com/tobitege) and others | Virtual display, OTP pairing, keyboard and trackpad, profiles, Apollo integration |
| [Artemide](https://github.com/derflacco/moonlight-android) | [DerFlacco](https://github.com/derflacco) (IlFlacco) | MediaTek and AV1 tuning (vendor keys, RFI), LFR, CPU affinity and ADPF. **Lunimbo is a direct fork of this repo** |

On the PC, Lunimbo works with [Apollo](https://github.com/ClassicOldSong/Apollo) (ClassicOldSong), [Vibepollo](https://github.com/Nonary/Vibepollo) (Nonary) and [Sunshine](https://github.com/LizardByte/Sunshine) (LizardByte).

**License:** [GNU GPL v3](LICENSE.txt), inherited from Moonlight. Every author's copyright notices are kept; Lunimbo's changes are released under the same license. The credits are also in the app, under *Settings → About → Credits and license*.

Thank you all!

[↑ Contents](#contents)

---

## Support Lunimbo

Hi, I'm elestopa. I started Lunimbo because I wanted to play from my PC on my phone and my TVs with the lowest latency possible. Thank you so much for using it 💙

Lunimbo is free and **will always be free and open source (GPL v3)**: no ads, no paid features, nothing locked. If you feel like buying me a coffee, you can do it through [PayPal](https://paypal.me/elestopa). It's completely voluntary, and using it and telling me how it runs already helps a lot. If donations come to cover the Google developer account, I will publish Lunimbo on the Play Store.

To be fully transparent:
- **How Lunimbo is made:** I'm not an Android developer. I build it with AI help (Claude) and test it on my own devices. If you see something wrong in the code, [tell me](https://github.com/elestopa/moonlight-android/discussions) and I'll fix it.
- **The money comes to me, elestopa, personally.** It helps me spend more time on Lunimbo and buy test devices. It doesn't go to the original projects.
- **Donating gives you nothing extra:** no features, no priority, no advantage. It's never linked to the [anonymous stats](#bugs-reports-and-stats) either.

**The credit for the foundation belongs to others.** Lunimbo is an unofficial fork and wouldn't exist without [Moonlight](https://github.com/moonlight-stream/moonlight-android), [Artemis](https://github.com/ClassicOldSong/moonlight-android), [Artemide](https://github.com/derflacco/moonlight-android), [Apollo](https://github.com/ClassicOldSong/Apollo) and [Sunshine](https://github.com/LizardByte/Sunshine). Support them too: a star, a good bug report or some code. Of their repos, the only one I've seen asking for donations is Sunshine, through [GitHub Sponsors](https://github.com/sponsors/LizardByte) and [Patreon](https://www.patreon.com/LizardByte).

[↑ Contents](#contents)
