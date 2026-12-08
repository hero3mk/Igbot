# How the screenshots are made

These are the app's own screens, not photographs of a phone. The test at
`app/src/test/java/com/mybot/igreply/ShotTest.kt` puts the real composables into a Compose view at
411×914dp (xxhdpi) and draws them to a PNG, so what is in the README is what the code draws: the same
margins, cards, fonts and colours.

| # | File name | What it shows |
|:-:|:--|:--|
| 1a | `01-home-ar.png` | Home, Arabic: the status card with the main switch, today's numbers, the quick start list, the floating bar |
| 1b | `01-home-en.png` | The same screen in English |
| 3a | `03-games-ar.png` | Games, Arabic: the game count, the enable switch, and every game with its command |
| 3b | `03-games-en.png` | The same screen in English |
| 4a | `04-playtest-ar.png` | The play test screen, Arabic: the player name, the command chips, the conversation, the command field |
| 4b | `04-playtest-en.png` | The same screen in English |

## Making them again

1. Open Actions, pick **Render the screens**, and run the workflow on the branch you changed.
2. Download the `shots` artifact. It holds `home-ar.png`, `home-en.png`, `games-ar.png`,
   `games-en.png`, `playtest-ar.png` and `playtest-en.png` at 1233×2742.
3. Copy them into this folder under the names in the table above, and update the README if a caption
   or the alt text no longer matches what is on the screen.

The test renders with the entrance animations off and the snow off, so every block is in the picture
and nothing is half faded in.

## Rules

- Never ship a picture the code cannot draw. If a screen changes, run the job again the same day.
- A phone screenshot is only for something a render cannot show, such as a real Instagram
  notification arriving. If one is used, cover names, profile pictures, phone numbers and any
  message that is not yours to publish. The bot account name can stay.
