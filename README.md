# Diana: Moonlight for MediaTek phones, Android TV, Fire TV and Internet play

[Español](README.es.md) · **English**

Diana is my build of Moonlight for Android, in English and Spanish. I use it with **Apollo** on the PC and tune it with real tests on a **Poco X6 Pro** (Dimensity 8300), a **TCL Smart TV Pro G10** (Realtek, Android 14) and a 2021 **Fire TV Stick 4K Max**.

It installs as **Diana** (package `com.limelight.noirdebug`), so it can live next to Moonlight or Artemis. Lineage: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → DerFlacco → **Diana**.

What's new in each version: [changelog](CHANGELOG.md).

---

## Install

### On a TV, Google TV or Fire TV (with Downloader)
1. Install the **Downloader** app from the TV's store.
2. Allow it to install apps:
   - **Fire TV:** Settings → My Fire TV → Developer options → *Install unknown apps* → turn on Downloader. If you don't see "Developer options", go to My Fire TV → About and click the device name 7 times.
   - **Google TV / Android TV:** Settings → System → About → click "Android TV OS build" 7 times to enable developer mode. Then Settings → Apps → Security & restrictions → *Unknown sources* → turn on Downloader.
3. In Downloader, enter the code **8141310**. It always downloads the latest TV build (`diana-tv.apk`).
   You can also open `aftv.news/8141310` in any browser, or use the direct link:
   https://github.com/elestopa/moonlight-android/releases/latest/download/diana-tv.apk

`diana-tv.apk` works on any TV, including those with a 32-bit system like the Fire TV 4K Max.

### On a phone
Download `diana-movil.apk` (arm64) from **Releases** or the direct link:
https://github.com/elestopa/moonlight-android/releases/latest/download/diana-movil.apk

### Updating
- Diana tells you when a new version is out. It installs over the previous one and keeps settings and pairing.
- **If you come from an old Diana signed with another key**, Android will say "app not installed". Uninstall it first and pair with the PC again. This only happens once.

---

## Set up for your device

**You don't need to change anything to start.** Diana detects the device and applies what worked best in testing. If it doesn't recognize it, it uses safe values (1080p60, automatic codec, 20 Mbps). Anything you change by hand is always kept.

| Device | Resolution | Codec | Bitrate |
|---|---|---|---|
| MediaTek Dimensity phone | Native, up to 120 fps | AV1 if the chip can, otherwise HEVC | Automatic |
| Fire TV 4K Max, 4K, 4K Plus | 1080p60 | HEVC | 20 Mbps |
| Fire TV Lite, 3rd gen, 4K 2018 | 1080p60 | HEVC | 15 Mbps |
| Realtek / MediaTek TV or box (TCL, Philips, Sony, Hisense…) | 1080p60 | HEVC | 20 Mbps |
| Other TVs, phones and tablets | 1080p60 | Automatic | 20 Mbps / automatic |

---

## PC setup (Apollo)

- **Use Apollo's virtual display.** The PC renders exactly each device's resolution and fps, and frame pacing improves.
- **Don't change the resolution while a game is open.** It gave me a blue screen with Avatar. Diana warns you if you're about to resume a game with a different resolution or fps.
- **Press "Quit" before switching devices**, so the next one doesn't inherit the previous virtual display.
- Leave Apollo's `max_bitrate` at 0. Diana already sets the Internet cap.

### Optional: playing away from home
Diana works at home without any of this. Only if you want to play from outside:
- **Easiest: Tailscale or ZeroTier** on the PC and the phone. No ports to open, and it works even if your ISP uses CGNAT (shared public IP), where opening ports doesn't help.
- **Without a VPN:** forward TCP 47984, 47989 and 48010, and UDP 47998–48000 on your router. Or enable UPnP in Apollo if your router supports it.
- **If your IP changes**, a DDNS name (DuckDNS, No-IP…) lets Diana find the PC anyway. Add the PC using that name. If the name has both IPv4 and IPv6 it works, with slightly smaller packets.
- Away from home the bitrate is capped automatically: it starts at up to 30 Mbps and, after a clean session, the next one goes up towards your normal bitrate. If there were dropouts, it goes down to what actually got through. It learns separately for each PC and network. On mobile data it starts at 10 and never goes above 20. If you prefer a fixed value, set *Video bitrate away from home*.

