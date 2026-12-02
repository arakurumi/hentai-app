package com.kurumi.hentai.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kurumi.hentai.R
import com.kurumi.hentai.ui.icons.HentaiIcons

private val SpeedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private enum class SettingsPane { MAIN, QUALITY, SPEED, SUBTITLES }

@Composable
internal fun SettingsMenu(
    state: PlayerUiState,
    onQuality: (QualityOption?) -> Unit,
    onStream: (String?) -> Unit,
    onSubtitle: (SubtitleOption?) -> Unit,
    onSpeed: (Float) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var pane by remember { mutableStateOf(SettingsPane.MAIN) }

    Box {
        CompactIconButton(
            icon = HentaiIcons.Settings,
            contentDescription = stringResource(R.string.player_playback_settings),
            onClick = {
                pane = SettingsPane.MAIN
                expanded = true
            },
            containerSize = 32.dp,
            iconSize = 18.dp,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(196.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            when (pane) {
                SettingsPane.MAIN -> {
                    SettingsMenuRow(
                        label = stringResource(R.string.player_quality),
                        value = when {
                            state.streamQualityLabels.isNotEmpty() -> state.selectedStreamLabel
                                ?: stringResource(R.string.player_auto)
                            state.isAutoQuality -> stringResource(R.string.player_auto)
                            else -> state.selectedQualityLabel ?: stringResource(R.string.player_auto)
                        },
                    ) { pane = SettingsPane.QUALITY }
                    SettingsMenuRow(
                        label = stringResource(R.string.player_speed),
                        value = formatSpeed(state.speed),
                    ) { pane = SettingsPane.SPEED }
                    if (state.subtitles.isNotEmpty()) {
                        SettingsMenuRow(
                            label = stringResource(R.string.player_subtitle),
                            value = state.selectedSubtitleLabel ?: stringResource(R.string.player_off),
                        ) { pane = SettingsPane.SUBTITLES }
                    }
                }

                SettingsPane.QUALITY -> {
                    SettingsHeaderRow(stringResource(R.string.player_quality)) { pane = SettingsPane.MAIN }
                    if (state.streamQualityLabels.isNotEmpty()) {
                        SettingsOptionRow(stringResource(R.string.player_auto), state.selectedStreamLabel == null) {
                            expanded = false
                            onStream(null)
                        }
                        state.streamQualityLabels.forEach { label ->
                            SettingsOptionRow(label, state.selectedStreamLabel == label) {
                                expanded = false
                                onStream(label)
                            }
                        }
                    } else {
                        SettingsOptionRow(stringResource(R.string.player_auto), state.isAutoQuality) {
                            expanded = false
                            onQuality(null)
                        }
                        state.qualities.forEach { option ->
                            SettingsOptionRow(
                                label = option.label,
                                selected = !state.isAutoQuality && state.selectedQualityLabel == option.label,
                            ) {
                                expanded = false
                                onQuality(option)
                            }
                        }
                    }
                }

                SettingsPane.SPEED -> {
                    SettingsHeaderRow(stringResource(R.string.player_speed)) { pane = SettingsPane.MAIN }
                    SpeedOptions.forEach { option ->
                        SettingsOptionRow(formatSpeed(option), option == state.speed) {
                            expanded = false
                            onSpeed(option)
                        }
                    }
                }

                SettingsPane.SUBTITLES -> {
                    SettingsHeaderRow(stringResource(R.string.player_subtitle)) { pane = SettingsPane.MAIN }
                    SettingsOptionRow(stringResource(R.string.player_off), state.selectedSubtitleLabel == null) {
                        expanded = false
                        onSubtitle(null)
                    }
                    state.subtitles.forEach { option ->
                        SettingsOptionRow(option.label, state.selectedSubtitleLabel == option.label) {
                            expanded = false
                            onSubtitle(option)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMenuRow(
    label: String,
    value: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        if (value != null) {
            Spacer(Modifier.weight(1f))
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = HentaiIcons.Back,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(13.dp)
                    .rotate(180f),
            )
        }
    }
}

@Composable
private fun SettingsHeaderRow(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onBack)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = HentaiIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingsOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = HentaiIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private fun formatSpeed(speed: Float): String {
    val rounded = (speed * 100).toInt() / 100f
    return if (rounded % 1f == 0f) "${rounded.toInt()}x" else "${rounded}x"
}
