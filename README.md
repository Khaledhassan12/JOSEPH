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

[![F-Droid](https://img.shields.io/f-droid/v/com.khaledhassan.joseph)](https://f-droid.org/packages/com.khaledhassan.joseph/)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE)
[![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031)-3DDC84)](#phones-and-android-versions)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)](https://developer.android.com/jetpack/compose)
[![Tests](https://img.shields.io/badge/tests-4310-success)](docs/DEVELOPMENT.md#tests)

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

The full manual, with what to do when a step misbehaves:
[on the web](https://jemcik.github.io/Joseph/setup.html) or
[in this repository](docs/SETUP.md).

<details>
<summary><b>Trouble installing?</b> Play Protect, sideloading, and checking the APK</summary>

<br>

**F-Droid is the easy way:** install the F-Droid client, search for Joseph, and
updates arrive like any other app's. F-Droid is an installer the phone already
trusts once you have allowed it, so nothing below applies.

**The APK from Releases** asks whether to allow installing from your browser or
file manager; that is the sideload prompt. The two are the same file: F-Droid
builds each tag on their own machine, checks the result against the APK here
byte for byte, and publishes **this** project's signed APK rather than one of
their own - so whichever way you installed, the other can update it in place,
with no uninstall and no pairing again. Verified on 0.8: what F-Droid serves is
byte-identical to `jemrec-0.8.apk` on the releases page, down to the signature.

**Play Protect may get in the way, and what it takes differs by phone.** It
warns about apps it has not seen before, which is every app that is not on
Play, so this is not a judgement about Joseph. Three phones, three outcomes:

| Phone | What happened |
| --- | --- |
| Honor Magic 8 Pro | Installed with no complaint. |
| Galaxy S20 | Refused. Turning Play Protect off long enough to install, then back on, worked. It is in the Play Store under your profile picture → Play Protect → Settings. |
| LineageOS | Refused from the browser. Opening the same file from the **Files** app installed it. Each app that can install needs *Install unknown apps* granted to it separately, and not every one of them is allowed to. |

**To check what you downloaded** rather than trust it: every release is signed
with the same certificate, and the release workflow prints its digest on each
run:

    apksigner verify --print-certs jemrec-0.8.apk
    SHA-256: 50aeab3630f0198ea3845db51413b1ad29582f78240fa2df6fe55ba8537afdf8

</details>

<details>
<summary><b>Why "start by itself" matters</b> after a restart</summary>

<br>

A reboot kills the recorder, and building it again takes a few seconds of
Wi-Fi. With auto-start allowed (on an Honor: Settings → Battery → App launch →
Joseph → *Manage manually*, with *Auto-launch* on), the recorder was back
**ten seconds** after Wi-Fi came on, with the app never opened. Without it,
the phone declined to start the app at boot and nothing came back by itself -
**opening Joseph once** had it recording sixteen seconds later. That is the
fallback, and it always works.

On MagicOS 11 a restart can leave Wireless debugging switched on without
starting it. Since 0.25.1 Joseph sees that and switches it off and on itself:
recording again **eleven seconds** after its first try, which came as the
phone was unlocked, with the app never opened. Since 1.5 Wireless debugging is
off before a restart, unless you had it on, and switching it on starts it: on
the same phone, restarted with it off, the recorder was up 10.4 seconds after
Joseph's Wi-Fi try, about 13 after its first, nothing tapped.

Wi-Fi is needed to *rebuild* the recorder, never to use it. Once it is up,
recording carries on with Wi-Fi off, on mobile data, anywhere. The measurements
are in [How Joseph works](docs/ARCHITECTURE.md#after-a-restart).

Android's own Battery setting for an app can hold Joseph back on any phone.
Set to *Restricted*, Android lets nothing of Joseph's run in the background:
none of its jobs runs there, so a recorder that stops may stay stopped until
something starts Joseph - you opening it, or Android for a reason of its own.
With exact call tracking off, a call is saved only when you next open Joseph,
and in Ask first it is not recorded at all; a messenger's call most likely so
with it on too. Auto-delete and the trash's 30 days wait for it as well.
Joseph says so, on its home screen and once in a notification, with a button
to App info, where it is changed.

</details>

> [!IMPORTANT]
> **Recording calls is your responsibility.** Consent law differs by country and
> sometimes by state: one party, all parties, or a spoken notice. Joseph records
> what you tell it to and warns nobody on your behalf.

## What you can do

<a href="https://www.youtube.com/watch?v=v5JV6KUUj_I"><img src="docs/video/features.jpg" alt="The features video: Joseph's screens on a pocket recorder" width="560"></a>

**Prefer to watch?** What it does, in 1:51
[on YouTube](https://www.youtube.com/watch?v=v5JV6KUUj_I), on the app's own
screens.

| | |
| --- | --- |
| **Record every call, or be asked** | Automatic mode records every call you have not left out; ask-first records nothing until you tap Record - in a notification, or on a button over the call's screen that stays until you answer it or the call ends. About 12 MB an hour, or smaller or larger in Settings → Saving → Quality; a call that comes in quiet is saved louder. A Quick Settings tile turns recording on and off, and a long press on it opens Joseph. → [more](docs/ARCHITECTURE.md#recording-and-being-asked) |
| **Start at the answer** | Exact call tracking cuts the ringing, skips calls nobody answered, and splits call waiting into one recording per call. → [more](docs/ARCHITECTURE.md#exact-call-tracking) |
| **Record only the calls you want** | All your contacts, all but some, only some, or none - and other numbers on their own switch. → [more](docs/ARCHITECTURE.md#whose-calls-to-record) |
| **Messenger calls** | WhatsApp, Telegram, Viber, and Google Meet calls and meetings, both sides, each switched on separately, with the caller's name from the app's notification. Android 14+. Your phone records phone calls itself? Switch *Phone calls* off, and Joseph records only these. → [more](docs/ARCHITECTURE.md#messenger-calls) |
| **See every call** | The Calls tab is your call log, each call with its recording - or, if there is none, why. Search either list, or narrow it with a tap. Each part of a call recorded in parts says which it is: Part 1 of 2. → [more](docs/ARCHITECTURE.md#the-calls-tab) |
| **Name files your way** | By date and time, with the caller, with the phone number for a program that sorts them, or the way Honor's Phone app plays them from its call history. → [more](docs/ARCHITECTURE.md#file-names) |
| **Play, keep, clean up** | A call plays as its waveform, to see where people talk, with both sides in both ears - one earbud is enough - and plays on with the screen off, under the phone's media controls; held to your ear, it moves to the earpiece and the screen goes dark, as in a call. A keep mark, a 30-day Recently deleted, and auto-delete for old or very short ones. → [more](docs/ARCHITECTURE.md#playing-in-the-background) |
| **Hear about problems** | A notification after each call, which also says when its recording came out silent, stopped early or is in parts, and when one saved long after its call came out silent; and one when the recorder is down, a call went unrecorded or was saved away from your folder, the phone stopped Joseph or held it back in the background, or Joseph is still off an hour after you turned it off. The home screen says so while Joseph's notifications are off, its battery use is Restricted, its folder is out of reach, or a screen lock would stop the recorder - that one fixed with a tap. A call that came out wrong? *Copy a report* in Diagnostics says how it was recorded, for an issue on GitHub. → [more](docs/ARCHITECTURE.md#after-the-call-and-when-something-is-wrong) |
| **Answering machine** | Off until you switch it on. Answers a phone call you have not taken after 5 to 30 seconds - after two rings when Do Not Disturb would silence the caller, and at once, if you choose, for numbers that are neither in your contacts nor ones you have called - plays your greeting, recorded in Joseph or an audio file of yours, and keeps the message; a caller you left out of recording, it does not answer. Take the call or hang up from its notification while they speak. Unless you do, a call it took is a missed call in your phone's call log, and when a caller hangs up during the greeting without a word, you get a missed-call notification. It stands down for a day after you call an emergency number. A test call tells you whether it works on your phone. → [more](docs/ARCHITECTURE.md#the-answering-machine) |
| **Open your banking app** | Some banking apps won't open while Developer options or debugging is on. Turning Joseph off can hide Developer options too, or switch all debugging off; turning it on puts back what it switched off - away from Wi-Fi too, with *Start without Wi-Fi*. Still off an hour later, a notification says so, with a button to turn it on. Settings → When Joseph is off. → [more](docs/ARCHITECTURE.md#off-and-debugging-with-it) |
| **Take your settings along** | *Export settings* saves your choices to a small file, and *Import settings* takes them from one, on a new phone or after a reinstall, once you have seen what it would change. The people chosen in *Whose calls to record* go by phone number. Your recordings, the greeting, the answering machine's own switch and what Android asks you about on each phone stay behind: after an import Joseph lists what is left to do. → [more](docs/ARCHITECTURE.md#settings-to-a-file-and-back) |
| **Three looks** | Memo, calm and simple; Deck, a pocket recorder with an LCD and a REC key; Multitrack, a sound editor with a colour for each caller. Each light, dark or as the phone, in Settings → Theme. → [more](docs/ARCHITECTURE.md#three-looks) |

Recordings are Opus files in the phone's standard `Recordings/Joseph` folder,
where any file manager or music app can open them - or in a folder you choose.

## How it works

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

<br>

Yes, calls and meetings, both sides, on Android 14 or newer - once you switch
Google Meet on under *Messenger calls*. Like the messengers, it is off until
you do. Meet puts its calls through Android's own call service, and up to 0.21
Joseph took them for phone calls and recorded every one, meetings included.
Now a call is a phone call only when Android says the phone itself is in one.

</details>

<details>
<summary><b>Does it record imo, Messenger, Google Voice, Zoom, WeChat, Jitsi Meet or Microsoft Teams?</b></summary>

<br>

On Android 14 or newer each has a switch under *Messenger calls*, off until
you turn it on - imo with its HD and Lite builds too. Their users asked for
them - Jitsi Meet and Microsoft Teams came in 1.17, the others in 1.12 - and
we have not run them: each was read from its own code, never installed. What
we could read plays and captures a call
the way the recorder takes one; imo Lite and WeChat leave the kind of call
audio to parts we could not read. Google Voice was tested by a user on a Pixel: incoming
calls over Wi-Fi, both sides, with the caller's name. Jitsi Meet's recordings
carry no name: its notification says only that there is a meeting. An app that
is only in a work profile has no switch: Android does not show it to Joseph.

Where an app's code shows a way a recording can fail, Settings says so under
its switch: imo may play a call over Bluetooth headphones as media sound,
which is not recorded; Zoom may not be recorded with *Original sound for
musicians* on; and after WeChat shares the phone's sound, in a live stream or
a screen share, only your side is recorded until the phone restarts. If a call
in an app you switched on is not recorded, *Copy a report* in Diagnostics says
why - paste it into an issue on GitHub.

</details>

<details>
<summary><b>Does it record Molly, Forkgram or another fork of a messenger?</b></summary>

<br>

No. *Messenger calls* has only each app's own builds, from the people who make
it, and no forks or other unofficial builds. Telegram alone has many forks,
and each would need an entry of its own in Joseph. A fork can also change, in
any release, what Joseph relies on: the call notification it reads the
caller's name from, and whether the app lets its call audio be recorded. The
apps' own builds are recognised outside the Play Store too: Signal's APK from
signal.org, Telegram's from telegram.org. More in
[discussion #96](https://github.com/jemcik/Joseph/discussions/96).

</details>

<details>
<summary><b>My phone already records phone calls. Can Joseph record only messenger calls?</b></summary>

<br>

Yes, since 1.24, on Android 14 or later, where messenger calls can be recorded:
switch *Phone calls* off in Settings. Joseph then leaves phone calls alone - no
recording, no question, no notification - and still records the messengers you
switched on, or asks about them, as you set it. The Calls tab says *Phone calls
off* beside a phone call it left alone, and the header says that only messenger
calls are recorded. The answering machine has its own switch, and goes on
answering; a call you take from it is not recorded from there on.

It also keeps two recorders off one call, where either may lose a side or its
sound - but for a call the answering machine takes. Joseph has not been tried
beside a phone's own recorder.

</details>

<details>
<summary><b>Will callers hear my greeting?</b></summary>

<br>

On the two phones we have tried it on, yes, and on a user's Redmi Note 10T with
*Phone calls in mono* on. No app can play sound into a
call, so the recorder does it as the shell: on the Honor, and on a Galaxy S23
over VoLTE, through an output Android calls *in-call music*; on that S23 over
Wi-Fi Calling through Android's call-screening route, picked for each call by
the way it goes. Not every phone has either. Before you switch the answering machine on,
its *Checks* tell you in a second whether yours does, and a *Test call*
settles it for that kind of call: 2G, VoLTE and Wi-Fi Calling differ. If its
recording stops, or nothing of the caller reaches it after your greeting, the test
says so and names *Phone calls in mono* to try. Your
microphone is muted while the greeting plays and the message is left, so the
caller hears your greeting and nothing of your room.

</details>

<details>
<summary><b>Can the greeting be an audio file?</b></summary>

<br>

Yes, since 1.22: in *Answering machine*, tap *Use an audio file* and choose an MP3,
WAV, OGG or M4A from your phone, 30 seconds at most. Joseph makes a greeting of it,
at the level of a recorded one, and keeps that copy, so you can delete the file. Over a
phone call music sounds thin, because calls carry little above a voice. *Beep after your greeting* switches the beep off, if your
greeting already says when to speak.

</details>

<details>
<summary><b>Can unknown callers go straight to the answering machine?</b></summary>

<br>

Yes, since 1.20: in *Answering machine*, set *Numbers not in your contacts* to
*At once*. Your phone may still ring for a moment, because Joseph is told of a call
only as it starts to ring. Contacts ring as usual, and so do numbers you have called
from this phone, while your call log still shows the call; hidden numbers count as
unknown. Joseph needs your call log and contacts for this, and when it cannot tell who
is calling, the phone rings as it does for everyone. Spam callers get your greeting
too, and then know that the number is in use.

</details>

<details>
<summary><b>Will I know someone called if they hang up during the greeting?</b></summary>

<br>

Yes. Since 1.16 Joseph posts *Missed call*, with *Call back* when the
number is known, on its own *Missed calls* channel, with a sound and the
light on, if your phone has one. And every call the answering machine took
that you did not take over, message or not, is a missed call in your
phone's call log, as it would be had the phone rung out: your dialer lists
it with your other missed calls. A call you took over or hung up yourself,
a test call, and one that lasted under a second stay answered. Joseph's
Calls tab still says what came of each one: its message, **Hung up during
the greeting**, **You hung up at the greeting** or **Greeting could not
play**.

</details>

<details>
<summary><b>Ask first's question goes before I can tap it</b></summary>

<br>

How long a pop-up stays is the phone's: Android itself keeps this one until you
answer it, but some phones show pop-ups in a way of their own - a Galaxy on One
UI's *Brief* pop-up style may take it away in seconds. Switch on Settings →
Recording → *Record button over calls*: a button on the call's screen, locked
phone or not, that stays until you answer it or the call ends, in place of the
pop-up. Drag it up or down to where it is not in the way. And until the call
ends, Joseph's own notification in the shade has *Record* too - after *Not now*
as well.

</details>

<details>
<summary><b>Why does it need Wi-Fi?</b></summary>

<br>

Only to *start* the recorder: that is the one step that needs Wireless
debugging, which Android runs over Wi-Fi. Once started, the recorder carries on
with Wi-Fi off, on mobile data, anywhere. A reboot stops it, and the next few
seconds of Wi-Fi bring it back by themselves (see
[Get started](#get-started), step 3), once Android gets round to starting
Joseph: five minutes after the unlock on a Galaxy S20 locked again at once.
Unplugging the phone from a computer can stop it too, or on a Galaxy S20
plugging it in (a charger does not), and so can choosing a USB mode with the
cable in - file transfer on a Galaxy S23, charging only on an Honor; on Wi-Fi
it is back within seconds, by itself. With the screen off, step 3 matters
here as well: without it, an Honor's battery manager kept the recorder down for about four minutes in two
tests of three, and 8.5 minutes in another. Until then nothing is recorded -
the header says so, a notification says the phone held Joseph back the moment
it lets Joseph run again, and one says the recorder is down if it stays down
two minutes (silently during a call, and again with its sound after it).
Ended during a call, the recorder is
started again in the call where it can be, and records the rest of it as a
second recording. And if When Joseph is off is set to *Turn all debugging off*,
turning Joseph back on needs Wi-Fi too.

**Settings → Start without Wi-Fi** takes the Wi-Fi away from all of that
until the phone restarts: it opens a debugging port of its own, numbered once
for your phone, which the recorder can be started over with no network at all. After a restart, the first start
needs Wi-Fi once, as before. The cost is the open port, on every network the
phone joins whenever USB debugging is on - unless *Turn all debugging off*
goes with Joseph; see [Starting without
Wi-Fi](docs/ARCHITECTURE.md#starting-without-wi-fi).

</details>

<details>
<summary><b>Why aren't calls recorded while my phone is locked?</b></summary>

<br>

Most often, Developer options' **Default USB configuration**. With a PIN,
pattern or password, Android switches USB to charging at every lock and back
to that setting at every unlock; where it is a data mode, such as *File
transfer*, each switch stops the debugging service the recorder runs under,
and the recorder with it - on some phones until you open Joseph, or for 15
minutes or more, until its next check
([issue #131](https://github.com/jemcik/Joseph/issues/131)). Since 1.7 the
home screen says so, with **Set to No data transfer**: one tap, and a lock no
longer stops it. A phone plugged into a computer then only charges until you
choose *File transfer* in its USB notification. A swipe lock, or no lock,
does not do it: Android counts the phone as unlocked.

Set to *No data transfer* already? Then the phone may be stopping Joseph in
the background: see [Get started](#get-started), step 3.
→ [A screen lock and the USB
default](docs/ARCHITECTURE.md#a-screen-lock-and-the-usb-default)

</details>

<details>
<summary><b>Why isn't it on Google Play?</b></summary>

<br>

Play removed call recorders in 2022 by forbidding the Accessibility API for
recording, and no policy change since has re-opened the door. That is a
distribution decision, not a technical one - the app itself never needed Play,
and F-Droid asks only that a build be free software and reproducible from its
source, which this one is. It never will be on Play.

</details>

<details>
<summary><b>Will Joseph use Shizuku?</b></summary>

<br>

No, by design. Joseph gets the shell's rights the way Shizuku does without
root - from the phone's own Wireless debugging - but by itself, with no second
app to keep running. When the recorder goes down, Joseph starts it again with
its own pairing; it would need that pairing alongside Shizuku too, so Shizuku
would be a second way in, with its own ways to fail, not a replacement. And
Joseph switches Wireless debugging on only for the few seconds it takes to
start the recorder. For a recorder built on Shizuku, there is
[ShizuCallRecorder](https://f-droid.org/packages/com.kitsumed.shizucallrecorder/).
More in [discussion #155](https://github.com/jemcik/Joseph/discussions/155).

</details>

<details>
<summary><b>How do I get a new version before F-Droid has it?</b></summary>

<br>

From [Releases](https://github.com/jemcik/Joseph/releases), here. F-Droid builds
each release on its own machines and checks it against the APK there before
publishing it, which takes some days: 0.30 reached F-Droid four days after its
release. What it publishes is that same APK, signed by Joseph's own key, so the
one from Releases installs over F-Droid's as an update - nothing lost, no
pairing again - and the next one can come from either.

- **What you have, and what is newest:** Settings → About shows this
  version, and *Newest version* opens the newest release in your browser. Its
  page has the APK; open the download, and allow your browser to install apps
  if Android asks (see *Trouble installing?* above).
- **To be told of each release:** an app that watches GitHub releases, such
  as [Obtainium](https://github.com/ImranR98/Obtainium), installs updates from
  the releases page and notifies you of new ones; or, with a GitHub account,
  *Watch → Custom → Releases* on this repository.

Joseph does not check for updates itself: it would have to reach the internet
and be allowed to install apps, and it does neither.

</details>

<details>
<summary><b>Is recording calls legal?</b></summary>

<br>

It depends on where you and the other person are: some places need one party's
consent, some everyone's, some a spoken notice. That is your responsibility;
Joseph records what you tell it to and warns nobody on your behalf.

</details>

<details>
<summary><b>Where are my recordings, and what happens to them if I uninstall?</b></summary>

<br>

In the phone's standard `Recordings/Joseph` folder (or the folder you chose),
as Opus files any music app can play; Share can also convert one to `.m4a` for
iPhones and Macs. An hour of calls takes about 12 MB; Settings → Saving →
*Quality* has a smaller choice and two larger ones, for calls recorded from
then on. They are yours rather than the app's, so they stay when
Joseph is uninstalled - delete them first if you want them gone. Deleted ones
wait in Recently deleted for 30 days. Installed again, Joseph shows them as
they were, once you let it read them (it asks): each recording carries its own
marks - a message, kept, who a messenger call was with - inside the file.

</details>

<details>
<summary><b>Can I move my settings to a new phone?</b></summary>

<br>

Yes, since 1.23: Settings → *Export or import settings*. **Export settings** saves
your choices to a small file, where you choose; **Import settings** opens it on the
other phone, or on this one after a reinstall, and shows what it would change before
anything does.

- **The people in Whose calls to record** go by phone number, and are looked for
  among the new phone's contacts, so have those there first. For anyone not found,
  the switch for numbers not in your contacts decides, and Joseph says which
  numbers those are. With none of them found, *Whose calls to record* stays as it
  was on that phone.
- **The file** is plain text: which messengers you record and those people's phone
  numbers are in it, no names and no recordings.
- **Not in it:** your recordings, the greeting, the answering machine being on,
  Joseph's pairing, and what Android asks you about on each phone, such as the
  recordings folder. After an import Joseph lists what the old phone had and this
  one does not.

Your recordings are ordinary files: copy their folder to the new phone, into
`Recordings/Joseph` or a folder you then choose in Settings → *Saving to*. In the
first, Joseph asks to show them while its list is empty, so copy them before the
first call.

</details>

<details>
<summary><b>Is a call kept if my phone dies in the middle of it?</b></summary>

<br>

Up to a few seconds before it went off, since 1.13.5: the recorder puts what
it has recorded on the phone's storage every 5 seconds, and Joseph saves it
once the phone is on again and the recorder is back. Before, a battery that
ran out or a crash mid-call could lose the whole call. On the emulator, cut
12 seconds into a call and started again, 9.5 to 9.9 seconds were saved.
More in [How Joseph works](docs/ARCHITECTURE.md#a-phone-that-dies-mid-call).

</details>

<details>
<summary><b>Setup stays on Finish connecting</b></summary>

<br>

Joseph is paired, and now has to find the port Wireless debugging listens on -
a new one each time it is switched on. Android announces it over mDNS, and
sometimes gives the port from before Wireless debugging was last switched off
and on, or none at all. Since 1.9 Joseph then looks for it among the phone's
own local ports, which takes a second or a few, and sends each one it finds
listening a short adb hello; nothing leaves the phone. Since 1.14 a port that
answers but is not the phone's own shell - another app listening there - is
passed over for the next. If the card says nothing answers for Wireless
debugging, or that Joseph could not confirm what answers is this phone's own,
turn it off and on again in Settings; Joseph connects while you are there. If it says Wireless debugging turns
Joseph away, tap *Pair again*. Still stuck? Tap *Copy a report* on the card and
paste it into [an issue](https://github.com/jemcik/Joseph/issues/new?template=bug.yml).

</details>

<details>
<summary><b>Setup says Android would not let Joseph change debugging settings</b></summary>

<br>

Your phone refuses Joseph the one setting setup grants it until a switch of
the phone's own is set, and the card names it. On an OPPO, OnePlus or realme
phone it is *Disable system optimization*, the last switch in Developer
options' Apps section (*Disable permission monitoring* on older ones; where it
says just *Permission monitoring*, turn that off instead); some show it only
in English, so if it is not there, set the phone's language to English, turn
it on and set the language back. On a Xiaomi it is *USB
debugging (Security settings)*. Then tap **Try again**. Setup does not finish
without that setting: it is what lets Joseph turn Wireless debugging on to
start its recorder, after a restart say. Leave it that way afterwards: the
recorder needs it too, to switch Wireless debugging off again after each
start, and to turn debugging off when Joseph is uninstalled. Reported from two OnePlus phones
(issues #61 and #64); we have none to try it on.

</details>

<details>
<summary><b>My banking app won't open while debugging is on</b></summary>

<br>

Choose in Settings → **When Joseph is off** what goes off with Joseph, then
turn Joseph off - with the record button or the Quick Settings tile - before
you open the bank:

- **Hide Developer options**: Developer options go off. USB debugging stays on,
  so Joseph keeps its recorder and turns back on instantly, anywhere.
- **Turn all debugging off**: USB debugging goes off too, and the recorder with
  it. Turning Joseph back on then needs Wi-Fi and takes about 15 seconds, and
  the answering machine is off until then. Away from Wi-Fi, Joseph asks first -
  unless **Start without Wi-Fi** is on (Settings → Debugging), or a computer
  or another app opened a debugging port: then it comes back anywhere, on
  mobile data or none, until the phone restarts.

Try the first; if your bank still refuses, the second. Wireless debugging is
off already while Joseph runs - Joseph switches it on only for the seconds it
takes to start the recorder - and if you switched it on yourself, either
choice switches it off too. With **Start without
Wi-Fi** on, the first leaves its debugging port open while Joseph is off, which
a bank may look for too; the second closes it. Turning Joseph back on puts back
what it switched off.

Forgot to turn it back on? An hour after you turned it off, a notification says
**Joseph is still off**; its **Turn on** opens Joseph and turns it on. It comes
once each time you turn Joseph off, and **Remind me**, on the same screen,
switches it off.

Measured on an Honor (Android 17): with
Developer options and Wireless debugging off, the recorder ran on through Wi-Fi
off and on, a locked screen and a call, recorded both sides. Our own banks open
with debugging on, so we could not test one that refuses - if yours needed the
second choice, or neither worked, say so in [issue #37](https://github.com/jemcik/Joseph/issues/37).

</details>

<details>
<summary><b>Why does Joseph ask me to pair again?</b></summary>

<br>

Android forgets a debugging pairing 7 days after it is made, however often
Joseph connects over Wireless debugging: those connections never renew it.
(Ones made in adb's older way do - over a cable, or to *Start without
Wi-Fi*'s port - by Android's source; not measured.) The recorder keeps
recording, but the next time it has to start - after a restart, say - the phone
turns Joseph away, and Joseph opens its pairing step and says why. Turn on
*Keep Joseph paired* in Settings (setup asks about it) and Android keeps the
pairing for good: it turns Android's pairing timeout off - *Disable adb
authorization timeout* in Developer options, on phones that show it (an Honor
does not) - which keeps a computer you allowed over a cable as well.
Removed under *Wireless debugging → Paired devices*, a pairing is gone at once
either way. → [Keeping the pairing](docs/ARCHITECTURE.md#keeping-the-pairing)

</details>

<details>
<summary><b>How do I turn debugging off for good?</b></summary>

<br>

Uninstall Joseph first. If the recorder is running, it notices the uninstall
within a few minutes, puts back Android's pairing timeout if *Keep Joseph
paired* turned it off, turns both debugging switches off and exits - on an
OPPO, OnePlus or realme phone only while its *Disable system optimization*
switch is set as setup asked, or they stay on for you to turn off. Either way, once Joseph is gone nothing
turns them back on. To have it off only while Joseph is off, see the question
above.

</details>

Something else? Ask in [Discussions](https://github.com/jemcik/Joseph/discussions),
where ideas go too. A call that came out wrong is worth
[an issue](https://github.com/jemcik/Joseph/issues/new?template=bug.yml),
with *Copy a report* from Diagnostics, tapped before the next call; stuck in
setup, with the *Copy a report* on its card.

## Support Joseph

Joseph is free: no ads, no account, and nothing collected about you. If it has
been useful to you, you can support its development on
**[Donatello](https://donatello.to/jemcik)**.

## For developers

Build with **JDK 21** (exactly - the daemon's bytes depend on it) and an Android
SDK with platforms 37.1 and 36 and build-tools 36.0.0:

    ./gradlew assembleDebug     # build
    ./gradlew test              # 4310 tests, screenshots of the screens included

| | |
| --- | --- |
| [How Joseph works](docs/ARCHITECTURE.md) | The design, the measurements behind it, every feature in depth, and every permission. |
| [Developing Joseph](docs/DEVELOPMENT.md) | Building, the tests (logic, screenshots, emulator checks), and how a release reaches F-Droid. |
| [SETUP.md](docs/SETUP.md) | The end-user manual: every step, and what to do when one misbehaves. Generated by `tools/build_site.py` along with [the same page on the site](https://jemcik.github.io/Joseph/setup.html) - edit it there, or the two drift. |
| [ADB-NOTES.md](docs/ADB-NOTES.md) | Five undocumented behaviours of the ADB library, each measured, each of which cost a day; one of them fixed in Joseph's copy of it. |
| [fastlane/metadata](fastlane/metadata/android/en-US) | The F-Droid listing: description, changelogs, icon and screenshots, written by `tools/render_icon.py` and `tools/shoot.py` alongside the README's. |

Everything else that would have gone in a document is in the code, beside the
thing it explains, with the measurement it came from.

Joseph is written by one person and does not take pull requests. An idea is
welcome in [Ideas](https://github.com/jemcik/Joseph/discussions/categories/ideas).

## Licence

Apache-2.0. See [LICENSE](LICENSE), and [NOTICE.md](NOTICE.md) for what is vendored and under what terms, chiefly an audio-only fork of [scrcpy](https://github.com/Genymobile/scrcpy)'s server in `shellserver/`, whose changes are listed in [shellserver/PATCHES.md](shellserver/PATCHES.md).

<sub>Based on the open-source project [JemRec](https://github.com/jemcik/JemRec) by jemcik (Apache-2.0).</sub>
