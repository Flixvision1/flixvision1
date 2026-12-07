package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.localization.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.AppThemeOption
import com.example.model.ProfileColorOption
import com.example.model.UserPreferences
import com.example.model.UserProfile
import com.example.viewmodel.AppSettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSectionPage {
    HUB,
    APPEARANCE,
    PROFILES,
    BACKUP_RESTORE
}

/**
 * Settings screen strictly matching the reference screenshots with ONLY the 3 requested sections:
 * 1. Appearance (App language, App Theme [10 themes], Immersive Mode)
 * 2. Profiles (Edit Profile, Manage, Add Profile)
 * 3. Backup and Restore (Export backup, Restore backup via zero-permission Android SAF)
 */
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    viewModel: AppSettingsViewModel,
    onSearchClick: () -> Unit,
    bottomBarHeight: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    var currentPage by rememberSaveable { mutableStateOf(SettingsSectionPage.HUB) }

    BackHandler(enabled = currentPage != SettingsSectionPage.HUB) {
        currentPage = SettingsSectionPage.HUB
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .testTag("settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .then(
                    if (bottomBarHeight > 0.dp) {
                        Modifier.padding(bottom = bottomBarHeight)
                    } else Modifier
                )
        ) {
            // Minimal top row: optional Back arrow on sub-screens + top-end Search icon matching reference
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentPage != SettingsSectionPage.HUB) {
                    IconButton(
                        onClick = { currentPage = SettingsSectionPage.HUB },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = colors.onBackground,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = strings.search,
                        tint = colors.onBackground,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            when (currentPage) {
                SettingsSectionPage.HUB -> SettingsHubContent(
                    onOpenAppearance = { currentPage = SettingsSectionPage.APPEARANCE },
                    onOpenProfiles = { currentPage = SettingsSectionPage.PROFILES },
                    onOpenBackup = { currentPage = SettingsSectionPage.BACKUP_RESTORE }
                )

                SettingsSectionPage.APPEARANCE -> AppearanceSettingsContent(
                    preferences = preferences,
                    onSelectLanguage = viewModel::setLanguage,
                    onSelectTheme = viewModel::setAppTheme,
                    onToggleImmersive = viewModel::setImmersiveMode
                )

                SettingsSectionPage.PROFILES -> ProfilesSettingsContent(
                    preferences = preferences,
                    onUpdateProfile = viewModel::updateProfile,
                    onAddProfile = viewModel::addProfile,
                    onSwitchProfile = viewModel::switchProfile,
                    onDeleteProfile = viewModel::deleteProfile
                )

                SettingsSectionPage.BACKUP_RESTORE -> BackupRestoreSettingsContent(
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun SettingsHubContent(
    onOpenAppearance: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsHubCard(
            title = strings.appearanceTitle,
            subtitle = strings.appearanceSubtitle,
            onClick = onOpenAppearance,
            testTag = "settings_card_appearance"
        )

        SettingsHubCard(
            title = strings.profilesTitle,
            subtitle = strings.profilesSubtitle,
            onClick = onOpenProfiles,
            testTag = "settings_card_profiles"
        )

        SettingsHubCard(
            title = strings.backupRestoreTitle,
            subtitle = strings.backupRestoreSubtitle,
            onClick = onOpenBackup,
            testTag = "settings_card_backup_restore"
        )

        Spacer(modifier = Modifier.height(18.dp))
    }
}

@Composable
private fun SettingsHubCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 112.dp)
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(width = 1.dp, color = colors.outlineVariant, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 24.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.sp
                ),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp
                ),
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AppearanceSettingsContent(
    preferences: UserPreferences,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppThemeOption) -> Unit,
    onToggleImmersive: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val languageSubtitle = when (preferences.language) {
        AppLanguage.ENGLISH -> strings.englishDisplay
        AppLanguage.KURDISH_SORANI -> strings.kurdishDisplay
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
            .testTag("settings_appearance_page")
    ) {
        SettingsSectionLabel(text = strings.appearanceTitle)

        FlatSettingRow(
            title = strings.appLanguageTitle,
            subtitle = languageSubtitle,
            onClick = { showLanguageDialog = true },
            testTag = "setting_app_language"
        )

        FlatSettingRow(
            title = strings.appThemeTitle,
            subtitle = preferences.appTheme.displayName,
            onClick = { showThemeDialog = true },
            testTag = "setting_app_theme"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .clickable { onToggleImmersive(!preferences.immersiveMode) }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("setting_immersive_mode"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.immersiveModeTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = colors.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (preferences.immersiveMode) strings.immersiveModeOn else strings.immersiveModeOff,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = preferences.immersiveMode,
                onCheckedChange = onToggleImmersive,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onPrimary,
                    checkedTrackColor = colors.primary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = colors.onBackground,
                    uncheckedTrackColor = colors.outline.copy(alpha = 0.5f),
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.testTag("immersive_mode_switch")
            )
        }
    }

    if (showLanguageDialog) {
        val options = remember(strings) {
            listOf(
                AppLanguage.ENGLISH to strings.englishDisplay,
                AppLanguage.KURDISH_SORANI to strings.kurdishDisplay
            )
        }
        FlatRadioListDialog(
            title = strings.appLanguageTitle,
            options = options,
            selected = preferences.language,
            cancelLabel = strings.cancel,
            onSelect = { lang ->
                showLanguageDialog = false
                onSelectLanguage(lang)
            },
            onDismiss = { showLanguageDialog = false },
            optionTagPrefix = "language_option",
            dialogTag = "language_picker_dialog"
        )
    }

    if (showThemeDialog) {
        val themeOptions = remember {
            AppThemeOption.entries.map { it to it.displayName }
        }
        FlatRadioListDialog(
            title = strings.appThemeTitle,
            options = themeOptions,
            selected = preferences.appTheme,
            cancelLabel = strings.cancel,
            onSelect = { theme ->
                showThemeDialog = false
                onSelectTheme(theme)
            },
            onDismiss = { showThemeDialog = false },
            optionTagPrefix = "theme_option",
            dialogTag = "theme_picker_dialog"
        )
    }
}

