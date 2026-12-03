package com.rafi.jomi.ui.screens.converter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rafi.jomi.R
import com.rafi.jomi.core.Motion
import com.rafi.jomi.core.rememberReduceMotion
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.report.ReportLine
import com.rafi.jomi.ui.components.ApproxNote
import com.rafi.jomi.ui.components.NumberField
import com.rafi.jomi.ui.components.ResultCard
import com.rafi.jomi.ui.components.ShareReportSheet
import com.rafi.jomi.ui.components.UnitPicker
import com.rafi.jomi.ui.theme.ButtonShape
import com.rafi.jomi.ui.theme.ChipShape
import kotlinx.coroutines.delay

/**
 * Land unit converter screen with live results, regional profile switcher, and copy-to-clipboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(
    onBack: () -> Unit,
    onSaveHistory: (String, String) -> Unit = { _, _ -> },
    onAddToCard: (Double, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: ConverterViewModel = viewModel(factory = ConverterViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val reduceMotion = rememberReduceMotion()
    var showProfileSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tool_converter),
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
                    AssistChip(
                        onClick = { showProfileSheet = true },
                        label = {
                            Text(
                                text = state.activeProfile.nameBn,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = ChipShape,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    IconButton(
                        onClick = { showShareSheet = true },
                        enabled = state.results.isNotEmpty() && !state.isInputError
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                NumberField(
                    label = stringResource(R.string.converter_input_label),
                    value = state.inputText,
                    onValueChange = viewModel::onInputChange,
                    errorText = if (state.isInputError) {
                        stringResource(R.string.error_invalid_number)
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1.2f)
                )
                UnitPicker(
                    selectedId = state.selectedUnitId,
                    onSelect = viewModel::selectUnit,
                    units = UnitEngine.landUnits,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    items = state.results,
                    key = { _, item -> item.unit.id }
                ) { index, item ->
                    StaggeredResultItem(
                        index = index,
                        reduceMotion = reduceMotion
                    ) {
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
                                    onSaveHistory(state.inputText, state.selectedUnitId)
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
                                    val parsed = com.rafi.jomi.core.BanglaDigits.parseDoubleOrNull(
                                        state.inputText
                                    )
                                    if (parsed != null && parsed > 0.0) {
                                        val sqft = UnitEngine.toBase(
                                            parsed,
                                            state.selectedUnitId,
                                            state.activeProfile
                                        )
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
    }

    if (showProfileSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = sheetState
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = stringResource(R.string.converter_select_profile),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                LazyColumn {
                    items(state.allProfiles, key = { it.id }) { profile ->
                        val isSelected = profile.id == state.activeProfile.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    viewModel.selectProfile(profile.id)
                                    showProfileSheet = false
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = profile.nameBn,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        val selectedLabel = UnitEngine.findUnit(state.selectedUnitId)?.labelBn ?: state.selectedUnitId
        val reportData = ReportData(
            title = stringResource(R.string.tool_converter),
            inputs = listOf(
                ReportLine(
                    label = stringResource(R.string.converter_input_label),
                    value = "${state.inputText} $selectedLabel"
                ),
                ReportLine(
                    label = stringResource(R.string.converter_select_profile),
                    value = state.activeProfile.nameBn
                )
            ),
            results = state.results.take(6).map { item ->
                ReportLine(label = item.unit.labelBn, value = item.formattedValue)
            }
        )
        ShareReportSheet(
            reportData = reportData,
            onDismiss = { showShareSheet = false }
        )
    }
}

@Composable
private fun StaggeredResultItem(
    index: Int,
    reduceMotion: Boolean,
    content: @Composable () -> Unit
) {
    val shouldAnimate = !reduceMotion && index < Motion.MAX_STAGGER_ITEMS
    val risePx = with(LocalDensity.current) { 8.dp.toPx() }
    val alpha = remember { Animatable(if (shouldAnimate) 0f else 1f) }
    val offsetY = remember { Animatable(if (shouldAnimate) risePx else 0f) }

    LaunchedEffect(shouldAnimate) {
        if (shouldAnimate) {
            delay(index * Motion.STAGGER_MS.toLong())
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = Motion.STANDARD_MS,
                    easing = Motion.StandardEasing
                )
            )
        }
    }
    LaunchedEffect(shouldAnimate) {
        if (shouldAnimate) {
            delay(index * Motion.STAGGER_MS.toLong())
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = Motion.STANDARD_MS,
                    easing = Motion.StandardEasing
                )
            )
        }
    }

    Column(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}
