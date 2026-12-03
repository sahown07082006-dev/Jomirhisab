package com.rafi.jomi.ui.screens.scale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.math.ScaleDirection
import com.rafi.jomi.math.ScaleInputMode
import com.rafi.jomi.math.ScaleMath
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ApproxNote
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.ResultCard
import com.rafi.jomi.ui.components.ShareReportSheet
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.CardShape

/**
 * Scale-map calculator screen supporting ratio and inch-to-feet scale inputs,
 * bidirectional length conversion, and map-area to real-area conversion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScaleScreen(
    onBack: () -> Unit,
    onSaveHistory: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: ScaleViewModel = viewModel(factory = ScaleViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    val mapLengthUnitDefs = remember { ScaleMath.mapLengthUnits.map { it.toUnitDef() } }
    val realLengthUnitDefs = remember { ScaleMath.realLengthUnits.map { it.toUnitDef() } }
    val mapAreaUnitDefs = remember { ScaleMath.mapAreaUnits.map { it.toUnitDef() } }

    val activeLengthUnits = if (state.direction == ScaleDirection.MAP_TO_REAL) {
        mapLengthUnitDefs
    } else {
        realLengthUnitDefs
    }
    val selectedLengthUnitId = if (state.direction == ScaleDirection.MAP_TO_REAL) {
        state.mapLengthUnitId
    } else {
        state.realLengthUnitId
    }
    val selectedLengthUnitLabel = activeLengthUnits
        .firstOrNull { it.id == selectedLengthUnitId }?.labelBn.orEmpty()
    val selectedAreaUnitLabel = mapAreaUnitDefs
        .firstOrNull { it.id == state.mapAreaUnitId }?.labelBn.orEmpty()
    val sqftUnitLabel = stringResource(R.string.unit_sqft_label)
    var showShareSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tool_scale),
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
            item(key = "scale_input_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ScaleInputMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = state.scaleMode == mode,
                                onClick = { viewModel.selectScaleMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ScaleInputMode.entries.size
                                ),
                                label = {
                                    Text(
                                        text = stringResource(
                                            if (mode == ScaleInputMode.RATIO) {
                                                R.string.scale_mode_ratio
                                            } else {
                                                R.string.scale_mode_inch_feet
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            )
                        }
                    }

                    NumberField(
                        label = stringResource(
                            if (state.scaleMode == ScaleInputMode.RATIO) {
                                R.string.scale_ratio_input_label
                            } else {
                                R.string.scale_inch_feet_input_label
                            }
                        ),
                        value = state.scaleValueText,
                        onValueChange = viewModel::onScaleValueChange,
                        suffix = if (state.scaleMode == ScaleInputMode.INCH_TO_FEET) {
                            stringResource(R.string.scale_unit_feet)
                        } else {
                            null
                        },
                        errorText = if (state.scaleValueError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Next
                    )
                }
            }

            item(key = "length_header") {
                Text(
                    text = stringResource(R.string.scale_length_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item(key = "length_direction_and_input") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ScaleDirection.entries.forEachIndexed { index, dir ->
                            SegmentedButton(
                                selected = state.direction == dir,
                                onClick = { viewModel.selectDirection(dir) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ScaleDirection.entries.size
                                ),
                                label = {
                                    Text(
                                        text = stringResource(
                                            if (dir == ScaleDirection.MAP_TO_REAL) {
                                                R.string.scale_dir_map_to_real
                                            } else {
                                                R.string.scale_dir_real_to_map
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            )
                        }
                    }

                    NumberField(
                        label = stringResource(
                            if (state.direction == ScaleDirection.MAP_TO_REAL) {
                                R.string.scale_map_measure_label
                            } else {
                                R.string.scale_real_measure_label
                            }
                        ),
                        value = state.lengthText,
                        onValueChange = viewModel::onLengthChange,
                        suffix = selectedLengthUnitLabel,
                        errorText = if (state.lengthError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Next
                    )

                    UnitPicker(
                        selectedId = selectedLengthUnitId,
                        onSelect = viewModel::selectLengthUnit,
                        units = activeLengthUnits,
                        label = stringResource(R.string.converter_unit_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(
                items = state.lengthResults,
                key = { "len_${it.id}" }
            ) { item ->
                ResultCard(
                    label = item.labelBn,
                    valueText = item.formattedValue,
                    unitLabel = item.labelBn,
                    onCopy = {
                        clipboard.setText(
                            AnnotatedString("${item.formattedValue} ${item.labelBn}")
                        )
                    }
                )
            }

            item(key = "area_header") {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.scale_area_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.scale_area_square_reminder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item(key = "area_inputs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField(
                        label = stringResource(R.string.scale_map_area_label),
                        value = state.mapAreaText,
                        onValueChange = viewModel::onMapAreaChange,
                        suffix = selectedAreaUnitLabel,
                        errorText = if (state.mapAreaError) {
                            stringResource(R.string.error_invalid_positive_number)
                        } else {
                            null
                        },
                        imeAction = ImeAction.Done
                    )
                    UnitPicker(
                        selectedId = state.mapAreaUnitId,
                        onSelect = viewModel::selectMapAreaUnit,
                        units = mapAreaUnitDefs,
                        label = stringResource(R.string.converter_unit_label),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "area_sqft_summary") {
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.area_total_sqft_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = state.formattedRealSqft,
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.unit_sqft_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            items(
                items = state.areaResults,
                key = { "area_${it.unit.id}" }
            ) { item ->
                ResultCard(
                    label = item.unit.labelBn,
                    valueText = item.formattedValue,
                    unitLabel = item.unit.labelBn,
                    onCopy = {
                        clipboard.setText(
                            AnnotatedString("${item.formattedValue} ${item.unit.labelBn}")
                        )
                    }
                )
            }

            item(key = "save_and_note") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (state.canSave) {
                                val summary = if (state.formattedRealSqft != NumberFormat.EM_DASH) {
                                    "${state.formattedRealSqft} $sqftUnitLabel"
                                } else {
                                    state.lengthResults.firstOrNull()?.let {
                                        "${it.formattedValue} ${it.labelBn}"
                                    }.orEmpty()
                                }
                                onSaveHistory(state.scaleValueText, summary)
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
        val scaleLabel = stringResource(
            if (state.scaleMode == ScaleInputMode.RATIO) {
                R.string.scale_mode_ratio
            } else {
                R.string.scale_mode_inch_feet
            }
        )
        val scaleValue = if (state.scaleMode == ScaleInputMode.RATIO) {
            stringResource(R.string.scale_ratio_value, state.scaleValueText)
        } else {
            "${state.scaleValueText} ${stringResource(R.string.scale_unit_feet)}"
        }
        val inputs = buildList {
            add(ReportLine(label = scaleLabel, value = scaleValue))
            if (state.lengthText.isNotBlank() && state.lengthResults.isNotEmpty()) {
                val lenInputLabel = stringResource(
                    if (state.direction == ScaleDirection.MAP_TO_REAL) {
                        R.string.scale_map_measure_label
                    } else {
                        R.string.scale_real_measure_label
                    }
                )
                add(ReportLine(label = lenInputLabel, value = "${state.lengthText} $selectedLengthUnitLabel"))
            }
            if (state.mapAreaText.isNotBlank() && state.formattedRealSqft != NumberFormat.EM_DASH) {
                add(
                    ReportLine(
                        label = stringResource(R.string.scale_map_area_label),
                        value = "${state.mapAreaText} $selectedAreaUnitLabel"
                    )
                )
            }
        }
        val results = buildList {
            state.lengthResults.take(3).forEach { item ->
                add(ReportLine(label = item.labelBn, value = item.formattedValue))
            }
            if (state.formattedRealSqft != NumberFormat.EM_DASH) {
                add(ReportLine(label = stringResource(R.string.unit_sqft_label), value = state.formattedRealSqft))
            }
            state.areaResults.take(3).forEach { item ->
                add(ReportLine(label = item.unit.labelBn, value = item.formattedValue))
            }
        }
        val reportData = ReportData(
            title = stringResource(R.string.tool_scale),
            inputs = inputs,
            results = results
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { showShareSheet = false }
        )
    }
}
