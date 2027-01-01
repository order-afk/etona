<p align="right"><a href="README.md">Türkçe</a> | English</p>

<p align="center"><img src="docs/images/logo.svg" width="88" height="88" alt="Etona icon: an old wooden television with a lace cloth on top"></p>

<h1 align="center">Etona</h1>

<p align="center">A simple live TV app for Turkish channels, on phones, tablets and televisions.<br>Free, without ads or an account.</p>

<p align="center">
  <a href="https://github.com/order-afk/etona/releases/latest"><img src="docs/images/en/download.svg" height="64" alt="Download the APK: Android 8.0 or later, free"></a>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/en/showcase-dark.png">
    <img src="docs/images/en/showcase-light.png" width="840" alt="A channel in full screen on a television, with its name and the progress of the program below; beside it, channel cards on a phone">
  </picture>
  <br>
  <sub>These are the app's own screens. Channel and program names are made up, and a drawn landscape stands in for the broadcast.</sub>
</p>

<p align="center">
  <a href="https://github.com/order-afk/etona/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/order-afk/etona?style=flat&label=release&labelColor=1E1E1E&color=0B3D91"></a>
  <img alt="Android 8.0 or later" src="https://img.shields.io/badge/Android-8.0%2B-0B3D91?style=flat&labelColor=1E1E1E">
  <img alt="Google services are not needed" src="https://img.shields.io/badge/Google%20services-not%20needed-0B3D91?style=flat&labelColor=1E1E1E">
  <img alt="No ads" src="https://img.shields.io/badge/ads-none-0B3D91?style=flat&labelColor=1E1E1E">
  <a href="LICENSE"><img alt="License: GPL-3.0 or later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-0B3D91?style=flat&labelColor=1E1E1E"></a>
</p>

<p align="center">
  <a href="#on-a-television">On a television</a> |
  <a href="#on-a-phone-or-tablet">On a phone or tablet</a> |
  <a href="#features">Features</a> |
  <a href="#installation">Installation</a> |
  <a href="#common-questions">Common questions</a> |
  <a href="#help-and-contributing">Help</a> |
  <a href="#development">Development</a>
</p>

## Why Etona?

Etona was made so that older family members can watch television without asking anyone for help.

- **It starts with the picture.** On a television, the channel you watched last opens in full screen. There is no home
  menu in between.
- **Text and buttons are large.** The playback buttons carry their name as well as an icon. The light and the dark theme
  both have high contrast.
- **It deals with interruptions itself.** If a source does not answer and the channel has a backup, Etona switches to it.
- **It asks nothing of you.** No account, no ads, no usage tracking. It has two permissions: to use the internet, and to
  see whether there is a connection.
- **It runs on older devices.** It is tuned for tablets and TV boxes with 2 GB of memory.

## On a television

Everything works with the arrow keys of the remote:

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/en/remote-dark.png">
    <img src="docs/images/en/remote-light.png" width="760" alt="Keys of the remote. Up arrow: next channel. Down arrow: previous channel. OK or left arrow: channel list and search. Right arrow: menu. Back key twice: exit.">
  </picture>
</p>

In the channel list, the right arrow opens the schedule of the channel you are on:

<p align="center"><img src="docs/images/en/tv-schedule.png" width="840" alt="On a television: the channel list on the left, and beside it the schedule of the selected channel with times"></p>

<table>
  <tr>
    <th width="50%">Search</th>
    <th width="50%">Menu</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/en/tv-search.png" width="400" alt="Search on a television: large letter keys on the left, the channels found on the right"></td>
    <td align="center"><img src="docs/images/en/tv-menu.png" width="400" alt="Menu on a television: pause, sound, quality, picture, favorite, theme and settings"></td>
  </tr>
  <tr>
    <td valign="top">Etona has its own letter keys, so Android's keyboard does not open.</td>
    <td valign="top">Pause, sound, quality, picture shape, favorites and theme are in one place.</td>
  </tr>
</table>

Play/pause and mute keys work too, if the remote has them. Some boxes do not pass the mute key on to apps; the menu can
turn the sound off there.

## On a phone or tablet

