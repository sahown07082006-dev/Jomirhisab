package com.rafi.jomi.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.ThemeMode
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.data.units.UnitProfile
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.CardShape
import com.rafi.jomi.ui.theme.TextFieldShape

/**
 * Settings screen for regional unit profiles, digit/theme preferences, default card unit,
 * history clearing, and app information.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val banglaDigits = uiState.digitMode == DigitMode.BANGLA

    var profileToDelete by remember { mutableStateOf<UnitProfile?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val historyClearedMsg = stringResource(R.string.settings_history_cleared)
    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0" }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "profiles_section") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_profiles_title),
                    subtitle = stringResource(R.string.settings_profiles_warning)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.profiles.forEach { profile ->
                            ProfileRow(
                                profile = profile,
                                selected = profile.id == uiState.activeProfileId,
                                banglaDigits = banglaDigits,
                                onSelect = { viewModel.selectProfile(profile.id) },
                                onEdit = { viewModel.openEditProfileEditor(profile) },
                                onDelete = { profileToDelete = profile }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = viewModel::openNewProfileEditor,
                            shape = ButtonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.settings_new_profile))
                        }
                    }
                }
            }

            item(key = "digits_section") {
                SettingsSectionCard(title = stringResource(R.string.settings_digits_title)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.digitMode == DigitMode.BANGLA,
                            onClick = { viewModel.setDigitMode(DigitMode.BANGLA) },
                            label = { Text(text = stringResource(R.string.settings_digits_bangla)) }
                        )
                        FilterChip(
                            selected = uiState.digitMode == DigitMode.ENGLISH,
                            onClick = { viewModel.setDigitMode(DigitMode.ENGLISH) },
                            label = { Text(text = stringResource(R.string.settings_digits_english)) }
                        )
                    }
                }
            }

            item(key = "theme_section") {
                SettingsSectionCard(title = stringResource(R.string.settings_theme_title)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                            label = { Text(text = stringResource(R.string.settings_theme_system)) }
                        )
                        FilterChip(
                            selected = uiState.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            label = { Text(text = stringResource(R.string.settings_theme_light)) }
                        )
                        FilterChip(
                            selected = uiState.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            label = { Text(text = stringResource(R.string.settings_theme_dark)) }
                        )
                    }
                }
            }

            item(key = "default_unit_section") {
                SettingsSectionCard(title = stringResource(R.string.settings_default_area_unit_title)) {
                    UnitPicker(
                        selectedId = uiState.defaultAreaUnit,
                        onSelect = viewModel::setDefaultAreaUnit,
                        units = UnitEngine.landUnits
                    )
                }
            }

            item(key = "history_section") {
                SettingsSectionCard(title = stringResource(R.string.settings_history_title)) {
                    OutlinedButton(
                        onClick = { showClearHistoryDialog = true },
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.settings_clear_history))
                    }
                }
            }

            item(key = "about_section") {
                SettingsSectionCard(title = stringResource(R.string.settings_about_title)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_about_version, versionName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.settings_about_offline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    uiState.editorState?.let { editor ->
        ProfileEditorSheet(
            editor = editor,
            onDismiss = viewModel::closeProfileEditor,
            onNameChange = viewModel::updateEditorName,
            onShotokChange = viewModel::updateEditorShotok,
            onKathaChange = viewModel::updateEditorKatha,
            onBighaChange = viewModel::updateEditorBigha,
            onKoraChange = viewModel::updateEditorKora,
            onGondaChange = viewModel::updateEditorGonda,
            onKaniChange = viewModel::updateEditorKani,
            onSave = viewModel::saveProfileEditor
        )
    }

    profileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = { Text(text = stringResource(R.string.settings_profile_delete_title)) },
            text = { Text(text = stringResource(R.string.settings_profile_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomProfile(target.id)
                        profileToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(text = stringResource(R.string.settings_clear_history_confirm_title)) },
            text = { Text(text = stringResource(R.string.settings_clear_history_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        viewModel.clearHistory {
                            onShowMessage(historyClearedMsg)
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(text = stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun ProfileRow(
    profile: UnitProfile,
    selected: Boolean,
    banglaDigits: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val kathaStr = NumberFormat.formatResult(profile.kathaSqft, banglaDigits = banglaDigits)
    val kaniStr = NumberFormat.formatResult(profile.kaniSqft, banglaDigits = banglaDigits)
    val kathaLabel = UnitEngine.findUnit("katha")?.labelBn.orEmpty()
    val kaniLabel = UnitEngine.findUnit("kani")?.labelBn.orEmpty()
    val sqftLabel = stringResource(R.string.unit_sqft_label)

    Surface(
        onClick = onSelect,
        shape = TextFieldShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = profile.nameBn,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$kathaLabel: $kathaStr $sqftLabel · $kaniLabel: $kaniStr $sqftLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!profile.isBuiltIn) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditorSheet(
    editor: ProfileEditorState,
    onDismiss: () -> Unit,
    onNameChange: (String) -> Unit,
    onShotokChange: (String) -> Unit,
    onKathaChange: (String) -> Unit,
    onBighaChange: (String) -> Unit,
    onKoraChange: (String) -> Unit,
    onGondaChange: (String) -> Unit,
    onKaniChange: (String) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sqftSuffix = stringResource(R.string.unit_sqft_label)
    val positiveError = stringResource(R.string.error_invalid_positive_number)

    val shotokLabel = UnitEngine.findUnit("shotok")?.labelBn.orEmpty()
    val kathaLabel = UnitEngine.findUnit("katha")?.labelBn.orEmpty()
    val bighaLabel = UnitEngine.findUnit("bigha")?.labelBn.orEmpty()
    val koraLabel = UnitEngine.findUnit("kora")?.labelBn.orEmpty()
    val gondaLabel = UnitEngine.findUnit("gonda")?.labelBn.orEmpty()
    val kaniLabel = UnitEngine.findUnit("kani")?.labelBn.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    if (editor.isNew) R.string.settings_new_profile else R.string.settings_edit_profile
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = onNameChange,
                    label = { Text(text = stringResource(R.string.settings_profile_name_label)) },
                    isError = editor.nameError,
                    singleLine = true,
                    shape = TextFieldShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (editor.nameError) {
                    Text(
                        text = stringResource(R.string.settings_profile_name_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                    )
                }
            }

            NumberField(
                label = shotokLabel,
                value = editor.shotokText,
                onValueChange = onShotokChange,
                suffix = sqftSuffix,
                errorText = if (editor.shotokError) positiveError else null,
                imeAction = ImeAction.Next
            )

            NumberField(
                label = kathaLabel,
                value = editor.kathaText,
                onValueChange = onKathaChange,
                suffix = sqftSuffix,
                errorText = if (editor.kathaError) positiveError else null,
                imeAction = ImeAction.Next
            )

            Column {
                NumberField(
                    label = bighaLabel,
                    value = editor.bighaText,
                    onValueChange = onBighaChange,
                    suffix = sqftSuffix,
                    errorText = if (editor.bighaError) positiveError else null,
                    imeAction = ImeAction.Next
                )
                if (editor.showBighaHint && !editor.bighaError) {
                    Text(
                        text = stringResource(R.string.settings_profile_bigha_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                    )
                }
            }

            NumberField(
                label = koraLabel,
                value = editor.koraText,
                onValueChange = onKoraChange,
                suffix = sqftSuffix,
                errorText = if (editor.koraError) positiveError else null,
                imeAction = ImeAction.Next
            )

            NumberField(
                label = gondaLabel,
                value = editor.gondaText,
                onValueChange = onGondaChange,
                suffix = sqftSuffix,
                errorText = if (editor.gondaError) positiveError else null,
                imeAction = ImeAction.Next
            )

            NumberField(
                label = kaniLabel,
                value = editor.kaniText,
                onValueChange = onKaniChange,
                suffix = sqftSuffix,
                errorText = if (editor.kaniError) positiveError else null,
                imeAction = ImeAction.Done
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = ButtonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = onSave,
                    shape = ButtonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            }
        }
    }
}
