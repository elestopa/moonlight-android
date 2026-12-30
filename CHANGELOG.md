# Changelog

[Español](CHANGELOG.es.md) · **English** · [Back to the README](README.md)

Each version is published in [Releases](https://github.com/elestopa/moonlight-android/releases) as `Lunimbo N` (the tag is still `diana-N`, from when it was called Diana). On a TV, Downloader code **8141310** always gets the latest one.

## Next version

### Easier for newcomers (not tried on any device)
- **If your PC isn't in the list,** there are now two buttons right there: *My PC isn't here*, which looks for the reason, and *Prepare the PC, step by step*, a guide inside the app that also works on a TV.
- **The PIN, big and with the place to type it.** If it fails, the message stays on screen and has *Try again*. It used to last a few seconds.
- **Second device with Apollo:** Apollo only gives every permission to the first one you pair; the rest can't open games or use the gamepad until you change it. Lunimbo notices and tells you what to turn on. It is in [Apollo's permission guide](https://github.com/ClassicOldSong/Apollo/wiki/Permission-System).
- **After pairing, it explains the game list:** what *Desktop* and *Steam Big Picture* are and how to add yours. Shown once.
- **A phone without a gamepad?** Before the first game it offers to put buttons on the screen. It asks once, and never whoever has already played.
- **Settings with just the essentials:** a new install shows about 15 options instead of more than 140. At the top, *See all settings* shows the rest, and you can go back whenever you like. It changes no setting. If you already used Lunimbo you still see everything, with *See only the essentials* in case you prefer it.
- **Clearer texts** when pairing, turning on the PC, adding it by its address and while connecting.
- **Whose it is:** thinking of people who don't know the subject is elestopa's idea; made for Lunimbo. The on-screen buttons already came from Moonlight, and pairing and permissions from Moonlight, Artemis and Apollo.

### Prepare this device, shorter and clearer
- **The whole test is for Android 13 or later.** With an older one, like the Fire TV 4K Max's, it measures the device and the network but doesn't compare the game. The app tells you before you start.
- **What it does:** it measures your device, your network and a bit of your game, and tells you what works best there. You choose between *Best latency*, *Latency and smoothness* and *Best smoothness*. It changes nothing without asking, and you can go back to the settings from before.
- **How to use it:** *Settings → Recommend settings → Prepare this device*. Press *Start*, choose a game and play. When you leave you see the result.
- **Shorter:** about 2 minutes of play instead of 3. It ends as soon as it is clear; 3 is the most.
- **Have to leave early? Nothing is lost:** what it measured is kept and added to your next game.
- **It tells you before measuring:** when the game starts it says that it is measuring and that meanwhile it may run a bit worse. That is only during the test: afterwards you play as usual.
- **If something goes wrong, it says so soon:** it warns you if it sees micro-stutter with your settings, and offers something better when you leave. It also says when it can't measure, and what it needs.
- **What the game needs:** to be open, not paused, at as many fps as the screen has Hz.
- **On a TV:** in *Measure this device* you can see which button is selected, with a white border. This fixes 588, where the letters were black on black. With an Android older than 13 the test can be repeated, and the game shows as "not on this Android" instead of "to do".
- **The stops of connecting no longer count:** if the picture stops in the first 5 seconds, with the desktop still or while the game gets there, the message when you leave no longer takes it for a problem of your network. The report still notes them. The report button is no longer cut off.
- **Tried with 588 on elestopa's Fire TV 4K Max:** the device and network tests in a row, and almost 6 minutes of Avatar at 119-120 fps, about 34 ms and no crashes. The two points above come from there; fixed with automated tests, not seen on the TV yet.
- **If the game doesn't get the focus when you connect,** it says so after 30 seconds, a minute before, and explains what to do. That time doesn't count for the result. Seen by elestopa on a Poco X6 Pro with 581.
- **First real test, on elestopa's Poco X6 Pro with 581:** it ended in under 2 minutes and confirmed what was already in use. Its calculation, 39 ms without *One frame per refresh* and 42 with it, matches what was measured on that screen on 27 December.
- **The result is easier to understand:** if there is nothing to change, it just says so. Instead of "micro-stutter 100% of the time", how many frames of every 100 are out of step.
- **Sharing the result is up to you,** and you see first what is sent. The test is just as complete if you say no.
- **What it is based on:** a game of about 5 minutes recorded on elestopa's Realtek TCL, at 1440p60. With 2 minutes in a row it was right 7 times out of 10. Stopping as soon as it is clear, it was right in the 30 starts tried, in about 2 minutes each (2:40 the longest); adding up games of 40 seconds, also, in a minute and a half. It is a calculation with a single TV: a sign, not a guarantee.
- **Tried in one real game only:** it still has to be seen on more devices. If you use it, tell us how it went.
- **Whose it is:** the test, making it shorter, adding several up and warning first are elestopa's ideas; made for Lunimbo.

## Lunimbo 576 (Testing, 30 December 2026)

Everything that has come out in Testing since 537. Not in Stable yet.

### Prepare this device
- **One single test, in one go, with one button:** it tests the device and the network, opens your list of games and, in a game of about 3 minutes, compares the ways to show the frames. It only stops if there is something to decide. It tells you when it has enough, and the result comes when you leave, with *Apply*. It needs a game open: playing is best, or else on a scene, not paused. The desktop doesn't send enough frames, and it tells you so. If you can't right then, it finishes with your next game.
- **You only choose between *Best latency*, *Latency and smoothness* and *Best smoothness*,** each with an explanation, the ms and the micro-stutter of each on your device. The one with the least delay that looks smooth nearly all the time is already selected. If two are the same, only what makes a difference is listed. The names of the settings are in *See details*.
- **The rule is the same for everyone and the result is each device's own:** it comes from measuring, not from a list of models. What you change by hand is respected.
- **One game is enough to compare:** you play with your settings, and Lunimbo works out with those same frames what the others would have given. It never changes anything without your permission.
- **Measuring has a cost, so it stops when it has enough:** on the Honor Pad X9a at 120 fps in *Balanced*, an earlier build that measured in every game dropped 6.1% of the frames, against 5.1% without measuring (3 runs of 4 minutes each). Now it measures for about 3 minutes during the preparation, and in 3 games at most if it doesn't manage.
- **In your other games it only compares if your settings already follow the refreshes of the screen** (*One frame per refresh*, or *Balanced* when it syncs): there it asks Android for nothing more. If another option suits you better, it tells you.
- **Where it is:** *Settings → Recommend settings* and *First steps → More help*.
- **You can go back to the settings from before,** it doesn't propose a change for small differences, and it doesn't decide with a game that had cuts, losses or a hung decoder: it asks for another.
- **At the end it asks whether you want to share the result,** and you can see first what is sent: model, versions, what was measured on the device, the network and the game, what it proposed and whether you applied it. No IP, PC name or games. The test is just as complete if you say no. If you already send stats, it tells you once that they now include this, and you can refuse.
- **Limits:** the comparison needs Android 13 or later and as many fps as the screen has Hz (60 on a 60 Hz one, 120 on a 120 Hz one). Otherwise it runs the other two tests and the usual messages stay. It doesn't detect decoders that hang.
- **Where it comes from:** about 8 minutes of games recorded on elestopa's Realtek TCL at 1440p60. Calculated, not measured on the screen: *Lowest latency* gives 40 ms with micro-stutter 38% of the time; *Intermediate*, 42 ms and 25%; *Lowest latency* with *One frame per refresh*, 45 ms and none; *Automatic*, 50, and *Always*, 56, also without it.
- **Not tried on any device,** and the limits it uses come from that single TV.
- **Whose it is:** elestopa's idea; made for Lunimbo.

### Advice about frame generation
- **If the game doesn't reach 90 or 120 fps and on your device those fps have less delay than 60,** the message when you leave says that 2x frame generation can help, with both figures and its catch: half the frames aren't real and it adds latency inside the game, which Lunimbo doesn't measure.
- **It only shows with at least 3 of your streams at each rate,** at the same resolution. Lunimbo can't know whether the game already uses it.
- **Where it comes from:** elestopa's Fire TV 4K Max, about 34 ms at 120 fps and 60 at 60. Checked with automatic tests; not seen on any device.
- **Whose it is:** elestopa's idea; made for Lunimbo.

### Frozen picture on boxes with an Amlogic chip
- **If the decoder of an Amlogic box hangs twice in a minute, Lunimbo restarts it without the low latency options.** Until now it restarted it the same way and it hung again. It stays like that until you close the app; the delay may be somewhat higher.
- **It now also notices a decoder that takes the video in and gives almost nothing back.** Before, it only noticed when it stopped taking video.
- **If it still hangs, it offers to try H.264 when you leave.** Nothing changes without your permission. This message can show up on any device whose decoder hangs several times; before, those cuts were blamed on the network.
- **Who sees no change:** devices that work well. Restarting without low latency is only for Amlogic, and never on Fire TV, where those options prevent hangs.
- **Where it comes from:** a report from someone with a Technicolor box on Android TV 9. 55 fps arrived and 4 were seen, with 4 hangs in 48 seconds.
- **The cause isn't proven, and we don't know whether this fixes it:** we have no such box. The rules that decide are checked with automated tests, the decoder isn't. If you have one, send a report: it now says how many times it hung and whether it went on without low latency.
- **Whose it is:** made for Lunimbo. Moonlight already knew that those options hang some Amlogic devices, from a Xiaomi TV.

### Larger on-screen stats
- **New setting *Size of the stats*: Normal, Large or Very large,** to read them from the couch. It is with the other stats settings and works for the single line and for the full list.
- **If large text doesn't fit, it stays as large as it can.** By default nothing changes.
- **Checked with automated tests;** not seen on any device.
- **Whose it is:** the idea of improving accessibility is elestopa's; made for Lunimbo.

### Gamepad vibration strength
- **New setting from 10 to 100%,** for people it bothers or whose hands get tired. By default, 100%: what the game asks for. Until now it could only be on or off.
- **It also works for triggers that vibrate.** Very low, some gamepads may not vibrate.
- **The maths is checked with automated tests;** not tried with any gamepad.
- **Whose it is:** made for Lunimbo.

### "It doesn't connect": help step by step
- **It asks the PC and tells you what it found:** this device has no network, it is on another network, the PC doesn't answer, or it seems on but without Apollo. Below, what to try and in which order.
- **Where it is:** in the *Help* button of connection errors, in the menu of a PC that is off, and in *First steps → More help*. Moonlight's web page is still one button away.
- **Limit:** it only checks whether the PC answers. It doesn't check the video and sound ports.
- **How it decides is checked with automated tests;** not tried on any device.
- **Whose it is:** made for Lunimbo.

### Frozen picture on TCL MediaTek TVs when the volume shows up
- **On some TCL TVs with a MediaTek chip and Android 14 (C6K, C7K, QM6K…), the picture froze when the volume or a menu came up.** An invisible 1-pixel layer avoids it, with no new setting.
- **It costs about one frame of delay on those TVs,** as measured by Pavel Bragin. It is only used with the firmware that has the bug: older than V655 (T653T01) or V339 (T653T02). Other TVs stay the same, TCL Realtek included.
- **Not tried on any device:** we have none of those TVs.
- **Whose it is:** werwolfby found the cause ([Moonlight #1602](https://github.com/moonlight-stream/moonlight-android/issues/1602)); the fix is by Alexander Puzynia ([Moonlight, PR 1638](https://github.com/moonlight-stream/moonlight-android/pull/1638)); the firmware versions and the measurement, by Pavel Bragin ([Moonlight TCL](https://github.com/pabragin/moonlight-tcl)).

### Crashes with some keyboards, and two other bugs
- **The app could close when starting with some keyboards, seen on HONOR and Lenovo devices with Android 13 or later.** They send codes that aren't in the table; now those keys count as unknown.
- **When adding a PC by its IP, the message saying it is on another network could be wrong.**
- **The app no longer closes when opened on TVs without Android's `uimode` service.**
- **Keyboards and networks are checked with automated tests; `uimode` isn't.** Nothing tried on devices.
- **Whose it is:** keyboards, cause and fix proposed in [Moonlight #1635](https://github.com/moonlight-stream/moonlight-android/issues/1635); the network message, fixed by Cameron Gutman ([fe32803c](https://github.com/moonlight-stream/moonlight-android/commit/fe32803c)); `uimode`, reported in [Moonlight #1625](https://github.com/moonlight-stream/moonlight-android/issues/1625).

### 120 fps on 120 Hz TVs and monitors
- **If the device is plugged into a 120 Hz TV or monitor and you play at 60 fps, Lunimbo offers once to measure whether it keeps up with 120.** For TV boxes, sticks, Shield and Android TVs. It looks at the modes that output declares, not at the model: some devices give 120 Hz at 1080p and only 60 at 4K.
- **If you play at 4K60 and the output has no more than 60 Hz there, it isn't offered:** it won't ask you to trade sharpness for smoothness.
- **What you gain:** a smoother picture and less delay, if the PC runs the game at 120 fps. Nothing changes without your permission.
- ***Measure this device* sets the output to 120 Hz while it measures,** even if that means going down to 1080p, and then leaves it as it was. The screen may go black for a few seconds. Before, it stayed at whatever resolution it had and could say that it didn't reach 120.
- **When you play above 60 fps on a TV or monitor, the 120 Hz mode is asked for directly.** On Android 12 or later, some devices could stay at 60 unless *Match content frame rate* was on *Always*.
- ***Recommend settings* also shows the 120 fps option on those devices,** not only on Fire TV.
- **Not offered on Realtek TVs:** on a TCL G10, 1080p at 120 raised the delay to 246 ms.
- **Not tried on any device with a 120 Hz output:** we have none. If you do, send a report.
- **Whose it is:** including monitors was elestopa's idea; made for Lunimbo.

### 4K at 60 fps on TVs and boxes that can
- **If you play at home below 4K, it goes well and your screen is 4K, Lunimbo offers once to measure whether the device keeps up with 4K at 60.** If it does, there is a button to use it. Nothing changes without your permission.
- **What you gain and lose:** a sharper picture, for more work on the PC and more data over the network. It only measures the device: it doesn't know whether your PC reaches 60 fps at 4K.
- **Not offered on Fire TV:** on one, 4K at 60 took about 71 ms; on another, 1080p at 120 took 34.
- **How it decides is checked with automatic tests;** not tried on any device.
- **Whose it is:** putting 4K at 60 first was elestopa's idea; made for Lunimbo.

### It offers to measure when the numbers say it may help
- **If decoding is slow in 3 sessions with the same settings, it offers *Measure this device* once,** in case another codec is faster. It shows when it takes at least 1.25 times what a frame lasts (about 21 ms at 60 fps).
- **The offer to measure 1080p at 120 fps on 60 Hz screens is no longer only for Fire TV.** It shows on other TVs and boxes with 45 ms of delay or more, never on Realtek. The button to use it only appears if less delay is measured.
- **Where it comes from:** the anonymous stats. An Amlogic TV box took 24 ms to decode and 97 ms to the screen (3 sessions) and got no message. The limit was chosen with little data.
- **How it decides is checked with automatic tests;** not seen on any device.
- **Whose it is:** made for Lunimbo.

### Test my network, to know if the stutter comes from the Wi-Fi
- **It asks the router and the PC at the same time for 30 seconds.** If the delays match, they are between this device and the router; if only the PC shows them, after it. If the router doesn't answer well, it says it can't tell. A single cut of 2 seconds or more counts too.
- **Where it is:** in the PC's menu (long press) and inside "Is it my Wi-Fi?".
- **It sends very little data:** it can look fine and still fail while you play.
- **How it decides is checked with automatic tests;** not tried on any device or network.
- **Whose it is:** made for Lunimbo.

### Turn on and enter
- **When you choose a PC that is off, *Turn on and enter* wakes it, waits up to two and a half minutes and enters by itself.** If a game was open, it goes back to it. The PC has to be paired already.
- **It depends on your PC (Wake-on-LAN) and, away from home, on your router too.**
- **Not tried on any device.**
- **Whose it is:** made for Lunimbo, from requests by Moonlight and Apollo users.

### Close the game and suspend the PC
- **New in the menu during a stream, and it asks first.** Lunimbo can't suspend it on its own: it uses a command that you add in Apollo, called *Suspend*, *Sleep* or similar. If you don't have one, it explains how to add it ([guide](https://github.com/elestopa/moonlight-android/blob/moonlight-noir/docs/SUSPENDER-PC.md)). It doesn't work with Sunshine.
- **Not tried on any PC.**
- **Whose it is:** made for Lunimbo, from requests by Moonlight and Apollo users.

### Go back to what worked
- **If a stream goes badly after changing video settings, it shows what changed and offers to bring back those of the last one that went well.** It always asks. It doesn't show if the problem is the PC, or on another kind of network.
- **They are kept only on your device,** and are not in the stats.
- **Checked with automatic tests;** not seen on any device.
- **Whose it is:** made for Lunimbo.

### The message after a stream helps more with the Wi-Fi
- **If the picture stopped now and then, it says so even if there was another problem.** Before, if the network came in bunches, it only offered *Balanced*, which doesn't remove pauses. And if the PC sent few fps, it didn't mention them.
- **New button, "Is it my Wi-Fi?":** how to check (over a cable or next to the router) and what to change, from the easiest to the router's settings. It shows if you play at home and without a cable. In other messages it is under *More…*.
- **The advice about pauses no longer waits a week.** It was tied to the request for a report. Now it can show once a day at most, and doesn't come back until 10 streams later. The report is asked for once a week at most.
- **Where it comes from:** other people's streams on a moto e15 and a Samsung SM-X610, with many pauses. Their Wi-Fi is the likely cause, but that isn't proven.
- **Checked with automatic tests;** not seen on any device. The router part has only been tried on a TP-Link AX3000.
- **Whose it is:** elestopa's idea; made for Lunimbo.

### More clues in the report, and the fast Wi-Fi asked for on its own
- **The report says whether battery saver was on and how hot the device got** in the last stream (heat, on Android 10 or later). Both make a phone slow down or lower its Hz. It is not in the anonymous stats.
- **The two Wi-Fi requests,** high performance and low latency, are now made separately. Before, if the phone refused the first one, as some Galaxy S10 do, the second was never made.
- **The line in the report is checked with automatic tests;** the Wi-Fi part has not been tried on any device.
- **Whose it is:** made for Lunimbo.

### On phones, *Automatic* sound is stereo over USB and Bluetooth
- **On phones and tablets, *Automatic* only uses 5.1 if the sound comes out through HDMI.** Over USB or Bluetooth it is nearly always headphones, and some adapters say they take more channels. With 5.1 Android may refuse its fast output, and then the sound comes later.
- **Nothing changes on TVs and TV boxes:** soundbars and receivers, over USB or optical too, still get 5.1 if they take it.
- **If you have a 5.1 system over USB on the phone,** choose 5.1 in *Settings → Surround sound configuration*. Whatever you chose by hand doesn't change.
- **It is a precaution:** we haven't seen any phone where it happened. Checked with automatic tests, not tried on devices.
- **Whose it is:** made for Lunimbo.

### The report tells how the sound was played
- **It says where the sound came out, how many channels, whether Android gave its fast output, the buffer, how many times it ran out of sound and how many packets were thrown away.** For the first time this can be known on phones: until now there was no data at all.
- **It is only in the report,** which you read first and send yourself if you want to. It is not in the anonymous stats.
- **Checked with automatic tests;** not seen on any device. The sound itself doesn't change.
- **Whose it is:** made for Lunimbo.

### *Balanced* no longer loses frames on 90, 120, 144 or 165 Hz screens
- **When the screen's Hz are not a multiple of the fps, *Balanced* showed far fewer frames.** 60 fps on a screen at 90 Hz came out as 45; 90 fps at 120 Hz, as 60. The rest were dropped. The rule came from Moonlight, and there it rounded the wait between frames up to too many refreshes.
- **Now they all fit.** They take one or two refreshes in turns, so the pace is not as even as 60 fps at 120 Hz, but none is lost. The wait in the queue goes down too: from about 40 ms to about 16 with 60 fps at 90 Hz.
- **Who sees no change:** 60 or 120 fps at 120 Hz, 90 at 90 and 60 at 60 were fine and keep the same rule. *Lowest latency* doesn't change either.
- **Calculated with automatic tests, not seen on any device.** It came from reviewing the code, not from a complaint.
- **Whose it is:** made for Lunimbo.

## Lunimbo 537 (December 28, 2026)

### Less delay with the TV's own speakers
- **With the TV's own speakers, *Automatic* sound is now stereo.** Some TVs say they take many channels even when the sound comes out of their speakers, and Lunimbo sent them 5.1. That was our mistake.
- **Measured on elestopa's TCL** (Realtek, Avatar at 1440p60, 5 minutes in stereo against the session in 5.1): the queued sound went from 99 to 59 ms. With 5.1, Android did not allow its fast sound output.
- **What you notice:** elestopa felt far less delay while playing. The picture hardly changed (from 42.5 to 40.9 ms since it arrives), so we think what you notice is hearing each action sooner. Gamepad delay has not been measured.
- **The automatic change worked on that TCL** with test build 517: it chose stereo by itself. Not tried: soundbars, receivers and other TVs.
- **If you have a soundbar or receiver that takes 5.1,** *Automatic* still uses it. If your TV shows it to Android as its own speakers, you will get stereo: choose 5.1 in *Settings → Surround sound configuration*. Whatever you chose by hand doesn't change.
- **The report now says which sound *Automatic* uses.** It used to say stereo even when it was 5.1.
- **Whose it is:** made for Lunimbo, from elestopa's test.

### Less delay on Realtek TVs with *Balanced*
- ***Automatic* waits less on those TVs.** When a frame comes late, the ones after it wait one refresh more (about 17 ms at 60 Hz), so that the next late one is not seen. That wait used to stay for most of the session, as with *Always*. Now it is given up after two seconds, if it is no longer needed.
- **What you gain and what you lose:** gamepad and mouse respond sooner, for an occasional micro-stutter. If you prefer the smoothest picture, choose *Always* in *Settings → Advanced settings*; for the least delay, *Intermediate*.
- **Who it affects:** only devices with a Realtek decoder, Android 13 or later and *Balanced* frame pacing.
- **Where it comes from:** elestopa noticed delay on a TCL with two games, and *Intermediate* improved it. On *Automatic*, 92% of the frames of a session waited that extra refresh; on *Intermediate*, 23%.
- **Calculated, not measured on the screen:** replaying on a computer the real times of 2 minutes of Avatar on that TV, the delay since a frame arrives would be 57 ms with *Always*, 51 with *Automatic* and 44 with *Intermediate*. About 8, 19 and 113 frames a minute would be repeated or skipped.
- **Tried only on that TCL G10,** at 1440p60 over cable. With test build 517 and everything on *Automatic*, one session of 1:34: smoother and with fewer micro-stutters than *Intermediate*, and a bit more delay (about 4-8 ms, calculated). 48% of the frames waited one more refresh and 17 a minute were skipped. With 530, 6 minutes in the menu of the same game: 44% and 14 a minute, with no frames lost; nobody was watching how it looked.
- **What it does not fix:** the micro-stutters that remain come from frames the TV takes longer to decode. Removing them altogether needs more delay. Nor does it remove delay that comes from the PC, the game or the TV itself.
- **The options of *Sync frames to the screen* now say what you gain and what you lose with each one,** and which devices they act on.
- **Not tried:** long sessions, HDR, other Realtek TVs, and this version on Fire TV. On a Poco X6 Pro, a 4-minute session with 517 went well.
- **Whose it is:** made for Lunimbo; it brings no code from another project.

### The report counts the frames that wait and the ones skipped
- **If you play on *Balanced* and Lunimbo syncs the frames to the screen,** the report says how many waited one more refresh and how many were skipped. That tells, on other TVs, whether the wait is what causes the delay.
- **It is in the report,** which you read first and send if you want to, and, if you have their box ticked, in the anonymous stats (see below).
- **It is Lunimbo's own count,** from the refreshes Android announces, not what the TV really showed. Seen in the report of elestopa's TCL.

### Smoother *Prefer lowest latency* (experimental)
- **"One frame per refresh" is now there for everybody, off by default.** When two frames arrive for the same screen refresh, Android shows one and throws the other away. With the option, the second one waits for the next refresh. It is in *Settings → Advanced settings* and shows up if you use *Prefer lowest latency* on Android 13 or later.
- **What you gain and what you lose:** a smoother picture, for about 3-4 ms more delay. If you want the lowest delay, leave it off.
- **It is also offered in *Recommend settings*,** on devices where it can act. It never turns itself on: it's up to you.
- **Lunimbo counts whether you would need it.** With the option off, it looks now and then at how many frames of your session land on the same refresh; the figure is in the report. Above 3%, it offers the option when you leave and in the summary of your last session. It is worked out by Lunimbo: it has not been compared, in the same session, with the frames Android really throws away.
- **The suggestions shown after a session no longer close with a tap outside the message.** One closed after 2 seconds, before elestopa could read it.
- **Only measured on a Poco X6 Pro,** over Wi‑Fi, at 120 fps on its 120 Hz screen. On the desktop, the frames Android throws away went from 7% to 0.1-0.2% (44-second sessions), and in a game, from 7.7% to 0.3% (one 40-second session with the option and one without). The delay went from about 30.5 ms to 33.6-35.4 ms, not counting the network or decoding.
- **Not tested:** long sessions, any other device and switching it on from *Recommend settings* (seen in the list on a Poco X6 Pro, not pressed). If it gives you stutter or delay, turn it off and send a report.
- **When it does nothing:** with any other frame pacing, or if you play at more fps than your screen has Hz, like 120 fps on a 60 Hz TV.
- **If you turned it on in an old test build,** you will find it off: it does not come back by itself with the update.
- **Whose work it is:** it was made for Lunimbo; it brings no code from other projects. elestopa tried it and decided to offer it to everybody.

### Five new things in the anonymous stats
- **They are only sent if you have their box ticked,** and it comes unticked. If you already had it ticked, they are added to what you were sending; untick it in *Settings → Your sessions*. They still carry no ID.
- **About "One frame per refresh":** how many frames land on the same refresh without the option, how much delay it adds and, if you try it, whether you keep it or turn it off. They are there to decide, model by model, whether it should ever be on by default. Sessions with the option, which were not sent before, are kept apart from the rest.
- **About *Balanced*, when Lunimbo syncs the frames to the screen:** how many wait one more refresh and how many are skipped. They tell whether other TVs have the delay elestopa noticed on a TCL.
- **They are Lunimbo's own counts,** not what the screen really showed. Those about *Balanced* arrived fine from a session on elestopa's TCL with test build 530; those about "One frame per refresh" have only been checked with automatic tests.
- **Whose work it is:** made for Lunimbo. Claude's idea, approved by elestopa.

### False message on some TVs
- **Lunimbo no longer says "This device didn't show everything" without knowing it.** On elestopa's TCL (Realtek), Android only tells which frames it showed while something is drawn over the video. Without the on-screen stats it stopped telling, and the message blamed the TV: it said 41 of 54 fps when nobody knew.
- **Now, if Android stays silent for more than 10% of the session,** the shown fps are left as unknown, also in the report and in the anonymous stats. If Android does tell, the message still appears when it should.
- **The session summary no longer says "About 58 fps were shown" when nobody knows either:** it gives the ones that arrived and says the device does not tell how many it showed.
- **That delay measured now and then no longer counts to judge the device either.** On those TVs, without the on-screen stats, it came from a few frames, nearly always from menus. Lunimbo now uses the decoding time there, which is measured on all of them, and doesn't compare frame pacing options with that figure.
- **What it does not fix:** in the report and in the anonymous stats, the delay to the screen of those TVs still comes only from the moments when Android tells.
- **Checked** with automatic tests that repeat what was seen on that TCL. Not tested on any device yet.
- **Whose work it is:** made for Lunimbo, from the test sessions on elestopa's TCL.

### "Can't keep up" when it can
- **If one session piles up delay but others went well with the same settings, Lunimbo no longer says that your device can't keep up with them.** It says that it fell behind that time and that it may be a one-off. If that happens more often than it goes well, the message stays as before.
- **Where it comes from:** on elestopa's TCL, which plays 1440p60 well, the picture got stuck at about 420 ms when a test went from 25 to 60 fps, and the message said that it couldn't keep up with 1440p at 60.
- **The delay itself** is covered in the next section.
- **Checked** only with automatic tests. Not tested on any device.
- **Whose work it is:** made for Lunimbo.

### Delay after the fps go up on Realtek TVs
- **On TVs with a Realtek decoder, the picture should no longer get stuck with about 440 ms of delay when it goes from a few fps to 60,** for example after a video or a loading screen.
- **What happened:** from what was measured, the TV sets how fast it takes the picture out by the time stamp of each frame. That was the moment it arrived, which is uneven, and at times the TV stayed at 25, 48 or 50 fps. The time stamps now go at a fixed pace, the fps you ask for.
- **Measured on elestopa's TCL** (HEVC, 1440p60, with an animation): stuck in 0 of 10 jumps from 25 to 60 fps, against 8 of 10 with test build 499. At a steady 60 fps the delay is the same (63 and 62 ms); at 25, 43 against 40 ms, in a single session per version.
- **In a game** it has only been used for short whiles, on that same TV and without repeating the test of the fps jumps.
- **Not tested:** HDR, long sessions, other fps and other Realtek TVs. If you notice delay or stutter, send a report.
- **Nothing changes** on other devices, or with the smoothest frame pacing and *Balanced with fps limit*.
- **Whose work it is:** made for Lunimbo; it brings no code from other projects. The measurements are from elestopa's TCL.

### *Balanced* when the TV misses frames
- **With *Prefer lowest latency*, Lunimbo no longer says that it went well if the TV skips a few frames per second.** It tells you and offers *Balanced*. Nothing changes by itself: it's up to you.
- **Only on TVs with a Realtek chip,** where *Balanced* is the recommended frame pacing. On a Fire TV, for example, it added too much delay.
- **Where it comes from:** on elestopa's TCL, at 1440p60 and with nothing lost on the network, *Prefer lowest latency* showed 56 of 60 fps and looked sluggish. With *Balanced* the delay goes from 39 to 58 ms.
- **What it can't do:** that TCL only tells the frames it showed while the on-screen stats are on. Without them nobody knows, and it offers nothing.
- **Checked** only with automatic tests. Not seen on any device.
- **Whose work it is:** made for Lunimbo, from what elestopa noticed.

### Shorter new version notice
- **The buttons are no longer cut at the bottom.** When the text is long and the three buttons don't fit in one row, Android stacks them and cuts the last ones. Now the text, which scrolls, gives way and the buttons are whole. This covers every similar message. elestopa saw it on a Poco X6 Pro.
- **What's new in the notice is a summary,** with the main points of each topic and what has not been tested. On phones and tablets, *See everything that's new* opens the full list.
- **You will see it from the update after this one:** the notice is drawn by the version you already have installed.
- **Not tested on any device.** Checked with automatic tests that simulate a phone, also with large text and on its side, and a TV.

### Tidier code inside
- **The video measurements, the on-screen stats texts and the settings for each chip move out of the decoder** into Lunimbo's own classes. You should not notice anything: it makes fixes less risky and makes it easier to bring in what's new from Moonlight and Artemis.
- **Measured on a TCL (Realtek)** against 475, in 8 alternating runs with an animation: 0 dropped frames in both and the same delay (48-54 ms). Not tested yet with a game or on other devices.

## Lunimbo 475 (December 26, 2026)

### Update notices on TVs
- **Lunimbo now tells you even if you never close it.** TVs keep it open in the background, and the notice nearly always depended on a fresh start. It now looks for a new version when you come back to the PC list or the game list, at most every half hour and never during a game. Reported by elestopa on a TCL.
- **The *Update to…* button is now on TVs too,** in the PC list, and it stays there if you choose *Later*. Until now only phones and tablets had it.
- **If the TV has just turned on and has no network yet,** it tries again a few seconds later. Before, that could take six hours.
- ***Software Update* and *What's new* are now in plain sight in *Settings → Misc*,** without opening *Advanced*.
- **Playing on a TV and no notice of this version?** Look for it one last time in *Settings → Misc → Advanced → Software Update*, or force stop Lunimbo in the TV's settings (or restart the TV) and open it again. Versions up to 454 only check at startup and every 6 hours.

### What's new, inside the app
- **After an update you get a short summary of what changed,** only once and never during a game. To see it again: *Settings → Misc → What's new*. Idea by elestopa.

### On-screen stats
- **It now says that showing them adds some latency,** in their setting and when you turn them on during a session. Use them to measure and turn them off to play. Reports and data don't need them on screen. Measured only with the full ones on a Fire TV (about 17 ms); how much it is on other devices or in Lite mode isn't known. Idea by elestopa.

### The TV's Game mode
- **If the TV doesn't say it can turn off its picture processing, Lunimbo tells you how to do it by hand:** Game mode or, if it won't let you, turning off motion smoothing, AI enhancements, noise reduction and dynamic contrast. It appears only once, after a session. An app can ask for it, but the TV decides. Not tested on any TV, and how much you gain hasn't been measured.

## Lunimbo 454 (December 26, 2026)

### Settings put in order
- ***Video Settings* goes from 28 options to 9:** the ones people really use, *Video codec* included. The rest is in *Picture on the screen*, *PC and virtual display* (it was *Host Settings*) and *Advanced Settings*, with the experiments last. Nobody loses their settings.
- **If an option can't do anything on your device, it isn't shown.** For example, *Even motion at 120 fps* only appears on 60 Hz screens, and *Sync frames to the screen* only with *Balanced*.
- **Shorter texts:** what each one does, who it helps and whether to touch it.
- **Three are gone:** *Tight Vsync*, which did nothing; *Snappy Input*, which only affected mouse clicks made with the gamepad, and *LFR*, which didn't lower the delay. If you used *LFR* you now get *Prefer lowest latency*, the pacing it already set.
- **Fixes:** the Switch Joy-Con checkbox was ignored, and *Remember mouse mode* was greyed out for no reason.

### Less data away from home
- **On mobile data, the resolution follows your screen's PPI:** on a small screen you can't make out every pixel, so it asks the PC only for the ones you can use, going by its size and pixels per inch. A 6.7-inch phone at 2592x1220 and 120 fps goes to 1872x880, and the most it can use drops from about 5.3 to 3.8 GB per hour.
- **The fps don't change,** everything stays the same on Wi‑Fi and TVs are left alone. When you connect it tells you the resolution and the data per hour. If you had set a bitrate for metered networks, it is kept.
- **If the game was already open,** it keeps the resolution it was opened with until you quit it, also when going from mobile data to Wi‑Fi. That now includes opening it from a shortcut.
- **To turn it off:** *Settings → Resolution by PPI (mobile data)*.

### Huge frames, TCL TVs and network
- **A frame that is too big no longer ends the session.** It could happen at 4K with a very high bitrate. Now there is a short break and it goes on. Idea from Moonlight TCL (Pavel Bragin) and Moonlight V+ (qiin2333).
- **TCL Realtek TVs on the G15 platform that haven't been updated** (some C6K, P8K, P8L and A400M): above 1080p, game mode is no longer requested, because it corrupts the picture with that firmware. The rest stay the same. Bug found by Moonlight TCL.
- **The report says where micro-stutters come from:** whether they were already there on the PC or were delayed on the way. It only measures. Idea from Nova (papi), based on Nonary's work.
- **Two fixes from Moonlight:** recovering lost packets no longer puts zeros in the picture if the PC sends them smaller than requested (Kainan Zhu), and measuring the network delay no longer waits for commands being sent (Cameron Gutman).

### Stats that say where pauses come from
- **If you turned on the anonymous stats, they now also send** how many pauses came with lost frames, how many were already there on the PC, how long the longest one was, the network delay to the PC, and whether you are on the Stable or the Testing channel. Until now they only said how many pauses there were, not whether they were due to the Wi‑Fi, the PC or Lunimbo.
- **They are still optional and anonymous:** never your PC, your games or what time you play. Turn them off in *Settings → Your sessions*.
- **The report** also says how many pauses were already there on the PC and, for the longest ones, how much of it was due to the PC.
- **A still picture no longer counts as a pause.** With a menu or a desktop that doesn't move, the PC sends few frames, and some went just over the limit. That is why you'll see fewer pauses than in earlier versions.
- **The message when you leave says whether the pauses came from the PC or happened on the way** when it is clear, and no longer suggests a cable to people already using one.

### What has been tested and what hasn't
- **Tested:** the settings in their new order, on a Poco X6 Pro and a TCL G10 TV. The resolution that follows the PPI, on the same phone over 5G: with good coverage it was smooth, at 119 fps and with no data lost.
- **It looks blurrier than on Wi‑Fi,** above all when moving: on mobile data it uses much less. If you have data to spare, set a higher bitrate for metered networks yourself and it is kept.
- **Played with this version on the TCL G10,** at 1440p and 60 fps with *Balanced*: 59.8 fps and 58 ms, with no lost frames. The report now tells pauses from the PC apart from those on the way.
- **Not explained yet:** another session on that TV, right after updating, had several cuts of 0.1 to 0.6 seconds. They didn't come back in the next two, which were short, and the cause isn't known. If it happens to you, send a report.
- **Not tested on a device:** the resolution that follows the PPI on a tablet, huge frames, TCL G15 TVs, the two Moonlight fixes on their own, and the new messages about pauses. The GB per hour are a calculation.

## Lunimbo 434 (December 26, 2026)

### A guide to get started
- **When you install Lunimbo for the first time, a short 4-step guide shows up:** get the PC ready, play without changing anything, keep going for a bit even if it runs badly so it can tell you what fails when you leave and, if it runs badly, measure the device. If you are only updating, you won't see it.
- **To see it whenever you want:** the book button on the main screen, which replaces the "?". *More help* opens the PC guide the "?" used to open, the settings picked for your device, the measurement and the shortcuts. It is now on Fire TV too.

### Is 120 fps worth it for you? The app now tells you
- **Asking for 120 fps can lower the latency even if your TV is 60 Hz.** It doesn't look smoother, but each picture arrives fresher. On a Fire TV 4K Max it went from about 60 ms to about 34.
- **On other devices it gets worse.** On a TCL with a Realtek chip it went up to about 246 ms at 120 fps; at 60 fps (1440p) it stays at about 51.
- **See which one is yours:** *Settings → Recommend settings → Measure this device*. It tries 60 and 120 fps without using the PC and tells you whether it's worth it and why.

### A delay figure that doesn't mislead
- **On many phones and tablets, Android doesn't say when each picture is seen,** only when it was handed over. Lunimbo used to show that as "arrival to screen", so it looked lower than it is. It now says "delay without the screen". Your delay doesn't change, only the figure.
- **Those measurements aren't mixed** with the ones that do count the screen when it suggests another frame pacing or 120 fps.

### Steadier 120 fps on 60 Hz screens (experimental)
- **New option *Even motion at 120 fps*,** off by default, next to *Frame pacing*. With *Lowest latency*, 120 fps and a 60 Hz screen, the picture sometimes moves 1 or 3 frames instead of 2, which shows as micro-stutters. This option spaces them out better, for about 2 to 4 ms more delay on average.
- **If you leave it off, nothing changes.**

### Why a session went badly
- **When you leave, Lunimbo tells you what failed:** the network, the PC, this device or the screen, and what you can do. With half a minute of moving picture it looks at everything; with less, only at the network and this device. If a setting fixes it, one press changes it.
- **Whenever you want:** the speech-bubble button on the main screen shows how the last session went, and you can send the report from there. It is also in *Settings → Your sessions*.
- **Without blaming the wrong thing:** if the numbers aren't enough, it says it isn't clear. And a few cuts in a long session no longer count as a network failure.
- **No nagging:** a clear fault of the network, the device or the screen is told even if you already saw another notice that day, but each one once a day at most. The rest keep the limit of one notice a day.
- **If the PC sends few fps** and it looks fine to you, press *It's fine like this* and it won't tell you again at that frame rate. It only suggests going down to 60 if the game never went above that. And if it was slower while you opened the game or changed its settings, but the closing stretch went well, it doesn't blame the PC.
- **If the network loses frames in several sessions,** it offers a lower bitrate. It doesn't if you already tried one that low and it lost just as many.

### If the decoder hangs
- **Now it tells you.** Lunimbo used to restart it over and over with a frozen picture and no message. Now it also tries a deeper restart and, if the picture doesn't come back, explains what you can do, without ending the session.

### What has been tested and what hasn't
- **Tested by playing:** on a Poco X6 Pro and a TCL with a Realtek chip; on the Honor Pad X9a, with Lunimbo 120. On a Fire TV 4K Max, only earlier builds with part of these changes.
- **Not seen on a real device:** the guide showing up by itself on a fresh install, a decoder that really hangs, a real network failure in the notice when you leave, and "Reconnecting…" on a TV. They pass the automated tests, and reconnecting has been seen working on a phone. If something fails there, send a report.
- **"Even motion at 120 fps"** has only been measured on a Fire TV 4K Max.
- **One option stays out:** "One frame per refresh", which shipped in the test channel (412), caused stutter and a lot of delay on a Poco X6 Pro. It is hidden and does nothing until its fix is tested.
- **Whose work it is:** everything new in this version is Lunimbo's own; it brings no fixes from other projects. The base is still Moonlight, Artemis and Artemide.

## Lunimbo 353 (December 25, 2026)

### Notices when you leave a session
- **If the network is uneven** and you play with *Lowest latency*, Lunimbo suggests *Balanced*, which spaces the frames out better. You decide, and it changes with one press.
- **If your TV does worse at 120 fps than at 60,** it tells you the measured delay and offers to go back to 60. It also warns you when you choose more fps in Settings than the TV's Hz.
- **If the device can't keep up with the chosen fps,** it no longer blames the network, not in the first try or during the session either: it says so and offers to go back to 60 fps (at 1440p on Realtek TVs). And it doesn't suggest a cable if you are already on one.
- **Measure this device** no longer calls a frame rate good if each picture takes too long to decode, even if none is lost.
- **If you play at 4K on a phone with a lower resolution,** it suggests the one that is enough for your screen, with less delay.
- **Fire TV:** *Measure this device* also tries 1080p at 120 fps if you play at 4K, and Lunimbo offers it once if your sessions have a fair amount of delay.
- **If the session stuttered,** it offers to send a report so it can be fixed. You see everything before sending it, it is never sent on its own, and you can tell it not to ask again.
- **No nagging:** one notice a day at most, besides the result of the first try.

### Stats and reports
- **Real Hz:** measured during the session, not only when leaving. The on-screen stats no longer say 120 fps if the screen runs at 60 Hz.
- **Reports:** they hold the time and length of the longest pauses in the last session, and how much the network varied.
- **Session length:** after a drop, the time with the error on screen no longer counts as played.
- **Privacy of the report:** the address, user and password used to wake the PC over the Internet are now removed too.
- **Anonymous stats:** if you have them on, they now also count how many pauses each session had, to know which models it happens on. Only the number, not the time.

### Network and connection
- **Frozen picture after a network hiccup:** on some devices, a few packets out of order could freeze the picture for 1 or 2 seconds. The video now recovers sooner. The fix comes from Moonlight.
- **Sessions cut off:** a network packet that did not come from your PC can no longer end the session.
- **Leaving early:** fixed possible crashes when leaving while it is still connecting or when switching to a floating window.

### Settings
- **Importing the keyboard layout or the special keys** on a TV with no file picker could close the app. It now tells you which folder to put the file in.
- **Exporting and importing settings:** the session history and what was measured on one device are no longer copied to another. If the file is damaged, nothing changes.
- **Mobile data:** the bitrate for metered networks can no longer raise the one you set for a game.
- **Updater:** if GitHub can't be reached properly, it no longer says you are up to date.
- **USB controller with the app's own driver:** letting go of the quit combination no longer opens the shortcuts menu or the stats.

## Lunimbo 300 (December 25, 2026)

### Recommend settings
- **It measures your device and tells you what suits it best:** go to *Settings → Recommend settings → Measure this device*. It plays a test video, without using the PC, and suggests a resolution, frame rate and codec. It takes between half a minute and 2 minutes.
- **It checks whether the screen really reaches that frame rate.** If it stays at fewer Hz than it claims, it tells you, and it tries 90 fps before suggesting 60.
- **Nothing changes without your permission,** and it keeps a bitrate you set by hand.
- It brings the ready-made configurations (less delay, smoother, weak Wi-Fi…), the recommended settings and the codec test together in one place.

### Video
- **Lowest latency:** it no longer discards a frame that arrives a bit late when there is no newer one. In some cases this can reduce stutter; on a good network you won't notice a difference.

### Settings
- **Tidier:** suggestions, statistics and reports are together in a new section, *Your sessions*. *Continue playing* and the web address for waking the PC over the Internet have moved too. The options that came from Moonlight and Artemis stay where they were.
- **Export and import on TVs with no file picker,** such as TCL models with Google TV: it used to show an error and save nothing. The copy is now saved in Lunimbo's folder and imported from there. If you uninstall the app, that copy is deleted.
- **LFR (Experimental):** it now says that it sets frame pacing to lowest latency even if you chose another one.

### Stats and reports
- **Shown fps:** the figure no longer makes false jumps. It is now called *Shown according to Android*, because it is what the system says and the screen may be running at less.
- **Reports:** they say how many frames arrived, how many were sent to the screen and which was the worst moment. That shows whether stutter comes from the device or from before it, meaning the PC or the network.

## Lunimbo 263 and earlier (December 23, 2026)

### Stats: asked once
- After the first try, Lunimbo asks a single time whether you want to send anonymous stats. It’s optional and it works the same whatever you answer. They are what helps most to make it run better on your device.

### Video: low latency settings per chip
- **Amlogic TV boxes with Android 14** (Xiaomi TV Stick 4K and TV Box S, onn 4K, Homatics and others): with HEVC the picture could stutter at a few frames per second even though the stats said 60. The low latency options that cause it are no longer used there. Fire TV doesn't change.
- **Snapdragon with Ultra Low Latency:** one setting was sent the wrong way round, which made the decoder wait and could leave some chips with no picture. Two others are gone too: one let the decoder drop frames silently, and the other could crash video on some models.
- **MediaTek Fire TV with AV1:** some queue settings that could cause wrong colors are no longer sent. HEVC and H.264 don't change.

### Settings
- **Importing settings:** the app closed right after importing a file, although the settings were saved correctly. It no longer does.
- **Codec test:** it now turns to landscape by itself and fills the screen.

### Diana is now called Lunimbo
- Same project and same app, new name: "Diana" was already the name of Artemis's debug builds, which was confusing.
- Android installs it as a separate app (package `com.limelight.lunimbo`). When you open it, it brings over your paired PCs and settings and offers to uninstall Diana.
- If you tried Lunimbo 219, where the bitrate and other settings went back to automatic, this version recovers the ones from Diana when you open it and keeps what you changed afterwards.
- You need to allow installing unknown apps again and pin your game shortcuts again, because they belonged to the old app.
- Downloader code 8141310 stays the same.

### Crashes and bugs fixed
- **Gamepad LED:** on Android 12 or later, with gamepads that have a color LED (such as PlayStation ones), Diana could crash if the game changed the color just as the gamepad disconnected or the session ended.
- **Leaving while it connects:** if you went back before seeing the picture, the connection could stay alive in the background and leave the next session waiting. It is now cancelled.
- **Mouse with the gamepad:** the B button (right click) can be held down. With *Snappy Input* on it stayed pressed, and clicks stopped working if a gamepad disconnected.
- **Trackpad:** after a double tap, the first two-finger gesture moved the cursor instead of scrolling.
- **Two gamepads as the same player:** sticks and triggers were mixed wrongly if both were moved at once.
- **Picture-in-picture:** Diana could crash with very wide video, such as 32:9.
- Fixed other rare crashes when a gamepad disconnects or when leaving a screen, and small memory leaks in long sessions.

### Updating without downloading twice
- Once the download ended, pressing *Update* again before Android answered downloaded it all a second time. Lunimbo now remembers it is under way and shows "Installing…", and says that the app may close by itself while it updates.
- If the install is cancelled or fails, it says so and offers *Try again*. The reason goes in the report.
- Some phones (seen on HyperOS) refused the first install without asking. Lunimbo now repeats it by itself with the confirmation screen, and neither that nor *Try again* downloads the update again when there is room to spare.

### True 4K on the NVIDIA Shield and other TV boxes
- When streaming at 4K, Diana could output 4096x2160 (cinema 4K) over HDMI instead of 3840x2160 if the TV supports it. It happened on the NVIDIA Shield and other boxes, and on some of them the stream failed to start. It now stays at 3840x2160.

### One-minute codec test
- *Settings → Test the codecs on this device*, below *Video codec*: plays a test video in HEVC, AV1 and H.264, measures decoding time, frames shown and frames lost, and says if your codec is already fine, or which one works better and why. It doesn't need the PC and only changes the setting if you want. The result also goes in the report.

### Better on other phones, tablets and TVs (MediaTek and more)
- **Screen refresh rate (Android 11 or later):** Diana asked for the right refresh rate and then replaced it with a weaker request, which Android only honours if the change can't be noticed. Now only the right one is made: on phones and tablets a 60 fps stream uses 120 Hz if the screen has it (less latency, a bit more battery), and a TV at 50 Hz can move to 60 if its settings allow matching the frame rate.
- **Less latency or more battery?** Your choice. By default Diana goes for the lowest latency: with 60 fps video it asks for 120 Hz, although you won't see more frames. To save battery, set *Video frame pacing* to *Balanced* and turn on *Allow refresh rate reduction*: the screen stays at 60 Hz. That checkbox only applies to *Balanced*; *Balanced with FPS limit* and *Prefer smoothest video* always lower the refresh rate. The setting now explains this.
- **MediaTek devices with PowerVR GE8xxx graphics** (Helio P22, P35, G25, G35 and similar): with HEVC the decoder could hang after packet loss. It now recovers with a full frame. Fire TVs are unchanged.
- If a MediaTek, Qualcomm or NVIDIA decoder rejects every low-latency setting, Diana tries without them or shows the error instead of retrying forever.

### The suggestion to drop to 60 fps no longer shows on 60 Hz TVs that keep up
- With 120 fps on a 60 Hz TV, such as a Fire TV 4K Max, Diana suggested dropping to 60 even though every frame was shown, which raised latency. Now it only does so when the device drops part of what arrives from the PC.

### First try: it tells you how it runs
- The first time you play with this version, it suggests playing for about 20 seconds as the stream starts. When you leave, it says whether it runs well or where the problem is (network, PC, screen or device) and what to try. It shows only once; *Settings → Forget saved measurements* brings it back.

### Notice when the PC sends few fps
- If the PC sends far fewer fps than you asked for (for example, 58 of 120), Lunimbo tells you when the session ends, even a short one (from about 12 seconds of moving picture), and lists what to check on the PC: fps limit, V-Sync, a maxed-out graphics card or the screen's refresh rate. Still pictures and network losses don't count.
- The report adds the fps of the worst seconds and the pauses of 100 ms or more between frames, which the average hides.
- Performance overlay: the bandwidth no longer reads 0 now and then on recent Android versions.

### See which version you have
- *Settings → Other → Version* shows the Diana number, the same one as in Releases (for example, "Diana 207 · 20.2.6 (57)"). It used to say the same in every version. The report has it too.

### Your help matters a lot, and it's always optional
- Anonymous stats (*Settings → Other*, off by default) and reports (speech-bubble button) are very important to make Diana run better on more devices, even if it already runs well for you.
- They never hold your IP, PC name or games, and you see the whole report before it is sent.

### More useful reports
- The report includes the network round trip to the PC, plus the received and shown fps of the last session, even if it was shorter than a minute. That tells apart network latency from device latency.
- It no longer says "local network" when you play over the Internet or mobile data and leave with *Disconnect*. The anonymous stats are fixed too.
- Sessions saved by older versions no longer say the decoder settings were off: they say they are unknown.

### Ready for the new name, Lunimbo
- Diana will be renamed **Lunimbo** in a later version. This one already knows how to install it from *Update* and hand over your paired PCs and settings. Nothing else changes for now.

### Fewer options for playing away from home
- *Wake over the Internet: address* and *UDP port* are gone: when you wake the PC, the signal already goes to the address you added it with (DDNS or public IP) and to the usual ports. If you had set them, they keep working.
- *Wake over the Internet: relay URL* is still in *Settings → Other*, at the end of the list.
- The home/away *Automatic profile* is gone. Normal profiles stay the same, and you switch them yourself.
- The menu of a PC that is off no longer shows the NVIDIA GameStream end-of-service link.

### Send a report in two presses
- New speech-bubble button on the main screen (also in *Settings → Other → Send a report*): pick how it runs (well, stutter, latency, disconnects…), read the whole text and press *Send*. No account, no QR and no typing.
- Reports no longer go to dpaste.com, where anyone with the link could read them and they expired after 7 days. They go to Diana's own server and they are not public: the developer reads them, with help from Claude (an AI), only to improve Diana, and they are deleted after 90 days. You get a short code in case you want to explain more on GitHub.
- The report holds the measurements of your last 10 sessions and, if you turned it on, the performance log, which is no longer saved as a loose file on the device.
- More privacy: bug reports now also drop the names and addresses (DDNS included) of your PCs, which could show up in the app's warnings.
- After a session of 10 minutes or more, Diana asks at most every two weeks if you want to send one. It never sends anything by itself, and you can turn the question off there.

### One APK for everything
- Each version ships a single APK, `diana.apk`, for phones, tablets, Android TV, Google TV and Fire TV (32 and 64 bits). No more choosing between the TV and the phone build, and everyone runs the same app.
- It installs over the one you have, without uninstalling or losing settings. Downloader code 8141310 and in-app updates keep working: `diana-tv.apk` and `diana-movil.apk` stay in every release as identical copies, so older versions keep updating themselves.

### Voluntary donations
- A PayPal link in the README and in *Settings → About → Credits and license* for anyone who wants to support the project. It's optional: Diana stays free and GPL v3, with no ads or paid features.

### One bitrate at home and away
- *Video bitrate away from home* is gone: the PC is the same whether you added it by local IP or DDNS, so your normal bitrate is used in both cases.
- *Video bitrate on metered networks* is back: on mobile data or a hotspot it uses a quarter of the normal bitrate (or the value you set).

### Wake your PC from outside home
- New *Wake over the Internet: relay URL* setting: Diana asks a device that is always on at home (Home Assistant, router, Raspberry Pi) to wake the PC. It works even when the router drops the wake-up packet, and with Tailscale without opening ports. *Wake PC* tells you whether the device at home answered.

### Keep playing from the home screen
- Your last 5 games appear on the TV home screen so you can start them with one click: in the Google TV / Android TV "Continue watching" row, and as Diana recommendations on Fire TV. Can be turned off in Settings → Other.

### Sending reports from a TV
- *Settings → Misc → Send a report*: *Upload and show QR* uploads the report and the TV shows a QR and a short link (dpaste.com/…) to open it on a phone. No account or password, and it is deleted after 7 days.
- *QR without internet*: the report text goes inside the QR (in several parts if long) and nothing leaves the TV.
- The *Bug report* is no longer the same as the device report: it adds the last crash, how the app closed lately and the latest warnings and errors, without IPs, e-mails or IDs.
- The last session's duration shows minutes and seconds (a session under a minute used to show as "0 min").

### Optimized configurations
- First item under *Video*: ready-made profiles for your device (*Recommended*, *Less delay* or *Smoother*, *Sharper 4K* if your TV and device can, and *Weak Wi-Fi or away from home*). Each one shows what it changes, and nothing is applied until you confirm.
- On the TCL, the recommended one becomes 1440p HEVC at 30 Mbps: steady 60 fps and about 56 ms. On Fire TV it reminds you to put the TV in Game mode.

### Per-game settings
- Long-press a game and pick *Settings for this game*: resolution, fps, bitrate, codec and frame pacing for that game on that PC only. Anything you leave alone comes from the normal settings (your device's optimized ones). A short message on launch says what is applied.
- *Protect the open game* (on): if you resume a game that is still open on the PC after changing resolution or fps, Diana resumes with the old ones and tells you, without asking. That way Apollo doesn't resize its virtual display with the game open (blue screen with NVIDIA).

### Smoother on TVs
- On the TCL, from 3 or 4 micro-stutters every 10 seconds to about 3 to 5 a minute: video is received at high priority and Diana re-measures the TV's refresh rate when connecting.

### If the network drops
- During a game, Diana tries to reconnect on its own for a minute ("Reconnecting…"). Back cancels it.
- The home screen channel shortcut no longer stays on an empty screen if the PC is slow to answer.

### Gamepad and shortcuts
- **L1 + Select + Start**: shortcuts menu. **R1 + Select + Start**: stats. The game doesn't get those buttons. They can be turned off in the gamepad settings.
- *Help: shortcuts and settings*, at the top of Settings, with every combination and what each important setting does.
- Fixes from Moonlight and Artemis: controller rumble, Xbox Elite 2 and Series X|S over Bluetooth, the "+" key, and middle click with 3 fingers on the trackpad.

### More
- *Disconnect when idle*: after 30 minutes without input (adjustable), it warns for 60 seconds and closes the connection.
- *Automatic* sound: 5.1 if the TV or soundbar supports it, stereo otherwise. Stereo users move once to automatic; if sound lags on your Fire TV, set it back to stereo.
- Lighter on-screen stats, on a single line by default.
- On TVs, the selected item has a violet outline in menus and dialogs.

### Update channel
- New *Update channel* setting: **Stable** (as before) or **Testing**, which gets new versions first so you can try them on one device without them reaching everyone.
- The new version notice shows what's new, and says when it's a test build.

### New version notice on phones
- Once a day, Diana checks for a new version and shows a silent notification, even if you don't open it. Tapping it opens the notice with what's new and the **Update** button. One small request a day, only with a network and not on low battery.
- If you choose *Later*, the PC list keeps an **Update to Diana N** button until you update or skip that version.
- It can be turned off in *Settings → Others → Notify new versions*. Nothing changes on TVs: the notice still shows when you open Diana.

### Diana learns from your sessions
- After each session Diana keeps the latency, frames shown and frames lost on the device. If another *Frame pacing* option was clearly faster with the same settings (on a Fire TV 4K Max: about 105 ms with Balanced, about 60 with *Prefer lowest latency*), it tells you when you're back on the list and switches if you agree. Nothing is sent.
- *Prefer lowest latency* is now recommended on almost every device (Dimensity: 19 to 8 ms; Fire TV 4K Max: about 105 to about 60 ms). *Balanced* stays only on Realtek TVs like the TCL.
- New box, unticked: *Send anonymous stats to improve Diana*. Only model, chip, versions, settings and measurements; never your IP, PC or games. Details in the README, *Privacy and stats*.
- With that same box, at most one note a day that Diana was used (version and device type, no IDs), to know how many installs are in use. And a *This is a test device* box so the developer's devices don't count in the summary.

### Fixes
- Audio no longer hangs when leaving a session, which made reconnecting impossible without force-stopping the app.
- The Miracast notice only appears when screen mirroring is really running. *Open* goes straight to *Force stop*. On TCL there's an experimental shortcut in Settings to turn it back on.

### Bitrate away from home
- Automatic no longer has a limit of its own: on a good connection it reaches your normal bitrate in one or two sessions.
- If the connection can't keep up, the next session drops to what actually got through instead of guessing.
- It learns separately for each PC and network, so a bad night at a hotel doesn't affect another home with fiber.
- Settings show the recommended value after your last session, and a notice tells you when a lower resolution makes sense.

## Version of 13 December 2026

### Update from inside the app
- The new version notice no longer sends you to GitHub: the **Update** button downloads the right APK (TV or phone) with a progress bar and opens Android's installer. Designed to be used with a TV and Fire TV remote.
- No APK is left on the device. Before installing, the file is checked against the published one.
- The first time, it explains how to allow app installs on Fire TV, Android/Google TV and phones. If space is short, it tells you how many MB to free.
- If your Diana was installed from an old build signed with another key, it explains the one-time reinstall, and from then on it updates by itself.
- *Settings → Updates* checks and installs right away.

### Bitrate away from home
- Fixed: the Internet bitrate showed 47 Mbps by default (the home value). It's now **Automatic**.
- One setting, *Video bitrate away from home*, for Internet, VPN and mobile data. It replaces *Bitrate on metered networks*.
- On mobile data, automatic starts at 10 Mbps and never goes above 20.

### Full range test
- Next to *Force full range video* there's a visual test: a pattern played through the same decoder as the stream. If you can tell all the white boxes apart, the setting is turned on; if they blend, it's turned off.

### Realtek and MediaTek TVs
- Realtek TVs (like the TCL Smart TV Pro G10): decoder low latency is no longer forced. With it, HEVC stalled and flickered black after each start. Without it, zero stalls at 1080p and 4K, with and without HDR.
- MediaTek TVs with HDR (not Fire TV): after data loss, a full frame (IDR) is requested instead of RFI. This is a precaution, not yet tested on a MediaTek device.

### Smoother TV playback
- With *Video frame pacing: Balanced*, each frame is scheduled for its own screen refresh instead of being released late, so Android no longer drops frames silently (Android 13+). On the TCL Smart TV Pro G10, repeated frames dropped from 11 % to under 3 % and latency from about 77 to 54 ms.
- New setting *Sync frames to the screen (Balanced)*: Automatic (Realtek TVs only), Always or Never.
- The full stats overlay shows the FPS that actually reach the screen and how long each frame takes to get there.

## diana-56
- **Settings → Misc → Report for GitHub** button: prepares a device or bug report without private data and shows it to you before sending.
- New GitHub Issues forms for device and bug reports.

## diana-54
- README in English and Spanish, and missing app texts translated.

## diana-52
- Warning when you're about to resume a game with a different resolution or fps (changing it with the game open can crash the PC).
- Automatic profile per PC: one for home and one for away, applied when connecting.
- Export and import settings, profiles, on-screen controls and key mappings.
- Adaptive Internet bitrate: starts at 20 Mbps and learns from each session with each PC.
- Wake the PC over the Internet (Wake-on-LAN) with optional address and port.

## diana-49
- `diana-tv.apk` contains 32-bit and 64-bit code: it installs on TVs with a 32-bit system like the Fire TV 4K Max.
- Defaults per device (resolution, codec and bitrate) for Dimensity phones, Fire TV and Realtek or MediaTek TVs.

## diana-45 and diana-47
- Only two APKs per version: `diana-tv.apk` and `diana-movil.apk`. The 3 most recent versions are kept.
- Release build, polished texts and translation.

## diana-41
- Install on TV and Fire TV with Downloader (code 8141310).

## diana-37 (first Diana version)
**MediaTek / Dimensity phones**
- Decoder ultra low latency on by default. On the Poco X6 Pro with AV1, decoding went from 11.9 to 7.0 ms and stutter from 27 % to 2 %.
- *Balanced* frame pacing by default, and the frame pacing setting is finally respected. *Tight Vsync* works again.
- ADPF and sustained performance mode fixed. MediaTek Codec2 keys corrected.

**Android TV, Google TV and Fire TV**
- Device type and Fire TV model detection to pick good values.
- Automatic decoder restart if it freezes.
- HDMI game mode (ALLM) on Android 11+ and decoder game mode for MediaTek TVs.
- Warning at start if Miracast is on in the TV.

**Internet play**
- STUN fixed: Diana finds the PC away from home without a VPN.
- Bitrate cap away from home and better home/away detection (Tailscale and ZeroTier at home now count as local).

**Other**
- Own name, icon and TV banner. Installs next to Moonlight or Artemis.
- New version notice and builds published automatically in Releases.
