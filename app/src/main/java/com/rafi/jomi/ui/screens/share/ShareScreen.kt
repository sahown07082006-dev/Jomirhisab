package com.rafi.jomi.ui.screens.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.math.ShareMode
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ApproxNote
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.ShareReportSheet
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.CardShape
import com.rafi.jomi.ui.theme.TextFieldShape

/**
 * Land share / division calculator screen supporting Equal, Ratio, and Fraction modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    onBack: () -> Unit,
    onSaveHistory: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: ShareViewModel = viewModel(factory = ShareViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val unitLabel = UnitEngine.findUnit(state.unitId)?.labelBn.orEmpty()
    var showShareSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tool_share),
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
                    IconButton(
                        onClick = { showShareSheet = true },
                        enabled = state.canSave
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share)
                        )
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "total_input") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(
                        label = stringResource(R.string.share_total_land),
                        value = state.totalText,
                        onValueChange = viewModel::onTotalChange,
                        suffix = unitLabel,
                        errorText = if (state.totalError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        }
                    )
                    UnitPicker(
                        selectedId = state.unitId,
                        onSelect = viewModel::selectUnit,
                        units = UnitEngine.landUnits,
                        label = stringResource(R.string.converter_unit_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "mode_tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ShareMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = state.mode == mode,
                            onClick = { viewModel.selectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ShareMode.entries.size
                            ),
                            label = {
                                Text(
                                    text = stringResource(modeLabelRes(mode)),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
            }

            if (state.fractionSumError) {
                item(key = "fraction_sum_error") {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.share_error_fraction_sum),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            itemsIndexed(
                items = state.heirs,
                key = { _, heir -> heir.id }
            ) { index, heir ->
                HeirRowCard(
                    index = index,
                    heir = heir,
                    mode = state.mode,
                    unitLabel = unitLabel,
                    banglaDigits = state.banglaDigits,
                    canRemove = state.heirs.size > 1,
                    onNameChange = { viewModel.updateHeirName(heir.id, it) },
                    onRatioChange = { viewModel.updateHeirRatio(heir.id, it) },
                    onNumeratorChange = { viewModel.updateHeirNumerator(heir.id, it) },
                    onDenominatorChange = { viewModel.updateHeirDenominator(heir.id, it) },
                    onRemove = { viewModel.removeHeir(heir.id) },
                    onCopy = {
                        if (heir.shareSqft != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboard.setText(
                                AnnotatedString("${heir.formattedValue} $unitLabel (${heir.mixedText})")
                            )
                        }
                    },
                    modifier = Modifier.animateItem()
                )
            }

            item(key = "add_heir") {
                OutlinedButton(
                    onClick = viewModel::addHeir,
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
                    Text(text = stringResource(R.string.share_add_heir))
                }
            }

            item(key = "footer_summary") {
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allocatedLine = if (state.totalAllocatedText != NumberFormat.EM_DASH) {
                            "${state.totalAllocatedText} $unitLabel (${state.totalAllocatedMixedText})"
                        } else {
                            NumberFormat.EM_DASH
                        }
                        Text(
                            text = "${stringResource(R.string.share_total_allocated)}: $allocatedLine",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (state.mode == ShareMode.FRACTION && state.remainingText != null) {
                            val remLine = "${state.remainingText} $unitLabel (${state.remainingMixedText})"
                            Text(
                                text = "${stringResource(R.string.share_remaining)}: $remLine",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item(key = "save_and_note") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (state.canSave) {
                                onSaveHistory(
                                    "${state.totalText} $unitLabel",
                                    state.totalAllocatedMixedText
                                )
                            }
                        },
                        enabled = state.canSave,
                        shape = ButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                    ApproxNote()
                }
            }
        }
    }

    if (showShareSheet) {
        val modeLabel = stringResource(modeLabelRes(state.mode))
        val results = state.heirs.mapIndexed { index, heir ->
            val indexText = NumberFormat.formatNumber(
                value = (index + 1).toDouble(),
                maxDecimals = 0,
                banglaDigits = state.banglaDigits,
                applySmallValueRule = false
            )
            val label = heir.name.trim().ifEmpty {
                stringResource(R.string.share_heir_default, indexText)
            }
            ReportLine(
                label = label,
                value = "${heir.formattedValue} $unitLabel (${heir.mixedText})"
            )
        }.let { baseLines ->
            if (state.mode == ShareMode.FRACTION && state.remainingText != null) {
                baseLines + ReportLine(
                    label = stringResource(R.string.share_remaining),
                    value = "${state.remainingText} $unitLabel (${state.remainingMixedText})"
                )
            } else {
                baseLines
            }
        }
        val reportData = ReportData(
            title = stringResource(R.string.tool_share),
            inputs = listOf(
                ReportLine(
                    label = stringResource(R.string.share_total_land),
                    value = "${state.totalText} $unitLabel ($modeLabel)"
                )
            ),
            results = results
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { showShareSheet = false }
        )
    }
}

@Composable
private fun HeirRowCard(
    index: Int,
    heir: ShareHeirUi,
    mode: ShareMode,
    unitLabel: String,
    banglaDigits: Boolean,
    canRemove: Boolean,
    onNameChange: (String) -> Unit,
    onRatioChange: (String) -> Unit,
    onNumeratorChange: (String) -> Unit,
    onDenominatorChange: (String) -> Unit,
    onRemove: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val indexText = NumberFormat.formatNumber(
        value = (index + 1).toDouble(),
        maxDecimals = 0,
        banglaDigits = banglaDigits,
        applySmallValueRule = false
    )
    val defaultTitle = stringResource(R.string.share_heir_default, indexText)
    val nonNegativeError = stringResource(R.string.share_error_non_negative)
    val positiveError = stringResource(R.string.error_invalid_positive_number)

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = heir.name,
                    onValueChange = onNameChange,
                    placeholder = { Text(text = defaultTitle) },
                    label = { Text(text = stringResource(R.string.share_heir_name_label)) },
                    singleLine = true,
                    shape = TextFieldShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (canRemove) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = stringResource(R.string.share_cd_remove_heir)
                        )
                    }
                }
            }

            when (mode) {
                ShareMode.EQUAL -> Unit
                ShareMode.RATIO -> {
                    NumberField(
                        label = stringResource(R.string.share_field_ratio),
                        value = heir.ratioText,
                        onValueChange = onRatioChange,
                        errorText = if (heir.ratioError) nonNegativeError else null,
                        imeAction = ImeAction.Done
                    )
                }
                ShareMode.FRACTION -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NumberField(
                            label = stringResource(R.string.share_field_numerator),
                            value = heir.numeratorText,
                            onValueChange = onNumeratorChange,
                            errorText = if (heir.numeratorError) nonNegativeError else null,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.weight(1f)
                        )
                        NumberField(
                            label = stringResource(R.string.share_field_denominator),
                            value = heir.denominatorText,
                            onValueChange = onDenominatorChange,
                            errorText = if (heir.denominatorError) positiveError else null,
                            imeAction = ImeAction.Done,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = heir.shareSqft != null, onClick = onCopy)
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.share_result_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (heir.formattedValue != NumberFormat.EM_DASH) {
                        "${heir.formattedValue} $unitLabel"
                    } else {
                        NumberFormat.EM_DASH
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (heir.mixedText != NumberFormat.EM_DASH) {
                    Text(
                        text = heir.mixedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun modeLabelRes(mode: ShareMode): Int {
    return when (mode) {
        ShareMode.EQUAL -> R.string.share_mode_equal
        ShareMode.RATIO -> R.string.share_mode_ratio
        ShareMode.FRACTION -> R.string.share_mode_fraction
    }
}
