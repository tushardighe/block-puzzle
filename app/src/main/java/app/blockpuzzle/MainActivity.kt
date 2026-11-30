package app.blockpuzzle

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.blockpuzzle.ui.GameScreen
import app.blockpuzzle.ui.LocalScale
import app.blockpuzzle.ui.Palette
import app.blockpuzzle.ui.Scale
import app.blockpuzzle.ui.SetupScreen
import app.blockpuzzle.ui.BlockPuzzleTheme

/**
 * The single activity. Rotation is handled in place (manifest configChanges) and everything lives
 * in [GameViewModel], so the game, the selected piece, the preview and any card survive it.
 */
class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // The screen stays on while the game is in the foreground (PRD 5.10).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideStatusBar()

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            BlockPuzzleTheme(state.settings.colour) { Host(state, vm) }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onForegrounded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The system can bring the bar back (after a swipe or the keyboard); hide it again.
        if (hasFocus) hideStatusBar()
    }

    private fun hideStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }
}

@Composable
private fun Host(state: UiState, vm: GameViewModel) {
    // Back does nothing on the game screen; it closes a card or Setup.
    BackHandler {
        when {
            state.screen == Screen.Setup -> vm.closeSetup()
            state.askNew -> vm.dismissNewGame()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Ground)) {
        // The scale comes from the area inside the navigation bar, and ignores the keyboard so
        // Setup does not shrink when it opens.
        val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        val padding = insets.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val scale = Scale.of(
            width = maxWidth - padding.calculateLeftPadding(direction) - padding.calculateRightPadding(direction),
            height = maxHeight - padding.calculateTopPadding() - padding.calculateBottomPadding(),
        )
        CompositionLocalProvider(LocalScale provides scale) {
            // The cards dim the whole screen, so the game screen applies the insets itself.
            val inside = Modifier.windowInsetsPadding(insets)
            when (state.screen) {
                Screen.Game -> GameScreen(state, vm, inside)
                Screen.Setup -> SetupScreen(state.setup, vm, inside.windowInsetsPadding(WindowInsets.ime))
            }
        }
    }
}