### Optional: waking the PC from outside (Wake-on-LAN over the Internet)
Enable *Wake on LAN* in the BIOS and on the Windows network adapter, forward a UDP port (for example 9) to the PC's IP on the router, and put your DDNS name or public IP in *Settings → Misc → Wake over the Internet*. Then, with the PC off, long-press the PC in Diana → *Send Wake-On-LAN request*. It doesn't work behind CGNAT; use the router's own remote wake or an always-on device at home.

---

## Tips

- **Wired network on the TV** if you can. On Wi-Fi, use 5 GHz and keep the router close.
- **Turn off Miracast / "screen mirroring" on the TV** if you don't use it: on the TCL it cut Wi-Fi and dropped from 59 to 51 fps. Diana warns you if it finds it on.
- **Turn on the TV's game mode.** Diana requests it on Android 11+.
- **Don't force AV1 on a Fire TV**: it decodes four times slower than HEVC there.
- **Turn on "Show stats overlay"** to see fps and decode time. If decoding takes more than about 10 ms at 60 fps, lower the bitrate or change codec.
- **If a MediaTek TV runs at half the fps**, try *MediaTek decoder game mode (TV)*.
- **For different settings at home and away**, create two profiles and assign them in *Automatic profile* (long-press the PC).
- **Backup:** *Settings → Misc → Export settings* saves settings, profiles and controls to move them to another device.

---

## Main features

- Defaults per device: Dimensity phones, Fire TV and Realtek or MediaTek TVs.
- Dimensity phones: decoder ultra low latency and *Balanced* frame pacing, with less stutter at 120 fps.
- TV: game mode (ALLM), Miracast warning and automatic decoder restart if it stalls.
- Internet play: finds the PC away from home, adjusts the bitrate by itself and switches profile when connecting.
- Wake the PC over the Internet, settings backup and new version notice.

All the details are in the [changelog](CHANGELOG.md).

---

## Privacy and stats

- **Measurements on the device (on):** after each session Diana keeps the latency, frames shown and frames lost on the device, with the video settings. If another *Frame pacing* option was clearly faster with the same settings, it tells you and offers to switch. Nothing leaves the device. Turn it off in **Settings → Other → Suggest settings after playing**; **Forget saved measurements** deletes the history.
- **Anonymous stats (off unless you tick it):** the *Send anonymous stats to improve Diana* box is in the recommended settings window and in **Settings → Other**. When ticked, after each session Diana sends a small message with: device maker, model and chip, type (phone, tablet, TV or Fire TV), Android and Diana versions, resolution, fps, codec, bitrate, frame pacing, Wi-Fi/cable/mobile, whether it was away from home, whether the on-screen stats were on, latency, decode time, frames shown, percentage of frames lost and duration in minutes.
- **Never sent:** your IP (the server doesn't store it), the PC name or address, games, accounts or any ID that links two sends. Only the day is kept, not the time.
- It's used to improve the recommended settings for each model. A weekly summary with only averages per model and setting (groups of 3+ sessions) is published on the [`estadisticas`](https://github.com/elestopa/moonlight-android/blob/estadisticas/stats/resumen.md) branch. The receiver's code is in [`stats-server/`](stats-server/README.md). Unticking the box stops sending and drops anything still pending.

---

## Reporting a device or a bug

In the app, open **Settings → Misc → Report for GitHub** and pick *Device report* or *Bug report*. You see the whole text before sending it, and it never includes IP addresses, host names, keys or device identifiers. You can also open a report in [Issues](https://github.com/elestopa/moonlight-android/issues/new/choose).

---

## Credits
- Moonlight: Cameron Gutman and contributors.
- Artemis: ClassicOldSong.
- DerFlacco: RFI and MediaTek keys, LFR and CPU affinity.

Licensed under GPLv3, like Moonlight.
