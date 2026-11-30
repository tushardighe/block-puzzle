# Simple Block Puzzle: Product Requirements

Version 1.0, 30 November 2026

A standalone app: it shares no code, data, settings or files with any other app, and this document contains everything needed to build it.

## 1. Purpose

A block puzzle for an 88-year-old with low vision. She fits pieces onto an 8 x 8 board; full rows and columns clear. All blocks are one dark colour, pieces are placed with taps, and there is nothing on screen except the board, three pieces and four buttons.

## 2. Design rules

These apply to every screen and override any other consideration.

1. **Nothing is communicated by colour alone.** Every state is also carried by a shape, a frame, a line or words. The player has low vision and difficulty telling some colours apart, green and purple in particular.
2. **Dark on light, high contrast.** Everything that matters is drawn in `#3D1029` on white, pale pink or yellow, at a contrast of at least 7:1.
3. **Large.** No control on her screen is smaller than 100 mockup pixels in either dimension.
4. **Tap only.** No dragging, swiping, long presses or double taps on her screen.
5. **Nothing is ever lost by accident.** The game saves itself after every move. Starting a new game asks first.
6. **No pressure.** No timer, no ranking, no streaks, no statistics.
7. **No choices on her screen.** Every option lives in the settings sheet. Her screen has only the controls needed to play.

## 3. Target device and platform

- OnePlus 12.1 inch tablet, Android 15 (confirm with `adb shell getprop ro.product.model` and `adb shell getprop ro.build.version.release`).
- Tablet only. Portrait and landscape.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`.
- `INTERNET` permission, used only to read the settings sheet.
- Sideloaded APK, installed and launched like any other app. Its own project, package name and repository. No shared modules or libraries with other apps beyond public open-source dependencies.

## 4. Reference mockup

Canvas page: https://claude.ai/artifact/1gV2MMd1LN9kVrYua8mxe2#page-blocks

Two playable artboards: Landscape (1260 x 890) and Portrait (890 x 1260). Pixel values in this document are mockup pixels. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup omits the New game confirmation card and all animation; both are specified here.

## 5. The game screen

### Shared elements

- **Headline:** shows the game's name (accent colour, weight 900) until there is something to say, then a short message (27 to 28 px, `#3D1029`, up to two lines). A message stays until her next accepted tap.
- **Flower:** 76 px, beside the headline. Decorative on a short tap. A 2 second hold opens Setup (section 7).
- **White buttons** (Undo, Help me): white, 4 px `#3D1029` border, radius 28, 30 px label, weight 900.
- **Accent button** (New game): accent fill, white 30 px label, radius 28.
- **Pressed state:** scale to 97 percent. Soft click sound on every accepted tap if sounds are on.
- **Debounce:** ignore a second tap on the same control within 300 ms.

### 5.1 Layout

Padding 40 on all sides. Gaps 18 between rows.

**Landscape:** the board is a 770 square on the left, vertically centred. The right column (gap 36) holds:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline and flower |
| 2 | fills | The three pieces, stacked, gap 14 |
| 3 | 100 | Undo, Help me (equal, gap 12) |
| 4 | 100 | "Lines: n" label, New game (equal, gap 12) |

**Portrait:** one column, 810 wide:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline and flower |
| 2 | 690 | Board, 690 square, centred |
| 3 | fills | The three pieces in a row, gap 14 |
| 4 | 100 | Undo and Help me on the left (three fifths of the width), "Lines: n" and New game on the right |

### 5.2 Board

- 8 x 8 squares. Frame: 6 px `#3D1029` border, radius 22, padding 6, ground `#C99BB0`, 4 px gaps.
- Empty square: white, radius 8. Filled square: `#3D1029`, radius 8.
- Every block is the same colour. There are no coloured pieces anywhere in the game.

### 5.3 Pieces

Ten shapes, never rotated or flipped. Coordinates are (row, column) of each block:

| Shape | Blocks |
|---|---|
| Single | (0,0) |
| Two across | (0,0) (0,1) |
| Two down | (0,0) (1,0) |
| Three across | (0,0) (0,1) (0,2) |
| Three down | (0,0) (1,0) (2,0) |
| Square | (0,0) (0,1) (1,0) (1,1) |
| Small corner | (0,0) (1,0) (1,1) |
| Small corner, other way | (0,0) (0,1) (1,1) |
| Long corner | (0,0) (1,0) (2,0) (2,1) |
| T | (0,0) (0,1) (0,2) (1,1) |

