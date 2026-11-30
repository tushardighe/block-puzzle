package app.blockpuzzle.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.blockpuzzle.GameViewModel
import app.blockpuzzle.R
import app.blockpuzzle.UiState
import app.blockpuzzle.domain.Game
import app.blockpuzzle.domain.Headline
import app.blockpuzzle.domain.Settings
import app.blockpuzzle.domain.Shape

/** Her one screen (PRD 5). Sizes are mockup pixels through [LocalScale]. */
@Composable
@Suppress("ModifierParameter") // [insets] goes on the layout only; the cards cover the whole screen.
fun GameScreen(state: UiState, vm: GameViewModel, insets: Modifier = Modifier) {
    val game = state.game
    Box(Modifier.fillMaxSize()) {
        if (game != null) Box(insets.fillMaxSize()) { GameLayout(game, state.flash, state.settings, vm) }

        Card(visible = state.askNew, onOutside = vm::dismissNewGame) { NewGameCard(vm) }
        Card(visible = state.showFinish, onOutside = vm::hideFinish) { FinishCard(game?.lines ?: 0, vm) }
    }
}

@Composable
private fun GameLayout(game: Game, flash: Long, settings: Settings, vm: GameViewModel) {
    val s = LocalScale.current
    val rows = Arrangement.spacedBy(s.dp(18))
    val buttons = Arrangement.spacedBy(s.dp(12))
    val pieces = Arrangement.spacedBy(s.dp(14))
    BoxWithConstraints(Modifier.fillMaxSize().padding(s.dp(40))) {
        if (maxWidth > maxHeight) {
            // Landscape: the board on the left, everything else in a column on the right. On a
            // squarer screen the board gives way so the column keeps a workable width.
            val side = minOf(maxHeight, s.dp(770), maxWidth - s.dp(36 + 330)).coerceAtLeast(0.dp)
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(36)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardView(game, flash, vm::onCell, Modifier.size(side))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = rows) {
                    HeadlineRow(game, vm, Modifier.fillMaxWidth().height(s.dp(84)))
                    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = pieces) {
                        for (slot in game.pieces.indices) {
                            PieceSlot(game, slot, blockPx = 40, vm, Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                        UndoAndHelp(settings, vm)
                    }
                    Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                        LinesAndNewGame(game, vm)
                    }
                }
            }
        } else {
            // Portrait: one column. The board gives way before the pieces get too small to read.
            val others = s.dp(84 + 190 + 100) + s.dp(18) * 3
            val side = minOf(maxWidth, s.dp(690), maxHeight - others).coerceAtLeast(0.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = rows, horizontalAlignment = Alignment.CenterHorizontally) {
                HeadlineRow(game, vm, Modifier.fillMaxWidth().height(s.dp(84)))
                BoardView(game, flash, vm::onCell, Modifier.size(side))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = pieces) {
                    for (slot in game.pieces.indices) {
                        PieceSlot(game, slot, blockPx = 52, vm, Modifier.weight(1f).fillMaxHeight())
                    }
                }
                Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = buttons) {
                    Row(Modifier.weight(3f).fillMaxHeight(), horizontalArrangement = buttons) { UndoAndHelp(settings, vm) }
                    Row(Modifier.weight(2f).fillMaxHeight(), horizontalArrangement = buttons) { LinesAndNewGame(game, vm) }
                }
            }
        }
    }
}

/** The game's name, or a short message, with the flower on the right. */
@Composable
private fun HeadlineRow(game: Game, vm: GameViewModel, modifier: Modifier) {
    val s = LocalScale.current
    val message = when (game.headline) {
        Headline.Title -> null
        Headline.TapBoard -> stringResource(R.string.now_tap_board)
        Headline.TapAgain -> stringResource(R.string.tap_again)
        Headline.NoFit -> stringResource(R.string.does_not_fit)
        Headline.ChooseFirst -> stringResource(R.string.choose_first)
        Headline.Cleared ->
            if (game.cleared == 1) stringResource(R.string.cleared_one)
            else stringResource(R.string.cleared_many, game.cleared.toString())
        Headline.Help -> stringResource(R.string.fits_here)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val space = Modifier.weight(1f).fillMaxHeight().padding(end = s.dp(12))
        if (message == null) {
            FitText(stringResource(R.string.title), s.text(42, color = LocalAccent.current, lineHeight = 1.12f), space, align = Alignment.CenterStart)
        } else {
            FitText(message, s.text(28, lineHeight = 1.12f), space, maxLines = 2, align = Alignment.CenterStart)
        }
        HoldFlower(s.dp(76), onHeld = vm::openSetup)
    }
}

/**
 * One of the three pieces in its button (PRD 5.3). The selected one turns yellow with a thick dark
 * border; a used one leaves a dashed empty slot that is not a control.
 */
