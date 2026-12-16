<div align="center">

<img src="docs/icon.png" width="112" alt="Joseph">

# Joseph

**A call recorder for unrooted Android. Phone and messenger calls, both sides.**

No root, no computer, no second app. The phone sets itself up.

<img src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
<img src="https://img.shields.io/badge/Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
<img src="https://img.shields.io/badge/Android_12+-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+">
<img src="https://img.shields.io/badge/Gradle-02303A?style=for-the-badge&logo=gradle&logoColor=white" alt="Gradle">
<img src="https://img.shields.io/badge/Material_3-757575?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3">
<img src="https://img.shields.io/badge/GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white" alt="GitHub Actions">
<img src="https://img.shields.io/badge/Apache_2.0-D22128?style=for-the-badge&logo=apache&logoColor=white" alt="Apache 2.0">

[Releases](https://github.com/Khaledhassan12/JOE/releases) · [Manual](docs/SETUP.md) · [Architecture](docs/ARCHITECTURE.md) · [Development](docs/DEVELOPMENT.md) · [Report an issue](https://github.com/Khaledhassan12/JOE/issues)

https://github.com/user-attachments/assets/d5503485-3c3f-4040-95e5-c1597a72ec03

<sub><b>See it in 60 seconds.</b><br>Tap play, and unmute for the voiceover.</sub>

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/memo/home-dark.png"><img src="docs/screenshots/memo/home.png" width="190" alt="Memo: the recordings list"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/deck/home-dark.png"><img src="docs/screenshots/deck/home.png" width="190" alt="Deck: the recordings list"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/multitrack/home-dark.png"><img src="docs/screenshots/multitrack/home.png" width="190" alt="Multitrack: the recordings list"></picture>

<sub>Three looks, <b>Memo</b>, <b>Deck</b> and <b>Multitrack</b> - white, AMOLED black, or the phone's own colours from its wallpaper (Settings → Theme).</sub>

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/memo/calls-dark.png"><img src="docs/screenshots/memo/calls.png" width="190" alt="The calls tab"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/memo/answering-dark.png"><img src="docs/screenshots/memo/answering.png" width="190" alt="The answering machine"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/memo/settings-dark.png"><img src="docs/screenshots/memo/settings.png" width="190" alt="Settings"></picture>

<sub>The calls tab, the answering machine and Settings.</sub>

<sub>The people in these screenshots are made up: the debug build invents them, so no real calls are shown.</sub>

</div>

## Contents

[Why Joseph](#why-joseph) · [Tech stack](#tech-stack) · [Architecture](#architecture) · [Project structure](#project-structure) · [Get started](#get-started) · [Features](#what-you-can-do) · [Privacy](#privacy-and-permissions) · [Build](#build-from-source) · [Author](#author) · [Licence](#licence)

## Why Joseph

- **Both sides of every call.** Phone calls, plus WhatsApp, Telegram, Viber, Google Meet, Instagram, Messenger, imo, Google Voice, Zoom, WeChat, Jitsi Meet and Microsoft Teams calls on Android 14 or newer.
- **No root, no computer, no second app.** The phone pairs with its own Wireless debugging and sets itself up in a few minutes.
- **Your recordings never leave your phone.** No account, no cloud, no analytics. Two reads go out and nothing else: *Check Updates* asks this project's GitHub Releases for a newer version, and the same background look fetches the developer's short messages, so Joseph can tell you something without shipping a release.
- **It tells you when something is wrong.** A silent recording, a recorder that is down or a call that went unrecorded each get a notification.
- **Your rules.** Record every call or be asked first, keep only some people's calls, and let old or very short recordings clear away.
- **Free and open.** Apache-2.0.

## Tech stack

| | Tool | Used for |
| --- | --- | --- |
| <img src="https://cdn.simpleicons.org/kotlin" width="22"> | **Kotlin** | The app and its tests |
| <img src="https://cdn.simpleicons.org/jetpackcompose" width="22"> | **Jetpack Compose + Material 3** | The three themes and every screen |
| <img src="https://cdn.simpleicons.org/android" width="22"> | **Android SDK** (min API 31) | Calls, notifications, MediaStore |
| <img src="https://cdn.simpleicons.org/openjdk" width="22"> | **Java** | The shell-side recorder (audio-only scrcpy server fork) |
| <img src="https://cdn.simpleicons.org/gradle" width="22"> | **Gradle (Kotlin DSL)** | Build, lint and unit tests |
| <img src="https://cdn.simpleicons.org/python" width="22"> | **Python** | Dev tools: screenshots, icon, docs site |
| <img src="https://cdn.simpleicons.org/githubactions" width="22"> | **GitHub Actions** | CI builds and tests |
| <img src="https://cdn.simpleicons.org/git" width="22"> | **Git + GitHub** | Source and releases |

## Architecture

### How it works

Android's `voice-call` audio source carries both sides of a call, but only
system-level identities may read it - and the one an ADB session runs as, the
**shell**, is among them. Getting a shell normally takes a computer, root, or a
helper app like Shizuku. Joseph makes the phone its own computer:

```mermaid
flowchart TB
    subgraph phone["Your phone - nothing leaves it"]
        direction TB
        app["Joseph app"]
        adb["Wireless debugging<br/>(adbd)"]
        rec["Recorder<br/>runs as the shell"]
        file[("Recording<br/>Opus file")]
        app -- "① pairs over 127.0.0.1" --> adb
        adb -- "② starts it" --> rec
        rec -- "③ records both sides" --> file
        app -- "④ collects it,<br/>authenticated" --> rec
    end
```

1. **The app pairs with the phone's own Wireless debugging** - the same pairing
   a laptop does, with both ends on the same handset.
2. **For a few seconds, it uses that session to start a small recorder** that
   runs as the shell, then closes it, and the recorder switches Wireless
   debugging off again. The recorder outlives both.
3. **The recorder watches the calls and writes each one to a file** itself, so
   a phone that freezes background apps cannot cut a recording short.
4. **The app collects the finished file** over a socket on which the recorder
   and the app each prove who they are.

Wi-Fi is needed only to start the recorder - after a reboot, say - never to
record. With *Start without Wi-Fi* on, Joseph opens a debugging port of its own,
chosen once per phone, and never closes or moves a port a computer or another app opened. **[The full design, and the measurements behind each decision →](docs/ARCHITECTURE.md)**



### Layers

```mermaid
flowchart TB
    ui["ui, setup, answering<br/>Compose screens and themes"]
    dom["calls, recordings, playback<br/>what a call is, where its file goes"]
    sys["system, capture, audio<br/>notifications, permissions, MediaStore"]
    adb["adb, recorder<br/>pairing and the shell-side recorder"]
    ui --> dom --> sys --> adb
```

### What happens on a call

```mermaid
flowchart TB
    c1["Phone call starts"]
    c2["Recorder (shell)<br/>records both sides"]
    c3["Phone call ends"]
    c4["Recorder sends the finished file<br/>to the Joseph app<br/>(authenticated socket)"]
    c5["Joseph app saves the file<br/>to Recordings/Joseph"]
    c6["Joseph app notifies:<br/>saved, or what went wrong"]
    c1 --> c2 --> c3 --> c4 --> c5 --> c6
```

### Recordings folder

New recordings are saved to `Recordings/Joseph`. Recordings already in the older recordings folder from earlier versions are still listed, so an update never hides existing recordings. Nothing is moved or deleted.

## Project structure

```text
JOSEPH/
├── app/          the Android app
│   └── …/joseph/
│       ├── adb/ recorder/
│       │   capture/ audio/
│       │   (pairing, recording)
│       ├── calls/ recordings/
│       │   playback/
│       │   (call log, files)
│       ├── answering/ setup/
│       │   system/
│       │   (answering machine,
│       │   setup, Android glue)
│       └── ui/ (screens, looks)
├── shellserver/  shell recorder
├── shellprobe/   shell probe
├── docs/         manual, design
├── fastlane/     store listing
├── tools/        dev scripts
└── gradle/       build setup
```

## Get started

1. **Install it.** Download the APK from [Releases](https://github.com/Khaledhassan12/JOE/releases).
2. **Follow the setup.** Joseph walks you through it and checks each step. The full manual is in [docs/SETUP.md](docs/SETUP.md).
3. **Make a call.** The recording shows up in the list, and a notification says it was saved.

https://github.com/user-attachments/assets/73644c5b-4ac5-4fef-b319-7a7830e370ef

<sub><b>First Run: from opening Joseph to the first recording.</b><br>Every setup step, with voiceover - tap play, and unmute.</sub>

<img src="https://github.com/user-attachments/assets/e86cff8f-e0c4-4f17-8077-b2abcce4fcf2" width="340" alt="First Run: the setup screens in order, connected by arrows">

<sub>The setup screens in order: permissions, battery, About phone, developer options, wireless debugging, pairing, the USB fix, and the first recording.</sub>

## What you can do

| | |
| --- | --- |
| **Record every call, or be asked** | Automatic mode records every call; ask-first records nothing until you tap Record - in a notification, or on a button over the call's screen that stays until you answer it or the call ends. About 12 MB an hour, or smaller or larger in Settings → Saving → Quality; a call that comes in quiet is saved louder. A Quick Settings tile turns recording on and off, and a long press on it opens Joseph. → [more](docs/ARCHITECTURE.md#recording-and-being-asked) |
| **Start at the answer** | Exact call tracking cuts the ringing, skips calls nobody answered, and splits call waiting into one recording per call. → [more](docs/ARCHITECTURE.md#exact-call-tracking) |
| **Keep only the calls you want** | All your contacts, all but some, only some, or none - and other numbers on their own switch. → [more](docs/ARCHITECTURE.md#whose-calls-to-keep) |
| **Messenger calls** | WhatsApp, Telegram, Viber, Google Meet, Instagram, Messenger, imo, Google Voice, Zoom, WeChat, Jitsi Meet and Microsoft Teams calls and meetings, both sides, each switched on separately, with the caller's name from the app's notification. Android 14+. → [more](docs/ARCHITECTURE.md#messenger-calls) |
| **See every call** | The Calls tab is your call log, each call with its recording - or, if there is none, why. Search either list, or narrow it with a tap. Each call says which SIM it went through, with the carrier's logo for Vodafone, Orange, WE and e&: on a phone with one SIM or several, on any make. Joseph matches the call's SIM to the names the recorder lists; if it cannot tell which SIM it was, the row shows no label rather than a wrong one, and *Copy a report* in Diagnostics then has a "SIM check" line (counts and the last four characters of each id) to send. Small motion makes the lists feel alive: recording cards lift when pressed, Calls rows slide in, the red dot pulses while a call is recorded, the tab pill slides, and the favourites star bounces. → [more](docs/ARCHITECTURE.md#the-calls-tab) |
| **Name files your way** | By date and time, with the caller, with the phone number for a program that sorts them, or the way Honor's Phone app plays them from its call history. → [more](docs/ARCHITECTURE.md#file-names) |
| **Play, keep, clean up** | A call plays as its waveform, to see where people talk, with both sides in both ears - one earbud is enough - and plays on with the screen off, under the phone's media controls; held to your ear, it moves to the earpiece and the screen goes dark, as in a call. A keep mark, a 30-day Recently deleted, and auto-delete for old or very short ones. → [more](docs/ARCHITECTURE.md#playing-in-the-background) |
| **A star that stays** | A recording you starred is still starred after Joseph restarts, and so is one you unstarred. |
| **Phone calls in mono** | For a phone whose calls come out with only your voice: Settings → *Phone calls in mono* asks Android for both sides in one channel. Off by default. |
| **Wi-Fi Calling** | A call that moves to Wi-Fi Calling mid-call is recorded on Android 14 too, not only on 15 and later. On Samsung phones a Wi-Fi Calling call no longer comes out silent, even when Android wrongly says another app is in a call; a messenger call that only rings or waits on hold no longer takes the recording away. |
| **Recordings stay in step** | If the recorder stalls for a moment during a call, the audio after it still lines up with the call instead of being cut short. |
| **Your side, where the phone gives it quietly** | In messenger calls, and phone calls that play through the mixer, Joseph raises your side by up to 18 dB where it comes in quiet, also where you talk over the other person, and brings the other person down toward it by up to 18 dB where they are much louder. On speakerphone their voice coming back into your microphone is brought well under their own side, and at the ear, where it comes back late as an echo, their side is moved to land on it once, so they are heard once. A recording that comes in quiet is saved louder, toward the loudness recommended for speech. *Copy a report* says by how much, and when the call moved between the earpiece, the speaker and a headset. → [more](docs/ARCHITECTURE.md#your-sides-level) |
| **Warned after a restart** | If recording was stopped and the phone restarts, Joseph tells you so on Android 15 and later too. |
| **Saved if the phone dies mid-call** | A call cut off by a dead battery, a crash or a forced restart is kept up to a few seconds before the cut, with no broken packets: the recorder puts what it has on the phone's storage every 5 seconds, and Joseph saves it once the phone is back and the recorder running. → [more](docs/ARCHITECTURE.md#a-phone-that-dies-mid-call) |
| **Steady on Android 12 and 13** | Android can take a decoder away from an app in the middle of its work on 12 and 13. Joseph now decodes and converts in memory it holds itself, so working out a waveform or converting a Share no longer crashes it. → [more](docs/ARCHITECTURE.md#a-decoder-taken-away) |
| **Lighter, and nothing lost** | With exact call tracking on, Android's call list is no longer read every second of some calls. Turning Joseph off, or changing a setting, is no longer lost when Android fails the first connection to the recorder. |
| **A setting the recorder missed** | If the recorder did not pick a setting up - Off included - it is put right at its next check, usually within 15 minutes, instead of waiting for a restart. |
| **Calls in parts, numbered** | A call recorded in parts says which part it is: "Part 1 of 2" in the Calls tab, and in the notification after the call. |
| **Merge split calls** | Off until you switch it on in Settings → Recording. Select two or more recordings of one call and the sheet opens with the caller's photo and the call's name: each part draws its own sound shape with a play key beside it, so you pick the exact part by ear. Nothing is joined until the joined recording has a name - type one, or keep the call's name, which then carries the word *Merged* in its own file name and the green *Merged* badge in the list, so it never reads the same as the part it was made from. What happens to the parts, and adding them to a recording already there, sit under *Advanced settings* in the same sheet, shut until you open it. The parts stay as they are, the joined recording is a new one, and nothing is re-encoded. → [more](docs/ARCHITECTURE.md#merging-a-calls-parts) |
| **Wireless debugging found past another app** | When another app answers where Wireless debugging should, Joseph passes it over and looks for the phone's own, up to three ports in one connect; setup says so when it cannot confirm that what answers is this phone's own shell. |
| **Hear about problems** | A notification after each call, which also says when its recording came out silent, stopped early or is in parts; and one when the recorder is down, a call went unrecorded or was saved away from your folder, or the phone stopped Joseph in the background and the recorder has not come back, or held it back. The home screen says so while Joseph's notifications are off, its battery use is Restricted, its folder is out of reach, or a screen lock would stop the recorder - that one fixed with a tap. A call that came out wrong? *Copy a report* in Diagnostics says how it was recorded, for an issue on GitHub. → [more](docs/ARCHITECTURE.md#after-the-call-and-when-something-is-wrong) |
| **Answering machine** | Off until you switch it on. Answers a phone call you have not taken after 5 to 30 seconds - after two rings when Do Not Disturb would silence the caller - plays the greeting you recorded and keeps the message, by the same rules as recording. Take the call or hang up from its notification while they speak. It stands down for a day after you call an emergency number. A test call tells you whether it works on your phone. → [more](docs/ARCHITECTURE.md#the-answering-machine) |
| **Missed in your call log** | A call the answering machine took that left no message is marked missed in the phone's own call log, as it would be had the phone rung out - with what came of it in the Calls tab: *Hung up during the greeting* or *Greeting could not play*. A call that left a message shows as its message, and one you took over or hung up yourself is left as it is. Joseph never asks to write the call log: the recorder, as the shell, makes that one change. → [more](docs/ARCHITECTURE.md#the-answering-machine) |
| **No wrong word while it saves** | A call that has just ended reads as recorded and not saved yet until it is saved, never *Not recorded* or *Recording deleted* - and a call in call waiting, a test call, and a call with no audio read as they should. A call ended with recording switched off says *Recording was off*. |
| **The recorder comes back by itself** | After Android's system restarts without the phone restarting, the recorder starts afresh and records calls again; and a recorder stopped during a call with Wi-Fi down comes back seconds after Wi-Fi is back, not up to half a minute. |
| **Open your banking app** | Some banking apps won't open while Developer options or debugging is on. Turning Joseph off can hide Developer options too, or switch all debugging off; turning it on puts back what it switched off - away from Wi-Fi too, with *Start without Wi-Fi*. Settings → When Joseph is off. → [more](docs/ARCHITECTURE.md#off-and-debugging-with-it) |
| **Three looks** | Memo, calm and simple; Deck, a pocket recorder with an LCD and a REC key; Multitrack, a sound editor with a colour for each caller. Light is white with Joseph's emerald green; Dark is true AMOLED black with the same green; System takes its colours from your wallpaper, like the rest of your phone. Settings → Theme. → [more](docs/ARCHITECTURE.md#three-looks) |
| **Widgets** | Three home-screen widgets, added from your launcher's *Widgets* list under Joseph: *Joseph status* (ready to record, off, cannot record, or setup not finished), *Latest recordings* (the newest few calls, as many as the widget is tall enough for) and *Recording stats* (recordings today, in the last 7 days, in all, and their total time). They wear the theme chosen in Settings → Theme, and a tap opens Joseph. They redraw when a recording is saved or removed, when the switch is turned and when the recorder is checked, and Android refreshes them every 30 minutes besides. → [more](docs/ARCHITECTURE.md#widgets) |
| **Told about a new version** | *Check Updates* in Settings asks this project's GitHub Releases whether a newer version is out, by hand or in the background every 15 minutes. The notice comes back if you swipe it away, after a wait that changes every time - a minute, a quarter of an hour, half an hour - with a different line each time, until you actually install it. The sheet says what is new, and what changed in the versions you skipped, one short line each; the last few changes stay there to read whenever you open it. The download is one download in both places: the same percentage in the sheet and in the notification, one Cancel that stops both, and a phone that restarts carries on from where it stopped. When the file is whole Android's installer opens by itself, one tap. Every release publishes its SHA-256 and Joseph checks the download against it, so a file that came down wrong is deleted rather than installed; the sheet and the notification both offer the retry when it fails. → [more](docs/ARCHITECTURE.md#check-for-updates) |

Recordings are Opus files in the phone's standard `Recordings/Joseph` folder,
where any file manager or music app can open them - or in a folder you choose.



## Phones and Android versions

| | Phone calls | Messenger calls |
| --- | :---: | :---: |
| **Android 12 and 13** | ✓ | — Android does not allow it; Settings lists every supported app, dimmed, with its real icon |
| **Android 14 and newer** | ✓ | ✓ WhatsApp, Telegram, Viber, Google Meet, Instagram, Messenger, imo, Google Voice, Zoom, WeChat, Jitsi Meet, Microsoft Teams |

Google Meet was tested on the Honor: calls both ways and a meeting. Signal,
Instagram, imo, Messenger, Zoom, WeChat, Jitsi Meet and Microsoft Teams take the
same path as the other messengers and have not been measured here; Google
Voice was tested by a user on a Pixel.
Developer options and Wireless debugging are on every Android phone, though the
menu they live in differs by make; Joseph names the right path for yours.
OPPO, OnePlus and realme phones on their own systems (ColorOS, OxygenOS,
realme UI) need one more switch there, and setup names that too.

**Both sides of the call** have been recorded on six phones, across three very
different Android builds:

| Phone | Build |
| --- | --- |
| Honor Magic 8 Pro (BKQ-N49) | MagicOS 10 and 11, Android 16 and 17 — the phone it was developed on |
| Samsung Galaxy S20 | One UI |
| Samsung Galaxy S23 | One UI, Android 16 and 17 — over Wi-Fi Calling too, which it carries like a messenger call |
| Samsung Galaxy M34 | One UI 8.5, Android 16 — over Wi-Fi Calling too, since 0.24, as its owner reported |
| Samsung Galaxy A17 | One UI 8.5, Android 16 — as its owner reported |
| OnePlus | LineageOS 23 |

Six is not a compatibility list. The one thing nobody can promise for a phone
they have not held is its audio hardware: some hand over both sides of the call,
some one, some silence. The **Self-test** answers it on yours in about a second:
it opens a real capture over the same path a call takes and tells you what came
out of it.

**The answering machine** has been tried on two phones by us: the Honor, on 2G
calls (its carrier would not register it for VoLTE), and a Galaxy S23 over VoLTE
and Wi-Fi Calling; and by a user on a Redmi Note 10T, where it works with
*Phone calls in mono* on: callers heard the greeting, and the messages hold
their voice. In stereo the same phone recorded a call answered by hand with both
voices, but its answering machine did not work. Whether a phone carries a greeting to the caller is up to
its audio hardware too - Android's own answer was wrong on the
Honor - so the answering machine's settings hold its own checks and a test call.
Ask the caller to say a few words after the beep: if the recording stops, or
nothing of them reaches it, a **Messages** row says so and names *Phone calls in
mono* to try, and a tap on it shows that switch in Settings.



## Privacy and permissions

- **No microphone permission.** The app never records; the recorder does the
  capturing - calls, and your answering-machine greeting.
- **No recording leaves the phone**, and nothing is collected about you. *Copy a
  report* in Diagnostics puts how the last call was recorded on the clipboard,
  with no number, name or sound in it, only when you tap it. *Check Updates*
  in Settings asks this project's GitHub Releases page whether a newer version
  exists (by hand, or in the background every 15 minutes and when Joseph
  opens, while the phone is online, unless you switch it off). The same
  background look reads the developer's messages - a small table of notes,
  warnings and announcements - so Joseph can tell you something without a new
  release. Neither request carries a recording, a setting or an identifier, and
  an update is downloaded only when you tap *Install Joseph*. The
  sheet says what is new in the version it offers, and - one short line each -
  what changed in the versions a phone skipped on the way there; Settings'
  *Check Updates* keeps the last few changes to read at any time.
- **Calls and contacts only if you allow them** - to name callers, keep calls
  by who they were with, and notice a call that went unrecorded. Everything
  works without them.
- **No caller on the lock screen.** While a recording plays, the phone's media
  controls name the caller only once it is unlocked; locked, they say *Call
  recording*.
- **USB debugging stays on while Joseph is on**, because the recorder needs
  it; **Wireless debugging only for the seconds Joseph takes to start the
  recorder**, unless you switch it on yourself. While Joseph is off, they can
  go too (Settings → When Joseph is off). While USB debugging is on, a computer
  you have authorised before can connect over a cable; while Wireless debugging
  is on, one you have paired with the phone can connect over the same Wi-Fi;
  an unpaired one cannot. Now and then, check *Wireless debugging →
  Paired devices* and remove anything you do not recognise. With *Keep Joseph
  paired*, which setup asks about, Android forgets no pairing - a computer's
  you allowed over a cable neither - until you turn it off in Settings; Start
  fresh and uninstalling put Android's timeout back - the recorder does it,
  so only while it runs. With *Start
  without Wi-Fi* on, Joseph's own debugging port (or the one a computer or another app opened) is open as well, to every network the
  phone joins, and announced there by the phone's serial number: a computer
  that reaches it, or an app on the phone, can ask to debug the phone, and the
  phone asks you - allow only one you expect.
  → [What stays switched on](docs/ARCHITECTURE.md#what-stays-switched-on)
- **Developer options' Default USB configuration** changes only when you tap
  *Set to No data transfer*, and Joseph never sets it back.

<details>
<summary><b>Every permission, and why</b></summary>

<br>

In the order Android lists them, because a permission a call
recorder does not explain is one its user has to guess at:

| Permission | Why |
| --- | --- |
| `INTERNET` | For Check Updates to reach GitHub Releases, and the same look to read the developer's messages. Android also requires it for any TCP socket, including the recorder's to `127.0.0.1`. |
| `REQUEST_INSTALL_PACKAGES` | To hand a downloaded update to Android's installer after you tap *Install Joseph*. |
| `ACCESS_NETWORK_STATE` | To tell whether there is Wi-Fi to rebuild the recorder over, instead of trying and failing - and for the background checks to ask Android for a network to run with (from Android 14 a job that asks for one needs it). |
| `WRITE_SECURE_SETTINGS` | Granted by the app to itself over its own ADB session. Nothing but a shell can grant it, so no user can be talked into it. It lets Joseph switch Wireless debugging on for each start of the recorder, USB debugging back on when the phone turns it off, and debugging off with Joseph when you ask it to. |
| `POST_NOTIFICATIONS` | The recording notice, the ask-first prompt, the pairing code box. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | To stay alive while a call is being recorded and while the finished file is collected; while the recorder is restarted after a computer's cable comes out; and for the seconds it takes to warn that the phone stopped Joseph in the background. `SPECIAL_USE` is the honest type: the microphone type would need a microphone permission this app does not hold. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | To play a recording on with the screen off, under the phone's media controls. It plays; it never records. |
| `RECEIVE_BOOT_COMPLETED` | A reboot kills the recorder; this is what arms the job that rebuilds it. |
| `READ_MEDIA_AUDIO` | To list recordings made before a reinstall. Refusing it only hides those. |
| `READ_EXTERNAL_STORAGE` | Android 12 only, which has no `READ_MEDIA_AUDIO`: the same, to list recordings made before a reinstall. It covers photos and videos too; Joseph reads only its own folder. Refusing it only hides those. |
| `READ_CALL_LOG`, `READ_CONTACTS` | Optional. The only way to know who a call was with: to label a recording, to name a file after the caller or their number, to keep or leave out a call by who it was with, and, for the call log, to notice a call that went unrecorded. |
| `MANAGE_ONGOING_CALLS` | For exact call tracking. Not one an app can ask for: the daemon allows it, as the shell, while the switch is on. Android then tells Joseph when each call is answered and ends. Tracking acts on a call in one case only: it hangs up the answering machine's call if the recorder is lost mid-message. The machine's answering is the recorder's, as the shell. Android also shows it other apps' calls that go through its call service, as WhatsApp's and Meet's do; from Android 14 it counts them for the recorder, to know whether one holds the phone's audio, and keeps nothing of them. |
| `USE_FULL_SCREEN_INTENT` | Keeps Ask first's question on screen during a call until you answer it, on phones that show pop-ups as Android does; without it, a minute. Given at install; if you turn it off in Android's settings, the question still waits in the shade, and in Ask first home says what it costs. Not used while the button over calls asks. |
| `SYSTEM_ALERT_WINDOW` | For Ask first's *Record button over calls*, and nothing else is drawn with it. Not held until you switch the button on: the recorder then allows it, as the shell, or Android's own page does (*Display over other apps*); switched off, the recorder takes it back, and where none is running Joseph says it is still allowed. |
| `VIBRATE` | So Ask first's question can be felt in a phone call, where Android drops every notification's own vibration - only if its notification vibrates in Android's settings. Given at install. |
| `WAKE_LOCK` | So the keep-alive job can finish its few seconds of work, and so a phone with its screen off stays awake while it brings the recorder back after a USB cable, a minute and a half at most. WorkManager declares it too. And for the lock a phone app holds in a call, which darkens the screen while you hold the phone to your ear to listen to a recording; the proximity sensor it goes by needs no permission, and is read only while Joseph plays a recording on its screen, while a call holds one back, and, once the phone is at your ear, until you take it down. |

What is left out, and why, is in
[How Joseph works](docs/ARCHITECTURE.md#what-it-does-not-ask-for).

</details>



## Build from source

You need JDK 17+ and the Android SDK (platforms 37 and 36, build-tools 36.0.0):

```bash
./gradlew assembleDebug   # build
./gradlew test            # unit tests, screenshots of the screens included
```

More in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Author

**Khaled Hassan** · [@Khaledhassan12](https://github.com/Khaledhassan12) · Android developer.

Joseph is maintained by Khaled Hassan. Ideas, bug reports and questions are welcome in [Issues](https://github.com/Khaledhassan12/JOE/issues).

## Licence

Apache-2.0. See [LICENSE](LICENSE), and [NOTICE.md](NOTICE.md) for what is vendored and under what terms, chiefly an audio-only fork of [scrcpy](https://github.com/Genymobile/scrcpy)'s server in `shellserver/`, whose changes are listed in [shellserver/PATCHES.md](shellserver/PATCHES.md).

<sub>Based on the open-source project [JemRec](https://github.com/jemcik/JemRec) by jemcik (Apache-2.0).</sub>
