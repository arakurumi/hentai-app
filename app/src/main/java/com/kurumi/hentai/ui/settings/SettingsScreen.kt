package com.kurumi.hentai.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurumi.hentai.BuildConfig
import com.kurumi.hentai.R
import com.kurumi.hentai.core.preferences.LockType
import com.kurumi.hentai.core.preferences.ThemeMode
import com.kurumi.hentai.data.source.SourceInfo
import com.kurumi.hentai.ui.components.FilterPill
import com.kurumi.hentai.ui.icons.HentaiIcons
import com.kurumi.hentai.ui.lock.AppLockSetupScreen

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    var baseUrl by remember(state.catalog.baseUrl) { mutableStateOf(state.catalog.baseUrl) }
    var lockDialog by remember { mutableStateOf<LockDialog?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SectionLabel(stringResource(R.string.settings_section_appearance)) }
            item {
                SettingsCard {
                    ThemeSelector(mode = state.themeMode, onSelect = viewModel::setThemeMode)
                }
            }

            item { SectionLabel(stringResource(R.string.settings_section_privacy)) }
            item {
                SettingsCard {
                    AnonymousRow(enabled = state.incognito, onToggle = viewModel::setIncognito)
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 50.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    AppLockRow(
                        enabled = state.appLock.isEnabled,
                        type = state.appLock.type,
                        onToggle = { enable ->
                            lockDialog = if (enable) {
                                LockDialog.SETUP
                            } else {
                                LockDialog.DISABLE
                            }
                        },
                    )
                    if (state.appLock.isEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 50.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        ChangeLockRow(onClick = { lockDialog = LockDialog.SETUP })
                    }
                }
            }

            item { SectionLabel(stringResource(R.string.settings_section_sources)) }
            item {
                SettingsCard {
                    state.sources.forEachIndexed { index, source ->
                        SourceRow(
                            source = source,
                            selected = source.id == state.catalog.sourceId,
                            onSelect = { viewModel.selectSource(source.id) },
                        )
                        if (index != state.sources.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 52.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }

                    if (state.selectedSource?.requiresBaseUrl == true) {
                        BaseUrlEditor(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            canSave = baseUrl.isNotBlank() && baseUrl.trim() != state.catalog.baseUrl,
                            onSave = { viewModel.setBaseUrl(baseUrl) },
                        )
                    }
                }
            }

            item { SectionLabel(stringResource(R.string.settings_section_about)) }
            item {
                SettingsCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.8.sp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    lockDialog?.let { dialog ->
        Dialog(
            onDismissRequest = { lockDialog = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                AppLockSetupScreen(
                    existing = state.appLock,
                    disableAfterVerify = dialog == LockDialog.DISABLE,
                    onDismiss = { lockDialog = null },
                    onSave = { type, secret ->
                        viewModel.setAppLock(type, secret)
                        lockDialog = null
                    },
                    onDisable = {
                        viewModel.clearAppLock()
                        lockDialog = null
                    },
                )
            }
        }
    }
}

private enum class LockDialog { SETUP, DISABLE }

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(content = content)
    }
}

@Composable
private fun ThemeSelector(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text(text = stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { option ->
                FilterPill(
                    text = stringResource(option.labelRes),
                    selected = option == mode,
                    onClick = { onSelect(option) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.settings_theme_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AnonymousRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    SettingsToggleRow(
        icon = HentaiIcons.EyeOff,
        title = stringResource(R.string.settings_anonymous_title),
        description = stringResource(R.string.settings_anonymous_description),
        checked = enabled,
        onToggle = onToggle,
    )
}

@Composable
private fun AppLockRow(
    enabled: Boolean,
    type: LockType,
    onToggle: (Boolean) -> Unit,
) {
    SettingsToggleRow(
        icon = HentaiIcons.Lock,
        title = stringResource(R.string.settings_app_lock_title),
        description = when {
            !enabled -> stringResource(R.string.settings_app_lock_description_off)
            type == LockType.PATTERN -> stringResource(R.string.settings_app_lock_description_pattern)
            else -> stringResource(R.string.settings_app_lock_description_pin)
        },
        checked = enabled,
        onToggle = onToggle,
    )
}

@Composable
private fun SettingsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun ChangeLockRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.settings_change_app_lock),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.settings_change),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun SourceRow(
    source: SourceInfo,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.width(8.dp))
        Text(
            text = source.displayName,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BaseUrlEditor(
    value: String,
    onValueChange: (String) -> Unit,
    canSave: Boolean,
    onSave: () -> Unit,
) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            label = { Text(stringResource(R.string.settings_base_url_label)) },
            placeholder = { Text(stringResource(R.string.settings_base_url_placeholder)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.settings_save_url)) }
    }
}

@get:StringRes
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