@Composable
private fun PieceSlot(game: Game, slot: Int, blockPx: Int, vm: GameViewModel, modifier: Modifier) {
    val s = LocalScale.current
    val shape = game.pieces[slot]
    if (shape < 0) {
        Canvas(modifier) {
            val px = s.dp(1).toPx()
            val line = 4f * px
            drawRoundRect(
                Palette.SoftLine,
                Offset(line / 2, line / 2),
                Size(size.width - line, size.height - line),
                CornerRadius(22f * px),
                style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f * px, 10f * px))),
            )
        }
        return
    }
    val selected = game.selected == slot
    val label = stringResource(R.string.piece, (slot + 1).toString())
    Pressable({ vm.onPiece(slot) }, modifier.semantics { contentDescription = label }) {
        Canvas(Modifier.matchParentSize()) {
            val px = s.dp(1).toPx()
            val line = (if (selected) 7f else 4f) * px
            val radius = 24f * px
            drawRoundRect(if (selected) Palette.Strong else Palette.White, cornerRadius = CornerRadius(radius))
            drawRoundRect(
                if (selected) Palette.Ink else Palette.SoftBorder,
                Offset(line / 2, line / 2),
                Size(size.width - line, size.height - line),
                CornerRadius(radius - line / 2),
                style = Stroke(line),
            )
            // Blocks at the mockup size, or smaller when three of them would not fit the button.
            val piece = Shape.ALL[shape]
            val gap = 3f * px
            val room = minOf(size.width, size.height) - 2 * 16f * px
            val block = minOf(blockPx * px, (room - 2 * gap) / 3f)
            val width = piece.cols * block + (piece.cols - 1) * gap
            val height = piece.rows * block + (piece.rows - 1) * gap
            val origin = Offset((size.width - width) / 2f, (size.height - height) / 2f)
            for ((row, col) in piece.blocks) {
                drawRoundRect(
                    Palette.Ink,
                    origin + Offset(col * (block + gap), row * (block + gap)),
                    Size(block, block),
                    CornerRadius(6f * px),
                )
            }
        }
    }
}

/** With Help me switched off in the sheet, Undo takes the whole space. */
@Composable
private fun RowScope.UndoAndHelp(settings: Settings, vm: GameViewModel) {
    val fill = Modifier.weight(1f).fillMaxHeight()
    ActionButton(stringResource(R.string.undo), vm::onUndo, fill)
    if (settings.helpButton) ActionButton(stringResource(R.string.help_me), vm::onHelp, fill)
}

/** "Lines: n" is the only number on the screen. */
@Composable
private fun RowScope.LinesAndNewGame(game: Game, vm: GameViewModel) {
    val s = LocalScale.current
    val fill = Modifier.weight(1f).fillMaxHeight()
    FitText(
        stringResource(R.string.lines_count, game.lines.toString()),
        s.text(30).copy(textAlign = TextAlign.Center),
        fill,
    )
    ActionButton(
        stringResource(R.string.new_game),
        vm::onNewGame,
        fill,
        fill = LocalAccent.current,
        textColor = Palette.White,
        border = 0.dp,
    )
}

/** A centred white card over the dimmed screen, fading in and out over 150 ms. */
@Composable
private fun Card(visible: Boolean, onOutside: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalScale.current
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Scrim)
                .pointerInput(onOutside) { detectTapGestures { onOutside() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(s.dp(640))
                    .clip(RoundedCornerShape(s.dp(40)))
                    .background(Palette.White)
                    // Taps on the card itself are not taps outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(s.dp(48)),
            ) { content() }
        }
    }
}

@Composable
private fun NewGameCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(20)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            stringResource(R.string.new_game_question),
            style = s.text(50, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.new_game_warning),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = s.dp(12)).height(s.dp(110)),
            horizontalArrangement = Arrangement.spacedBy(s.dp(16)),
        ) {
            val fill = Modifier.weight(1f).fillMaxHeight()
            ActionButton(stringResource(R.string.keep_playing), vm::onKeepPlaying, fill, fontPx = 34)
            ActionButton(
                stringResource(R.string.new_game),
                vm::onConfirmNewGame,
                fill,
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
                fontPx = 34,
            )
        }
    }
}

/** Shown when no piece fits. Worded as a finish, never as a loss (PRD 5.9). */
@Composable
private fun FinishCard(lines: Int, vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Flower(s.dp(140))
        BasicText(
            stringResource(R.string.well_played),
            style = s.text(56, color = LocalAccent.current, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            if (lines == 1) stringResource(R.string.finished_one) else stringResource(R.string.finished_many, lines.toString()),
            style = s.text(30, weight = 700, color = Palette.SecondaryText, lineHeight = 1.25f).copy(textAlign = TextAlign.Center),
        )
        ActionButton(
            stringResource(R.string.new_game),
            vm::onConfirmNewGame,
            Modifier.padding(top = s.dp(12)).size(s.dp(330), s.dp(110)),
            fill = LocalAccent.current,
            textColor = Palette.White,
            border = 0.dp,
            fontPx = 36,
        )
    }
}
