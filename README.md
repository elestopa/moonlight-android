# Diana: Moonlight for MediaTek phones, Android TV, Fire TV and Internet play

[Español](README.es.md) · **English**

Diana is my build of Moonlight for Android. I use it with **Apollo** on the PC and tune it with real tests on:

- **Phone:** Poco X6 Pro (MediaTek Dimensity 8300, 120 Hz screen)
- **TV:** TCL "Smart TV Pro" G10 (Realtek RTD2875P, Android 14)
- **Stick:** Fire TV Stick 4K Max, 2021 (MediaTek MT8696, Fire OS 7)

It installs as **Diana** (package `com.limelight.noirdebug`), so it can live next to Moonlight or Artemis. The app is available in English and Spanish.

Lineage: [Moonlight](https://github.com/moonlight-stream/moonlight-android) → [Artemis](https://github.com/ClassicOldSong/moonlight-android) → DerFlacco → **Diana**.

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

`diana-tv.apk` contains both 32-bit and 64-bit code. It installs on any TV, including those with a 32-bit system (like the Fire TV 4K Max), and uses 64-bit when the device allows it.

### On a phone
Download `diana-movil.apk` (arm64 only) from **Releases** or the direct link:
https://github.com/elestopa/moonlight-android/releases/latest/download/diana-movil.apk

### Updating
- When it opens (at most every 6 hours), Diana checks for a new version and offers the right APK for your device. It never installs by itself.
- Every version is signed with the same key and installs over the previous one, keeping settings and pairing.
- **If you come from an old Diana signed with another key**, Android will say "app not installed". Uninstall it first and pair with the PC again.

---

## Configured for your device out of the box

**You don't need to change anything to get started.** On install, Diana detects the device (model, processor, decoder, and whether it's a TV or a phone) and applies the settings that worked best in real tests. If it doesn't recognize the device, it uses **safe defaults** (1080p60, automatic codec, 20 Mbps) that work almost everywhere.

You stay in control: anything you change by hand is always kept, and Diana won't touch it again. Further down you'll find which settings are worth trying for lower latency or better performance.

| Device | Resolution | Codec | Bitrate | Other |
|---|---|---|---|---|
| MediaTek Dimensity phone (e.g. Poco X6 Pro) | Native minus the camera cutout (2592x1220 on the Poco) | AV1 if the chip decodes it, otherwise HEVC | Automatic by resolution (~47 Mbps at 2592x1220@120) | Up to 120 fps if screen and decoder allow it, Ultra Low Latency on, MediaTek Codec2 keys and ADPF |
| Fire TV 4K Max, 4K, 4K Plus | 1080p60 | HEVC | 20 Mbps | Never AV1 unless you force it |
| Fire TV Stick Lite, 3rd gen, 4K 2018 | 1080p60 | HEVC | 15 Mbps | |
| TV or box with a Realtek or MediaTek chip (TCL, Philips, Sony, Hisense…) | 1080p60 | HEVC | 20 Mbps | |
| Other TVs and boxes (not recognized) | 1080p60 | Automatic | 20 Mbps | Safe defaults |
| Other phones and tablets | 1080p60 (720p on smaller screens) | Automatic | Automatic | |

On every device: **Balanced** frame pacing and, over the Internet, an automatic cap that starts at **20 Mbps** and adjusts per PC.
*Ultra Low Latency* is only on by default on Dimensity phones, where the gain was measured. It hasn't been tested on TVs and does nothing on Android 10 or older; if your device can't use it, the option is greyed out.
The bitrate is recalculated whenever you change resolution or fps. Once you move it by hand, it's left alone.

What I measured playing Avatar: Frontiers of Pandora at 1080p60 (decode time per frame, lower is better):

| | HEVC | H.264 | AV1 |
|---|---|---|---|
| Fire TV 4K Max | 6.0 ms | 6.0 ms | 23.7 ms |
| TCL G10 | 7.8–8.0 ms | 14.3 ms | 8.7 ms |
| Poco X6 Pro (2592x1220@120, with ULL) | 5.3 ms | | 6–7 ms (117–118 fps) |

