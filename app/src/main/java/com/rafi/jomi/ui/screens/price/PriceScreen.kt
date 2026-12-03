package com.rafi.jomi.ui.screens.price

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ApproxNote
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.ShareReportSheet
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.CardShape

/**
 * Land price calculator screen supporting total price and per-unit price modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceScreen(
    onBack: () -> Unit,
    onSaveHistory: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: PriceViewModel = viewModel(factory = PriceViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current

    val areaUnitLabel = UnitEngine.findUnit(state.areaUnitId)?.labelBn.orEmpty()
    val priceUnitLabel = UnitEngine.findUnit(state.priceUnitId)?.labelBn.orEmpty()
    var showShareSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tool_price),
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
                        enabled = state.resultAmount != null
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
            item(key = "mode_tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PriceMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = state.mode == mode,
                            onClick = { viewModel.selectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = PriceMode.entries.size
                            ),
                            label = {
                                Text(
                                    text = stringResource(
                                        if (mode == PriceMode.TOTAL_PRICE) {
                                            R.string.price_mode_total
                                        } else {
                                            R.string.price_mode_unit
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
            }

            item(key = "area_inputs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(
                        label = stringResource(R.string.price_area_label),
                        value = state.areaText,
                        onValueChange = viewModel::onAreaChange,
                        suffix = areaUnitLabel,
                        errorText = if (state.areaError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Next
                    )
                    UnitPicker(
                        selectedId = state.areaUnitId,
                        onSelect = viewModel::selectAreaUnit,
                        units = UnitEngine.landUnits,
                        label = stringResource(R.string.price_area_unit_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "price_inputs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(
                        label = stringResource(
                            if (state.mode == PriceMode.TOTAL_PRICE) {
                                R.string.price_per_unit_label
                            } else {
                                R.string.price_total_input_label
                            }
                        ),
                        value = state.amountText,
                        onValueChange = viewModel::onAmountChange,
                        suffix = NumberFormat.CURRENCY_SYMBOL,
                        errorText = if (state.amountError) {
                            stringResource(R.string.share_error_non_negative)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Done
                    )
                    UnitPicker(
                        selectedId = state.priceUnitId,
                        onSelect = viewModel::selectPriceUnit,
                        units = UnitEngine.landUnits,
                        label = stringResource(
                            if (state.mode == PriceMode.TOTAL_PRICE) {
                                R.string.price_unit_label
                            } else {
                                R.string.price_target_unit_label
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "result_card") {
                val resultTitle = if (state.mode == PriceMode.TOTAL_PRICE) {
                    stringResource(R.string.price_result_total)
                } else {
                    stringResource(R.string.price_result_per_unit, priceUnitLabel)
                }
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = state.resultAmount != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboard.setText(AnnotatedString(state.formattedResult))
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = resultTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.formattedResult,
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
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
                            if (state.resultAmount != null) {
                                onSaveHistory(
                                    "${state.areaText} $areaUnitLabel",
                                    state.formattedResult
                                )
                            }
                        },
                        enabled = state.resultAmount != null,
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
        val amountLabel = stringResource(
            if (state.mode == PriceMode.TOTAL_PRICE) {
                R.string.price_per_unit_label
            } else {
                R.string.price_total_input_label
            }
        )
        val resultTitle = if (state.mode == PriceMode.TOTAL_PRICE) {
            stringResource(R.string.price_result_total)
        } else {
            stringResource(R.string.price_result_per_unit, priceUnitLabel)
        }
        val reportData = ReportData(
            title = stringResource(R.string.tool_price),
            inputs = listOf(
                ReportLine(
                    label = stringResource(R.string.price_area_label),
                    value = "${state.areaText} $areaUnitLabel"
                ),
                ReportLine(
                    label = amountLabel,
                    value = "${NumberFormat.CURRENCY_SYMBOL}${state.amountText} ($priceUnitLabel)"
                )
            ),
            results = listOf(
                ReportLine(label = resultTitle, value = state.formattedResult)
            )
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { showShareSheet = false }
        )
    }
}