- Three pieces are offered at a time. When all three have been placed, three new ones appear.
- Each piece sits in its own button: white, 4 px `#F3A9C4` border, radius 24. Its blocks are drawn at 40 px (landscape) or 52 px (portrait) with 3 px gaps, in `#3D1029`, radius 6.
- A used piece leaves an empty slot with a 4 px dashed `#C99BB0` border.
- **Dealing:** every new set of three must contain at least one piece that fits the board as it stands. At level `gentle`, when more than 60 percent of the board is filled, each dealt piece has at most three blocks.

### 5.4 Placing a piece: two taps

1. She taps a piece. Its button turns `#FFD166` with a 7 px `#3D1029` border. Headline: "Now tap the board."
2. She taps a square. The piece is shown there as a preview, with its top-left block on the tapped square, shifted inward if it would hang over an edge.
   - **It fits:** the preview squares are `#FFD166` with a 6 px `#3D1029` ring inside each. Headline: "Tap it again to place it."
   - **It does not fit:** the preview squares get a 5 px dashed frame inset 9 px (`#3D1029` on empty squares, white on filled squares). Headline: "It does not fit there. Try another spot."
3. Tapping any square of a preview that fits places the piece. Tapping anywhere else on the board moves the preview there.

Tapping a different piece at any point selects that piece and removes the preview. Tapping the board with no piece selected shows "Choose a piece first."

### 5.5 Clearing lines

- After a piece is placed, every full row and every full column clears at the same moment.
- Before they empty, the clearing squares show `#FFD166` with the 6 px ring for 400 ms.
- Headline: "Lovely! A line cleared." or "Lovely! 2 lines cleared."
- The "Lines: n" label goes up by the number cleared. It is the only number on screen. There are no points, combos, multipliers or best scores.

### 5.6 Help me

One tap selects a piece and shows a preview where it fits, with the headline "It fits here. Tap it to place it." She still makes the placing tap herself. Choose, in order: a placement that clears a line; otherwise a placement touching the most filled squares or edges; the currently selected piece is preferred when it has a valid spot. No limit and no count.

### 5.7 Undo

Reverses her last placement, including any lines it cleared and any new pieces it dealt. Unlimited steps back to the start of the game.

### 5.8 New game

- Tapping New game shows a centred card over a dimmed screen: "Start a new game?" (50 px), "This game will be cleared." (30 px), and two 110 px high buttons: **Keep playing** (white, dark border, on the left) and **New game** (accent fill, on the right).
- Tapping outside the card or pressing system Back is the same as Keep playing.
- If the current game is already finished, New game starts at once without asking.

### 5.9 When no piece fits

Show a centred card: a large flower (140), "Well played!" (56 px, accent), "No more room on the board. You cleared n lines." (30 px) and one **New game** button. It is worded as a finish, never as a loss. Undo remains available behind the card if she taps outside it.

### 5.10 Other behaviour

- Opening the app always resumes the game in progress. There is no title screen or menu.
- System Back on the game screen does nothing. Home leaves the app.
- The screen stays on while the game is in the foreground.
- Status bar hidden (immersive mode).
- Rotation relayouts in place and keeps the selected piece and preview.

## 6. Levels

| Level | Dealing rule |
|---|---|
| gentle (default) | As 5.3: one piece always fits, and small pieces only once the board is more than 60 percent full |
| standard | One piece always fits; no size limit |

## 7. Setup screen

Reached by pressing and holding the flower for 2 seconds. A thin ring fills around the flower from the 0.5 second mark; releasing early cancels. No password. It is the only screen besides the game.

Contents:

1. **Settings sheet link:** a text field and a Save button.
2. **Refresh now:** fetches the sheet immediately.
3. **Status:** time of the last successful fetch, or the last error in plain words.
4. **Current settings:** a read-only list of every setting in section 8 with the value now in use and whether it came from the sheet or is the default.
5. **Back to the game.**

There are no editable settings on this screen other than the link.

## 8. Remote settings from a Google Sheet

The admin changes options by editing a Google Sheet shared as "anyone with the link can view". The app has its own sheet link, its own fetching and parsing code, and its own cache. It does not read any other app's link or settings.

The app reads only a tab named `Blocks`. The admin may keep that tab in a spreadsheet of its own or alongside tabs used for other purposes.

### 8.1 Sheet format

Two columns, a header row, then one setting per row:

| setting | value |
|---|---|
| level | gentle |
| help_button | yes |
| colour | rose |
| sounds | yes |

### 8.2 Settings

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| level | `gentle`, `standard` | `gentle` | Next new game |
| help_button | `yes`, `no` | `yes` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

