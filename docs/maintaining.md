# Maintaining AyraGram

How changes reach `main`, and how a new version is released.

## Rules for `main`

Changes should arrive as pull requests that:

- pass the **repository** and **compile** checks
- have no open review comments
- are merged with **Squash and merge**, so that each change is one commit

[`.github/rulesets`](../.github/rulesets) has these rules as files. GitHub does not read them by
itself. Import them once in **Settings > Rules > Rulesets > New ruleset > Import a ruleset**. After
that, nobody can push straight to `main`, and release tags can't be moved or deleted.

## Review a pull request

1. Check that it does one thing and that the description is clear.
2. Read every changed file. Look closely at `.github`, Gradle files, `buildSrc` and submodules,
   because they can run code on other computers.
3. Build it and try it, if it changes the app.
4. Add a label. Labels sort the release notes.
5. Merge it with **Squash and merge**.

## Release a new version

1. Raise `APP_VERSION_CODE` in [gradle.properties](../gradle.properties). It must go up every time,
   or phones will not accept the update.
2. Add the version and build to [CHANGELOG.md](../CHANGELOG.md), and merge both to `main`.
3. Build that exact commit as [a version to share](building.md#a-version-to-share), with the same
   signing key as always.
4. Name the file `AyraGram-<version>-<build>-<processor>.apk`, for example
   `AyraGram-13.4.6-7422-arm64.apk`. The updater looks for this name.
5. Install it over the last release and check that login, chats and settings are still there.
6. Create a release with a tag such as `v13.4.6-7422`. Add the file and its SHA-256 checksum.
   Don't mark it as a pre-release, because the app would not find it.
7. Check for updates in the last release of the app, and install the new one from there.

**Keep a safe copy of the signing key.** Without it, nobody can update to a new version.

## Add a new Telegram version

1. Get the new code from
   [Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android).
2. Apply the changes between the version named in [NOTICE.md](../NOTICE.md) and the new one on a
   branch, and resolve the conflicts.
3. Search for `Ayra` in the changed classes to see that every call is still there.
4. Update the version in `gradle.properties`, `NOTICE.md` and the README, and test everything.