### Settings you can tweak

All optional. Change one at a time and watch the stats (*Show performance stats while streaming*) to see if it helps.

| You want… | Try | Trade-off |
|---|---|---|
| Lower latency | *Video frame pacing* → Prefer lowest latency | A bit more stutter |
| Lower latency on Snapdragon or Exynos phones | *Decoder Ultra Low Latency* | Turn it off if you see artifacts |
| Smoother picture | Raise fps (120 on fast screens) | More work for the PC and network |
| Less stutter on Wi-Fi | Lower the bitrate by 20–30 % | Slightly less sharp |
| Faster decoding | Switch codec: HEVC is usually fastest on TVs, AV1 on Dimensity | If decoding goes over ~10 ms at 60 fps, that codec doesn't suit the device |
| MediaTek TV running at half fps | *MediaTek TV decoder game mode* | One extra frame of delay |
| Different settings at home and away | Create two profiles and assign them in *Automatic profile…* (long-press the PC) | None |

---

## PC setup (Apollo)

- **Use Apollo's virtual display.** The PC renders exactly each device's resolution and fps instead of scaling the monitor, and frame pacing improves.
- **Don't change the virtual display resolution while a game is open.** It gave me a blue screen with Avatar. Diana now warns you if you're about to resume a game with a different resolution or fps and lets you keep the previous one. To use the new one, quit the game and start it again.
- **Press "Quit" before switching devices.** Otherwise the next device may inherit the previous virtual display, with another resolution.
- **Cap the game's fps to the stream's** in GPU-heavy games: it leaves headroom for the encoder and avoids stutter.
- Leave Apollo's `max_bitrate` at 0. It's a global limit that also applies at home; Diana already sets the Internet cap.

### Optional: playing away from home
Diana works at home without any of this. Only if you want to play from outside:
- **Easiest: Tailscale or ZeroTier** on the PC and the phone. No ports to open, and it works even if your ISP uses CGNAT (shared public IP), where opening ports doesn't help.
- **Without a VPN:** forward TCP 47984, 47989 and 48010, and UDP 47998–48000 on your router. Or enable UPnP in Apollo if your router supports it.
- **If your IP changes**, a DDNS name (DuckDNS, No-IP…) lets Diana find the PC anyway. Add the PC using that name. If the name has both IPv4 and IPv6 it works, with slightly smaller packets.
- Away from home the bitrate is capped automatically: it starts at 20 Mbps (10 on mobile data, where it never goes above 20), goes up slowly after clean sessions and down after "slow connection" warnings. If you prefer a fixed value, set *Video bitrate away from home*.

### Optional: waking the PC from outside (Wake-on-LAN over the Internet)
Diana always sends the magic packet to every address it knows for the PC, including the Internet one, on UDP ports 9 and 47009. At home it just works. To make it work from outside, your router has to let it through:

1. In the BIOS and in Windows (Device Manager → network adapter → *Power Management* and *Advanced*), enable *Wake on LAN* / *Wake on Magic Packet*. Wired works best.
2. On the router, forward a **UDP** port (e.g. 9) to the PC's IP. Many routers forget a sleeping PC's address after a while; if that happens, reserve its IP in DHCP and, if the router allows it, pin its MAC (static ARP) or forward to your network's broadcast address (e.g. 192.168.1.255).
3. In Diana, under *Settings → Misc*, set *Wake over the Internet: address* to your DDNS name or public IP, and *UDP port* to the one you forwarded if it isn't 9 or 47009.
4. With the PC off, long-press it in Diana → *Send Wake-On-LAN request*.

If your router or ISP doesn't allow it (CGNAT, for example), use the router's own remote wake feature or an always-on device at home (Raspberry Pi, Home Assistant).

---

## Tips

