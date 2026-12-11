package com.mauriciotogneri.fileexplorer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.mauriciotogneri.fileexplorer.R
import com.mauriciotogneri.fileexplorer.data.repository.CompressProgress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompressProgressDialog(
    progress: CompressProgress,
    onCancel: () -> Unit
) {
    BasicAlertDialog(onDismissRequest = {}, properties = ButtonsOnlyDialogProperties) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = stringResource(R.string.compress_compressing),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                // Against the bytes the archive can actually take, not the whole selection:
                // totalBytes counts the files that turned out to be unopenable too, and
                // compressedBytes never will. Floored at compressedBytes for the reason
                // OperationProgress.progressPercent gives. See CompressProgress.skippedBytes.
                val compressibleBytes = (progress.totalBytes - progress.skippedBytes)
                    .coerceAtLeast(progress.compressedBytes)
                // No total until the walk has measured the selection — the dialog can appear
                // before that — and an empty bar would read as a stall, so it runs without a
                // fraction.
                if (compressibleBytes > 0) {
                    LinearProgressIndicator(
                        progress = { progress.compressedBytes.toFloat() / compressibleBytes },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = progress.currentFile,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.ContentOrLtr),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                }
            }
        }
    }
}
