package app.blockpuzzle.domain

import kotlinx.serialization.Serializable

@Serializable
enum class Level(val key: String) { Gentle("gentle"), Standard("standard") }

enum class Accent(val key: String) { Rose("rose"), Plum("plum"), Lavender("lavender") }

/** The options the admin sets in the sheet (PRD 8.2). The defaults here are the PRD's defaults. */
data class Settings(
    val level: Level = Level.Gentle,
    val helpButton: Boolean = true,
    val colour: Accent = Accent.Rose,
    val sounds: Boolean = true,
)

/** Every setting, in the order the Setup screen lists them. [allowed] starts with the default. */
enum class SettingKey(val key: String, val allowed: List<String>) {
    Level("level", listOf("gentle", "standard")),
    HelpButton("help_button", YES_NO),
    Colour("colour", listOf("rose", "plum", "lavender")),
    Sounds("sounds", YES_NO);

    val default: String get() = allowed.first()
}

private val YES_NO = listOf("yes", "no")

/**
 * One row of the Setup screen's list. [value] is the value in use. [rejected] is what the sheet
 * said when that was not an allowed value (empty when the sheet's cell was blank), else null.
 */
data class SettingLine(val key: SettingKey, val value: String, val fromSheet: Boolean, val rejected: String? = null)

data class SettingsReport(val settings: Settings, val lines: List<SettingLine>, val recognised: Boolean)

/** Why the sheet could not be read, for the Setup screen. */
@Serializable
enum class FetchError { BadLink, Unreachable, NotShared, NoBlocksTab }

/** What is kept on the device about the sheet: the link, and the last good copy of the tab. */
@Serializable
data class SheetCache(
    val link: String = "",
    val csv: String? = null,
    /** Wall-clock time of the last successful fetch, 0 if never. */
    val fetchedAt: Long = 0,
    /** The outcome of the most recent attempt, null when it worked. */
    val error: FetchError? = null,
)

/** Reading the `Blocks` tab: two columns, setting and value (PRD 8). */
object SheetSettings {

    private val LINK_ID = Regex("/spreadsheets/(?:u/\\d+/)?d/([A-Za-z0-9_-]{15,})")
    private val BARE_ID = Regex("[A-Za-z0-9_-]{25,}")
    private val YES = setOf("yes", "y", "true", "on", "1")
    private val NO = setOf("no", "n", "false", "off", "0")

    /** The sheet id inside whatever the admin pasted: any docs.google.com sheet link, or the id alone. */
    fun sheetId(link: String): String? {
        val text = link.trim()
        LINK_ID.find(text)?.let { return it.groupValues[1] }
        return text.takeIf { BARE_ID.matches(it) }
    }

    /**
     * The address of the `Blocks` tab as CSV. `headers=1` stops Google guessing how many header
     * rows there are, which it gets wrong for a tab that is all text.
     */
    fun fetchUrl(link: String): String? = sheetId(link)?.let {
        "https://docs.google.com/spreadsheets/d/$it/gviz/tq?tqx=out:csv&sheet=Blocks&headers=1"
    }

    /**
     * Forgiving: names and values are trimmed and case-insensitive, unknown rows are ignored, and
     * an invalid value falls back to that setting's default and is reported. Null gives the defaults.
     */
    fun parse(csv: String?): SettingsReport {
        val raw = HashMap<SettingKey, String>()
        for (row in parseCsv(csv.orEmpty())) {
            val name = normalise(row.getOrElse(0) { "" })
            val key = SettingKey.entries.firstOrNull { it.key == name } ?: if (name == "color") SettingKey.Colour else continue
            raw[key] = row.getOrElse(1) { "" }.trim()
        }
        val lines = SettingKey.entries.map { key ->
            val said = raw[key]
            val value = said?.let { canonical(key, it) }
            when {
                said == null -> SettingLine(key, key.default, fromSheet = false)
                value == null -> SettingLine(key, key.default, fromSheet = false, rejected = said)
                else -> SettingLine(key, value, fromSheet = true)
            }
        }
        val value = lines.associate { it.key to it.value }
        fun yes(key: SettingKey) = value[key] == "yes"
        val settings = Settings(
            level = Level.entries.first { it.key == value[SettingKey.Level] },
            helpButton = yes(SettingKey.HelpButton),
            colour = Accent.entries.first { it.key == value[SettingKey.Colour] },
            sounds = yes(SettingKey.Sounds),
        )
        return SettingsReport(settings, lines, recognised = raw.isNotEmpty())
    }

    private fun normalise(text: String): String =
        text.trim().lowercase().replace(Regex("[\\s-]+"), "_")

    /** The allowed value that [said] means, or null. */
    private fun canonical(key: SettingKey, said: String): String? {
        val word = normalise(said)
        return when {
            key.allowed === YES_NO -> when (word.removeSuffix(".0")) {
                in YES -> "yes"
                in NO -> "no"
                else -> null
            }
            else -> word.takeIf { it in key.allowed }
        }
    }

    /** RFC 4180 CSV: quoted cells may hold commas, line breaks and doubled quotes. */
    internal fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = if (text.startsWith(Char(0xFEFF))) 1 else 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"')
                    i++
                }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' -> quoted = true
                c == ',' -> {
                    row += cell.toString()
                    cell.setLength(0)
                }
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row += cell.toString()
                    cell.setLength(0)
                    rows += row
                    row = ArrayList()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            rows += row
        }
        return rows
    }
}
