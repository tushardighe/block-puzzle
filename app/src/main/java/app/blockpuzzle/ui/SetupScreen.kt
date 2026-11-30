package app.blockpuzzle.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.blockpuzzle.GameViewModel
import app.blockpuzzle.R
import app.blockpuzzle.SetupState
import app.blockpuzzle.domain.FetchError
import app.blockpuzzle.domain.SettingLine
import java.text.DateFormat
import java.util.Date

private val Title = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(900), fontSize = 34.sp, color = Palette.Ink)
private val Heading = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(900), fontSize = 22.sp, color = Palette.Ink)
private val Body = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(700), fontSize = 18.sp, lineHeight = 25.sp, color = Palette.SecondaryText)
private val Strong = Body.copy(fontWeight = FontWeight(900), color = Palette.Ink)
private val ButtonText = TextStyle(fontFamily = Nunito, fontWeight = FontWeight(900), fontSize = 18.sp)

/**
 * The admin's screen (PRD 7): the sheet link, Refresh now, the status of the last fetch and a
 * read-only list of the settings in use. Everything else is changed in the sheet.
 */
@Composable
fun SetupScreen(setup: SetupState, vm: GameViewModel, modifier: Modifier = Modifier) {
    var link by rememberSaveable(setup.link) { mutableStateOf(setup.link) }
    val focus = LocalFocusManager.current
    val save = {
        focus.clearFocus()
        vm.onSaveLink(link)
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Flower(44.dp)
                Text(stringResource(R.string.setup_title), style = Title)
            }
            Text(stringResource(R.string.setup_intro), style = Body)

            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                label = { Text(stringResource(R.string.setup_link_label)) },
                singleLine = true,
                textStyle = Body.copy(color = Palette.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(onClick = save) { Text(stringResource(R.string.setup_save), style = ButtonText) }
                OutlinedButton(onClick = vm::onRefresh, enabled = setup.link.isNotEmpty() && !setup.fetching) {
                    Text(stringResource(R.string.setup_refresh), style = ButtonText)
                }
            }

            Text(stringResource(R.string.setup_status), style = Heading, modifier = Modifier.padding(top = 10.dp))
            Status(setup)

            Text(stringResource(R.string.setup_current), style = Heading, modifier = Modifier.padding(top = 10.dp))
            Column {
                for (line in setup.lines) {
                    HorizontalDivider(color = Palette.SoftBorder)
                    SettingRow(line)
                }
                HorizontalDivider(color = Palette.SoftBorder)
            }

            Button(onClick = vm::closeSetup, modifier = Modifier.padding(top = 10.dp)) {
                Text(stringResource(R.string.setup_back), style = ButtonText)
            }
        }
    }
}

/** The last error in plain words, and the time of the last successful fetch. */
@Composable
private fun Status(setup: SetupState) {
    val lastRead = if (setup.fetchedAt > 0) {
        val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(setup.fetchedAt))
        stringResource(R.string.status_last_read, time)
    } else null
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            setup.fetching -> Text(stringResource(R.string.status_fetching), style = Body)
            setup.link.isEmpty() -> Text(stringResource(R.string.status_no_link), style = Body)
            setup.error != null -> {
                val message = when (setup.error) {
                    FetchError.BadLink -> R.string.error_bad_link
                    FetchError.Unreachable -> R.string.error_unreachable
                    FetchError.NotShared -> R.string.error_not_shared
                    FetchError.NoBlocksTab -> R.string.error_no_tab
                }
                Text(stringResource(message), style = Strong)
                if (lastRead != null) Text(lastRead + " " + stringResource(R.string.status_using_last), style = Body)
            }
            lastRead != null -> Text(lastRead, style = Body)
            else -> Text(stringResource(R.string.status_never), style = Body)
        }
    }
}

@Composable
private fun SettingRow(line: SettingLine) {
    val allowed = line.key.allowed.joinToString(", ")
    val source = when {
        line.fromSheet -> stringResource(R.string.source_sheet)
        line.rejected == null -> stringResource(R.string.source_default)
        line.rejected.isEmpty() -> stringResource(R.string.source_blank, allowed)
        else -> stringResource(R.string.source_rejected, line.rejected, allowed)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(line.key.key, style = Body, modifier = Modifier.width(170.dp))
        Text(line.value, style = Strong, modifier = Modifier.width(130.dp))
        Text(source, style = if (line.rejected != null) Strong else Body, modifier = Modifier.weight(1f))
    }
}
