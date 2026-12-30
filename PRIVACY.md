# Privacy

AyraGram has no server of its own, and it adds no statistics or ads to Telegram's app.

This page describes what AyraGram adds. Telegram has its own
[privacy policy](https://telegram.org/privacy) for your account and messages.

## What is stored on your phone

Everything is in the private storage of the app. Other apps cannot read it on a normal phone.

| Data | File | Protection |
| --- | --- | --- |
| Settings, ghost rules, filters, snoozes and the list of locked chats | `ayragram.xml` | Not encrypted |
| Your Chat Lock PIN | `ayragram.xml` | Stored as a salted hash |
| Kept deleted and edited messages, if turned on | `ayra_history.db` and Telegram's own database | Not encrypted |
| What Local Premium keeps, such as pinned chats, folders, tags and stickers | `ayra_premium.xml` | Not encrypted |
| The newest update that was found | `ayra_update.xml` | Not encrypted |

## Which other services are contacted

Your messages, calls and files go through Telegram, as in any Telegram app.

| Service | When | What it gets | How to avoid it |
| --- | --- | --- | --- |
| GitHub | Up to every 10 minutes while you use the app | A question for the newest version | Turn off **Check by itself** under **Updates** |
| Google Firebase | A notification arrives | Notifications that Telegram sends to your phone | Use a phone without Google services |
| Google Translate | You turn on **Translate with Google** and translate | The text to translate | Leave it off, which is the default |
| Yandex Translate | You turn on **Translate with Yandex** and translate | The text to translate | Leave it off, which is the default |
| Apple | You play music without a cover. Telegram's own app does this too | Artist and title | Turn on **Don't look up music covers** |

These services also see your internet address, like any website you visit.

If you turn on **Better link previews**, links to X, TikTok, Reddit and Instagram that you send are
changed to other websites. The people who open them visit those websites. It is off by default.

Links, bots and mini apps you open can contact their own websites. Telegram's own features, such as
maps, use the same services as in the official app.

## Permissions

AyraGram does not ask for permission to send SMS or to read your call log. When you log in with a
call, you type the code yourself.

## Other people's privacy

Keeping deleted messages keeps things that others wanted to remove. Please be considerate, and
follow the laws where you live.

## Remove your data

Log out in the app and uninstall it. To delete your Telegram account, use Telegram's own
[account page](https://my.telegram.org/auth?to=delete).
