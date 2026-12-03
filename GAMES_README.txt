Replix 2.1 — games, group games and tools
=========================================

Everything runs on the phone. No server, no accounts, no cost.

Send these to the Instagram account Replix watches:

Menu and points
  !games            command list (card layout)
  !howto <game>     how to play any game (card layout), e.g. !howto hangman
  !game stop        stop the running game
  !score            my points
  !profile          my points, level, rank, daily streak
  !top              leaderboard (@username)
  !me USERNAME      register your Instagram username once, so the leaderboard,
                    your profile and group mentions use @username instead of the
                    display name Instagram sends. !me shows it, !me reset clears it.
  !daily            daily bonus, grows with the streak

Solo games
  !guess !rps !trivia !emoji !scramble !math !truefalse !wordchain !xo
  !hangman [ar|en]  the word language is stated in the reply
  !riddle !hilo !seq !capital !quiz !sticks !duel
  !flags !odd !missing !memory !count !bj (!hit / !stand)
  !typing !reverse !sort !clock

Group games
  !mafia            mafia round, !mafia help
  !party            group quiz, !party help, players !pjoin CODE, host !pstart CODE
  !poll a | b | c   group poll, everyone votes !v 1, results !pollend
  !bomb             letter bomb: each player sends a word starting with the shown letter
  !truth !dare !wyr !pick

Quick
  !coin !dice !8ball !fact

Tools
  !tools            tool list
  !calc 12*(3+4)    calculator (+ - * / % parentheses)
  !random 1 100     random number
  !time !date !age 2000-08-12 !bmi 80 180 !zodiac 8 12 !uuid
  !flip !upper !lower !len !wc !rate !ship !lucky !quote !tip
  !stats !ping

How it works
- Games are handled before normal reply rules, and only for explicit game
  commands or while a game is running.
- State and scores live in SharedPreferences on this device.
- The player name comes from the notification's own message data
  (sender / sender_person), with a "Name: text" fallback for groups. That makes
  points per person instead of per chat.
- Instagram only sends the display name in a notification, never the username.
  Each player registers once with !me USERNAME and the bot stores that mapping on
  the phone, so the leaderboard, !profile and group results show and mention the
  real @username. Players who never registered keep showing their display name.
- Replying is done by injecting text into Instagram's own reply action on the
  notification. If Instagram posts a notification without that action, or only a
  group summary, no app can reply to it. The home screen shows the last
  notification and whether it had a reply button.
