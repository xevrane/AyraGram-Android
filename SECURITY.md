# Security policy

## Supported versions

Only the [newest release](https://github.com/xevrane/AyraGram-Android/releases/latest) and the
newest code on the `main` branch get security fixes.

## Report a problem

**Please do not open a public issue for a security problem.**

Use GitHub's private form:
[Report a vulnerability](https://github.com/xevrane/AyraGram-Android/security/advisories/new).

If the form is not available, open an issue that only says you want to report a security problem,
without any details, and wait for a private way to send them.

Please include:

- what an attacker could do
- the steps to repeat it
- your AyraGram version, phone model and Android version

Never send your login code, `api_hash`, signing keys or private chats.

This is a small project, so there is no fixed response time and no bug bounty. Please allow time
for a fix before you publish the details.

## Where to report

- **AyraGram's own code**, such as Chat Lock, ghost mode, filters or the updater: report it here.
- **Telegram's servers, protocol or official apps:** write to security@telegram.org.

If you are not sure, report it here.

## Known limits

These are how the features work today, not bugs:

- **Chat Lock is not encryption.** It hides chats inside the app from someone who is using your
  phone. Your other devices do not know about it.
- **Kept deleted and edited messages are not encrypted.** They are in the private storage of the
  app.
