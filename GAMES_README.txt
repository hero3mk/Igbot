Replix Games update
===================

Added an in-app Games Hub and a local per-sender mini-game engine.

Games / commands (send these to the Instagram account monitored by Replix):
- !games       Show the command list
- !guess       Guess a random number from 1 to 100
- !rps         Rock / Paper / Scissors against the bot
- !trivia      General knowledge multiple-choice question
- !emoji       Emoji riddle
- !scramble    Unscramble a word
- !coin        Flip a coin
- !dice        Roll a six-sided die
- !math        Quick arithmetic challenge
- !truefalse   True-or-false question
- !wordchain   Continue a word chain
- !xo          Tic-tac-toe against the bot
- !score       Show this conversation sender's score
- !game stop   End the active game

Implementation notes:
- Games are handled before normal reply rules, only for explicit game commands or
  while a sender has an active game.
- State and scores are stored locally in SharedPreferences on this Android device.
- The state key is the notification sender title. In a group conversation this may
  be the group title, not an individual participant, depending on Instagram's
  notification payload. Therefore group multiplayer/player attribution is not
  guaranteed.
- Cross-device multiplayer, shared leaderboards, timed games, and game invites
  require a shared backend and are not included.
- Replies still depend on Instagram exposing a RemoteInput direct-reply action.

Build:
- Source now lives at the repo root (no more update.zip or replix_work folder). Firebase was removed: everything is stored on the phone.
- Open this folder in Android Studio and let Gradle sync.
- This source package does not include Gradle Wrapper files.
- APK build and runtime behavior have not been verified in this environment.
