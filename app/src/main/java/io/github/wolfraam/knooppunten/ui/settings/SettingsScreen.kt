package io.github.wolfraam.knooppunten.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wolfraam.knooppunten.Language
import io.github.wolfraam.knooppunten.R
import io.github.wolfraam.knooppunten.data.AppSettings
import io.github.wolfraam.knooppunten.data.NavigationMode
import io.github.wolfraam.knooppunten.navigation.Announcement
import io.github.wolfraam.knooppunten.navigation.Speaker
import io.github.wolfraam.knooppunten.navigation.VoicePhrases
import io.github.wolfraam.knooppunten.navigation.VoiceSettings
import io.github.wolfraam.knooppunten.navigation.VoiceStatus

private data class ModeOption(val mode: NavigationMode, @StringRes val title: Int, @StringRes val description: Int)

private val MODES = listOf(
    ModeOption(
        NavigationMode.SCREEN,
        R.string.mode_screen,
        R.string.mode_screen_text,
    ),
    ModeOption(
        NavigationMode.SCREEN_AND_VOICE,
        R.string.mode_screen_voice,
        R.string.mode_screen_voice_text,
    ),
    ModeOption(
        NavigationMode.VOICE_ONLY,
        R.string.mode_voice,
        R.string.mode_voice_text,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit, onAbout: () -> Unit) {
    val mode by settings.navigationMode.collectAsStateWithLifecycle()
    val voice by settings.voice.collectAsStateWithLifecycle()
    val askOffline by settings.askOfflineMap.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back)) }
                },
                title = { Text(stringResource(R.string.settings)) },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.navigate),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    Column(Modifier.selectableGroup()) {
                        MODES.forEach { option ->
                            ModeRow(option, selected = option.mode == mode, onSelect = { settings.setNavigationMode(option.mode) })
                        }
                    }
                    if (mode.voice) VoiceCheck(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
                }
            }
            if (mode.voice) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text(
                            stringResource(R.string.spoken_messages),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        ANNOUNCEMENTS.forEach { option ->
                            val on = option.announcement in voice.enabled
                            val description = if (option.announcement == Announcement.DISTANCE) {
                                distanceDescription(voice.distanceEveryKm)
                            } else stringResource(option.description)
                            SwitchRow(stringResource(option.title), description, on) { settings.setAnnouncement(option.announcement, it) }
                            if (option.announcement == Announcement.WARNING && on) {
                                WarnChoice(voice.warnAtM, onToggle = settings::setWarnAt)
                            }
                            if (option.announcement == Announcement.OFF_ROUTE && on) {
                                OffRouteRepeatChoice(voice.offRouteRepeatS, onSelect = settings::setOffRouteRepeatS)
                            }
                            if (option.announcement == Announcement.DISTANCE && on) {
                                DistanceChoice(voice.distanceEveryKm, onSelect = settings::setDistanceEveryKm)
                            }
                        }
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.offline_map),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                    SwitchRow(
                        stringResource(R.string.offline_ask),
                        stringResource(R.string.offline_ask_setting_text),
                        askOffline,
                        settings::setAskOfflineMap,
                    )
                }
            }
            Text(
                stringResource(R.string.settings_notification_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(onClick = onAbout)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.about), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.about_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private data class AnnouncementOption(val announcement: Announcement, @StringRes val title: Int, @StringRes val description: Int)

private val ANNOUNCEMENTS = listOf(
    AnnouncementOption(Announcement.NEXT_NODE, R.string.say_next, R.string.say_next_text),
    AnnouncementOption(Announcement.WARNING, R.string.say_warning, R.string.say_warning_text),
    AnnouncementOption(Announcement.OFF_ROUTE, R.string.say_off_route, R.string.say_off_route_text),
    AnnouncementOption(Announcement.WRONG_WAY, R.string.say_wrong_way, R.string.say_wrong_way_text),
    // De uitleg hangt af van de gekozen afstand: zie distanceDescription.
    AnnouncementOption(Announcement.DISTANCE, R.string.say_distance, R.string.say_distance_text),
    AnnouncementOption(Announcement.ARRIVAL, R.string.say_arrival, R.string.say_arrival_text),
)

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Om de hoeveel kilometer de resterende afstand gezegd wordt: één keuze. */
@Composable
private fun DistanceChoice(selected: Int, onSelect: (Int) -> Unit) {
    ChoiceChips(stringResource(R.string.choice_distance), Modifier.selectableGroup()) {
        VoiceSettings.DISTANCE_CHOICES.forEach { km ->
            FilterChip(
                selected = km == selected,
                onClick = { onSelect(km) },
                label = { Text("$km km") },
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

/** Uitleg bij de resterende afstand, met een voorbeeld voor de gekozen [km]: geteld tot het eind. */
@Composable
private fun distanceDescription(km: Int): String = stringResource(R.string.say_distance_text, 3 * km, 2 * km, km)

/** Om de hoeveel seconden naast de route herhaald wordt waar de route ligt: één keuze. */
@Composable
private fun OffRouteRepeatChoice(selected: Int, onSelect: (Int) -> Unit) {
    ChoiceChips(stringResource(R.string.choice_repeat), Modifier.selectableGroup()) {
        VoiceSettings.OFF_ROUTE_REPEAT_CHOICES.forEach { s ->
            FilterChip(
                selected = s == selected,
                onClick = { onSelect(s) },
                label = {
                    Text(
                        when {
                            s == 0 -> stringResource(R.string.choice_repeat_never)
                            s % 60 == 0 -> "${s / 60} min"
                            else -> "$s s"
                        }
                    )
                },
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

/** Op hoeveel meter voor een knooppunt de vooraankondiging komt: één of meer keuzes. */
@Composable
private fun WarnChoice(selected: Set<Int>, onToggle: (Int, Boolean) -> Unit) {
    ChoiceChips(stringResource(R.string.choice_warning)) {
        VoiceSettings.WARN_CHOICES.forEach { m ->
            val on = m in selected
            FilterChip(
                selected = on,
                // De laatste afstand blijft aan; helemaal uit kan met de schakelaar.
                onClick = { onToggle(m, !on) },
                label = { Text(if (m == 1000) "1 km" else "$m m") },
                modifier = Modifier.semantics { role = Role.Checkbox },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(caption: String, modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) { chips() }
    }
}

@Composable
private fun ModeRow(option: ModeOption, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Column(Modifier.weight(1f).padding(top = 10.dp, end = 12.dp)) {
            Text(stringResource(option.title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(option.description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Stem uitproberen, en een waarschuwing als er geen stem in de taal van de app is. */
@Composable
private fun VoiceCheck(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    val status by speaker.status.collectAsStateWithLifecycle()
    var installFailed by remember { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (status) {
            VoiceStatus.NO_VOICE -> {
                Text(
                    stringResource(R.string.voice_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                FilledTonalButton(onClick = {
                    try {
                        context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                    } catch (_: ActivityNotFoundException) {
                        installFailed = true
                    }
                }) { Text(stringResource(R.string.voice_install)) }
                if (installFailed) {
                    Text(
                        stringResource(R.string.voice_install_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            VoiceStatus.UNAVAILABLE -> Text(
                stringResource(R.string.voice_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            else -> OutlinedButton(
                onClick = {
                    val example = VoicePhrases.of(Language.current).warning(300.0, "42", afterRef = "17", turn = 90f)
                    speaker.speak(example, interrupt = true)
                },
                enabled = status == VoiceStatus.READY,
            ) {
                Icon(painterResource(R.drawable.ic_volume), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.voice_test), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