@Composable
private fun ProfilesSettingsContent(
    preferences: UserPreferences,
    onUpdateProfile: (String, String, ProfileColorOption) -> Unit,
    onAddProfile: (String, ProfileColorOption) -> Unit,
    onSwitchProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val activeProfile = preferences.activeProfile

    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var showManageDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<UserProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
            .testTag("settings_profiles_page")
    ) {
        SettingsSectionLabel(text = strings.profilesTitle)

        FlatSettingRow(
            title = strings.editProfileTitle,
            subtitle = activeProfile.name,
            onClick = { editingProfile = activeProfile },
            testTag = "setting_edit_profile"
        )

        FlatSettingRow(
            title = strings.manageProfilesTitle,
            subtitle = strings.manageProfilesSubtitle,
            onClick = { showManageDialog = true },
            testTag = "setting_manage_profiles"
        )

        FlatSettingRow(
            title = strings.addProfileTitle,
            subtitle = strings.addProfileSubtitle,
            onClick = { showAddDialog = true },
            testTag = "setting_add_profile"
        )
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            title = strings.editProfileTitle,
            initialName = profile.name,
            initialColor = profile.colorOption,
            onConfirm = { newName, newColor ->
                onUpdateProfile(profile.id, newName, newColor)
                editingProfile = null
            },
            onDismiss = { editingProfile = null },
            dialogTag = "edit_profile_dialog"
        )
    }

    if (showAddDialog) {
        ProfileEditorDialog(
            title = strings.addProfileTitle,
            initialName = "",
            initialColor = ProfileColorOption.entries[preferences.profiles.size % ProfileColorOption.entries.size],
            onConfirm = { name, color ->
                onAddProfile(name, color)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
            dialogTag = "add_profile_dialog"
        )
    }

    if (showManageDialog) {
        ManageProfilesDialog(
            profiles = preferences.profiles,
            activeProfileId = activeProfile.id,
            onSwitch = { profile ->
                onSwitchProfile(profile.id)
                showManageDialog = false
            },
            onRename = { profile ->
                showManageDialog = false
                editingProfile = profile
            },
            onRequestDelete = { profile ->
                deletingProfile = profile
            },
            onDismiss = { showManageDialog = false }
        )
    }

    deletingProfile?.let { target ->
        val colors = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            containerColor = colors.surfaceContainerHighest,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            shape = RoundedCornerShape(8.dp),
            title = { Text(text = strings.deleteAction) },
            text = { Text(text = "${target.name} — ${strings.deleteProfileConfirm}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProfile(target.id)
                        deletingProfile = null
                    },
                    modifier = Modifier.testTag("confirm_delete_profile")
                ) {
                    Text(text = strings.deleteAction, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) {
                    Text(text = strings.cancel, color = colors.primary)
                }
            }
        )
    }
}