<table>
  <tr>
    <th width="50%">Channels and search</th>
    <th width="50%">Player</th>
  </tr>
  <tr>
    <td align="center">
      <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/en/home-dark.png"><img src="docs/images/en/home-light.png" width="188" alt="Channel cards with the name and the current program, categories above them"></picture>
      <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/en/search-dark.png"><img src="docs/images/en/search-light.png" width="188" alt="“cocuk” in the search field, and below it two channels with Çocuk in their name"></picture>
    </td>
    <td align="center">
      <img src="docs/images/en/player.png" width="188" alt="Player on an upright phone: Full screen in the corner of the picture, five large buttons at the bottom">
      <img src="docs/images/en/picture.png" width="188" alt="Panel for picture and quality: Fit, Fill, Stretch and the quality levels">
    </td>
  </tr>
  <tr>
    <td valign="top">Channels are sorted into categories, with one for your favorites. Typing “cocuk” is enough to find “Çocuk”; capitals and Turkish letters are not needed.</td>
    <td valign="top">Five large buttons at the bottom, star and gear at the top. The star adds the channel to your favorites, the gear opens picture shape and quality.</td>
  </tr>
</table>

<table>
  <tr>
    <th width="58%">Full screen</th>
    <th width="42%">Tablet</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/en/fullscreen.png" width="460" alt="Large picture on a phone turned sideways, with the button Shrink in the corner"></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/en/tablet-dark.png"><img src="docs/images/en/tablet-light.png" width="330" alt="Four columns of channel cards on a tablet"></picture></td>
  </tr>
  <tr>
    <td valign="top">Turns the picture sideways and enlarges it, even if the phone's rotation is locked. <b>Shrink</b> turns it back.</td>
    <td valign="top">Three columns upright, four sideways.</td>
  </tr>
</table>

## Features

| Feature | What it does |
|---|---|
| **Channels** | More than 50 channels come with the app. The list updates itself over the internet; without a connection, the last download is used. |
| **Backup sources** | Moves on to the next backup when a source fails, and gives up on a silent one after 8 seconds. Repeats an unanswered request first. Not every channel has a backup: the only or last source gets 20 seconds. |
| **Schedule** | Shows the current and the next program, on a television the next 24 hours. Some channels have no program data. |
| **Search** | Capitals, Turkish letters, spaces and punctuation make no difference. It knows former names too: “fox” finds NOW. |
| **Pause** | Uses no data while paused. Playback goes on live; there is no rewinding or recording. |
| **Sound** | Mutes only Etona and leaves the volume of the device alone. |
| **Picture** | Fit, Fill or Stretch. |
| **Quality** | Chosen by screen, memory and connection, or by you. At most 1080p on a television and 1440p on phones and tablets. |
| **Theme** | Light, dark, or as set on the device. |
| **Language** | English or Turkish. The names of channels and programs stay as they are. |
| **Ease of use** | Favorites Only (My Channels), Large View, Audio Boost (+6 dB), corner clock, auto-playing the last channel on launch on phones/tablets, a top-right Close button, and TV remote `1–9` keys for your first 9 favorites. |
| **Your own list** | Channels from an M3U address appear in the category “External”. |

## Installation

