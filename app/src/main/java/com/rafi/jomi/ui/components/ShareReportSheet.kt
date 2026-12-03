package com.rafi.jomi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafi.jomi.R
import com.rafi.jomi.report.ReportBuilder
import com.rafi.jomi.report.ReportData
import com.rafi.jomi.ui.theme.CardShape
import com.rafi.jomi.ui.theme.TextFieldShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bottom sheet offering Text, Image (PNG), and PDF report sharing options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareReportSheet(
    reportData: ReportData,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val chooserTitle = stringResource(R.string.report_chooser_title)
    var isBusy by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.report_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            ShareOptionRow(
                badge = stringResource(R.string.report_badge_text),
                title = stringResource(R.string.report_option_text),
                subtitle = stringResource(R.string.report_option_text_sub),
                enabled = !isBusy,
                onClick = {
                    val text = ReportBuilder.buildText(reportData)
                    ReportBuilder.shareText(context, text, chooserTitle)
                    onDismiss()
                }
            )

            ShareOptionRow(
                badge = stringResource(R.string.report_badge_image),
                title = stringResource(R.string.report_option_image),
                subtitle = stringResource(R.string.report_option_image_sub),
                enabled = !isBusy,
                onClick = {
                    isBusy = true
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            val bitmap = ReportBuilder.buildBitmap(reportData)
                            try {
                                ReportBuilder.saveBitmapToCache(context, bitmap)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        isBusy = false
                        ReportBuilder.shareFile(context, uri, "image/png", chooserTitle)
                        onDismiss()
                    }
                }
            )

            ShareOptionRow(
                badge = stringResource(R.string.report_badge_pdf),
                title = stringResource(R.string.report_option_pdf),
                subtitle = stringResource(R.string.report_option_pdf_sub),
                enabled = !isBusy,
                onClick = {
                    isBusy = true
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            ReportBuilder.buildPdfAndSaveToCache(context, reportData)
                        }
                        isBusy = false
                        ReportBuilder.shareFile(context, uri, "application/pdf", chooserTitle)
                        onDismiss()
                    }
                }
            )
        }
    }
}

@Composable
private fun ShareOptionRow(
    badge: String,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = TextFieldShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 52.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
