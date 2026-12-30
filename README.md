<div align="center">

<img src="store-assets/banner.svg" width="100%" alt="Lunimbo. Streaming time. Your PC games on your phone and TV, with very little latency">

<a href="https://github.com/elestopa/moonlight-android/releases/latest"><img src="store-assets/btn-download.svg" height="40" alt="Download the latest version"></a>
<a href="CHANGELOG.md"><img src="store-assets/btn-changelog.svg" height="40" alt="Changelog"></a>
<a href="#bugs-reports-and-stats"><img src="store-assets/btn-report.svg" height="40" alt="Report a bug"></a>

[Español](README.es.md) · **English**

</div>

I'm elestopa. I started Lunimbo because I wanted to play my PC games on my phone and on the TVs at home with as little latency as possible. It's a hobby to learn from: I'm not an Android developer, I build it with AI help (Claude) and test it on the devices I own. It's free, open and with nothing paid: one more option, in case it runs better for you. And if you see something wrong in the code, [tell me](https://github.com/elestopa/moonlight-android/discussions) and I'll fix it.

It runs on Android, Android TV, Google TV and Fire TV, with Apollo or Sunshine on the PC. It comes from [Moonlight](https://github.com/moonlight-stream/moonlight-android), [Artemis](https://github.com/ClassicOldSong/moonlight-android) and [Artemide](https://github.com/derflacco/moonlight-android), and tries to arrive already tuned for your device and to tell you what's wrong when something is.

> **Already had Lunimbo or Diana?** [This is how to get the latest version](#already-had-lunimbo-or-diana).<br>
> **Got a device I don't have?** [Give me a hand testing](#take-part).

<p align="center">
  <img src="store-assets/primeros-pasos.es.png" width="200" alt="First steps guide inside the app, in four points, in Spanish">
  &nbsp;
  <img src="store-assets/recomendar-ajustes.es.png" width="200" alt="The Recommend settings window with the setups it suggests for a Poco X6 Pro, in Spanish">
  &nbsp;
  <img src="store-assets/resumen-partida.es.png" width="200" alt="Summary shown after a session: about 117 of 120 fps arrived, in Spanish">
  <br>
  <sub>First steps, "Recommend settings" and the summary after a session, on a Poco X6 Pro (app in Spanish).</sub>
</p>

<p align="center">
<a href="#install"><b>Install</b></a> · <a href="#not-sure-which-settings-to-use"><b>Which settings</b></a> · <a href="#whats-new">What's new</a> · <a href="#if-something-feels-off">If something feels off</a> · <a href="#to-get-more-out-of-it">Get more out of it</a> · <a href="#what-has-been-measured">Measurements</a> · <a href="#your-data-plainly">Your data</a> · <a href="#take-part">Take part</a> · <a href="#credits">Credits</a>
</p>

## Not sure which settings to use?

**Let Lunimbo measure it.** *Prepare this device* tests your device, your network and about 2 minutes of your game, and tells you what works best there. You choose between *Best latency*, *Latency and smoothness* and *Best smoothness*, with no need to know the settings.

**⚠️ Comparing your game needs Android 13 or later.** With an older one, like the one on Fire TV, it measures the device and the network.

1. Go to *Settings → Recommend settings → Prepare this device*.
2. Press *Start*, choose a game and play for a while. While it measures it may run a bit worse; it tells you when it starts and when it ends.
3. Leave and choose. Nothing changes without your permission, and you can go back.

If you leave early, nothing is lost: several short games add up.

> **For now it is in Testing (588), not in Stable:** [how to get it](#take-part). The calculation comes from a game recorded on my TCL; there is also one real game on my Poco X6 Pro (*Avatar*, with 581), which matched what I measured there on 27 December. It still has to be tried on more devices. If you use it, [tell me how it went](https://github.com/elestopa/moonlight-android/discussions).

## What's new

**In Stable, Lunimbo 537:**
- **TV on its own speakers:** *Automatic* sound is stereo. On my TCL queued audio went from 99 to 59 ms.
- **Realtek TVs on *Balanced*:** *Automatic* drops the extra wait sooner, so it responds faster at the cost of the odd micro-stutter.
- ***One frame per refresh*** (experimental) is now visible, off by default.

**In Testing (588), not in Stable yet.** The latest is [*Prepare this device*](#not-sure-which-settings-to-use), shorter and clearer. Almost all of it is only checked with automated tests, not seen on devices:
- **When something goes wrong:** *Test my network*, step-by-step help when it won't connect, *Is it my Wi-Fi?* and going back to the settings that worked.
- **PC:** wake and enter in one go, and put the PC to sleep when you're done ([how to set it up, in Spanish](docs/SUSPENDER-PC.md)).
- **Comfort:** bigger on-screen stats and adjustable gamepad rumble strength.
- **Picture:** it offers to measure 4K at 60 or 120 fps where that may help, and *Balanced* no longer loses frames on 90, 120, 144 or 165 Hz screens.
- **Fixes:** Amlogic boxes with a frozen picture (not confirmed to solve it), the picture freezing when the volume bar shows on some MediaTek TCLs (fix by Alexander Puzynia, [Moonlight 1638](https://github.com/moonlight-stream/moonlight-android/pull/1638), measured by Pavel Bragin) and crashes with some keyboards (proposed in [Moonlight 1635](https://github.com/moonlight-stream/moonlight-android/issues/1635)).

[How to try them](#take-part) · [Changelog](CHANGELOG.md) · [What I'm working on](https://github.com/elestopa/moonlight-android/discussions/143)

## Some numbers, for those who enjoy them

All measured on my own devices, one of each. They're my figures, not a promise about yours.

- **Poco X6 Pro** (Dimensity 8300): AV1 at 2592x1220 and 120 Hz, ~117 fps. On AV1, decoding went from 11.9 to 7.0 ms with the MediaTek tuning.
- **Fire TV 4K Max** on a 60 Hz TV: asking for 120 fps with 2x FG, ~34 ms from the picture arriving to the screen; at 60, ~60 ms.
- **TCL G10** (Realtek): HEVC 1440p60 at 51 Mbps, 51-58 ms to the screen. With stereo sound, queued audio went from 99 to 59 ms.
- **TP-Link AX3000 router:** without TWT, OFDMA and Airtime Fairness, gaps over 30 ms went from ~16 to ~3 per minute.

The detail, caveats included, is under [What has been measured](#what-has-been-measured).

## Install

**First, on the PC,** install [Apollo](https://github.com/ClassicOldSong/Apollo) or [Sunshine](https://github.com/LizardByte/Sunshine). I'd go with Apollo: it's what I test with and it's light on the GPU. [Vibepollo](https://github.com/Nonary/Vibepollo) works too; on my PC it had the same latency and used more GPU.

**On a TV or Fire TV,** open *Downloader* (allow it to install apps) and enter code **8141310**.

**On a phone or tablet,** [download `lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) or scan this:

<img src="store-assets/qr-lunimbo.png" width="140" alt="QR code to download lunimbo.apk">

Then open Lunimbo on the same network as the PC, choose the PC (if it doesn't show up, add it with the **+** button) and type the PIN you see into Apollo's web page. That's it: play without changing anything. To fine-tune, *Settings → Recommend settings → Measure this device*, which doesn't use the PC and takes 2 minutes at most.

It's one APK for everything, 32 and 64 bits. It installs separately (package `com.limelight.lunimbo`), so it can live next to Moonlight or Artemis, and it updates from inside the app, keeping settings and pairing.

<details>
<summary>Minimum and recommended requirements</summary>

**Phone, tablet or TV**
- Minimum: Android 5.0 and a hardware H.264 decoder.
- Recommended: a hardware HEVC or AV1 decoder. Android 13 or later for *One frame per refresh*.

**PC**
- Minimum: Windows 10, Ryzen 3 or Core i3, 4 GB of RAM and a graphics card with a video encoder (NVIDIA with NVENC, AMD with VCE 1.0 or a compatible Intel).
- Recommended: Apollo, for its virtual display, and headroom on the graphics card while playing (below 95%).

**Network**
- Minimum: 5 GHz Wi-Fi (802.11ac) on both the PC and the device.
- Recommended: PC on a cable; device on a cable or 5 GHz Wi-Fi.

The PC and network minimums are the ones [Apollo](https://github.com/ClassicOldSong/Apollo#system-requirements) publishes; [Sunshine](https://github.com/LizardByte/Sunshine#%EF%B8%8F-system-requirements) also runs on Linux and macOS, and on Windows now asks for version 11. The recommendations come from my own tests, with a single PC and a few devices.

</details>

### Already had Lunimbo or Diana?

- **Old Lunimbo:** *Settings → Misc → Advanced → Software Update*, or install [`lunimbo.apk`](https://github.com/elestopa/moonlight-android/releases/latest/download/lunimbo.apk) over it, without uninstalling.
- **Diana:** to Android it's a different app. Install Lunimbo, open it so it brings over your PCs and settings, and remove Diana afterwards if you like. Very old Dianas can't do this with their *Update* button, and you may have to pair again.
- **On a TV:** *Downloader* app, code **8141310**.

## If something feels off

Play for at least half a minute with something moving, then leave: Lunimbo tries to tell you whether it was the network, the PC, the device or the screen (you can also find it in *Settings → Your sessions → How your last session went*). And a bit of home advice: **change one thing at a time**. Testing also has a network test, help when it won't connect and *Prepare this device*.

**It freezes or stutters now and then.** It's almost always the Wi‑Fi. Use the 5 GHz band, move closer to the router and, if you can, wire the PC.

**It runs badly almost all the time,** especially on a modest phone. Go down to 720p and 60 fps in *Video Settings*. Try *Measure this device* too: it doesn't use the network, so if it does well there and badly while playing, look at the Wi‑Fi and the PC.

**Only some games run badly.** The PC is probably at its limit: lower the quality or cap the fps to keep the GPU below 95 %, and close other programs.

**Micro-stutter.** Cap the game at the fps you ask for in Lunimbo, with NVIDIA App or RTSS.

**On the TV:**
- If the **sound** is late, *Audio Settings → Surround sound configuration → Stereo*. With the TV's own speakers, *Automatic* already does it. Bluetooth always adds delay.
- If it **responds** late, use *Game* mode. If you can't, turn off motion smoothing, AI enhancements, noise reduction and dynamic contrast.
- If it's **Realtek** (like the TCLs I have tested), use *Balanced* pacing. If it still responds late and runs Android 13 or later, try *Settings → Advanced Settings → Sync frames to the screen → Intermediate*, with a few more micro-stutters.
- Turn off Miracast or "screen mirroring" if you don't use it, and turn off the on-screen stats to play: they add latency.

**Odds and ends.** If resolution or fps look wrong, use Apollo's virtual display, press *Quit Session* before switching devices and don't change resolution with a game open. If the sound is quiet, with a game streaming set *Steam Streaming Speakers* to 100% in Windows.

<details>
<summary>How much of this has been measured</summary>

- **Micro-stutter:** on a Poco X6 Pro at 120 (with *007*, a one-minute measurement) NVIDIA App and RTSS arrived the same at the phone. On a Honor tablet at 120 Hz it went away when capping with RTSS.
- **Stereo sound:** on my TCL it made a big difference.
- **Picture processing:** I haven't measured how much you gain.
- **Intermediate:** I noticed it on my TCL G10, but it is not measured on screen.
- **On-screen stats:** the full ones add about 17 ms on a Fire TV; the rest is not measured.

</details>

<details>
<summary>If it stutters, it's almost always the Wi‑Fi: what to check on the router</summary>

If the picture freezes now and then (100 ms or more) even though ping looks fine, the router is usually to blame. On a TP-Link AX3000 (Wi‑Fi 6), turning off TWT, OFDMA and Airtime Fairness fixed it:

| Measure | Before | After |
|---|---|---|
| Gaps over 30 ms | ~16/min | ~3/min |
| Max ping to the router | 45 ms | 6 ms |
| Delay measured by Lunimbo | 8.3 ms | 5.1 ms |

Also: a fixed 5 GHz channel, WMM on and *Smart Connect* (band steering) off (so it doesn't jump between 2.4 and 5 GHz). To rule out Wi‑Fi, try a cable or USB tethering.

</details>

## To get more out of it

### Smoother picture (experimental)

*One frame per refresh*, under *Settings → Advanced Settings*, is off by default. If two frames arrive for the same refresh, the second waits for the next one instead of being lost. It needs Android 13 or later, *Prefer lowest latency* and a screen with at least as many Hz as the fps you ask for. I have only measured it on my X6 Pro: dropped frames went from 7-8% to 0.1-0.3%, with about 3-4 ms more latency.

### 120 fps on 60 Hz screens

The screen still shows 60 pictures per second, but each one arrives fresher and latency can drop a lot. You need a powerful PC and a device that can decode 120 fps. **It doesn't work on every device:** try it with *Measure this device*.

<details>
<summary>How to set it up and what I measured</summary>

Under *Unlock all possible frame rates* pick 120, with *Prefer lowest latency*. In the game, cap at 120, turn Reflex on and keep the GPU below 95%. Change the fps with the game and the session closed. If the game can't reach 120, see [frame generation](#frame-generation). If you can't hold a steady 120, stay at 60.

What I measured on my Fire TV is under [Frame generation](#frame-generation).

On a TCL G10, at 1080p120 latency goes up to ~246 ms and frames are lost, and the same happens at 1440p120; at 1440p60 in *Balanced* it stays at 51-58 ms.

</details>

### Frame generation

**Frame generation for less input lag?** It sounds odd, but on a 60 Hz screen it can happen. On my Fire TV 4K Max, at 120 with 2x FG I feel a better response than at 60 without it: the picture takes about 34 ms to reach the screen, against about 60. FG adds some delay inside the game, so it depends on each device and each game: try both and keep the one that feels better.

It also looks smoother to me, but that is by eye and the TV is 60 Hz. Half the frames aren't real. To try it, ask for 120 fps in Lunimbo ([how to set it up](#120-fps-on-60-hz-screens)).

On my Fire TV 4K Max (HEVC 1080p, *Avatar: Frontiers of Pandora* on Ultra; PC with RTX 5070, Ryzen 7 5700X and 32 GB at 3600), from the picture arriving to the screen:

| Lunimbo / game | Latency | GPU |
|:---:|:---:|:---:|
| 60 / 60 | ~60 ms | 82% |
| 60 / 120 | ~62 ms | 99% |
| 120 / 120 with 2x FG | ~34 ms* | 97% |

*Not counting what FG adds.

Raising only the game doesn't help. With AV1 that Fire TV went up to 71 ms: use HEVC. This is one PC and one game.

### Playing away from home

It works, on mobile data too. Internet latency adds on top of the home latency.

<details>
<summary>Mobile data, VPN and waking the PC</summary>

- On a Poco X6 Pro over 5G (test builds) it was smooth with good coverage and came in bursts on an uneven network.
- On Wi‑Fi it uses your normal bitrate. On mobile data, ¼ of it (*Bitrate on mobile data*).
- On phones and tablets, on mobile data the resolution also drops to the pixels per inch you can tell apart (*Resolution by PPI (mobile data)*). On the X6 Pro, from 2592x1220 to 1872x880 and from 11.8 to 8.5 Mbps (5.3 to 3.8 GB/h). It looks blurrier, especially in motion. Not used on TVs, and not tested on tablets.
- With a VPN, WireGuard adds 1-2 ms. If you get drops, try an MTU of 1280.
- To wake the PC from outside, the reliable way is *Settings → PC and virtual display → Wake over the Internet: relay URL*, which asks a device that is always on at home (Home Assistant, router, Raspberry Pi). On Home Assistant: a `lunimbo-encender` webhook that calls `wake_on_lan.send_magic_packet` with `{{ trigger.json.mac }}`.

</details>

## What has been measured

My test bench is what there is at home, one unit of each:

| Device and the setting that works best | Result |
|---|---|
| **Poco X6 Pro** (Dimensity 8300)<br>AV1 2592x1220 at 120, lowest latency, ultra low latency | ~117 fps, 6-7 ms decoding |
| **Fire TV 4K Max** (1080p TV)<br>HEVC 1080p at 120, lowest latency, 28 Mbps | ~34 ms to the screen (with 2x FG) |
| **TCL G10 TV** (Realtek)<br>HEVC 1440p at 60, Balanced, 51 Mbps | 51-58 ms to the screen, depending on the test |
| **Honor Pad X9a** (Snapdragon 685)<br>HEVC 1080p at 60, Balanced, 50 Mbps | 42-48 ms, without the wait for the screen |

<details>
<summary>How to read these figures, comparison and data from other people</summary>

Latencies from the moment the picture arrives at the device, without PC or network. Don't compare phones with TVs: on TVs the figure includes the wait for the screen and on many phones it doesn't. On the X6 Pro at 120 Hz, add about 30 ms to the ~8 ms Lunimbo shows, going by what Android records (not checked with a camera).

On the X6 Pro, with the same game and equivalent settings, [Artemide](https://github.com/derflacco/moonlight-android) and Lunimbo (without *One frame per refresh*) tie on latency: 30.4 and 30.6-30.7 ms from the app to the screen. It is a single device and a few runs.

On the Honor, *lowest latency* goes down to ~12 ms, but with the screen at 60 Hz it skips frames in bursts.

From other people, taken from the [anonymous statistics](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) as of 30 December 2026. Few sessions, so treat it as a guide. Delay without the wait for the screen:

- Poco X7 (Dimensity 7300), HEVC 2712x1220 at 60 and 120: ~11 ms (21 sessions).
- Lenovo Tab P11 Pro 2nd gen (Kompanio 1300T), HEVC 1080p at 120: ~6-7 ms (16 sessions).
- Samsung SM-X730 (MediaTek MT6991), AV1 HDR 2560x1600 at 120: ~7-8 ms (16 sessions).

</details>

## What else it has

- **Different settings for each game:** long-press the game.
- **Automatic reconnect** after a short drop.
- **A notice when you leave** if the session went badly, with the likely cause.
- **On the TV:** your last 5 games on the home screen, and 5.1 sound with a soundbar or receiver that supports it.

What changes in each version is in the [changelog](CHANGELOG.md).

<details>
<summary>Gamepad, keyboard and touchscreen shortcuts</summary>

Gamepad:
- L1 + R1 + Select + Start: disconnect (the game stays open on the PC).
- L1 + Select + Start: shortcuts menu. Hold L1, then Select, press Start and let go of all three.
- R1 + Select + Start: show or hide the stats.
- Select + Start: Guide button, if your gamepad has none.
- Hold Start 1 s: gamepad as mouse, if it's on. Stick moves, A clicks, B right-clicks.
- Double-tap Start, holding the second press: full menu, if the Back menu is on.
- Without Select: Start + L1 is Select and Start + R1 is Guide.
- Gamepad emulated as PlayStation: Select + L1 is the touchpad click.

The PC doesn't receive the two combos with L1 or R1 + Select + Start. They can be turned off in the gamepad settings.

TV remote: *Back* opens the full menu if the Back menu is on; otherwise it leaves the game.

Physical keyboard:
- Ctrl + Alt + Shift + Q: disconnect.
- Ctrl + Alt + Shift + S: stats.
- Ctrl + Alt + Shift + Z: release or capture the mouse.
- Ctrl + Alt + Shift + C: show or hide the local cursor.

Everything else goes to the PC, such as Ctrl + Alt + Shift + F1…F12 to switch monitor. If Android keeps a key (Windows, Alt + Tab), turn on Lunimbo's accessibility service.

Without a keyboard, from *Advanced menu → Send special keys*: Esc, F11, Alt + F4, Alt + Enter, Ctrl + V, Win, Win + D, Win + G, Win + Alt + B (HDR), Ctrl + Alt + Tab, Shift + Tab, Win + Shift + Left and Ctrl + Alt + Shift + F1 / F12. That menu also opens the Task Manager.

Touchscreen:
- 2 fingers: right click (mouse and trackpad modes).
- 3 fingers: system keyboard. 4: full keyboard. 5: menu, if the Back menu is on.
- In multi-touch mode (the default), turn on *Enable multi-touch gestures* to use the 3, 4 and 5-finger ones.
- A floating button to open the menu, in the interface settings.

</details>

<details>
<summary>Honor tablets at 120 Hz (experimental)</summary>

On the Honor Pad X9a, Honor keeps its own list of apps allowed above 60-90 Hz and Lunimbo isn't on it. [Lunimbo 120](https://github.com/elestopa/moonlight-android/releases/tag/lunimbo-120) is the same app under the package name of an Android sample app that is on it (`com.example.android.apis`).

Read the warnings before installing. It has only been tested on that tablet, it lags behind the regular Lunimbo (it stayed at 436, because what came after hasn't been tested on the Honor), Android may warn about it or block it, it can't coexist with *API Demos* and it will stop working if Honor changes its list.

</details>

<details>
<summary>For the curious: what it does on MediaTek chips and TCL TVs, and who it comes from</summary>

What it does on MediaTek chips (Dimensity, Kompanio, Fire TV 4K Max) and who it comes from:

- Asks the decoder for MediaTek's own low latency mode ([Moonlight](https://github.com/moonlight-stream/moonlight-android)).
- Vendor keys so it decodes sooner and the chip doesn't lower its clocks ([alonsojr1980](https://github.com/alonsojr1980/moonlight-android-turbo) and [DerFlacco](https://github.com/derflacco/moonlight-android), via Artemis). Lunimbo fixes several names that did nothing on the Dimensity 8300.
- *Decoder Ultra Low Latency* (setting from [Artemis](https://github.com/ClassicOldSong/moonlight-android); on by default is Lunimbo's).
- Asks for more CPU based on how long each frame takes, with ADPF on Android 12 or later (DerFlacco; Lunimbo fixed bugs).
- Recovers lost packets without asking for a full frame, RFI (Moonlight and DerFlacco). Not used for HEVC on a PowerVR GE8xxx GPU (Helio P22 to G35), where it hangs the decoder (found by Moonlight).
- On Fire TV with AV1, doesn't send the keys that give wrong colors (seen by [Nightjar](https://github.com/RamazanKara/nightjar)).
- On MediaTek TVs, *MediaTek TV decoder game mode*, off by default (Lunimbo).

On the X6 Pro with AV1, decoding went from 11.9 to 7.0 ms and stutter from 27% to 2%, with several of these changes at once: I don't know how much each one adds. The Fire TV has been tested with HEVC. Not tested: TVs with a MediaTek chip, the PowerVR rule, the Fire TV AV1 rule and the decoder game mode.

The TCL TVs I have tested use a Realtek chip. This is Lunimbo's work for them:

- On the TCL G10 it doesn't ask the decoder for low latency, because HEVC got stuck at the start.
- *Balanced* schedules each frame for its own refresh: on the G10, repeated frames went from 11% to under 3% and latency from about 77 to 54 ms.
- It doesn't recommend HEVC below 1440p, because it smears colors.
- *Lowest latency* isn't worth it on the G10: it goes from 58 to 39 ms, but shows about 56 of 60 fps and looks jumpy.

Ideas from other projects, with Lunimbo's code:

- A huge frame no longer ends the session ([Moonlight TCL](https://github.com/pabragin/moonlight-tcl), by Pavel Bragin, and [Moonlight V+](https://github.com/qiin2333/moonlight-vplus), by qiin2333). Not tested on any device.
- On Realtek G15 TCLs without the update it doesn't ask for game mode above 1080p, because it corrupts the picture (bug found by [Moonlight TCL](https://github.com/pabragin/moonlight-tcl/issues/2)). Not tested on any device.
- The report says whether a hitch starts on the PC or later ([Nova](https://github.com/papi-ux/nova), by papi, building on [Nonary](https://github.com/Nonary/moonlight-qt)'s work). Used on the X6 Pro and the G10.

</details>

## Take part

I can only test on my own devices, so I only know what happens on yours if you tell me. It's all optional and the app works the same without it. **[What I'm working on and what needs testing](https://github.com/elestopa/moonlight-android/discussions/143)**

**If you want to try new things first,** this is the way:

Go to *Settings → Misc → Advanced → Update channel → Testing* and press *Software Update* (under *Misc*). Testing versions may break, and there isn't always one: in the meantime you get Stable.

To go back, choose *Stable* in the same place. The app doesn't downgrade by itself: you stay on the Testing one until a newer Stable comes out, or you install Stable [by hand](#install) over it, without uninstalling.

## Bugs, reports and stats

### Your data, plainly

- **I don't see your IP.** The server neither reads nor stores it. As with any website, the connection goes through the provider, Cloudflare. Your PC's name and your games aren't sent either.
- **Stats, only if you turn them on:** model, settings and measurements of each session, and at most one usage note a day. Nothing in them identifies you. What is public is a summary per model, only for groups of 3 sessions or more.
- **Reports, only if you press Send:** you see the whole text first. The app takes out IPs, PC names, e-mails and keys. They aren't published: I read them, with help from Claude, and they are deleted after 90 days.
- ***Prepare this device*** (Testing only for now): when it finishes you can share the result, if you want: model, what was measured, the proposed settings and whether you applied them. No IP, PC name or games. If you already send stats, it tells you once and you can say no.
- **You decide:** the app works the same if you send nothing, and the server's code is published.

### How to send it

- **Report:** *Settings → Your sessions → Send a report*, or the speech bubble on the main screen. No account, you read the whole text before sending and you get a code.
- **Questions, or telling me how it runs:** [Discussions](https://github.com/elestopa/moonlight-android/discussions/categories/works-on-my-device).
- **Anonymous stats:** *Settings → Your sessions → Send anonymous stats to improve Lunimbo*. They come unticked. Sessions of 10 minutes or more help the most.

<details>
<summary>The full list of what is sent</summary>

Stats (unticked by default): model, chip, versions, update channel, settings and measurements of each session (latency, fps, frames lost, pauses: how many, the longest and where they come from; network delay, length, whether it ran over Wi-Fi, cable or mobile data, and whether you were away from home; about "One frame per refresh", how many frames collide without it, how much delay it adds and, if you try it, whether you keep it or turn it off; about *Balanced*, how many wait one more refresh and how many are skipped), plus at most one note a day that Lunimbo was used (version and device type) to count active installs. Never your PC, games or anything linking two reports; your IP is neither read nor stored. Turn them off in *Settings → Your sessions*. The [summary is public](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) and the receiver is in [`stats-server/`](stats-server/README.md).

Reports (only if you press *Send*): model, settings, measurements of your latest sessions (for the last one, also when its pauses happened), a code for that report and, if something is wrong, the app's errors. Lunimbo takes out IPs, the names and addresses of your PCs, e-mails and keys. They are not public: I read them, with help from Claude, only to improve Lunimbo, and they are deleted after 90 days.

</details>

## Credits

The foundation belongs to others. Lunimbo's code comes, in this order, from:

- [Moonlight for Android](https://github.com/moonlight-stream/moonlight-android) (originally *Limelight*), by Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy and [its contributors](https://github.com/moonlight-stream/moonlight-android/graphs/contributors): protocol, decoding, controllers and pairing.
- [Artemis](https://github.com/ClassicOldSong/moonlight-android) (`noir` branch), by [ClassicOldSong](https://github.com/ClassicOldSong) (Yukino Song), with [Janyger](https://github.com/Janyger), [tobitege](https://github.com/tobitege) and others: virtual display, OTP, keyboard and trackpad, profiles and Apollo integration.
- [Artemide](https://github.com/derflacco/moonlight-android), by [DerFlacco](https://github.com/derflacco) (IlFlacco): MediaTek and AV1 tuning, LFR, CPU affinity and ADPF. Lunimbo is a direct fork of this repository.

On the PC it works with Apollo (ClassicOldSong), Vibepollo (Nonary) and Sunshine (LizardByte). License [GNU GPL v3](LICENSE.txt), inherited from Moonlight; copyright notices are kept and Lunimbo's changes are released the same way. The credits are also in the app, under *Settings → About → Credits and license*.

## If you feel like supporting

Lunimbo is free and will stay that way, open source, with no ads and nothing paid. Telling me how it runs already helps a lot. If you also want to buy me a coffee, there's [PayPal](https://paypal.me/elestopa). That money comes to me, not to the original projects, it helps me spend time on it and buy test devices, and it gets you no features or priority and is never linked to the stats. If donations ever cover the Google developer account, I'll publish it on the Play Store.

Support the people who built the foundation too: a star, a good bug report or some code. In their repositories the only one I've seen asking for donations is Sunshine, through [GitHub Sponsors](https://github.com/sponsors/LizardByte) and [Patreon](https://www.patreon.com/LizardByte).

Thanks for using it.