Etona is available only as an APK file from [GitHub Releases](https://github.com/order-afk/etona/releases). It is not on
Google Play or F-Droid.

### Phone and tablet

1. On the device, open the page of the [latest release](https://github.com/order-afk/etona/releases/latest) and tap
   `Etona-v….apk` under **Assets**.
2. Open the downloaded file. The first time, Android asks for permission: turn on **Allow from this source** and go back.
3. Tap **Install**.

### TV box

**With a USB stick:** Copy the APK to the stick, plug it into the box and open the file from the file manager of the box.

**From a computer:** In the settings of the box, press the build number 7 times to unlock the developer options, and turn on
USB debugging there. Then, on the computer, in the folder with the APK:

```bash
adb connect BOX_IP_ADDRESS:5555
adb install -r Etona-v*.apk
```

### Updating

Etona does not update itself. Install the APK of the new version in the same way; favorites and settings are kept.

<details>
<summary><b>Verify the download</b></summary>

<br>

Download the `.sha256` file with the same name as well. With both in the same folder:

| System | Command |
|---|---|
| Linux | `sha256sum -c Etona-v*.apk.sha256` |
| macOS | `shasum -a 256 -c Etona-v*.apk.sha256` |
| Windows | Compare the output of `certutil -hashfile FILE.apk SHA256` with the value in the `.sha256` file |

</details>

<details>
<summary><b>Coming from Sade TV (1.1.0 and older)</b></summary>

<br>

To Android, Etona is a separate app, and it installs next to Sade TV. Favorites and settings do not move over. Set them up
again in Etona, then remove Sade TV.

</details>

## Common questions

**A channel does not open. What can I do?**<br>
If the app says “This channel is not answering right now”, it has tried every source of the channel. Press **Try Again** a
little later. Some broadcasters do not allow viewing from outside Türkiye.

**The television shows the phone screens, or the phone shows the television screens. How do I fix it?**<br>
Open **Settings**, and under **Interface Mode** choose **TV Box** or **Tablet and Phone**.

**The app is in Turkish. How do I switch to English?**<br>
Open the settings: the gear on a phone or tablet, or the right arrow and then **Ayarlar** on a television. Choose **English**
in the first section, **Dil / Language**. A new installation is in English by itself if the device is.

**How do I add my own channel list?**<br>
Open **Settings**, and under **External Channel List (M3U)** turn on **Use the external list**. Then enter the address of the
list in the field below and save it.

**Do I have to update the app when the address of a channel changes?**<br>
No. The channel list has a repository of its own, [etona-data](https://github.com/order-afk/etona-data). Once it is corrected
there, the app fetches the new list by itself.

## Help and contributing

- **For a bug, an idea, or a channel that has not opened for days,**
  [open an issue on GitHub](https://github.com/order-afk/etona/issues/new) (needs a free account). Give the model of your
  device, its Android version and the version of Etona, which is on Android's app info screen.
- **Everybody can read issues.** Do not add the address of your external list: it can contain your user name and password.
- **To add or correct a channel,** follow the [steps in etona-data](https://github.com/order-afk/etona-data#katkı) (in
  Turkish).
- **Before contributing code,** read [SPEC.md](SPEC.md). Changes have to pass `./scripts/qa-gate.sh`.

## Development

Kotlin, Jetpack Compose, Compose for TV, Media3 ExoPlayer, Room and DataStore. You need JDK 17 or later and the Android SDK,
with its path in `ANDROID_HOME`.

| Task | Command |
|---|---|
| Debug APK | `./gradlew assembleDebug` |
| Tests, lint, the shrunk release APK and its checks | `./scripts/qa-gate.sh` |

`qa-gate.sh` also checks the release APK for its permissions, the absence of Google services, the launcher entries for phone
and TV, and the size limit of 4 MiB. Without a signing key, the APK is built unsigned.

The pictures on this page are drawn from the screens of the app. To redraw them after a change of the interface:

```bash
ETONA_IMAGES="$PWD/docs/images" ./gradlew testDebugUnitTest --tests '*ReadmeImages' --rerun
```

- [SPEC.md](SPEC.md): technical specification
- [docs/SIDELOAD_CHECKLIST.md](docs/SIDELOAD_CHECKLIST.md): signing, publishing a release, and testing on devices
- [etona-data](https://github.com/order-afk/etona-data): the channel list

The application ID is `app.etona`. The code keeps the package `com.orderafk.sadetv` on purpose; it comes from the app's
former name.

## Legal notice

- Etona is a player. It does not host or rebroadcast anything. Streams open directly from the third-party addresses in the
  list; whether they are available is not guaranteed and can depend on the country.
- Channel names, logos and broadcasts belong to their owners and are not covered by Etona's license.
- Etona has no official connection to the broadcasters. You are responsible for the lawful use of any external list you add.
- The channel list is downloaded over HTTPS only. Streams, program data and external lists may use HTTP addresses.

## License

Copyright (C) 2026 order-afk

Etona is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License** as
published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version
(**`GPL-3.0-or-later`**). It is distributed in the hope that it will be useful, but **without any warranty**. Full text:
[LICENSE](LICENSE).
