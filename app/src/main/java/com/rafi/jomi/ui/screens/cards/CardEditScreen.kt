package com.rafi.jomi.ui.screens.cards

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.data.db.LandCard
import com.rafi.jomi.data.db.LandCardRepository
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.TextFieldShape

/**
 * Create/edit screen for a saved [LandCard], including up to 5 Photo Picker images.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditScreen(
    onBack: () -> Unit,
    onShareCard: (LandCard) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: CardEditViewModel = viewModel(factory = CardEditViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val unitLabel = UnitEngine.findUnit(state.areaUnitId)?.labelBn.orEmpty()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addImage(uri)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (state.cardId > 0L) R.string.card_edit_title else R.string.card_new_title
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    state.loadedCard?.let { card ->
                        IconButton(onClick = { onShareCard(card) }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.cd_share)
                            )
                        }
                        IconButton(onClick = { viewModel.setShowDeleteConfirm(true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.cd_delete)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                CardTextField(
                    label = stringResource(R.string.card_field_title),
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    errorText = if (state.titleError) stringResource(R.string.card_error_title_required) else null
                )
            }

            item(key = "mouza") {
                CardTextField(
                    label = stringResource(R.string.card_field_mouza),
                    value = state.mouza,
                    onValueChange = viewModel::onMouzaChange
                )
            }

            item(key = "dag_khatian") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CardTextField(
                        label = stringResource(R.string.card_field_dag),
                        value = state.dagNo,
                        onValueChange = viewModel::onDagNoChange,
                        modifier = Modifier.weight(1f)
                    )
                    CardTextField(
                        label = stringResource(R.string.card_field_khatian),
                        value = state.khatianNo,
                        onValueChange = viewModel::onKhatianNoChange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "area") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(
                        label = stringResource(R.string.card_field_area),
                        value = state.areaText,
                        onValueChange = viewModel::onAreaChange,
                        suffix = unitLabel,
                        errorText = if (state.areaError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Next
                    )
                    UnitPicker(
                        selectedId = state.areaUnitId,
                        onSelect = viewModel::onAreaUnitSelect,
                        units = UnitEngine.landUnits,
                        label = stringResource(R.string.converter_unit_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "note") {
                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::onNoteChange,
                    label = { Text(text = stringResource(R.string.card_field_note)) },
                    minLines = 3,
                    maxLines = 5,
                    shape = TextFieldShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "photos") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.card_photos_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (state.imagePaths.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.imagePaths, key = { it }) { path ->
                                CardPhotoThumbnail(
                                    path = path,
                                    onRemove = { viewModel.removeImage(path) }
                                )
                            }
                        }
                    }
                    if (state.imagePaths.size < LandCardRepository.MAX_IMAGES) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            shape = ButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(text = stringResource(R.string.card_add_photo))
                        }
                    }
                }
            }

            item(key = "save_button") {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.save(onSaved = onBack)
                    },
                    enabled = !state.isSaving,
                    shape = ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            }
        }
    }

    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowDeleteConfirm(false) },
            title = { Text(text = stringResource(R.string.card_delete_confirm_title)) },
            text = { Text(text = stringResource(R.string.card_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.delete(onDeleted = onBack) }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowDeleteConfirm(false) }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CardTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(text = label) },
            isError = errorText != null,
            singleLine = true,
            shape = TextFieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp)
            )
        }
    }
}

@Composable
private fun CardPhotoThumbnail(
    path: String,
    onRemove: () -> Unit
) {
    val bitmap = rememberCardThumbnail(path, maxSizePx = 300)
    Box(modifier = Modifier.size(96.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.card_photos_label),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(TextFieldShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(TextFieldShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(28.dp)
                .background(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Clear,
                contentDescription = stringResource(R.string.cd_remove_photo),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