- **Wire the TV** whenever you can. On Wi-Fi, use 5 GHz and keep the router close.
- **Turn off Miracast / screen mirroring / Wi-Fi Direct on the TV** if you don't use it. On the TCL it dropped Wi-Fi every 1.2 s: turning it off took me from 51 to 59 fps. Diana warns you at stream start if it detects it.
- **Enable the TV's game mode** (or ALLM). Diana requests it on Android 11+, but some TVs need it allowed in their picture settings.
- **Don't force AV1 on a Fire TV**: it decodes four times slower there than HEVC.
- **Turn on the performance stats** to see real fps and decode time. If decoding goes over ~10 ms at 60 fps, lower the bitrate or switch codec.
- **On phones**, disable battery saver and use the system game mode if there is one. With Wi-Fi 6 at 120 fps, the Poco does better near the router.
- **If a MediaTek TV (TCL, Philips, Sony, Hisense) runs at half fps**, try *MediaTek TV decoder game mode*. It's off by default because it adds a frame of delay.
- **If the picture freezes but audio keeps going**, wait a second: Diana restarts a stuck decoder by itself (it happened with HEVC on the TCL).

### Backing up your settings
*Settings → Misc → Export settings* saves a file with every setting, profile, on-screen control and key map. *Import settings* loads it on another device or after reinstalling. Paired PCs aren't included: pairing again takes a few seconds. On TVs without a file picker (like Fire TV), the file goes to the app's folder and the path is shown on screen.

---

## What's different from Moonlight and DerFlacco

### MediaTek / Dimensity phones
- Ultra Low Latency on by default on Dimensity phones. On the Poco with AV1, decode time dropped from 11.9 to 7.0 ms and stutter from 27 % to 2 %.
- Balanced frame pacing by default, and the pacing option is finally respected (it used to be overwritten). Balanced gave 117 fps with 1–2 % stutter versus 106–110 fps with 7–13 % in lowest-latency mode. "Tight Vsync" now actually works.
- ADPF fixed: it reports the real decode time of each frame. Sustained performance mode on Android 7+ (on 12+ only without ADPF).
- MediaTek Codec2 keys fixed, and the log (`VendorParams`) shows which ones each decoder really accepts.
- The fps counter in the stats overlay is correct with LFR.

### Android TV, Google TV and Fire TV
- Device detection (`DeviceClass`): TV or box, Fire TV model (AFTMM, AFTKA, AFTKM, AFTKRT…), chip and low-end (2 GB RAM or less). That picks the defaults in the table above.
- Default bitrate on Fire TV capped at 35 Mbps, Amazon's HEVC maximum (15 Mbps on low-end models). You can raise it by hand.
- Decoder watchdog: if it stops producing frames for 1.5 s with a full input queue, it restarts and requests a full frame.
- Realtek: `vdec-lowlatency`, a MediaTek/Amazon key, is no longer sent.
- Miracast warning at stream start, with a shortcut to settings and "Don't show again".
- ALLM / HDMI game mode requested on Android 11+, logging whether the TV supports it.

### Internet play
- STUN fixed: Moonlight only looked up the public IP with a VPN active, so it couldn't find the PC from outside.
- *Video bitrate away from home* option, for Internet, VPN and mobile data. On automatic it starts at 20 Mbps (10 on mobile data) and learns from each Internet session with each PC.
- Automatic profile per PC: one for home and one for away, applied when connecting.
- Wake-on-LAN with optional address and port to wake the PC over the Internet.
- Better local/remote detection: with Tailscale or ZeroTier at home, the LAN PC no longer counts as remote.
- 1184-byte packets over IPv6 or a VPN that allows it, about 15 % fewer packets per frame.

### Build
- GitHub Actions builds the APK on every change and publishes main-branch builds to *Releases* (keeping the last 3).

---

## Credits
- Moonlight: Cameron Gutman and contributors.
- Artemis: ClassicOldSong.
- DerFlacco: RFI and MediaTek keys, LFR and CPU affinity.

GPLv3, same as Moonlight.
