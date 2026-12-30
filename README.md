<div align="center">
  <img src="docs/banner.png" alt="AyraGram for Android, a smooth and private Telegram app">
  <br><br>
  <p>
    <a href="https://github.com/xevrane/AyraGram-Android/releases/latest"><img src="https://img.shields.io/github/v/release/xevrane/AyraGram-Android?label=release&color=8b6cf0" alt="Newest release"></a>
    <a href="https://github.com/xevrane/AyraGram-Android/releases"><img src="https://img.shields.io/github/downloads/xevrane/AyraGram-Android/total?color=8b6cf0" alt="Downloads"></a>
    <a href="#star-history"><img src="https://img.shields.io/github/stars/xevrane/AyraGram-Android?style=flat&color=8b6cf0" alt="Stars"></a>
    <a href="https://github.com/xevrane/AyraGram-Android/actions/workflows/checks.yml"><img src="https://github.com/xevrane/AyraGram-Android/actions/workflows/checks.yml/badge.svg?branch=main" alt="Checks"></a>
    <a href="https://github.com/xevrane/AyraGram-Android/actions/workflows/compile.yml"><img src="https://github.com/xevrane/AyraGram-Android/actions/workflows/compile.yml/badge.svg?branch=main" alt="Compile"></a>
    <br>
    <img src="https://img.shields.io/badge/Android-6.0%2B-8b6cf0?logo=android&logoColor=white" alt="Android 6.0 or newer">
    <img src="https://img.shields.io/badge/based%20on-Telegram%2013.4.6-8b6cf0?logo=telegram&logoColor=white" alt="Based on Telegram 13.4.6">
    <a href="LICENSE"><img src="https://img.shields.io/badge/licence-GPLv2-8b6cf0" alt="Licence: GPLv2"></a>
  </p>
  <p>
    <a href="#download">Download</a> ·
    <a href="#features">Features</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#privacy-and-security">Privacy</a> ·
    <a href="#build-from-source">Build</a> ·
    <a href="#questions">Questions</a> ·
    <a href="#contributing">Contributing</a>
  </p>
</div>

AyraGram is a free, open source Telegram app for Android. It uses your normal Telegram account
and Telegram's own servers, so your chats are the same everywhere. It adds ghost mode, locks for
single chats, tools for busy chats and a calm purple design.

