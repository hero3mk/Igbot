![Replix](docs/banner.png)

# Replix

**An Instagram auto-reply bot that runs on your own phone.** No server, no dashboard, no password handed to a website: the app reads the messages, decides the answer, and sends it back through Instagram itself.

![version](https://img.shields.io/badge/version-2.8.12-2563eb?style=flat-square)
![android](https://img.shields.io/badge/Android-7.0%2B-3ddc84?style=flat-square)
![kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?style=flat-square)
![server](https://img.shields.io/badge/server-none-0f172a?style=flat-square)

بالعربي: Replix تطبيق أندرويد بيرد على رسايل إنستجرام بدالك، على الموبايل نفسه. مفيش سيرفر ومفيش باسورد بيتسلم لموقع. فيه ألعاب وقصة ومتجر نقاط، وبيتكلم 14 لغة، وكل شات بيختار لغته لوحده.

---

## What it is

Replix is an Android app for one job: answer Instagram messages for you, in the chat they came from, with the words you want. You give it rules (keywords, exact phrases, similar text, patterns, or a welcome message), and it replies with one of your texts, or plays a game with whoever wrote. It also knows a story with four chapters and seven endings, keeps points for the people who play, and can hand a message to an AI model of your choice when nothing else fits. Everything runs on the phone, and everything it knows is stored in the app.

## Read this first: two ways in, one of them is risky

There are two ways Replix can hear a message.

| Path | How it hears | Status |
|:--|:--|:--|
| **Notifications** (default) | Android hands the app the message text, and Replix replies with Instagram's own reply button | Recommended. Nothing to install, no login outside the app |
| **Screen reader** (optional) | Android's accessibility service reads the Instagram chat that is open on the screen | Works for busy groups where Instagram sends a count and no text. Only while that chat is open |
| **Termux bridge** (optional, off by default) | A Python script in Termux logs into the account with an unofficial library and asks the app for the reply | **Risky. Instagram flagged the bot account and locked it behind a password change on 2026-12-05.** Do not use it as the way in |

The bridge exists because Instagram sometimes never sends the text of a busy group at all. It works, and it is the reason this project has a warning at the top instead of a feature list. It is off unless you turn it on, it needs its own setup in Termux, and Instagram can lock the account for it. If you only want the bot to answer normal chats and games, you never need it.

## Screens

These are the app's own screens, drawn from its code at phone size (411x914dp, xxhdpi) by the render job in [`.github/workflows/shots.yml`](.github/workflows/shots.yml). How to make them again is in [`docs/screenshots/CAPTURE.md`](docs/screenshots/CAPTURE.md).

<!-- SCREENSHOT SLOT 1: docs/screenshots/01-home-ar.png -->
<!-- SCREENSHOT SLOT 1: docs/screenshots/01-home-en.png -->
<!-- SCREENSHOT SLOT 3: docs/screenshots/03-games-ar.png -->
<!-- SCREENSHOT SLOT 3: docs/screenshots/03-games-en.png -->
<!-- SCREENSHOT SLOT 4: docs/screenshots/04-playtest-ar.png -->
<!-- SCREENSHOT SLOT 4: docs/screenshots/04-playtest-en.png -->

| <img src="docs/screenshots/01-home-ar.png" width="380" alt="Home screen in Arabic: the status card with the main switch, today's messages and replies, the quick start list, and the floating bottom bar"> | <img src="docs/screenshots/01-home-en.png" width="380" alt="Home screen in English: the same status card, numbers and quick start list"> |
|:--:|:--:|
| Home, Arabic | Home, English |
| <img src="docs/screenshots/03-games-ar.png" width="380" alt="Games screen in Arabic: the game count, the enable switch, and every game with its command"> | <img src="docs/screenshots/03-games-en.png" width="380" alt="Games screen in English: the same list, with the commands in Latin"> |
| Games, Arabic | Games, English |
| <img src="docs/screenshots/04-playtest-ar.png" width="380" alt="Play test screen in Arabic: the player name field, a row of command chips, the conversation with the bot, and the command field at the bottom"> | <img src="docs/screenshots/04-playtest-en.png" width="380" alt="Play test screen in English: the same three parts, with the commands in Latin"> |
| Play test, Arabic | Play test, English |

## Try every game before you connect anything

Games has a card called **Play test inside the app**, and it is a chat with the bot that never leaves the phone. Type the same commands you would send on Instagram (`!g`, `!hm`, `!m`, `!s`) and the bot answers exactly as it would in a real chat: the same questions, the same points, the same endings, in the language you picked.

- No Instagram account, no notification access, no accessibility service. It works on a fresh install before anything is set up.
- A player name field, so you can play Mafia and the party quiz as several people, one name at a time.
- A row of chips for the commands you will use most, and a command field that stays left to right, so `!g` never flips to `g!` in an Arabic chat.
- Points you win there are real points. They land in the same store as the games played on Instagram, and they show on the leaderboard.

## Features

**Auto-reply rules**
- Seven ways to match: any message, keywords, exact phrase, similar text, pattern, regular expression, or a welcome rule for first-time contacts.
- One reply, all replies, or a random one, with a delay between them, and the option to cancel the other rules.
- Conditions: screen off, charging, silent mode, do not disturb, in a car.
- Time windows and weekdays, a probability, per-contact and per-chat limits, ignored lists, chained rules that fire one after another, and a pause switch.

**Games and the story**
- 30 entries in four groups: 14 solo (the Radio story is one of them), 12 group games and 4 quick commands, with 8 tools beside them.
- Solo: the Radio story, hangman, riddles, flags, memory, blackjack, word chain, number guess, trivia, scramble, math, rock paper scissors, tic tac toe, higher or lower.
- Group: mafia with roles and voting, a party quiz, a poll with a live count, letter bomb, truth or dare, would you rather, pick one, and player challenges.
- Elimination roulette, the group game: the bot picks a remaining player at random and mentions them, that player names who goes out, then the bot picks another remaining player, until one is left. The one who went out never gets the next turn. Only the player whose turn it is can eliminate somebody, decided by the sender id the app was given and never by what the message says. Everyone who joined gets a point, third gets 3, second 5, and the winner 8. The game needs a real sender id, so it runs only where the app receives one; a notification carries a display name and nothing else, so there it says so and does not start.
- Points, levels, a title shop, badges, a daily bonus, quests, and a leaderboard that stays on the phone.

**Language**
- Fourteen languages, listed below with their codes. The app follows the phone on first run, and Settings has a language section with a flag next to each name plus a **follow the phone** row that hands the choice back.
- Every chat picks its own reply language: an Arabic group and an English direct chat can run side by side, decided by `!l`.
- Arabic gets its own right-to-left layout, and a Latin command or handle inside an Arabic line is kept the right way round.

**Ways in**
- Notification replies that work with the Instagram app closed.
- The optional screen reader for busy groups (reads only the open Instagram chat, nothing else on the phone).

**Extras**
- Optional AI answers with your own Gemini or OpenAI key, model name included, off by default.
- Backup and restore of rules as a JSON file.
- A checkup screen that shows what the last notification contained and why a reply did or did not happen.
- An About screen with the version, the licence, and a developer row with three drawn brand marks: Instagram, TikTok and Discord.

### The fourteen languages

| Code | Language | Its own name | Flag in the picker |
|:--|:--|:--|:--:|
| `ar` | Arabic | العربية | 🇪🇬 |
| `en` | English | English | 🇬🇧 |
| `fr` | French | Français | 🇫🇷 |
| `es` | Spanish | Español | 🇪🇸 |
| `de` | German | Deutsch | 🇩🇪 |
| `pt` | Portuguese | Português | 🇵🇹 |
| `it` | Italian | Italiano | 🇮🇹 |
| `ru` | Russian | Русский | 🇷🇺 |
| `tr` | Turkish | Türkçe | 🇹🇷 |
| `hi` | Hindi | हिन्दी | 🇮🇳 |
| `id` | Indonesian | Indonesia | 🇮🇩 |
| `zh` | Chinese | 中文 | 🇨🇳 |
| `ja` | Japanese | 日本語 | 🇯🇵 |
| `ko` | Korean | 한국어 | 🇰🇷 |

`!l` in a chat sets that chat's reply language, and `!l` alone shows the one in use. It takes the code (`!l ko`), the English name (`!l korean`) or the name in the language itself (`!l 한국어`), and `!l ar` / `!l عربي` both work for Arabic. The other spellings of the command are `!lang`, `!language`, `!لغه` and `!لغة`. The bot's own messages follow it: menus, games, the story and the replies.

## What keeps it closed

Replix holds your rules, your points and, if you turn them on, an AI key and a bridge token. Four things keep that on the phone and out of a copy of the app.

- **Encrypted at rest.** The rules, the AI key and the bridge token are sealed with AES-GCM under a key that is generated inside the phone's Android Keystore. The key cannot be read back out, not by the app and not by anyone with the phone.
- **Release builds are shrunk.** R8 full mode with resource shrinking: names are rewritten, unused code and resources are dropped, and the build is not debuggable. What you could unpack from the APK is not the source of this app.
- **A tampered copy refuses to run.** On launch the app checks its own signing certificate. If it is not the release key, it shows a refusal screen instead of your rules and chats.
- **Android backup is off.** `allowBackup` is false, so the encrypted store is not copied off the phone by the system's backup service.

There is no analytics, no crash reporting, no Firebase and no server of ours. The app opens a connection in exactly two cases: when you turn AI on, and the message you sent goes to the provider you chose with your key, and when you turn the Termux bridge on, which talks to Instagram through the script in Termux.

## How it looks

- **Dark, with one accent pair.** Magenta and cyan on near black, one palette driving the whole app: cards, the switch, the numbers, the accents.
- **Drawn icons.** Every icon in the app is drawn in code from paths, not an emoji and not an icon pack: the five bar tabs, the screen headers, the arrows, the check marks and the small marks on the cards. The language flags are the one exception, because there is no drawn flag for fourteen countries.
- **A floating bar.** The five tabs (Home, Rules, Games, History, More) sit in a floating pill above the content instead of a bar docked to the edge, and it gets out of the way when the keyboard opens.
- **Edge to edge.** The status bar and the navigation bar are transparent, the content draws behind them, and the icons on them are light, in both the app and its sheets.
- **Bundled fonts.** Noto Sans Arabic, Noto Sans and Noto Sans Mono ship inside the APK, so Arabic is the same on every phone instead of the system's Naskh face, and the Latin headings sit in the same voice as the Arabic ones.
- **No light theme.** The app is dark only. A light palette is defined in the code but nothing switches to it yet.

## Commands

Every command has a short form, two or three characters, so a group message stays short. The full command keeps working, and both take an argument (`!hm ar`, `!h المشنقة`, `!bmi 175 70`). An empty full-command cell means the command has no separate short form.

![Command cheat sheet](docs/commands.png)

The list below is the app's own five sections in the app's order, then the two game packs and the help commands. `!g` prints the same thing inside the app, and every one of these answers in the play test screen.

<details>
<summary><b>Games</b> · الألعاب — 7 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!g` | `!games` | games menu |
| `!gs` | `!games solo` | solo games |
| `!gg` | `!games group` | group games |
| `!gq` | `!games quick` | quick commands |
| `!gt` | `!games tools` | tools |
| `!gp` | `!games points` | my points |
| `!gx` | `!game stop` | stop the running game |

</details>

<details>
<summary><b>Solo games</b> · ألعاب فردية — 14 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!s` | `!story` | the Radio, a story in four chapters |
| `!gu` | `!guess` | guess the number |
| `!rp` | `!rps` | rock paper scissors |
| `!tv` | `!trivia` | general knowledge |
| `!sc` | `!scramble` | unscramble the word |
| `!mt` | `!math` | quick math |
| `!wch` | `!wordchain` | word chain |
| `!xo` |  | tic tac toe |
| `!hm` | `!hangman` | hangman |
| `!rd` | `!riddle` | riddle |
| `!hl` | `!hilo` | higher or lower |
| `!fl` | `!flags` | name the flag |
| `!mm` | `!memory` | memory order |
| `!bj` |  | blackjack 21 |

</details>

<details>
<summary><b>Group games</b> · ألعاب جماعية — 12 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!m` | `!mafia` | mafia, and the help |
| `!pa` | `!party` | party quiz, and the help |
| `!pl` | `!poll` | start a group poll |
| `!v` |  | vote in the poll |
| `!ple` | `!pollend` | show the poll result |
| `!bb` | `!bomb` | letter bomb |
| `!tu` | `!truth` | truth question |
| `!dr` | `!dare` | dare |
| `!wy` | `!wyr` | would you rather |
| `!pi` | `!pick` | pick one option |
| `!ch` | `!challenge` | challenge a player for 5 points |
| `!ro` | `!roulette` | elimination roulette, a group game |

</details>

<details>
<summary><b>Quick commands</b> · أوامر سريعة — 4 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!co` | `!coin` | flip a coin |
| `!dc` | `!dice` | roll a dice |
| `!8b` | `!8ball` | ask the magic ball |
| `!fc` | `!fact` | a random fact |

</details>

<details>
<summary><b>Tools</b> · أدوات — 9 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!t` | `!tools` | tools menu |
| `!ca` | `!calc` | calculator, e.g. `!calc 12*(3+4)` |
| `!rn` | `!random` | random number, e.g. `!random 1 100` |
| `!tm` | `!time` | time and date |
| `!dt` | `!date` | today's date |
| `!ag` | `!age` | your age from a birthday, e.g. `!age 2000-08-12` |
| `!bmi` |  | body mass index, e.g. `!bmi 175 70` |
| `!me` |  | register your username, so the bot can mention you |
| `!l` | `!lang` | reply language of this chat |

</details>

<details>
<summary><b>Points and shop</b> · النقاط والمتجر — 12 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!so` | `!score` | your points |
| `!pr` | `!profile` | your level and rank |
| `!tp` | `!top` | top 10 players |
| `!dy` | `!daily` | daily bonus |
| `!qu` | `!quest` | today's challenge |
| `!sh` | `!shop` | title shop, pay with points |
| `!by` | `!buy` | buy an item |
| `!ti` | `!title` | wear or remove a title |
| `!mst` | `!mystats` | your statistics |
| `!bd` | `!badges` | badges you unlocked |
| `!ac` | `!accept` | accept a challenge |
| `!rf` | `!refuse` | refuse a challenge |

</details>

<details>
<summary><b>Mafia</b> · مافيا — 9 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!m` | `!mafia` | mafia, and the help |
| `!jn` | `!join` | join the round |
| `!go` | `!start` | start the round |
| `!rl` | `!role` | your role |
| `!kl` | `!kill` | night kill |
| `!sv` | `!save` | save a player |
| `!chk` | `!check` | investigate a player |
| `!vo` | `!vote` | vote |
| `!sts` | `!status` | who is still in |

</details>

<details>
<summary><b>Party quiz</b> · مسابقة جماعية — 5 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!pa` | `!party` | party quiz, and the help |
| `!pj` | `!pjoin` | join a party |
| `!px` | `!pstart` | start a party |
| `!py` | `!pstatus` | party status |
| `!a` |  | answer the question |

</details>

<details>
<summary><b>Help and extras</b> · كمان — 5 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!h` | `!howto` | how to play a game, e.g. `!h المشنقة` |
| `!hlp` | `!help` | the same help |
| `!hp` | `!howtopack` | the extra games |
| `!myq` | `!myquiz` | your own questions |
| `!my` | `!mycontent` | your own questions and commands |

</details>

Inside a game the answers are words too: `!hit` and `!stand` in blackjack, `!s1` `!s2` `!s3` for the story's chapters, `!v` in a poll, and the mafia and party commands above.

## Install

1. Open [Releases](https://github.com/hero3mk/Igbot/releases) and download the newest `Replix-x.y.z.apk` from its Assets.
2. Tap the file. Android asks to allow installs from this source: allow it for the browser or file manager you used, then continue.
3. Open Replix. Try the play test card in Games first: it needs no account and nothing turned on.
4. Turn on the main switch.
5. Give it notification access: the app's first card opens the right screen, or go to Settings, Notifications, Device and app notifications, and turn Replix on. This is what lets it read a message and use Instagram's reply button.
6. Optional, for busy groups only: turn on the screen reader switch in the checkup screen, then enable `Replix screen reader` in Settings, Accessibility.
7. Remove battery optimisation for Replix, so Android does not freeze it in the background.
8. Write your rules.

The APK is signed with one fixed key, so a new version installs over the old one and keeps your rules, points and permissions. Android 7.0 or newer.

## How it answers

Three things can bring a message in: the notification listener, the accessibility reader, and the optional Termux bridge. All three end in the same place, one function that decides the answer: games first, then your rules, then the AI if you turned it on. Whatever comes back is sent through Instagram's own reply action (or typed into the open chat by the screen reader), so the message comes from the account, not from a fake client. The play test screen calls the same function with your typing instead of Instagram, which is why a game that works there works in a chat.

### The Termux bridge, in detail

It is a Python script the app serves to Termux, using [instagrapi](https://github.com/adw0rd/instagrapi) to log into the account and read conversations the notifications never carry. It has its own card in the app: a switch, a foreground service, a data counter, and settings for the fallback interval and the safety check.

What it costs and what it risks:
- It logs in as an unofficial client, which is against Instagram's terms. On 2026-12-05 Instagram decided the account looked compromised and locked it until the password was changed. That is a lock, not a permanent ban, but it is the account telling you it noticed.
- It needs Termux installed, the phone on a charger, and a Python environment with instagrapi.
- It uses about 2 MB a day with the default settings (live connection on, ten minute safety check, two conversations watched). The app shows the real number on the bridge card.

If you are not chasing busy-group text, leave it off.

## FAQ

**Will my account get banned?**
Automation is against Instagram's terms, so there is always a risk. The notification path acts through the app's own reply button and is the safest of the three. The screen reader is next: it only reads the screen and types a reply. The Termux bridge is the one that already got an account locked, because it logs in as a different client.

**Does it need my Instagram password?**
Not for the notification path or the screen reader. Only the Termux bridge asks for a password, and it keeps it in Termux on the phone, never in the app.

**Does it work with Instagram closed?**
Yes on the notification path: Android hands over the message and Replix replies through the notification's reply action. The screen reader is the opposite: it needs that chat open on the screen.

**Why does it answer some groups and not others?**
A busy group often gets one notification that says "10 new messages" with no text. There is nothing to read there. That is the case the screen reader and the bridge exist for.

**Is there a server or an account?**
No. Nothing to sign up for, nothing of ours to go down, and no data of yours on anyone else's machine.

**What does it cost?**
Nothing. The only optional cost is the AI feature, which uses your own key at your provider's prices, and it is off by default.

**Does it speak Arabic?**
Yes, and thirteen more: the app and the bot ship in fourteen languages (see the table above). The app follows the phone on first run, Settings has a language section with a flag on each one, and every chat can pick its own with `!l ar` or `!l ko`. The games, the story, the menus and every reply follow it.

**Can I try the games without Instagram?**
Yes. Games, then the play test card. It is a chat with the bot inside the app, with the same commands and the same answers, and it needs no account and no permission.

**How do I update?**
Install the newer APK over the old one. The signing key is fixed, so it upgrades in place.

**Is it open source?**
No. The code is here so you can read it and see what the app does. It is all rights reserved: no copying, no changing, no redistributing, and no building something else out of it. See [LICENSE](LICENSE).

**Not affiliated with Instagram or Meta.** Replix talks to Instagram through the app and, optionally, through an unofficial library. Use it on accounts you are allowed to automate.

## Credits

Built by [uv.rs](https://github.com/hero3mk)

Instagram [uv.rs](https://instagram.com/uv.rs) · TikTok [@uv.rs](https://www.tiktok.com/@uv.rs) · Discord `okv_`

And the libraries and tools behind it:

- [instagrapi](https://github.com/adw0rd/instagrapi) for the unofficial Instagram client used by the optional bridge.
- Kotlin and Jetpack Compose, and the Android accessibility and notification APIs that make the safe paths possible.
- Noto Sans, Noto Sans Arabic and Noto Sans Mono, bundled for the app's text.
- Built and released with GitHub Actions; every version here was compiled by the workflow in `.github/workflows/build.yml`.
- Written for one person's groups, then cleaned up enough to publish.