`colour` sets the accent (headline, New game button): rose `#A8245F`, plum `#6E2A7F`, lavender `#5B4A9E`.

A setting marked "next new game" never interrupts a game in progress.

### 8.3 Fetching

- Read the tab as CSV over HTTPS: `https://docs.google.com/spreadsheets/d/<sheet id>/gviz/tq?tqx=out:csv&sheet=Blocks`. Extract the sheet id from whatever link form the admin pastes.
- Fetch when the app comes to the foreground if the last successful fetch is more than 15 minutes old, and on Refresh now.
- Timeout 10 seconds. Fetching never blocks or delays the game.
- Cache the last good settings in the app's private storage. Offline, or on any error, keep using the cache; with no cache, use the defaults.
- Parsing is forgiving: names and values are trimmed and case-insensitive; `yes/no`, `true/false`, `on/off` and `1/0` are all accepted; unknown rows are ignored; an invalid value falls back to that setting's default and is reported on the Setup screen.
- She never sees an error, a loading indicator or any sign that a fetch happened.
- Only settings are read. The app sends nothing about her play anywhere.

## 9. Visual design

| Token | Value |
|---|---|
| Ground | `#FFF0F5` |
| Ink | `#3D1029` |
| Secondary text | `#5C2A44` |
| Accent, default (rose) | `#A8245F` |
| Soft line | `#C99BB0` |
| Pale pink | `#F8DCE7` |
| Selected or suggested | `#FFD166` |
| Soft border and shadow | `#F3A9C4` |
| Dimmed overlay | `#3D1029` at 60 percent |

- **Typeface:** Nunito 700 and 900, bundled (SIL Open Font License).
- **Flower:** drawn in code, no image assets. On a 24 unit square: five round petals of radius 4 in `#EE7FA8`, centred at (12, 6.5), (17.2, 10.3), (15.2, 16.4), (8.8, 16.4) and (6.8, 10.3), and a centre of radius 2.6 at (12, 12) in `#FFD166`.
- **Cards over the screen:** white, radius 40, padding 48, 640 wide, centred.

## 10. Language

- All text from string resources, English and Hindi, chosen by the device language.
- Numbers are always Western numerals.
- Strings to translate: Block puzzle, Undo, Help me, Lines, Now tap the board., Tap it again to place it., It does not fit there. Try another spot., Choose a piece first., Lovely! A line cleared., Lovely! n lines cleared., It fits here. Tap it to place it., Well played!, No more room on the board. You cleared n lines., Start a new game?, This game will be cleared., Keep playing, New game, and the Setup screen text.

## 11. Saved state

Stored in the app's private storage and written after every move: the board, the three pieces, the selected piece, the lines count and the undo history. Also the sheet link and the cached settings. A corrupt save falls back to a fresh game without a crash or a message.

## 12. Out of scope

Points, combos, best scores, piece rotation, dragging pieces, power-ups, coloured blocks. Also: adverts, accounts, sharing, achievements, daily challenges, themes, phone layout, and any in-app settings other than the sheet link.

## 13. Acceptance tests on the tablet

1. Tap a piece, tap a square: a preview appears. Tap the preview: the piece is placed. Nothing is ever placed by a single tap on the board.
2. A preview that does not fit shows dashed frames and the message, and tapping it does nothing.
3. Completing a row and a column with one piece clears both, and Lines goes up by 2.
4. Help me shows a valid preview and does not place the piece by itself.
5. Undo after a clearing move restores the cleared squares, the piece and the Lines count.
6. Over 200 automated deals at each level, every dealt set contains a piece that fits.
7. When no piece fits, the "Well played!" card appears.
8. Rotating with a preview showing keeps the preview.
9. Reopening the app after a reboot shows the same game exactly as she left it.
10. New game during a game asks first, and Keep playing returns with nothing changed. New game after finishing starts at once.
11. Viewed in greyscale (Developer options, Simulate colour space, Monochromacy), every state is still distinguishable.
12. With Wi-Fi off, the app starts and plays normally using the last settings, with no visible error.
13. An invalid value in the sheet falls back to the default and is reported on the Setup screen.
14. Holding the flower for 2 seconds opens Setup, and a short tap does nothing.
15. Switching the device language to Hindi changes all text.

## 14. Suggested build order

1. Board, pieces, two-tap placement and line clearing, with unit tests for fitting, clearing and dealing.
2. Help me, Undo, saved state, the finish card.
3. Both orientations.
4. Setup screen and sheet settings.
5. Hindi strings, sounds, and the full acceptance pass.
