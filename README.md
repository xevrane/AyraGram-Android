# AyraGram for Android

An unofficial, open source Telegram app for Android with a calm purple design. It uses your
normal Telegram account and Telegram's own servers, so your chats are the same everywhere.

There is also [AyraGram for Windows](https://github.com/xevrane/AyraGram).

![Start pages](docs/start-pages.png)

![Chats and settings](docs/look.png)

## Status

This is an early version, based on Telegram for Android 13.4.6. There is no download here yet.

| | |
| --- | --- |
| Done | Name, logo, purple light and dark themes, start pages and six cat app icons |
| Tested | Start pages, login page, settings and app icons, on a virtual phone |
| Not tested yet | Login, real chats, media and calls, on a real phone |
| Not included yet | Extra features of the Windows app, such as Ghost mode and Chat Lock |

Notifications may arrive late or not at all while the app is closed. They need a Firebase
project, see [step 4](#build-from-source).

AyraGram installs next to the official Telegram app and does not replace it. It needs
Android 6 or newer.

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
