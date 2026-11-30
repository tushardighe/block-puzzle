# Block Puzzle

A block puzzle for an 88-year-old with low vision, for a 12.1 inch Android tablet. She fits pieces onto an 8 x 8 board with taps; full rows and columns clear. Requirements: [docs/block-puzzle-prd.md](docs/block-puzzle-prd.md).

A standalone app: Kotlin, Jetpack Compose, single activity, package `app.blockpuzzle`, `minSdk 30`.

## Build and install

```
gradlew testDebugUnitTest assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Settings sheet

Options are changed in a Google Sheet shared as "Anyone with the link can view". The app reads only a tab named `Blocks`: a header row, then one setting per row. Paste the sheet's link in Setup (hold the flower for 2 seconds).

| setting | value |
|---|---|
| level | gentle |
| help_button | yes |
| colour | rose |
| sounds | yes |

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| `level` | `gentle`, `standard` | `gentle` | Next new game |
| `help_button` | `yes`, `no` | `yes` | Immediately |
| `colour` | `rose`, `plum`, `lavender` | `rose` | Immediately |
| `sounds` | `yes`, `no` | `yes` | Immediately |

## Screenshots

Taken on an emulator at the tablet's resolution (3000 x 2120), saved at half size in [docs/screenshots](docs/screenshots).

### Playing, landscape

| | |
|---|---|
| A game in progress ![A game in progress](docs/screenshots/01-game-landscape.png) | First tap: a piece is selected ![A piece is selected](docs/screenshots/02-piece-selected.png) |
| Second tap: a preview that fits ![A preview that fits](docs/screenshots/03-preview-fits.png) | A preview that does not fit ![A preview that does not fit](docs/screenshots/04-preview-does-not-fit.png) |
| Help me suggests a spot ![Help me](docs/screenshots/05-help-me.png) | After a line cleared ![A line cleared](docs/screenshots/06-line-cleared.png) |

### Cards and Setup

| | |
|---|---|
| New game asks first ![New game card](docs/screenshots/07-new-game-card.png) | No piece fits ![Well played card](docs/screenshots/08-well-played.png) |
| Setup, for the admin ![Setup](docs/screenshots/09-setup.png) | |

### Portrait

| | |
|---|---|
| English ![Portrait](docs/screenshots/10-game-portrait.png) | Hindi ![Portrait in Hindi](docs/screenshots/11-hindi-portrait.png) |
