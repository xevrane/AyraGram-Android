# Contributing

Thank you for helping. Beginners are welcome, and so are small changes.

## Report a problem or share an idea

Search the [issues](https://github.com/xevrane/AyraGram-Android/issues?q=is%3Aissue) first, then
[open a new one](https://github.com/xevrane/AyraGram-Android/issues/new/choose). Hide names, phone
numbers, chats and login codes in screenshots.

Do not post security problems in public. Follow the [security policy](SECURITY.md) instead.

## Change the code

1. For a large change, open an issue first, so that nobody works for nothing.
2. Fork the project and [build the app](docs/building.md).
3. Make a branch with one small, clear change.
4. Try it on a phone or virtual phone, in light and dark mode.
5. Run the quick check:

   ```bash
   python .github/check_repo.py
   ```

6. Open a pull request that says what changed and how you tested it.

GitHub then checks the files and compiles the Java code. A maintainer reads the change, may ask for
something, and merges it as one commit.

## Code style

- Put new code in `com/ayragram`, and keep changes to Telegram's own classes to single lines.
  [How the code is organised](docs/architecture.md) shows where things are.
- Use 4 spaces, and write like the code around it. Don't reformat lines you did not change.
- Give a new feature a switch in AyraGram Preferences. Anything that sends messages or
  links to another service must be off by default.
- Use theme colours. The brand colour is purple.
- Use short, plain words in the interface.
- Write commit titles that say what the change does, for example "Keep the PIN page above the
  keyboard".

## Never commit

`local.properties`, signing keys, passwords, your API hash, your own `google-services.json`, or
pictures of real chats.

## Licence

Your contribution is published under the [GNU GPL v2](LICENSE), like the rest of the project.
Everyone here follows the [Code of Conduct](CODE_OF_CONDUCT.md).