@Composable
private fun BackupRestoreSettingsContent(
    viewModel: AppSettingsViewModel
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorking = true
            try {
                val (json, summary) = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open output stream")
                }
                Toast.makeText(
                    context,
                    "${strings.backupExportedSuccess} (${summary.favoritesCount}/${summary.historyCount}/${summary.profilesCount})",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Throwable) {
                Toast.makeText(context, strings.backupOperationFailed, Toast.LENGTH_LONG).show()
            } finally {
                isWorking = false
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorking = true
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Unable to open backup file")
                }
                val summary = viewModel.restoreBackupJson(json)
                Toast.makeText(
                    context,
                    "${strings.backupRestoredSuccess} (${summary.favoritesCount}/${summary.historyCount}/${summary.profilesCount})",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Throwable) {
                Toast.makeText(context, strings.backupOperationFailed, Toast.LENGTH_LONG).show()
            } finally {
                isWorking = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
            .testTag("settings_backup_page")
    ) {
        SettingsSectionLabel(text = strings.backupRestoreTitle)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isWorking) {
                LinearProgressIndicator(
                    color = colors.primary,
                    trackColor = colors.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }

        FlatSettingRow(
            title = strings.exportBackupTitle,
            subtitle = if (isWorking) strings.backupWorking else strings.exportBackupSubtitle,
            enabled = !isWorking,
            onClick = {
                val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                exportLauncher.launch("flix_vision_backup_$dateStamp.json")
            },
            testTag = "setting_export_backup"
        )

        FlatSettingRow(
            title = strings.restoreBackupTitle,
            subtitle = if (isWorking) strings.backupWorking else strings.restoreBackupSubtitle,
            enabled = !isWorking,
            onClick = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            testTag = "setting_restore_backup"
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        ),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
    )
}

@Composable
private fun FlatSettingRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = if (enabled) colors.onBackground else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 19.sp
            ),
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun <T> FlatRadioListDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    cancelLabel: String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    optionTagPrefix: String,
    dialogTag: String
) {
    val colors = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = colors.surfaceContainerHighest,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(dialogTag)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp, bottom = 10.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    options.forEachIndexed { index, (value, label) ->
                        val isSelected = value == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { onSelect(value) }
                                .testTag("${optionTagPrefix}_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelect(value) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.primary,
                                    unselectedColor = colors.onSurfaceVariant
                                )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("${dialogTag}_cancel")
                    ) {
                        Text(
                            text = cancelLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.6.sp
                            ),
                            color = colors.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    title: String,
    initialName: String,
    initialColor: ProfileColorOption,
    onConfirm: (String, ProfileColorOption) -> Unit,
    onDismiss: () -> Unit,
    dialogTag: String
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }

    val canSave = name.trim().isNotEmpty()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceContainerHighest,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(dialogTag)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp, bottom = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.onSurface
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 28) name = it },
                    singleLine = true,
                    placeholder = {
                        Text(text = strings.profileNameHint, color = colors.onSurfaceVariant)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant,
                        cursorColor = colors.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${dialogTag}_name_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = strings.profileColorLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileColorOption.entries.forEach { option ->
                        val isSelected = option == selectedColor
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, colors.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColor = option }
                                .testTag("profile_color_${option.key}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = strings.cancel, color = colors.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        enabled = canSave,
                        onClick = { onConfirm(name.trim(), selectedColor) },
                        modifier = Modifier.testTag("${dialogTag}_save")
                    ) {
                        Text(
                            text = strings.save,
                            color = if (canSave) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageProfilesDialog(
    profiles: List<UserProfile>,
    activeProfileId: String,
    onSwitch: (UserProfile) -> Unit,
    onRename: (UserProfile) -> Unit,
    onRequestDelete: (UserProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val canDelete = profiles.size > 1

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceContainerHighest,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manage_profiles_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp, bottom = 12.dp, start = 18.dp, end = 12.dp)
            ) {
                Text(
                    text = strings.manageProfilesTitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    profiles.forEach { profile ->
                        val isActive = profile.id == activeProfileId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isActive) colors.primary.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { onSwitch(profile) }
                                .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("manage_profile_row_${profile.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(profile.colorOption.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.initial,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActive) {
                                    Text(
                                        text = strings.activeProfileBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRename(profile) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("rename_profile_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = strings.renameAction,
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                enabled = canDelete,
                                onClick = { onRequestDelete(profile) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("delete_profile_${profile.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = strings.deleteAction,
                                    tint = if (canDelete) colors.error.copy(alpha = 0.9f)
                                    else colors.onSurfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = strings.close, color = colors.primary)
                    }
                }
            }
        }
    }
}
