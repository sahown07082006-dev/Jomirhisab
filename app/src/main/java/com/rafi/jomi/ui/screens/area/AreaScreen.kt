package com.rafi.jomi.ui.screens.area

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.math.AreaShape
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ApproxNote
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.ResultCard
import com.rafi.jomi.ui.components.ShareReportSheet
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.CardShape
import com.rafi.jomi.ui.theme.ChipShape

/**
 * Area calculator screen supporting 6 geometric shapes with live conversion to all land units.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AreaScreen(
    onBack: () -> Unit,
    onSaveHistory: (Double, String) -> Unit = { _, _ -> },
    onAddToCard: (Double, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: AreaViewModel = viewModel(factory = AreaViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val unitLabel = UnitEngine.findUnit(state.lengthUnitId)?.labelBn.orEmpty()
    var showShareSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tool_area),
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
                        enabled = (state.areaSqft ?: 0.0) > 0.0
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
            item(key = "shape_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AreaShape.entries.forEach { shape ->
                        FilterChip(
                            selected = state.shape == shape,
                            onClick = { viewModel.selectShape(shape) },
                            label = {
                                Text(
                                    text = stringResource(shapeLabelRes(shape)),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            shape = ChipShape
                        )
                    }
                }
            }

            item(key = "length_unit") {
                UnitPicker(
                    selectedId = state.lengthUnitId,
                    onSelect = viewModel::selectLengthUnit,
                    units = UnitEngine.lengthUnits,
                    label = stringResource(R.string.area_length_unit_label),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "shape_fields") {
                ShapeInputFields(
                    shape = state.shape,
                    hasDiagonal = state.hasDiagonal,
                    fields = state.fields,
                    fieldErrors = state.fieldErrors,
                    unitSuffix = unitLabel,
                    isInvalidTriangle = state.isInvalidTriangle,
                    onFieldChange = viewModel::onFieldChange,
                    onToggleDiagonal = viewModel::setHasDiagonal
                )
            }

            item(key = "sqft_summary") {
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
                            text = state.formattedSqft,
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.unit_sqft_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (state.isApproximate) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.area_approx_quad_note),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            state.sketchSpec?.let { sketch ->
                item(key = "land_sketch") {
                    LandSketchCard(
                        spec = sketch,
                        banglaDigits = state.banglaDigits
                    )
                }
            }

            items(
                items = state.unitResults,
                key = { it.unit.id }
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

            item(key = "actions_footer") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val sqft = state.areaSqft
                                if (sqft != null && sqft > 0.0) {
                                    onSaveHistory(sqft, state.shape.name)
                                }
                            },
                            shape = ButtonShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.action_save))
                        }
                        Button(
                            onClick = {
                                val sqft = state.areaSqft
                                if (sqft != null && sqft > 0.0) {
                                    onAddToCard(sqft, state.activeProfile.id)
                                }
                            },
                            shape = ButtonShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.action_add_to_card))
                        }
                    }
                    ApproxNote()
                }
            }
        }
    }

    if (showShareSheet) {
        val shapeLabel = stringResource(shapeLabelRes(state.shape))
        val sqftLabel = stringResource(R.string.unit_sqft_label)
        val approxNote = if (state.isApproximate) {
            stringResource(R.string.area_approx_quad_note)
        } else {
            null
        }
        val reportResults = buildList {
            add(ReportLine(label = sqftLabel, value = state.formattedSqft))
            state.unitResults.take(5).forEach { item ->
                add(ReportLine(label = item.unit.labelBn, value = item.formattedValue))
            }
        }
        val reportData = ReportData(
            title = stringResource(R.string.tool_area),
            inputs = listOf(
                ReportLine(label = stringResource(R.string.tool_area), value = "$shapeLabel ($unitLabel)")
            ),
            results = reportResults,
            sketch = state.sketchSpec,
            note = approxNote
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { showShareSheet = false }
        )
    }
}

@Composable
private fun ShapeInputFields(
    shape: AreaShape,
    hasDiagonal: Boolean,
    fields: AreaFields,
    fieldErrors: AreaFieldErrors,
    unitSuffix: String,
    isInvalidTriangle: Boolean,
    onFieldChange: (Int, String) -> Unit,
    onToggleDiagonal: (Boolean) -> Unit
) {
    val positiveError = stringResource(R.string.error_invalid_positive_number)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (shape) {
            AreaShape.RECTANGLE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NumberField(
                        label = stringResource(R.string.area_field_length),
                        value = fields.f1,
                        onValueChange = { onFieldChange(1, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f1) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                    NumberField(
                        label = stringResource(R.string.area_field_width),
                        value = fields.f2,
                        onValueChange = { onFieldChange(2, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f2) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AreaShape.TRIANGLE_BH -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NumberField(
                        label = stringResource(R.string.area_field_base),
                        value = fields.f1,
                        onValueChange = { onFieldChange(1, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f1) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                    NumberField(
                        label = stringResource(R.string.area_field_height),
                        value = fields.f2,
                        onValueChange = { onFieldChange(2, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f2) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AreaShape.TRIANGLE_3_SIDES -> {
                NumberField(
                    label = stringResource(R.string.area_field_side_a),
                    value = fields.f1,
                    onValueChange = { onFieldChange(1, it) },
                    suffix = unitSuffix,
                    errorText = if (fieldErrors.f1) positiveError else null
                )
                NumberField(
                    label = stringResource(R.string.area_field_side_b),
                    value = fields.f2,
                    onValueChange = { onFieldChange(2, it) },
                    suffix = unitSuffix,
                    errorText = if (fieldErrors.f2) positiveError else null
                )
                NumberField(
                    label = stringResource(R.string.area_field_side_c),
                    value = fields.f3,
                    onValueChange = { onFieldChange(3, it) },
                    suffix = unitSuffix,
                    errorText = if (fieldErrors.f3) positiveError else null
                )
            }

            AreaShape.TRAPEZOID -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NumberField(
                        label = stringResource(R.string.area_field_parallel_a),
                        value = fields.f1,
                        onValueChange = { onFieldChange(1, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f1) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                    NumberField(
                        label = stringResource(R.string.area_field_parallel_b),
                        value = fields.f2,
                        onValueChange = { onFieldChange(2, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f2) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                NumberField(
                    label = stringResource(R.string.area_field_height),
                    value = fields.f3,
                    onValueChange = { onFieldChange(3, it) },
                    suffix = unitSuffix,
                    errorText = if (fieldErrors.f3) positiveError else null
                )
            }

            AreaShape.QUADRILATERAL -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NumberField(
                        label = stringResource(R.string.area_field_side_1),
                        value = fields.f1,
                        onValueChange = { onFieldChange(1, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f1) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                    NumberField(
                        label = stringResource(R.string.area_field_side_2),
                        value = fields.f2,
                        onValueChange = { onFieldChange(2, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f2) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NumberField(
                        label = stringResource(R.string.area_field_side_3),
                        value = fields.f3,
                        onValueChange = { onFieldChange(3, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f3) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                    NumberField(
                        label = stringResource(R.string.area_field_side_4),
                        value = fields.f4,
                        onValueChange = { onFieldChange(4, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f4) positiveError else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.area_has_diagonal),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = hasDiagonal,
                        onCheckedChange = onToggleDiagonal
                    )
                }
                if (hasDiagonal) {
                    NumberField(
                        label = stringResource(R.string.area_field_diagonal),
                        value = fields.f5,
                        onValueChange = { onFieldChange(5, it) },
                        suffix = unitSuffix,
                        errorText = if (fieldErrors.f5) positiveError else null
                    )
                }
            }

            AreaShape.CIRCLE -> {
                NumberField(
                    label = stringResource(R.string.area_field_radius),
                    value = fields.f1,
                    onValueChange = { onFieldChange(1, it) },
                    suffix = unitSuffix,
                    errorText = if (fieldErrors.f1) positiveError else null
                )
            }
        }

        if (isInvalidTriangle) {
            Text(
                text = stringResource(R.string.error_invalid_triangle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

private fun shapeLabelRes(shape: AreaShape): Int {
    return when (shape) {
        AreaShape.RECTANGLE -> R.string.shape_rectangle
        AreaShape.TRIANGLE_BH -> R.string.shape_triangle_bh
        AreaShape.TRIANGLE_3_SIDES -> R.string.shape_triangle_3_sides
        AreaShape.TRAPEZOID -> R.string.shape_trapezoid
        AreaShape.QUADRILATERAL -> R.string.shape_quadrilateral
        AreaShape.CIRCLE -> R.string.shape_circle
    }
}
