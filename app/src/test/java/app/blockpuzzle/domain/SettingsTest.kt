package app.blockpuzzle.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {

    private val id = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde"

    @Test
    fun noSheetGivesTheDefaults() {
        val report = SheetSettings.parse(null)
        assertEquals(Settings(Level.Gentle, true, Accent.Rose, true), report.settings)
        assertFalse(report.recognised)
        assertTrue(report.lines.none { it.fromSheet })
        assertEquals(SettingKey.entries, report.lines.map { it.key })
    }

    @Test
    fun readsEverySetting() {
        val csv = """
            "setting","value"
            "level","standard"
            "help_button","no"
            "colour","plum"
            "sounds","no"
        """.trimIndent()
        val report = SheetSettings.parse(csv)
        assertEquals(Settings(Level.Standard, false, Accent.Plum, false), report.settings)
        assertTrue(report.recognised)
        assertTrue(report.lines.all { it.fromSheet && it.rejected == null })
    }

    @Test
    fun parsingIsForgiving() {
        val csv = "Setting,Value\r\n  LEVEL , Standard \r\nhelp-button,Off\r\ncolor,LAVENDER\r\nSounds,0\r\n" +
            "something_else,42\r\n,\r\n"
        assertEquals(Settings(Level.Standard, false, Accent.Lavender, false), SheetSettings.parse(csv).settings)
        for ((word, expected) in listOf("yes" to true, "TRUE" to true, "On" to true, "1" to true, "no" to false, "false" to false, "OFF" to false, "0" to false)) {
            assertEquals(word, expected, SheetSettings.parse("setting,value\nhelp button,$word\n").settings.helpButton)
        }
    }

    @Test
    fun anInvalidValueFallsBackAndIsReported() {
        val report = SheetSettings.parse("setting,value\nlevel,harder\ncolour,plum\nsounds,\nhelp_button,maybe\n")
        assertEquals(Settings(colour = Accent.Plum), report.settings)
        val level = report.lines.first { it.key == SettingKey.Level }
        assertEquals(SettingLine(SettingKey.Level, "gentle", fromSheet = false, rejected = "harder"), level)
        assertEquals("", report.lines.first { it.key == SettingKey.Sounds }.rejected)
        assertEquals("maybe", report.lines.first { it.key == SettingKey.HelpButton }.rejected)
        assertTrue(report.lines.first { it.key == SettingKey.Colour }.fromSheet)
    }

    @Test
    fun aTabWithNoSettingsIsNotRecognised() {
        assertFalse(SheetSettings.parse("Type,Label,Link\nApp,,WhatsApp\n").recognised)
    }

    @Test
    fun findsTheSheetIdInAnyLink() {
        val expected = "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Blocks&headers=1"
        for (link in listOf(
            "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing",
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=123",
            "docs.google.com/spreadsheets/d/$id",
            "https://docs.google.com/spreadsheets/u/0/d/$id/htmlview",
            "  https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Blocks ",
            id,
        )) assertEquals(link, expected, SheetSettings.fetchUrl(link))
    }

    @Test
    fun rejectsWhatIsNotASheetLink() {
        for (link in listOf("", "hello", "https://example.com/sheet", "https://docs.google.com/spreadsheets/d/e/2PACX-1vQ/pubhtml")) {
            assertNull(link, SheetSettings.fetchUrl(link))
        }
    }

    @Test
    fun csvHandlesQuotes() {
        assertEquals(
            listOf(listOf("a", "b,c", "d\"e"), listOf("f", "")),
            SheetSettings.parseCsv(Char(0xFEFF) + "a,\"b,c\",\"d\"\"e\"\nf,"),
        )
    }
}
