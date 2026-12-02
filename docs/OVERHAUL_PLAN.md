# Replix overhaul plan (stage 1: docs and CI only, no app code changed)

Written by Instinct for review. Nothing here changes how the app behaves.

## What the repo looks like today
- `app/` (root) is the older app. `replix_work/` is the newer one with `GameEngine.kt` (in-DM games).
- The Actions workflow extracts `update.zip` over `replix_work/` before building, so the APK is built from the zip contents, not from the checked-in `replix_work/` files. The zip and the folder differ (the zip also has `GameCloud.kt`, Firebase files and `google-services.json`). Suggest picking one source of truth and deleting the other.
- Last build on main: success (2026-12-02).

## Goal
Games run inside Instagram DMs through the bot. Single and group games, scores, Arabic and English, no player app, zero cost, state stored on the phone.

## Design for DM games
- Keep the on-phone engine (`GameEngine.kt`): commands start with `!` (`!games`, `!xo`, `!trivia`...). State and scores in SharedPreferences. No server.
- Add text-only multiplayer for a group chat: `!mafia` opens a lobby, players send `!join`, the bot runs night/day rounds by replying in the group. Secret roles are sent by private DM reply to each player.
- Known limit: the bot only sees Instagram notifications. In a group, the notification title is the group name, and the sender name may not be exposed. Player attribution in groups must be verified on a real phone before building Mafia. If it is not reliable, use a join code each player sends in a private chat with the bot.
- Language: reply in the language of the command or a per-chat `!lang ar|en` switch.
- Scores: per chat leaderboard `!score` and `!top`.
- The phone must stay on, online, with notification access granted. Instagram may treat automated replies as a policy issue, so use a secondary account for testing.

## Stages
1. Docs and CI (this PR): plan, PR builds produce an APK artifact.
2. Clean-up: single source of truth for the source tree, remove Firebase if staying zero-server, README.
3. UI polish: theme, app icon, animations, Arabic/English strings.
4. Games: lobby system, Mafia, more single games, scores.
Each stage is its own PR. Nothing has been compiled or run on a device by Instinct; the Actions build is the first real check.
