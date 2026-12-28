# Build from source

You only need this if you want to change the code. Otherwise, use the
[ready-made download](https://github.com/xevrane/AyraGram-Android/releases/latest).

## What you need

| | |
| --- | --- |
| Tools | JDK 21, Git, Android SDK 36, Android NDK 27.2.12479018 and CMake 3.22.1 |
| Telegram keys | Your own free API ID and hash from [my.telegram.org](https://core.telegram.org/api/obtaining_api_id) |
| Notifications | Optional: your own free [Firebase](https://console.firebase.google.com/) project |

On Windows, run the commands in Git Bash and keep the folder path short.

## Steps

1. Get the code with its libraries.

   ```bash
   git clone --recursive --shallow-submodules https://github.com/xevrane/AyraGram-Android.git
   cd AyraGram-Android
   ```

2. Make a file named `local.properties` in the main folder. Git ignores it, so your keys stay
   private.

   ```properties
   sdk.dir=/path/to/Android/Sdk
   AYRA_API_ID=12345
   AYRA_API_HASH=your_api_hash
   ```

3. Build a test version. The first build takes a while, because it also builds the C++ code.

   ```bash
   bash gradlew :TMessagesProj_AppStandalone:assembleAfatDebug
   ```

To build only for your phone's processor, add `-PAYRA_ABI=arm64-v8a`. That is much faster.

## Only check the Java code

This needs no Telegram keys and only two of the libraries. The **Compile** check does the
same for every pull request.

```bash
git submodule update --init --depth 1 TMessagesProj_Modules/media TMessagesProj_Modules/jlatexmath
bash gradlew :TMessagesProj:compileDebugJavaWithJavac
```

## Notifications

Without your own Firebase project, messages may arrive late or not at all while the app is closed.

1. Add an Android app with the ID `com.ayragram.app` to your Firebase project.
2. Save its `google-services.json` as
   `TMessagesProj_AppStandalone/src/debug/google-services.json`. For a version to share, use
   `src/standalone` instead. Git ignores both.
3. Upload a service account key of the project at [my.telegram.org](https://my.telegram.org/apps),
   under **FCM credentials**. Never publish that key.

## A version to share

Use your own signing key. `ayraSigning()` in
[build.gradle](../TMessagesProj_AppStandalone/build.gradle) shows how `AYRA_SIGNING` in
`local.properties` points to it. Never publish that key or its passwords.

```bash
bash gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone -PAYRA_ABI=arm64-v8a
```

If you publish your own app, give it another name and app ID, and set your own update address with
`-PAYRA_UPDATE_URL=...`. Otherwise it looks for updates here.

## If the build stops

| Message | What helps |
| --- | --- |
| A file or folder in `jni` is missing | Run `git submodule update --init --recursive --depth 1` |
| `Java heap space`, or the computer runs out of memory | Close other programs, or build for one processor only |
| Path too long on Windows | Move the project to a short path, such as `C:\AyraGram` |
| You can't log in to the app you built | Check the API ID and hash in `local.properties` |
