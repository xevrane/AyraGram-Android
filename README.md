# AyraGram for Android

An unofficial, open source Telegram app for Android with a calm purple design. It uses your
normal Telegram account and Telegram's own servers, so your chats are the same everywhere.

There is also [AyraGram for Windows](https://github.com/xevrane/AyraGram).

![Start pages](docs/start-pages.png)

![Chats and settings](docs/look.png)

## Status

This is an early version, based on Telegram for Android 13.4.6. APKs are on the releases page, and the app looks there for updates.

| | |
| --- | --- |
| Done | Purple light and dark themes, start pages, six cat app icons and the features below |
| Tested | The features below with made-up chats, on a virtual phone without internet |
| Not tested yet | Login, real chats, media and calls, on a real phone |

Notifications may arrive late or not at all while the app is closed. They need a Firebase
project, see [step 4](#build-from-source).

AyraGram installs next to the official Telegram app and does not replace it. It needs
Android 6 or newer.

## Features

Open **Settings > AyraGram Preferences**, or **AyraGram** in the menu of a chat.

- **Ghost mode** hides that you read, type, watch stories or are online. Use it everywhere, in one
  chat, for a while or at set hours. **Read but not told** lists what you read secretly.
- **Chat Lock** puts a PIN on single chats. It hides them in the app, it is not encryption.
- **Snooze** takes a chat out of the list and brings it back by itself.
- **Quick jump** finds chats, settings and actions in one box.
- **Catch me up** shows replies, polls, liked messages, media and links of a busy chat, without
  marking anything as read.
- **Waiting for you** lists people who wrote last and got no answer.
- **Message history** keeps messages that others delete or edit. It is off by default, and the
  copies on your phone are not encrypted.
- **Filters** hide messages by word or regular expression, and **shadow ban** hides one person.
- **Message Shot** makes a picture of a message or of the screen.
- **Smaller things**: quiet hours, ask before sending stickers, GIFs or voice messages, hide ads,
  stories or reactions, seconds in times, message details, IDs and account age, better link
  previews, Google translation, photo corners, animation speed, and a backup of your settings.

Everything is kept on your phone only. Google translation is off by default and sends the text
to Google when you turn it on.

## Build from source

You need JDK 21, Android SDK 36, Android NDK 27.2.12479018 and Git. On Windows, run the
commands in Git Bash and keep the folder path short.

1. Get the code with its libraries:

   ```bash
   git clone --recursive --shallow-submodules https://github.com/xevrane/AyraGram-Android.git
   cd AyraGram-Android
   ```

2. Get your own free API ID and hash from
   [my.telegram.org](https://core.telegram.org/api/obtaining_api_id).
3. Make a file named `local.properties` in the main folder. Git ignores it, so your keys stay
   private.

   ```properties
   sdk.dir=/path/to/Android/Sdk
   AYRA_API_ID=12345
   AYRA_API_HASH=your_api_hash
   ```

4. Optional, for notifications: make a [Firebase](https://console.firebase.google.com/) project
   with the app ID `com.ayragram.app`, and replace
   `TMessagesProj_AppStandalone/google-services.json` with your own file.
5. Build a test version. The first build takes a while.

   ```bash
   bash gradlew :TMessagesProj_AppStandalone:assembleAfatDebug
   ```

To build a version to share, use your own signing key. `ayraSigning()` in
[build.gradle](TMessagesProj_AppStandalone/build.gradle) shows how `AYRA_SIGNING` in
`local.properties` points to it. Never publish that key or its passwords.

```bash
bash gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone -PAYRA_ABI=arm64-v8a
```

## Contributing

Bug reports and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Disclaimer

AyraGram is an independent project. It is not made, endorsed or supported by Telegram, and it
comes without any warranty.

## Licence and credits

AyraGram is free software under the [GNU GPL v2](LICENSE). It is a changed version of
[Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android). See
[NOTICE.md](NOTICE.md).