Looking for the computer version? Get [AyraGram for Windows](https://github.com/xevrane/AyraGram).

<details>
<summary><b>Table of contents</b></summary>

- [Download](#download)
- [AyraGram and Telegram](#ayragram-and-telegram)
- [Screenshots](#screenshots)
- [Features](#features)
- [Android and Windows](#android-and-windows)
- [Speed](#speed)
- [Tests](#tests)
- [Privacy and security](#privacy-and-security)
- [Build from source](#build-from-source)
- [Project structure](#project-structure)
- [Questions](#questions)
- [Guides](#guides)
- [Contributing](#contributing)
- [Star history](#star-history)
- [Disclaimer](#disclaimer)
- [Licence and credits](#licence-and-credits)

</details>

## Download

**[Download the newest version](https://github.com/xevrane/AyraGram-Android/releases/latest)**

1. Download the file that ends in `arm64.apk` and open it on your phone.
2. Android asks whether your browser may install apps. Allow it.
3. Open AyraGram and log in with your phone number.

| | |
| --- | --- |
| Android | 6.0 or newer |
| Processor | 64-bit ARM (`arm64`), as in nearly all newer phones |
| Next to Telegram | Yes. AyraGram installs as its own app and replaces nothing |
| Updates | Inside the app. AyraGram tells you when there is a new version |

## AyraGram and Telegram

| | Telegram | AyraGram |
| --- | :---: | :---: |
| Your chats, groups, channels, bots, folders and stickers | ✅ | ✅ |
| Voice, video and group calls | ✅ | ✅ |
| Secret chats | ✅ | ✅ |
| Ghost mode, for everything or for one chat | – | ✅ |
| PIN for single chats | – | ✅ |
| Summary of what matters in a busy chat | – | ✅ |
| List of people you have not answered | – | ✅ |
| Hide a chat and let it come back later | – | ✅ |
| Jump to any chat, setting or action from one box | – | ✅ |
| Keep deleted and edited messages | – | ✅ |
| Hide messages by word, or from one person | – | ✅ |
| Folder tags, more pinned chats and tags in Saved Messages | Premium | ✅ on your phone |
| Headings, lists and tables in messages | Premium | ✅ as neat text |
| Picture of a message with Message Shot | – | ✅ |
| Quiet hours without sounds and pop-ups | – | ✅ |
| Hide the app from recordings and screenshots | – | ✅ |
| Ask before a sticker, GIF or voice message is sent | – | ✅ |
| No ads in channels | Premium | ✅ |
| Official support from Telegram | ✅ | – |

## Screenshots

The people and messages in all pictures are made up.

| Chats | Preferences | Ghost mode | Catch me up |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/chats.png" width="200" alt="Chat list in the dark theme"> | <img src="docs/screenshots/preferences.png" width="200" alt="AyraGram Preferences"> | <img src="docs/screenshots/ghost.png" width="200" alt="Ghost mode settings"> | <img src="docs/screenshots/catch-me-up.png" width="200" alt="Catch me up"> |

| Light theme | Quick jump | Waiting for you | Snooze |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/chat-light.png" width="200" alt="A chat in the light theme"> | <img src="docs/screenshots/quick-jump.png" width="200" alt="Quick jump"> | <img src="docs/screenshots/waiting.png" width="200" alt="Waiting for you"> | <img src="docs/screenshots/snooze.png" width="200" alt="Snooze"> |

## Features

Every feature has a switch in **Settings > AyraGram Preferences**. The tools for one chat are
under **AyraGram** in the menu of that chat. The [feature guide](docs/features.md) shows where
everything is.

### Ghost mode

- Three easy modes: **Off**, **Quiet** and **Full ghost**, or your own mix
- Hides that you read, type, watch stories or are online
- A rule for every chat: always hidden, never hidden, or like the others
- A timer, for a while or every day at set hours
- **Read but not told** lists the chats you read secretly, with a button to send the read tick
- A warning before a reply gives you away
- The same settings for all accounts, or separate ones

### Local Premium

- **Premium emoji** that people with AyraGram see too
- **Headings, lists and tables** that arrive as neat normal text
- More pinned chats and folders, and coloured **folder tags**
- **Tags in Saved Messages**, and up to 200 more stickers
- Colours, a star or an emoji for your own name, on your own screen

It is not Telegram Premium, and it can't unlock what Telegram's servers check. Off by default.

### Chat Lock

- A 4-digit PIN on single chats
- Hides the name, photo and messages in the chat list, search and notifications
- Locks again when you have been away for 5 minutes

Chat Lock hides chats in the app. It is not encryption.

### Keep up with busy chats

| Feature | What it does |
| --- | --- |
| **Catch me up** | Shows replies to you, polls, the most liked messages, media and links of a busy chat, without marking anything as read |
| **Waiting for you** | Lists people who wrote last and got no answer from you |
| **Snooze** | Takes a chat out of the list and brings it back by itself at the time you choose |
| **Quick jump** | Finds chats, settings and actions in one box |

### Message history and filters

- Keep messages that others delete, and earlier versions of edited ones. Off by default
- **Edit history** shows every earlier version of a message
- Delete everything that was kept with one button
- Hide messages by word or regular expression, in every chat or only in one
- **Shadow ban** hides one person's messages without blocking them
- Hide what blocked people write in groups
- Copy your rules and share them with friends

### Design

- A calm purple style in dark and light, with new start pages
- Six cat app icons
- Bubbles without tails, and three fonts for code
- Hide the All Chats tab, or the counters on folders
- Photo corners from square to circle
- Animation speed from slowest to fastest, and buttons that give in when you press them

<details>
<summary><b>More tools</b></summary>

- **Message Shot** makes a picture of one message or of the screen
- **Repeat** a message, and find all **messages from one person** in a group
- **Your own message menu** with only what you use
- **Quiet hours** without sounds and pop-ups. Calls still ring
- **Hide the app from recordings** and screenshots
- **Ask before sending** stickers, GIFs, voice messages and round videos
- **Hide** ads, stories, and reactions in channels, groups or private chats
- **Message details**, IDs, and the estimated age of an account
- **Seconds** in message times
- **Better link previews** for X, TikTok, Reddit and Instagram. Off by default
- **Google or Yandex translation** as a choice. Off by default
- **Backup** of your AyraGram settings as text

</details>

## Android and Windows

Your chats are the same in both apps. AyraGram's own settings are separate.

| Feature | Android | Windows |
| --- | :---: | :---: |
| Ghost mode with timers and a rule for each chat | ✅ | ✅ |
| Chat Lock, a PIN for single chats | ✅ | ✅ |
| Quick jump, Catch me up, Waiting for you and Snooze | ✅ | ✅ |
| Keep deleted messages and earlier versions of edited ones | ✅ | ✅ |
| Message filters and shadow ban | ✅ | ✅ |
| Hide ads, stories and reactions | ✅ | ✅ |
| Quiet hours, Message Shot, message details and IDs | ✅ | ✅ |
| Hide the app from recordings | ✅ | ✅ |
| Backup of your settings, and updates inside the app | ✅ | ✅ |
| Local Premium | ✅ | ✅ |
| Repeat a message, and messages from one person | ✅ | ✅ |
| Two chats side by side | – | ✅ |
| Organised Saved Messages | – | ✅ |
| New voice and music player, viewer and call screens | – | ✅ |
| Compact chat list, your own font and message width | – | ✅ |

## Speed

- Pictures are prepared on up to three processor cores at the same time
- Twice as many small files, such as profile photos and gifts, load at once
- Phones with more memory keep more pictures ready
- The native code is built for speed instead of small size
- A startup profile helps the first scrolls run smoothly

Preparing 120 profile photos took 136 ms instead of 233 ms on a virtual phone. Your numbers will
differ.

The first day after an install can feel slower. Android prepares new apps for speed overnight,
while the phone charges.

## Tests

| Test | Result |
| --- | --- |
| 48 automatic feature tests: ghost mode, Local Premium, Chat Lock, Snooze, history, filters and backup | Passed |
| Full update inside the app: login, chats and settings stay | Passed |
| Damaged update file: it is deleted and not installed | Passed |
| Everyday use on a real phone, with notifications | Passed |

The first three ran on a virtual phone with made-up chats. They run before a release and are not
part of this repository. After every change, GitHub also runs two checks:

- **Checks** looks for secret keys, broken links and damaged files
- **Compile** makes sure that all Java code compiles

## Privacy and security

- AyraGram has **no server of its own** and adds no statistics or ads
- Locks, snoozes, rules and kept messages stay on your phone
- AyraGram does **not ask to send SMS or to read your call log**
- Ghost mode, message history and translation services are off until you turn them on
- An update is only offered if the file is complete, and Android only installs it if it has
  AyraGram's signature

| Please know | |
| --- | --- |
| Chat Lock is not encryption | It hides chats in the app, but not from someone who can copy the app's files |
| Kept messages are not encrypted | They are in the private storage of the app |
| Some features contact other services | GitHub for updates, Google for notifications, and Apple for missing music covers |

[PRIVACY.md](PRIVACY.md) lists what is stored and which services are contacted. Found a security
problem? Please report it privately, as described in [SECURITY.md](SECURITY.md).

## Build from source

You need JDK 21, the Android SDK and NDK, and your own free
[Telegram API keys](https://core.telegram.org/api/obtaining_api_id).

```bash
git clone --recursive --shallow-submodules https://github.com/xevrane/AyraGram-Android.git
cd AyraGram-Android
# Put your keys into local.properties, as the guide shows
bash gradlew :TMessagesProj_AppStandalone:assembleAfatDebug
```

The [build guide](docs/building.md) explains every step, notifications, signing and common
problems.

## Project structure

```text
AyraGram-Android
├── TMessagesProj
│   ├── src/main/java
│   │   ├── com/ayragram          AyraGram's own features and settings
│   │   └── org/telegram          the Telegram app
│   ├── src/main/res              pictures, texts and icons
│   └── jni                       network, calls and media in C and C++
├── TMessagesProj_AppStandalone   the app that is built from it
├── docs                          guides and pictures
└── .github                       checks, forms and rules
```

[How the code is organised](docs/architecture.md) explains every class and where to start.

## Questions

<details>
<summary><b>Is this made by Telegram?</b></summary>

No. AyraGram is an independent project that uses Telegram's public API.

</details>

<details>
<summary><b>Can my account be banned?</b></summary>

Nobody can promise that it is safe. Telegram allows other apps, but some features may go against
its rules. See the [disclaimer](#disclaimer).

</details>

<details>
<summary><b>Can I keep the normal Telegram app?</b></summary>

Yes. Both apps work next to each other with the same account.

</details>

<details>
<summary><b>Why does Android warn me about the APK?</b></summary>

Android warns about every app that does not come from an app store. Check that you got the file
from the releases page of this repository.

</details>

<details>
<summary><b>I forgot my Chat Lock PIN</b></summary>

Log out of that account in AyraGram and log in again. That removes its locks.

</details>

<details>
<summary><b>Notifications don't arrive</b></summary>

Check that notifications for AyraGram are on in Android's settings, and let the app work in the
background. Some phones stop apps to save battery.

</details>

More answers are in the [FAQ](docs/faq.md). [SUPPORT.md](SUPPORT.md) shows where to get help.

## Guides

| Using the app | Working on it |
| --- | --- |
| [Features](docs/features.md) | [Build from source](docs/building.md) |
| [Questions and answers](docs/faq.md) | [How the code is organised](docs/architecture.md) |
| [Privacy](PRIVACY.md) | [Contributing](CONTRIBUTING.md) |
| [Getting help](SUPPORT.md) | [Maintaining and releasing](docs/maintaining.md) |

## Contributing

Bug reports, ideas and pull requests are welcome, also from beginners.

1. Look through the [open issues](https://github.com/xevrane/AyraGram-Android/issues), or
   [open a new one](https://github.com/xevrane/AyraGram-Android/issues/new/choose).
2. Read [CONTRIBUTING.md](CONTRIBUTING.md) before you change the code.
3. Run `python .github/check_repo.py`, then open a pull request.

Everyone here follows the [Code of Conduct](CODE_OF_CONDUCT.md). See what changed in the
[changelog](CHANGELOG.md).

## Star history

If you like AyraGram, a star helps other people find it.

<div align="center">
  <a href="https://star-history.com/#xevrane/AyraGram-Android&xevrane/AyraGram&Date">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=xevrane/AyraGram-Android%2Cxevrane/AyraGram&type=Date&theme=dark">
      <img src="https://api.star-history.com/svg?repos=xevrane/AyraGram-Android%2Cxevrane/AyraGram&type=Date" width="640" alt="Star history chart">
    </picture>
  </a>
</div>

## Disclaimer

AyraGram is not made, endorsed or supported by Telegram. Some features, such as ghost mode,
keeping deleted messages and hiding ads, are not in the official apps and may go against
Telegram's [API terms](https://core.telegram.org/api/terms). You use them at your own risk.
The app comes without any warranty, as the licence explains.

## Licence and credits

AyraGram is free software under the [GNU GPL v2](LICENSE). You may use, study, change and share
it. If you share a changed version, you must share its source code under the same licence.

It is a changed version of
[Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android). All projects it
builds on are credited in [NOTICE.md](NOTICE.md).

<div align="center">
  <br>
  <img src="docs/icon.png" width="56" alt="AyraGram cat">
  <p><a href="#download">Back to top</a></p>
</div>
