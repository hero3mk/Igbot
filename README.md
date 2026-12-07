![Replix](docs/banner.png)

# Replix

**An Instagram auto-reply bot that runs on your own phone.** No server, no dashboard, no password handed to a website: the app reads the messages, decides the answer, and sends it back through Instagram itself.

![version](https://img.shields.io/badge/version-2.8.12-2563eb?style=flat-square)
![android](https://img.shields.io/badge/Android-7.0%2B-3ddc84?style=flat-square)
![kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?style=flat-square)
![server](https://img.shields.io/badge/server-none-0f172a?style=flat-square)

بالعربي: Replix تطبيق أندرويد بيرد على رسايل إنستجرام بدالك، على الموبايل نفسه. مفيش سيرفر ومفيش باسورد بيتسلم لموقع. فيه ألعاب وقصة ومتجر نقاط، وبيتكلم عربي وإنجليزي، وكل شات بيختار لغته لوحده.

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

| <img src="docs/screenshots/01-home-ar.png" width="380" alt="Home screen in Arabic: the status card with the main switch, today's messages and replies, the quick start list, and the floating bottom bar"> | <img src="docs/screenshots/01-home-en.png" width="380" alt="Home screen in English: the same status card, numbers and quick start list"> |
|:--:|:--:|
| Home, Arabic | Home, English |
| <img src="docs/screenshots/03-games-ar.png" width="380" alt="Games screen in Arabic: the game count, the enable switch, and every game with its command"> | <img src="docs/screenshots/03-games-en.png" width="380" alt="Games screen in English: the same list, with the commands in Latin"> |
| Games, Arabic | Games, English |

## Features

**Auto-reply rules**
- Seven ways to match: any message, keywords, exact phrase, similar text, pattern, regular expression, or a welcome rule for first-time contacts.
- One reply, all replies, or a random one, with a delay between them, and the option to cancel the other rules.
- Conditions: screen off, charging, silent mode, do not disturb, in a car.
- Time windows and weekdays, a probability, per-contact and per-chat limits, ignored lists, chained rules that fire one after another, and a pause switch.

**Games and the story**
- More than 30 games in Arabic and English: hangman, riddles, flags, memory, blackjack, word chain, number guess, trivia, a group party quiz, mafia with roles and voting, a group poll, and more.
- The Radio: a story in four chapters with seven endings, played by sending `!s1`, `!s2`, `!s3`.
- Points, a title shop, badges, a daily bonus, quests, player challenges, and a leaderboard.

**Language**
- Fourteen languages: Arabic, English, French, Spanish, German, Portuguese, Italian, Russian, Turkish, Hindi, Indonesian, Chinese, Japanese and Korean.
- It follows the phone's language by itself. Settings has a language section with a flag next to each name, and a "follow the phone" row that hands the choice back to the phone.
- Arabic or English per chat for the bot's own replies. A group can be Arabic while a direct chat is English.

**Ways in**
- Notification replies that work with the Instagram app closed.
- The optional screen reader for busy groups (reads only the open Instagram chat, nothing else on the phone).

**Extras**
- Optional AI answers with your own Gemini or OpenAI key, model name included, off by default.
- Backup and restore of rules as a JSON file.
- A checkup screen that shows what the last notification contained and why a reply did or did not happen.

**Privacy**
- No account password is stored in the app, no analytics, no Firebase, no server of ours.
- Rules, points and the history stay in the app's own storage. If you turn AI on, only that message goes to the AI provider you chose.
- The rules, your AI key and the direct-bridge token are stored encrypted, sealed with AES-GCM under a key that lives in the phone's Android Keystore and cannot be read back out.

## Commands

Every command has a short form, two or three characters, so a group message stays short. The full command keeps working, and both take an argument (`!hm ar`, `!h المشنقة`, `!bmi 175 70`).

![Command cheat sheet](docs/commands.png)

The same list as text:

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
<summary><b>Basics</b> · الأساسيات — 3 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!s` | `!story` | the Radio, a story in four chapters |
| `!l` | `!lang` | reply language of this chat |
| `!h` | `!howto` | how to play a game |

</details>

<details>
<summary><b>Solo games</b> · ألعاب فردية — 24 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!gu` | `!guess` | guess the number |
| `!rp` | `!rps` | rock paper scissors |
| `!tv` | `!trivia` | general knowledge |
| `!hm` | `!hangman` | hangman |
| `!rd` | `!riddle` | riddle |
| `!hl` | `!hilo` | higher or lower |
| `!mt` | `!math` | quick math |
| `!sc` | `!scramble` | unscramble the word |
| `!wch` | `!wordchain` | word chain |
| `!em` | `!emoji` | emoji riddle |
| `!tnf` | `!truefalse` | true or false |
| `!sq` | `!seq` | number sequence |
| `!fl` | `!flags` | name the flag |
| `!od` | `!odd` | the odd one out |
| `!ms` | `!missing` | the missing letter |
| `!mm` | `!memory` | memory order |
| `!cn` | `!count` | count the letters |
| `!ty` | `!typing` | type the sentence |
| `!rv` | `!reverse` | reverse the word |
| `!srt` | `!sort` | sort the numbers |
| `!ck` | `!clock` | clock reading |
| `!bb` | `!bomb` | letter bomb |
| `!pl` | `!poll` | group poll |
| `!ple` | `!pollend` | close the poll and show it |

</details>

<details>
<summary><b>Quick</b> · سريعة — 8 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!co` | `!coin` | flip a coin |
| `!dc` | `!dice` | roll a dice |
| `!8b` | `!8ball` | magic ball |
| `!fc` | `!fact` | a random fact |
| `!tu` | `!truth` | truth question |
| `!dr` | `!dare` | dare |
| `!wy` | `!wyr` | would you rather |
| `!pi` | `!pick` | pick one option |

</details>

<details>
<summary><b>Points and shop</b> · النقاط والمتجر — 13 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!so` | `!score` | your points |
| `!pr` | `!profile` | your level and rank |
| `!tp` | `!top` | top 10 players |
| `!dy` | `!daily` | daily bonus |
| `!qu` | `!quest` | today's challenge |
| `!sh` | `!shop` | title shop |
| `!by` | `!buy` | buy an item |
| `!ti` | `!title` | wear or remove a title |
| `!mst` | `!mystats` | your statistics |
| `!bd` | `!badges` | badges you unlocked |
| `!ch` | `!challenge` | challenge a player |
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
<summary><b>Party quiz</b> · مسابقة جماعية — 4 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!pa` | `!party` | party quiz, and the help |
| `!pj` | `!pjoin` | join a party |
| `!px` | `!pstart` | start a party |
| `!py` | `!pstatus` | party status |

</details>

<details>
<summary><b>Tools</b> · أدوات — 18 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!t` | `!tools` | tools menu |
| `!ca` | `!calc` | calculator |
| `!rn` | `!random` | random number |
| `!tm` | `!time` | time |
| `!dt` | `!date` | today's date |
| `!ag` | `!age` | age from a birthday |
| `!zo` | `!zodiac` | zodiac sign |
| `!uu` | `!uuid` | a uuid |
| `!fp` | `!flip` | flip text upside down |
| `!up` | `!upper` | UPPERCASE |
| `!lw` | `!lower` | lowercase |
| `!rt` | `!rate` | rate something |
| `!sp` | `!ship` | two names together |
| `!lk` | `!lucky` | lucky number |
| `!qt` | `!quote` | a quote |
| `!sg` | `!stats` | bot statistics |
| `!pg` | `!ping` | is the bot alive |
| `!dvl` | `!developer` | the developer's handles |

</details>

<details>
<summary><b>More</b> · كمان — 5 commands</summary>

| Short | Full command | What it does |
|:--|:--|:--|
| `!hp` | `!howtopack` | the extra games |
| `!myq` | `!myquiz` | your own questions |
| `!myc` | `!mycontent` | your own content |
| `!hlp` | `!help` | help |
| `!lng` | `!language` | reply language (other spelling) |

</details>


Commands that were already short stay as they are: `!a` `!v` `!me` `!my` `!tf` `!xo` `!bj` `!hit` `!stand` `!len` `!wc` `!tip` `!top` `!dev` `!age` `!bmi` `!buy` `!seq` `!odd` `!wyr` `!rps` `!s1` `!s2` `!s3` `!poll` `!stats` `!ping`.

## Install

1. Open [Releases](https://github.com/hero3mk/Igbot/releases) and download the newest `Replix-x.y.z.apk` from its Assets.
2. Tap the file. Android asks to allow installs from this source: allow it for the browser or file manager you used, then continue.
3. Open Replix and turn on the main switch.
4. Give it notification access: the app's first card opens the right screen, or go to Settings, Notifications, Device and app notifications, and turn Replix on. This is what lets it read a message and use Instagram's reply button.
5. Optional, for busy groups only: turn on the screen reader switch in the checkup screen, then enable `Replix screen reader` in Settings, Accessibility.
6. Remove battery optimisation for Replix, so Android does not freeze it in the background.
7. Write your rules, or try the games in the play test screen first.

The APK is signed with one fixed key, so a new version installs over the old one and keeps your rules, points and permissions. Android 7.0 or newer.

## How it answers

Three things can bring a message in: the notification listener, the accessibility reader, and the optional Termux bridge. All three end in the same place, one function that decides the answer: games first, then your rules, then the AI if you turned it on. Whatever comes back is sent through Instagram's own reply action (or typed into the open chat by the screen reader), so the message comes from the account, not from a fake client.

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
Yes. The app and the bot ship in 14 languages: Arabic, English, French, Spanish, German, Portuguese, Italian, Russian, Turkish, Hindi, Indonesian, Chinese, Japanese and Korean. Each chat picks its own with `!l ar` or `!l ko`, and the games, the story, the menus and every reply follow it.

**How do I update?**
Install the newer APK over the old one. The signing key is fixed, so it upgrades in place.

**Is it open source?**
No. The code is here so you can read it and see what the app does. It is all rights reserved: no copying, no changing, no redistributing, and no building something else out of it. See [LICENSE](LICENSE).

**Not affiliated with Instagram or Meta.** Replix talks to Instagram through the app and, optionally, through an unofficial library. Use it on accounts you are allowed to automate.

## Credits

Built by [uv.rs](https://github.com/hero3mk)

Instagram [uv.rs](https://instagram.com/uv.rs) · TikTok [@uv.rs](https://www.tiktok.com/@uv.rs) · Discord `_okv`

And the libraries and tools behind it:

- [instagrapi](https://github.com/adw0rd/instagrapi) for the unofficial Instagram client used by the optional bridge.
- Kotlin and Jetpack Compose, and the Android accessibility and notification APIs that make the safe paths possible.
- Built and released with GitHub Actions; every version here was compiled by the workflow in `.github/workflows/build.yml`.
- Written for one person's groups, then cleaned up enough to publish.
