# Screenshots to capture

These are in the README now, taken on the phone that runs the bot. Keep them in this folder under exactly these names.

| # | File name | Screen to capture | What must be visible |
|:-:|:--|:--|:--|
| 1 | `01-home.png` | Replix, the home screen | The main switch on, today's numbers, the checkup card |
| 2a | `02-chat-menu-ar.png` | Instagram, an Arabic chat with the bot account, after sending `!g` | The menu reply with the short commands, and the message `!g` above it |
| 2b | `02-chat-menu-en.png` | The same chat with the bot answering in English (`!l en`, or an English account) | The English menu with the same short commands |
| 3 | `03-games.png` | Replix, the games screen | The list of games with the short forms, and the points/leaderboard row |

`03-games.png` was taken before 2.7.5, so the long command next to each short one still reads right-to-left (`story! !s`). Re-shoot that one screen on 2.7.5 or later and drop it in under the same name: 2.7.5 keeps every command in one left-to-right piece.

## How

1. Phone screenshot: hold Power and Volume Down together (Samsung: Power and Volume Down; most others the same).
2. Crop the phone's own strips: the status bar at the top (clock, battery, wifi) and the gesture bar at the bottom. Keep the app's own top bar and bottom tabs.
3. Save as PNG, keep the phone's own resolution. Do not resize or compress.

## Before you post them

- Blur or cover real names, profile pictures, phone numbers and any message that is not yours to publish. The bot account name can stay.
- One chat only. Do not show a list of someone's conversations.
- If a screenshot shows a person's message, ask them or use a test account.

## After they land

Replace the placeholder table in `README.md` (the block between `<!-- SCREENSHOT SLOT 1 -->` and the end of that table) with:

```markdown
| ![Home](docs/screenshots/01-home.png) | ![The menu in a chat](docs/screenshots/02-chat-menu.png) | ![Games](docs/screenshots/03-games.png) |
|:--:|:--:|:--:|
| Home | `!g` in a chat | Games in the app |
```
