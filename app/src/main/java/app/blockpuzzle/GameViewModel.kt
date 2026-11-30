package app.blockpuzzle

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.blockpuzzle.domain.Board
import app.blockpuzzle.domain.FetchError
import app.blockpuzzle.domain.Game
import app.blockpuzzle.domain.GameCodec
import app.blockpuzzle.domain.Level
import app.blockpuzzle.domain.SettingLine
import app.blockpuzzle.domain.Settings
import app.blockpuzzle.domain.SheetCache
import app.blockpuzzle.domain.SheetSettings
import app.blockpuzzle.platform.FetchResult
import app.blockpuzzle.platform.SheetFetcher
import app.blockpuzzle.platform.Sounds
import app.blockpuzzle.platform.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class Screen { Game, Setup }

/** What the Setup screen shows about the sheet. */
data class SetupState(
    val link: String = "",
    val fetching: Boolean = false,
    val fetchedAt: Long = 0,
    val error: FetchError? = null,
    val lines: List<SettingLine> = emptyList(),
)

data class UiState(
    /** Null only for the moment it takes to read the saved game. */
    val game: Game? = null,
    /** The squares of the lines that have just cleared, shown for 400 ms before they empty (PRD 5.5). */
    val flash: Long = 0L,
    val settings: Settings = Settings(),
    val screen: Screen = Screen.Game,
    /** The "Start a new game?" card is showing. */
    val askNew: Boolean = false,
    /** She tapped outside the "Well played!" card, to look at the board or to undo. */
    val finishHidden: Boolean = false,
    val setup: SetupState = SetupState(),
) {
    val showFinish: Boolean get() = game?.finished == true && flash == 0L && !finishHidden && !askNew
}

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val sounds = Sounds()
    private val random = Random.Default

    // Saves run one at a time, in order, and are not cancelled when the screen goes away.
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var sheet = SheetCache()
    private var loaded = false
    private var flashing: Job? = null
    private var fetch: Job? = null
    private val lastTap = HashMap<String, Long>()

    init {
        viewModelScope.launch {
            val (cache, saved) = withContext(Dispatchers.IO) { storage.readSheet() to storage.readGame() }
            sheet = cache
            publishSheet()
            loaded = true
            // A missing or damaged save falls back to a fresh game (PRD 11).
            val game = saved?.let(GameCodec::decode)
            if (game != null) _state.update { it.copy(game = game) } else newGame()
            fetchIfStale()
        }
    }

    // ---- Playing ----

    fun onPiece(slot: Int) = play("piece$slot") { it.tapPiece(slot) }

    /** The board is one control for the debounce, so a doubled tap can never show and place a piece. */
    fun onCell(cell: Int) = play("board") { it.tapCell(cell, random) }

    fun onUndo() = play("undo") { it.undo() }

    fun onHelp() = play("help") { it.help() }

    /** Applies one tap of hers. A tap that changes nothing saves nothing. */
    private fun play(control: String, change: (Game) -> Game) {
        val game = _state.value.game ?: return
        if (!accept(control)) return
        click()
        val next = change(game)
        if (next == game) return
        flashing?.cancel()
        // A longer history means a piece was placed: the full lines of the board with the piece on it.
        val flash = if (next.history.size > game.history.size) Board.fullLines(game.board or game.previewMask) else 0L
        // Once she has put the finish card aside it stays aside until the game is finished afresh.
        val stillFinished = game.finished && next.finished
        _state.update { it.copy(game = next, flash = flash, finishHidden = it.finishHidden && stillFinished) }
        save(next)
        if (flash != 0L) {
            flashing = viewModelScope.launch {
                delay(FLASH_MILLIS)
                _state.update { it.copy(flash = 0L) }
            }
        }
    }

    fun onNewGame() {
        val state = _state.value
        val game = state.game ?: return
        if (!accept("new")) return
        click()
        // A finished game has nothing to lose, so it starts at once (PRD 5.8).
        if (game.finished) newGame() else _state.update { it.copy(askNew = true) }
    }

    fun onKeepPlaying() {
        if (!_state.value.askNew || !accept("keep")) return
        click()
        dismissNewGame()
    }

    /** Tapping outside the card, or system Back. */
    fun dismissNewGame() = _state.update { it.copy(askNew = false) }

    /** New game on either card. */
    fun onConfirmNewGame() {
        if (_state.value.game == null || !accept("confirm")) return
        click()
        newGame()
    }

    /** Tapping outside the "Well played!" card leaves the board, and Undo, in reach (PRD 5.9). */
    fun hideFinish() = _state.update { it.copy(finishHidden = true) }

    /** Debounce: a second tap on the same control within 300 ms is ignored (PRD 5). */
    private fun accept(control: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastTap[control]
        if (last != null && now - last < DEBOUNCE_MILLIS) return false
        lastTap[control] = now
        return true
    }

    private fun click() {
        if (_state.value.settings.sounds) sounds.click()
    }

    /** The level in the settings applies from here on; it never changes a game in progress (PRD 8.2). */
    private fun newGame() {
        flashing?.cancel()
        val level: Level = _state.value.settings.level
        val game = Game.start(level, random)
        _state.update { it.copy(game = game, flash = 0L, askNew = false, finishHidden = false) }
        save(game)
    }

    private fun save(game: Game) {
        saver.launch { storage.writeGame(GameCodec.encode(game)) }
    }

    // ---- Setup and the settings sheet ----

    fun openSetup() = _state.update { it.copy(screen = Screen.Setup, askNew = false) }

    fun closeSetup() = _state.update { it.copy(screen = Screen.Game) }

    fun onSaveLink(text: String) {
        val link = text.trim()
        fetch?.cancel()
        // With the link removed there is no sheet, so the game returns to the defaults.
        sheet = if (link.isEmpty()) SheetCache() else sheet.copy(link = link, error = null)
        persistSheet()
        publishSheet(fetching = false)
        fetchNow()
    }

    fun onRefresh() = fetchNow()

    /** The app came to the foreground (PRD 8.3). */
    fun onForegrounded() {
        if (loaded) fetchIfStale()
    }

    private fun fetchIfStale() {
        val age = System.currentTimeMillis() - sheet.fetchedAt
        if (age > STALE_MILLIS || age < 0) fetchNow()
    }

    private fun fetchNow() {
        val link = sheet.link
        if (link.isEmpty() || fetch?.isActive == true) return
        val url = SheetSettings.fetchUrl(link)
        if (url == null) {
            sheet = sheet.copy(error = FetchError.BadLink)
            persistSheet()
            publishSheet()
            return
        }
        fetch = viewModelScope.launch {
            publishSheet(fetching = true)
            val result = withContext(Dispatchers.IO) { SheetFetcher.fetch(url) }
            sheet = when (result) {
                is FetchResult.Ok ->
                    // Google answers with the first tab when there is none named Blocks, so a tab
                    // holding no setting at all is an error, and the last good settings stay.
                    if (SheetSettings.parse(result.text).recognised) {
                        sheet.copy(csv = result.text, fetchedAt = System.currentTimeMillis(), error = null)
                    } else {
                        sheet.copy(error = FetchError.NoBlocksTab)
                    }
                FetchResult.Unreachable -> sheet.copy(error = FetchError.Unreachable)
                FetchResult.NotASheet -> sheet.copy(error = FetchError.NotShared)
            }
            persistSheet()
            publishSheet(fetching = false)
        }
    }

    private fun persistSheet() {
        val cache = sheet
        saver.launch { storage.writeSheet(cache) }
    }

    /** Puts the settings now in force, and what Setup says about them, on screen. */
    private fun publishSheet(fetching: Boolean = _state.value.setup.fetching) {
        val report = SheetSettings.parse(sheet.csv)
        _state.update {
            it.copy(
                settings = report.settings,
                setup = SetupState(sheet.link, fetching, sheet.fetchedAt, sheet.error, report.lines),
            )
        }
    }

    override fun onCleared() {
        sounds.release()
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 300L
        const val FLASH_MILLIS = 400L
        const val STALE_MILLIS = 15 * 60 * 1000L
    }
}
