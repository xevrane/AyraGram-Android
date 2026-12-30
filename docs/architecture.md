# How the code is organised

AyraGram is based on Telegram for Android, a Java app with a C++ core. This page shows where to
start.

## Folders

| Folder | What is in it |
| --- | --- |
| `TMessagesProj/src/main/java/com/ayragram` | AyraGram's own features and settings |
| `TMessagesProj/src/main/java/org/telegram/ui` | Pages, chats, cells and menus |
| `TMessagesProj/src/main/java/org/telegram/messenger` | Messages, files, notifications and accounts |
| `TMessagesProj/src/main/java/org/telegram/tgnet` | Talking to Telegram's servers |
| `TMessagesProj/src/main/res` | Pictures, texts and icons |
| `TMessagesProj/src/main/assets` | Themes and other files |
| `TMessagesProj/jni` | Network, calls and media in C and C++ |
| `TMessagesProj_AppStandalone` | The app that is built and released, with the update windows |
| `TMessagesProj_Modules` | Video player, formulas and the Java side of calls |

The other `TMessagesProj_App...` folders belong to Telegram. AyraGram does not release them.

## AyraGram's own classes

| Class | What it does |
| --- | --- |
| `AyraConfig` | All switches and values |
| `AyraSettingsActivity` | AyraGram Preferences and the pages inside it |
| `AyraMenu` | Everything that AyraGram adds to menus, and small dialogs |
| `AyraGhost` | Ghost mode: decides what the other side may find out |
| `AyraPremium` | Local Premium: answers for the server, and what is kept on the phone |
| `AyraOwner` | The mark beside the name of the owner of AyraGram |
| `AyraLock`, `AyraPin` | Chat Lock and its PIN page |
| `AyraSnooze` | Snoozed chats |
| `AyraCatchUpActivity`, `AyraCatchBar` | Catch me up, and the bar that opens it |
| `AyraJumpActivity` | Quick jump |
| `AyraListActivity` | Lists such as Waiting for you and locked chats |
| `AyraHistory` | Kept deleted and edited messages |
| `AyraFilters` | Message filters and shadow ban |
| `AyraShot` | Message Shot |
| `AyraAbout` | ID and estimated age of an account or chat |
| `AyraCell` | The row that these pages use for chats and people |
| `AyraLinks` | Better link previews |
| `AyraTranslate` | Translation with Yandex |
| `AyraUpdater` | Updates from GitHub |
| `AyraSpeed` | How much of the phone is used to load pictures sooner |
| `AyraLook`, `AyraMotion`, `AyraCat`, `IntroArt` | Look, small motions and cat drawings |
| `AyraStrings` | Texts that Telegram's language packs must not replace |

## Where they meet Telegram's code

Telegram's classes call AyraGram's in single lines. Search for `Ayra` to find them all. The most
important places are:

| Telegram class | What AyraGram changes there |
| --- | --- |
| `ConnectionsManager`, `MessagesController` | Ghost mode, Local Premium, Snooze and message history |
| `NotificationsController` | Chat Lock, Snooze, filters and quiet hours |
| `ChatActivity`, `DialogsActivity` | Menus, Catch me up and filters |
| `ImageLoader`, `FileLoaderPriorityQueue` | Faster pictures |
| `ApplicationLoaderImpl`, `UpdateLayout` | Updates |

## Good to know

- Keep new code in `com/ayragram`, and Telegram's classes almost unchanged. Then a new Telegram
  version is easier to add.
- Add a switch with `flag("name", default)` in `AyraConfig`. Values stay in memory, so reading one
  is fast enough for drawing code.
- The interface runs on the main thread. Do slow work on `Utilities.globalQueue` and come back with
  `AndroidUtilities.runOnUIThread`.
- Don't create objects while drawing or scrolling.
- Use theme colours such as `Theme.key_windowBackgroundWhiteBlackText`, not fixed ones.
- AyraGram's texts are still written directly in the code, in English. Moving them to
  `strings.xml` so that they can be translated is a welcome contribution.
