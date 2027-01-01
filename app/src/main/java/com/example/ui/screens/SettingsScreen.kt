package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SortOrder
import com.example.data.preferences.ThemeMode
import com.example.ui.components.ManageGroupsDialog
import com.example.ui.components.RoutaWordmark
import com.example.ui.theme.BlueLightPrimary
import com.example.ui.theme.BrandWordmarkStyle
import com.example.ui.theme.LavenderLightPrimary
import com.example.ui.theme.RoutaTheme
import com.example.ui.theme.SageLightPrimary
import com.example.ui.theme.SlateLightPrimary
import com.example.ui.theme.TealLightPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    groups: List<String>,
    deviceCanAuthenticate: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAccentPreset: (AccentPreset) -> Unit,
    onSetAppLock: (Boolean) -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetLockTimeout: (Int) -> Unit,
    onSetHideSwitcher: (Boolean) -> Unit,
    onSetScreenshotProtection: (Boolean) -> Unit,
    onSetClipboardTimeout: (Int) -> Unit,
    onSetDuplicateDetection: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetAnimations: (Boolean) -> Unit,
    onSetDefaultSort: (SortOrder) -> Unit,
    onImportAccounts: () -> Unit,
    onExportBackup: () -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var showLockTimeoutDialog by remember { mutableStateOf(false) }
    var showClipboardDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showGroupsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_title)) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Appearance
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_appearance))
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Outlined.Palette,
                            title = stringResource(R.string.setting_theme),
                            subtitle = themeLabel(settings.themeMode),
                            onClick = { showThemeDialog = true },
                            modifier = Modifier.testTag("setting_theme_row")
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = Icons.Outlined.ColorLens,
                                title = stringResource(R.string.setting_dynamic_color),
                                subtitle = stringResource(R.string.setting_dynamic_color_desc),
                                checked = settings.dynamicColor,
                                onCheckedChange = onSetDynamicColor
                            )
                        }
                        if (!settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            SettingsDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.ColorLens,
                                title = stringResource(R.string.setting_accent_color),
                                subtitle = accentLabel(settings.accentPreset),
                                trailingDotColor = accentSwatch(settings.accentPreset),
                                onClick = { showAccentDialog = true }
                            )
                        }
                    }
                }

                // Security & Privacy
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_security))
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.setting_app_lock),
                            subtitle = if (deviceCanAuthenticate) {
                                stringResource(R.string.setting_app_lock_desc)
                            } else {
                                stringResource(R.string.setting_app_lock_unavailable)
                            },
                            checked = settings.appLockEnabled && deviceCanAuthenticate,
                            enabled = deviceCanAuthenticate,
                            onCheckedChange = onSetAppLock,
                            modifier = Modifier.testTag("setting_app_lock_row")
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Fingerprint,
                            title = stringResource(R.string.setting_biometric),
                            subtitle = stringResource(R.string.setting_biometric_desc),
                            checked = settings.biometricEnabled,
                            enabled = settings.appLockEnabled && deviceCanAuthenticate,
                            onCheckedChange = onSetBiometric
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Timer,
                            title = stringResource(R.string.setting_lock_timeout),
                            subtitle = lockTimeoutLabel(settings.lockTimeoutSeconds),
                            onClick = { showLockTimeoutDialog = true }
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.VisibilityOff,
                            title = stringResource(R.string.setting_hide_switcher),
                            subtitle = stringResource(R.string.setting_hide_switcher_desc),
                            checked = settings.hideCodesInBackground,
                            onCheckedChange = onSetHideSwitcher
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Screenshot,
                            title = stringResource(R.string.setting_screenshot_protection),
                            subtitle = if (BuildConfig.DEBUG) {
                                stringResource(R.string.setting_screenshot_protection_debug)
                            } else {
                                stringResource(R.string.setting_screenshot_protection_desc)
                            },
                            checked = !BuildConfig.DEBUG && settings.screenshotProtection,
                            enabled = !BuildConfig.DEBUG,
                            onCheckedChange = onSetScreenshotProtection
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.ContentCopy,
                            title = stringResource(R.string.setting_clipboard_timeout),
                            subtitle = clipboardTimeoutLabel(settings.clipboardClearSeconds),
                            onClick = { showClipboardDialog = true }
                        )
                    }
                }

                // Accounts & Backup
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_accounts))
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Outlined.FileDownload,
                            title = stringResource(R.string.setting_import_accounts),
                            subtitle = stringResource(R.string.setting_import_accounts_desc),
                            onClick = onImportAccounts,
                            modifier = Modifier.testTag("setting_import_row")
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.FileUpload,
                            title = stringResource(R.string.setting_export_backup),
                            subtitle = stringResource(R.string.setting_export_backup_desc),
                            onClick = onExportBackup,
                            modifier = Modifier.testTag("setting_export_row")
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Folder,
                            title = stringResource(R.string.setting_manage_groups),
                            subtitle = stringResource(R.string.setting_manage_groups_desc, groups.size),
                            onClick = { showGroupsDialog = true }
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.FilterNone,
                            title = stringResource(R.string.setting_duplicate_detection),
                            subtitle = stringResource(R.string.setting_duplicate_detection_desc),
                            checked = settings.duplicateDetection,
                            onCheckedChange = onSetDuplicateDetection
                        )
                    }
                }

                // General
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_general))
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Outlined.Language,
                            title = stringResource(R.string.setting_language),
                            subtitle = languageLabel(settings.language),
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier.testTag("setting_language_row")
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Vibration,
                            title = stringResource(R.string.setting_haptics),
                            subtitle = stringResource(R.string.setting_haptics_desc),
                            checked = settings.hapticFeedback,
                            onCheckedChange = onSetHaptics
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Animation,
                            title = stringResource(R.string.setting_animations),
                            subtitle = stringResource(R.string.setting_animations_desc),
                            checked = settings.animationsEnabled,
                            onCheckedChange = onSetAnimations
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.AutoMirrored.Outlined.Sort,
                            title = stringResource(R.string.setting_default_sort),
                            subtitle = sortLabel(settings.defaultSort),
                            onClick = { showSortDialog = true }
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.setting_about),
                            subtitle = stringResource(R.string.setting_about_desc, BuildConfig.VERSION_NAME),
                            onClick = { showAboutDialog = true }
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Description,
                            title = stringResource(R.string.setting_licenses),
                            subtitle = "Apache 2.0 • SIL OFL 1.1",
                            onClick = { showLicensesDialog = true }
                        )
                        SettingsDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Policy,
                            title = stringResource(R.string.setting_privacy),
                            subtitle = stringResource(R.string.offline_badge),
                            onClick = { showPrivacyDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        SingleSelectDialog(
            title = stringResource(R.string.setting_theme),
            options = ThemeMode.entries.map { it to themeLabel(it) },
            selected = settings.themeMode,
            onSelect = {
                onSetThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAccentDialog) {
        AlertDialog(
            onDismissRequest = { showAccentDialog = false },
            title = { Text(stringResource(R.string.setting_accent_color)) },
            text = {
                Column {
                    AccentPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetAccentPreset(preset)
                                    showAccentDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.accentPreset == preset,
                                onClick = {
                                    onSetAccentPreset(preset)
                                    showAccentDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(accentSwatch(preset))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(accentLabel(preset), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccentDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showLockTimeoutDialog) {
        SingleSelectDialog(
            title = stringResource(R.string.setting_lock_timeout),
            options = listOf(0, 30, 60, 300).map { it to lockTimeoutLabel(it) },
            selected = settings.lockTimeoutSeconds,
            onSelect = {
                onSetLockTimeout(it)
                showLockTimeoutDialog = false
            },
            onDismiss = { showLockTimeoutDialog = false }
        )
    }

    if (showClipboardDialog) {
        SingleSelectDialog(
            title = stringResource(R.string.setting_clipboard_timeout),
            options = listOf(0, 15, 30, 60).map { it to clipboardTimeoutLabel(it) },
            selected = settings.clipboardClearSeconds,
            onSelect = {
                onSetClipboardTimeout(it)
                showClipboardDialog = false
            },
            onDismiss = { showClipboardDialog = false }
        )
    }

    if (showLanguageDialog) {
        SingleSelectDialog(
            title = stringResource(R.string.setting_language),
            options = AppLanguage.entries.map { it to languageLabel(it) },
            selected = settings.language,
            onSelect = {
                onSetLanguage(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showSortDialog) {
        SingleSelectDialog(
            title = stringResource(R.string.setting_default_sort),
            options = SortOrder.entries.map { it to sortLabel(it) },
            selected = settings.defaultSort,
            onSelect = {
                onSetDefaultSort(it)
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false }
        )
    }

    if (showGroupsDialog) {
        ManageGroupsDialog(
            groups = groups,
            onRename = onRenameGroup,
            onDelete = onDeleteGroup,
            onDismiss = { showGroupsDialog = false }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RoutaWordmark(style = BrandWordmarkStyle)
                    Text(
                        text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = { Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.setting_privacy)) },
            text = { Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text(stringResource(R.string.setting_licenses)) },
            text = { Text(stringResource(R.string.licenses_body), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingDotColor: Color? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(trailingDotColor)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                    alpha = if (enabled) 1f else 0.45f
                )
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun <T> SingleSelectDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
private fun accentLabel(preset: AccentPreset): String = when (preset) {
    AccentPreset.BLUE -> stringResource(R.string.accent_blue)
    AccentPreset.TEAL -> stringResource(R.string.accent_teal)
    AccentPreset.LAVENDER -> stringResource(R.string.accent_lavender)
    AccentPreset.SLATE -> stringResource(R.string.accent_slate)
    AccentPreset.SAGE -> stringResource(R.string.accent_sage)
}

private fun accentSwatch(preset: AccentPreset): Color = when (preset) {
    AccentPreset.BLUE -> BlueLightPrimary
    AccentPreset.TEAL -> TealLightPrimary
    AccentPreset.LAVENDER -> LavenderLightPrimary
    AccentPreset.SLATE -> SlateLightPrimary
    AccentPreset.SAGE -> SageLightPrimary
}

@Composable
private fun lockTimeoutLabel(seconds: Int): String = when (seconds) {
    0 -> stringResource(R.string.timeout_immediate)
    30 -> stringResource(R.string.timeout_30s)
    60 -> stringResource(R.string.timeout_1m)
    300 -> stringResource(R.string.timeout_5m)
    else -> stringResource(R.string.timeout_30s)
}

@Composable
private fun clipboardTimeoutLabel(seconds: Int): String = when (seconds) {
    0 -> stringResource(R.string.timeout_never)
    15 -> stringResource(R.string.timeout_15s)
    30 -> stringResource(R.string.timeout_30s)
    60 -> stringResource(R.string.timeout_1m)
    else -> stringResource(R.string.timeout_30s)
}

@Composable
private fun languageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> stringResource(R.string.language_system)
    AppLanguage.ENGLISH -> stringResource(R.string.language_english)
    AppLanguage.ARABIC -> stringResource(R.string.language_arabic)
}

@Composable
private fun sortLabel(order: SortOrder): String = when (order) {
    SortOrder.CUSTOM -> stringResource(R.string.sort_custom)
    SortOrder.ALPHABETICAL -> stringResource(R.string.sort_alphabetical)
    SortOrder.RECENTLY_USED -> stringResource(R.string.sort_recently_used)
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    RoutaTheme {
        SettingsScreen(
            settings = AppSettings(),
            groups = listOf("Work", "Finance"),
            deviceCanAuthenticate = true,
            onSetThemeMode = {},
            onSetDynamicColor = {},
            onSetAccentPreset = {},
            onSetAppLock = {},
            onSetBiometric = {},
            onSetLockTimeout = {},
            onSetHideSwitcher = {},
            onSetScreenshotProtection = {},
            onSetClipboardTimeout = {},
            onSetDuplicateDetection = {},
            onSetLanguage = {},
            onSetHaptics = {},
            onSetAnimations = {},
            onSetDefaultSort = {},
            onImportAccounts = {},
            onExportBackup = {},
            onRenameGroup = { _, _ -> },
            onDeleteGroup = {}
        )
    }
}
