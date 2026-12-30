# Questions and answers

### Is AyraGram made by Telegram?

No. It is an independent project that uses Telegram's public API and servers.

### Can my account be banned for using it?

Nobody can promise that it is safe. Telegram allows other apps, but features such as ghost mode,
keeping deleted messages and hiding ads may go against its
[API terms](https://core.telegram.org/api/terms). They are your choice and your risk.

### Where can I download it?

Only from the [releases page](https://github.com/xevrane/AyraGram-Android/releases/latest). Do not
trust copies from other websites. You can also [build it yourself](building.md).

### Why does Android warn me about the APK?

Android warns about every app that does not come from an app store. Check that you got the file
from the releases page.

### Can I keep the normal Telegram app?

Yes. Both apps work next to each other with the same account.

### How does it update?

The app looks for a new version on GitHub, downloads it when you agree and opens Android's
installer. Your login and settings stay. The first time, Android asks you to allow AyraGram to
install apps.

### The app says it can't be installed

- An AyraGram you built yourself has another signature. Remove it first. This also logs you out.
- The ready-made file is only for 64-bit ARM phones. For others, [build it yourself](building.md).

### Why is it slower on the first day?

Android prepares new apps for speed overnight, while the phone charges.

### Notifications don't arrive

Check that notifications for AyraGram are on in Android's settings, and let the app work in the
background. Some phones stop apps to save battery. A version you built yourself also needs
[your own Firebase project](building.md#notifications).

### I forgot my Chat Lock PIN

Log out of that account in AyraGram and log in again. That removes its locks. Have another device
with Telegram ready, because you need a new login code.

### Does Local Premium give me Telegram Premium?

No. It gives you the Premium features that a phone can do by itself, and most of them only you can
see. Telegram's servers still treat you as a normal account. See the
[list of features](features.md#local-premium).

### Why do I have to type the code when Telegram calls me?

AyraGram can't see your calls, so that it doesn't need access to your call log. Tap **Get the code
another way** if the call doesn't arrive.

### Do my locks, snoozes and settings appear on my computer?

No. They stay on the phone where you set them. You can move your settings to another phone with
**Copy my settings** and **Load settings**.

### Is there a version for iPhone?

No. There are versions for Android and
[Windows](https://github.com/xevrane/AyraGram).
