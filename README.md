# Lunimbo

[Español](README.es.md) · **English**

Lunimbo is a Moonlight build for Android focused on two things: **the lowest possible latency** and **coming already tuned for your device**. It is tested on MediaTek Dimensity phones, Android TV, Google TV and Fire TV, with **Apollo** on the PC.

Lineage: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → [Artemide](https://github.com/derflacco/moonlight-android) → **Lunimbo**. It installs separately (package `com.limelight.lunimbo`), so it can live alongside Moonlight or Artemis.

**[Download the latest version](https://github.com/elestopa/moonlight-android/releases/latest)** · [Changelog](CHANGELOG.md) · [Report a bug](https://github.com/elestopa/moonlight-android/issues/new/choose)

## Contents

1. [Install](#install)
2. [Key settings](#key-settings)
3. [120 fps on 60 Hz TVs](#120-fps-on-60-hz-tvs)
4. [On the PC: which host to use](#on-the-pc-which-host-to-use)
5. [Network and router: if it stutters](#network-and-router-if-it-stutters)
6. [Playing away from home](#playing-away-from-home)
7. [Shortcuts](#shortcuts)
8. [Measured](#measured)
9. [What's new](#whats-new)
10. [Bugs or new devices](#bugs-or-new-devices)
11. [Help with data from your device](#help-with-data-from-your-device)
12. [Anonymous stats](#anonymous-stats)
13. [Credits](#credits)
14. [Support Lunimbo](#support-lunimbo)

> **Lunimbo gets better with your data.** I make it on my own, not for profit, and I can only test it on my own devices. What I really need to keep improving it is [stats](#help-with-data-from-your-device) from other phones and TVs. They are optional and anonymous, and [the summary is public](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md). If you’d rather not send them, that’s fine: Lunimbo works the same. Donations are a separate thing: if one comes in, thank you; if not, that’s fine too.

---

## Install

- **One APK for everything:** `lunimbo.apk` works on phones, tablets, Android TV, Google TV and Fire TV (32 and 64 bits, including 32-bit systems like the Fire TV 4K Max).
- **TV, Google TV or Fire TV:** install **Downloader**, allow it to install apps and enter code **8141310**. It always gets the latest version.
- **Phone or tablet:** download [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) (or get it from [Releases](https://github.com/elestopa/moonlight-android/releases/latest)).

  <img src="store-assets/qr-lunimbo.png" width="200" alt="QR code to download lunimbo.apk">

  Scan it with your phone's camera to download the latest version.

- **Updating:** Lunimbo tells you when there's a new version and updates from inside the app (**Update** button), keeping settings and pairing. If you come from Diana, see the note below.
- **Coming from Diana?** Lunimbo is its new name. It installs as a separate app (package `com.limelight.lunimbo`) and, when you open it, brings over your paired PCs and settings; then you can uninstall Diana. If your Diana was too old to hand them over, pair again.

Then have a look at the [key settings](#key-settings).

---

## Key settings

- **Use Apollo's virtual display.** The PC renders exactly each device's resolution and fps. Press *Quit* before switching devices and don't change resolution with a game open.
- **Recommended settings.** On first launch Lunimbo detects the device and shows the settings it applies (resolution, codec, bitrate, frame pacing) in a window. Anything you change by hand is kept.
- **Video frame pacing:** *Prefer lowest latency* on most devices. *Balanced* only on Realtek TVs like TCL, where it works better with display sync, or if you see stutter with lowest latency.
- **The on-screen stats add about 17 ms.** Use them to measure and turn them off to play. See what was [measured](#measured) on each device.
- **Turn off Miracast / "screen mirroring" on the TV** if you don't use it: with it on you may get stutter. If it's running, Lunimbo warns you and takes you to *Force stop*.

Still stuttering? It's almost always the Wi‑Fi: see [Network and router](#network-and-router-if-it-stutters).

[↑ Contents](#contents)

---

## 120 fps on 60 Hz TVs

For powerful PCs. The TV stays at 60 Hz, so **it doesn't look smoother: it lowers the latency**, because the picture arrives fresher.

| Where | Setting |
|---|---|
| Lunimbo | *Unlock all possible frame rates* → **120 fps**, *Prefer lowest latency* |
| Apollo | *Virtual Desktop* (virtual display) |
| Game | 120 fps cap, Reflex on and the GPU below 95 % |
| If it can't reach 120 | Lower the graphics or DLSS, or try 2x frame generation (FG) |

- **2x FG** fills the 120, but only half of the frames are real and it adds latency inside the game. Fine for slower games; for fast reactions, better without FG.
- **If you can't hold a steady 120, stay at 60.** Raising only the game's cap, with Lunimbo at 60, loads the GPU and doesn't lower the latency.
- **The TV's decoder has to keep up too.** On a TCL G10 (Realtek chip, 4K 60 Hz panel) the decoder can't keep up at 1440p120: latency goes up to 230-300 ms. 1440p at 60 in *Balanced* works well there.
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

## On the PC: which host to use

- **Recommended: [Apollo](https://github.com/ClassicOldSong/Apollo).** It's what I use and test Lunimbo with: it has a virtual display and is light on the GPU.
- **Compatible:** [Sunshine](https://github.com/LizardByte/Sunshine), without a virtual display, and [Vibepollo](https://github.com/Nonary/Vibepollo), a fork of Apollo that had the same latency on my PC but used more GPU.

[↑ Contents](#contents)

---

## Network and router: if it stutters

If the picture freezes now and then (gaps of 100 ms or more with no frames) even though ping looks fine, the router is usually to blame. On a Wi‑Fi 6 router (tested with a TP-Link AX3000) this fixed it:

- **Turn off TWT (Target Wake Time), OFDMA and Airtime Fairness.** They are power-saving and airtime-sharing features meant for many devices, and they add pauses to the video. With them off:

  | Measure | Before | After |
  |---|---|---|
  | Gaps over 30 ms | ~16/min | ~3/min |
  | Max ping to the router | 45 ms | 6 ms |
  | Arrival → display | 8.3 ms | 5.1 ms |

- **A fixed 5 GHz channel** (not automatic), so the router doesn't switch channels mid-game.
- **WMM on** (it prioritises game and video traffic).
- **Smart Connect / band steering off**, so the TV or phone doesn't jump between 2.4 and 5 GHz.
- **To rule out Wi‑Fi**, try a network cable or USB tethering. If the stutter goes away, the Wi‑Fi is the problem.

Names vary by brand; they're usually under the advanced or "professional" Wi‑Fi settings.

[↑ Contents](#contents)

---

## Playing away from home

- **Bitrate:** away from home on Wi‑Fi your normal bitrate is used, with no limit. On mobile data or a hotspot it uses ¼ of the bitrate (*Video bitrate on metered networks*). If the connection is weak, lower *Video bitrate* by hand and raise it again at home.
- **Internet latency adds on top** of the home latency: don't expect the same numbers as on the [couch](#measured).
- **The Wi‑Fi where you are** may have the same TWT issue described in [Network and router](#network-and-router-if-it-stutters), and you can't always change it.
- **VPN:** WireGuard adds 1-2 ms. If you get odd drops, check the MTU (try 1280).
- **Waking the PC from outside home:** the reliable way is *Settings → Host Settings → Wake over the Internet: relay URL*, which asks a device that is always on at home (Home Assistant, router, Raspberry Pi) to wake it. Home Assistant example: a `diana-encender` webhook that calls `wake_on_lan.send_magic_packet` with `{{ trigger.json.mac }}`. Adding the PC by DDNS or public IP and forwarding UDP port 9 to it on the router can work too, but many routers forget a powered-off PC after a few minutes.

[↑ Contents](#contents)

---

## Shortcuts

**Gamepad**
- **L1 + R1 + Select + Start:** disconnect (the game stays open on the PC).
- **Select + Start:** Guide button (Xbox/PS) if your gamepad has none.
- **Hold Start 1 s:** gamepad as mouse, if *Mouse emulation via gamepad* is on.
- **L1 + Select + Start** opens a shortcuts menu (stats, keyboard, mouse, full menu, help, disconnect, quit the game) and **R1 + Select + Start** shows or hides the stats. The PC doesn't receive these combos. They can be turned off in the gamepad settings.

**Keyboard**
- **Ctrl + Alt + Shift + Q:** disconnect.
- **Ctrl + Alt + Shift + Z:** release or recapture the mouse.
- **Ctrl + Alt + Shift + C:** show or hide the cursor.
- **Ctrl + Alt + Shift + S:** stats, like Moonlight for PC.

**Touchscreen**
- 2 fingers: right click. 3 fingers: system keyboard. 4 fingers: full on-screen keyboard.

*Settings → Help: shortcuts and settings* lists them all, with one line for each important setting.

[↑ Contents](#contents)

---

## Measured

| Device | Before | With Lunimbo |
|---|---|---|
| Fire TV 4K Max | ~105 ms | ~60 ms (lowest latency); [~34 ms at 120 fps](#120-fps-on-60-hz-tvs) |
| TCL TV (Realtek) | ~77 ms | ~54 ms (Balanced + display sync) |
| Dimensity phone | ~19 ms | ~8 ms |

The settings behind these numbers are in [Key settings](#key-settings).

### Tested by the developer

| Device | What works best | Result |
|---|---|---|
| Poco X6 Pro (Dimensity 8300) | AV1 2592x1220 at 120 fps, lowest latency, ultra low latency | ~117 fps, 6-7 ms decoding |
| Fire TV 4K Max (1080p TV) | HEVC 1080p at 120 fps, lowest latency, 28 Mbps | ~34 ms arrival → screen (with FG 2x) |
| TCL G10 TV (Realtek) | HEVC 1440p at 60 fps, Balanced, 51 Mbps | ~55 ms arrival → screen |
| Honor Pad X9a (Snapdragon 685) | HEVC 1080p at 60 fps, Balanced, 50 Mbps | 42-48 ms arrival → screen |

On the Honor, *lowest latency* goes down to ~12 ms, but with the screen at 60 Hz it skips frames in bursts. Measured on a single tablet.

### With data from other people

Taken from the [anonymous statistics](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md), as of 23 December 2026. Few sessions so far: treat them as a guide.

| Device | Settings used | Sessions | Arrival → screen |
|---|---|---|---|
| Poco X7 (Dimensity 7300) | HEVC 2712x1220, 60 and 120 fps, lowest latency | 17 | ~11 ms |
| Lenovo Tab P11 Pro 2nd gen (Kompanio 1300T) | HEVC 1080p at 120 fps, lowest latency | 3 | ~6 ms |

[↑ Contents](#contents)

---

## What's new

All of this is in the [latest stable version](https://github.com/elestopa/moonlight-android/releases/latest).

**Latest**
- Two-press reports from the main screen, with no account, and you see the text before sending.
- Ultra low latency on by default on every device whose decoder benefits from it, not just Dimensity.
- One bitrate at home and away (see [Playing away from home](#playing-away-from-home)).
- One APK for phones, tablets, Android TV, Google TV and Fire TV.

**For playing**
- Per-game settings: long-press a game to change its resolution, fps, bitrate, codec and frame pacing.
- Recommend settings: measures what your device can do, and you see what changes before applying it.
- Lunimbo learns from your sessions and suggests the fastest frame pacing.
- Automatic reconnect after a short network drop, without going back to the menu.
- Gamepad shortcuts menu and a help screen with every [shortcut](#shortcuts).
- Lighter one-line stats.
- Automatic 5.1 sound when the TV or soundbar supports it; stereo otherwise.

**On the TV**
- Your last 5 games on the home screen, one click away.
- Less stutter on Realtek TVs and a visual full-range test.
- The selected item is outlined in violet, easier to see.

**Updates**
- From inside the app, also with the TV remote, on a *Stable* or *Testing* channel.

Full details in the [changelog](CHANGELOG.md).

[↑ Contents](#contents)

---

## Bugs or new devices

*Settings → Your sessions → Send a report* (or the speech-bubble button on the main screen) sends a report in two presses, with no account: you see the whole text before it is sent. You can also open one in [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose). To just say how it runs for you, use [Discussions → Works on my device](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).

## Help with data from your device

Real data from each model helps improve the recommended settings. It is **always optional**, and you don't need a GitHub account or any other.

1. **Turn on the stats:** *Settings → Your sessions → Send anonymous stats to improve Lunimbo*.
2. **Play as usual**, ideally for 10 minutes or more.
3. **If something goes wrong, send a report:** *Settings → Your sessions → Send a report*, or the speech-bubble button on the main screen. You see the whole text before sending it, and you get a code in case you want to mention it.

Below is [what is sent and what isn't](#anonymous-stats) in each case.

[↑ Contents](#contents)

## Anonymous stats

**Optional, unticked by default, and very important to improve Lunimbo:** they show what works and what fails on each model. If you tick the box, each session sends model, chip, versions, settings and measurements (latency, fps, frames lost, length, whether it ran over Wi-Fi, cable or mobile data, and whether you were away from home), plus at most one note a day that Lunimbo was used (version and device type) to count active installs. Never your PC, games or anything linking two reports; your IP is neither read nor stored. Turn it off in *Settings → Your sessions*. Public summary on the [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) branch; receiver code in [`stats-server/`](stats-server/README.md).

**Reports are separate.** They are only sent if you press *Send* after seeing the text: model, settings, measurements of your latest sessions, a short code for that report and, if something is wrong, the app's errors. Lunimbo takes out IPs, the names and addresses of your PCs, e-mails and keys. They are not public: the developer reads them, with help from Claude (an AI), only to improve Lunimbo, and they are deleted after 90 days.

## Credits

Lunimbo exists thanks to the work of many people. Its code comes, in this order, from:

| Project | Authors | What it brings |
|---|---|---|
| [Moonlight for Android](https://github.com/moonlight-stream/moonlight-android) (originally *Limelight*) | Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy and the [Moonlight contributors](https://github.com/moonlight-stream/moonlight-android/graphs/contributors) | The foundation: streaming protocol, decoding, controllers, pairing |
| [Artemis](https://github.com/ClassicOldSong/moonlight-android) (`noir` branch) | [ClassicOldSong](https://github.com/ClassicOldSong) (Yukino Song), with contributions from [Janyger](https://github.com/Janyger), [tobitege](https://github.com/tobitege) and others | Virtual display, OTP pairing, keyboard and trackpad, profiles, Apollo integration |
| [Artemide](https://github.com/derflacco/moonlight-android) | [DerFlacco](https://github.com/derflacco) (IlFlacco) | MediaTek and AV1 tuning (vendor keys, RFI), LFR and CPU affinity. **Lunimbo is a direct fork of this repo** |

On the PC, Lunimbo works with [Apollo](https://github.com/ClassicOldSong/Apollo) (ClassicOldSong), [Vibepollo](https://github.com/Nonary/Vibepollo) (Nonary) and [Sunshine](https://github.com/LizardByte/Sunshine) (LizardByte).

**License:** [GNU GPL v3](LICENSE.txt), inherited from Moonlight. Every author's copyright notices are kept; Lunimbo's changes are released under the same license. The credits are also in the app, under *Settings → About → Credits and license*.

Thank you all!

[↑ Contents](#contents)

## Support Lunimbo

Hi, I'm elestopa. I started Lunimbo because I wanted to play from my PC on my phone and my TVs with the lowest latency possible. Thank you so much for using it 💙

Lunimbo is free and **will always be free and open source (GPL v3)**: no ads, no paid features, nothing locked. If you feel like buying me a coffee, you can do it through [PayPal](https://paypal.me/elestopa). It's completely voluntary, and using it and telling me how it runs already helps a lot. If donations come to cover the Google developer account, I will publish Lunimbo on the Play Store.

To be fully transparent:
- **How Lunimbo is made:** I'm not an Android developer. I build it with AI help (Claude) and test it on my own devices. If you see something wrong in the code, [tell me](https://github.com/elestopa/moonlight-android/issues/new/choose) and I'll fix it.
- **The money comes to me, elestopa, personally.** It helps me spend more time on Lunimbo and buy test devices. It doesn't go to the original projects.
- **Donating gives you nothing extra:** no features, no priority, no advantage. It's never linked to the [anonymous stats](#anonymous-stats) either.

**The credit for the foundation belongs to others.** Lunimbo is an unofficial fork and wouldn't exist without [Moonlight](https://github.com/moonlight-stream/moonlight-android), [Artemis](https://github.com/ClassicOldSong/moonlight-android), [Artemide](https://github.com/derflacco/moonlight-android), [Apollo](https://github.com/ClassicOldSong/Apollo) and [Sunshine](https://github.com/LizardByte/Sunshine). Support them too: a star, a good bug report or some code. Of their repos, the only one I've seen asking for donations is Sunshine, through [GitHub Sponsors](https://github.com/sponsors/LizardByte) and [Patreon](https://www.patreon.com/LizardByte).

[↑ Contents](#contents)
