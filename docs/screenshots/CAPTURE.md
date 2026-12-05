# Screenshots to capture

These are in the README now, taken on the phone that runs the bot. Keep them in this folder under exactly these names.

| # | File name | Screen to capture | What must be visible |
|:-:|:--|:--|:--|
| 1a | `01-home-ar.png` | Replix, the home screen, Arabic | The main switch on, today's numbers, the quick start card |
| 1b | `01-home-en.png` | The same screen with the app in English | The same cards, English labels |
| 2 | (dropped) | A chat with the bot after `!g` | Not in the README for now |
| 3a | `03-games-en.png` | Replix, the games screen, English | The list of games with the short forms |
| 3b | `03-games-ar.png` | The same screen, Arabic | The same list, right to left |

`03-games-ar.png` comes from a build before 2.7.5, so the long command next to each short one still reads the old way (`story! !s`). Re-shoot that screen on 2.7.5 or later: 2.7.5 keeps every command in one left-to-right piece.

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
