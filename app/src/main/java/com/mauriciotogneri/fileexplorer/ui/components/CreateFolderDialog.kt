package com.mauriciotogneri.fileexplorer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mauriciotogneri.fileexplorer.R
import com.mauriciotogneri.fileexplorer.data.util.AnalyticsTracker
import com.mauriciotogneri.fileexplorer.util.hasInvalidFileNameCharacters
import com.mauriciotogneri.fileexplorer.util.isValidFileName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateFolderDialog(
    existingNames: Set<String>,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val trimmedName = folderName.trim()
    val hasInvalidCharacters = hasInvalidFileNameCharacters(trimmedName)
    // The two names a valid name check refuses with no invalid character in them. They get a message
    // of their own: otherwise the confirm button greys out with nothing saying why.
    val isReservedName = trimmedName == "." || trimmedName == ".."
    val isBasicValid = isValidFileName(trimmedName)
    val hasCollision = isBasicValid && existingNames.contains(trimmedName)
    val isValid = isBasicValid && !hasCollision

    BasicAlertDialog(onDismissRequest = onDismiss, properties = ButtonsOnlyDialogProperties) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_create_folder),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    isError = hasInvalidCharacters || isReservedName || hasCollision,
                    supportingText = if (hasInvalidCharacters) {
                        { Text(stringResource(R.string.error_invalid_name)) }
                    } else if (isReservedName) {
                        { Text(stringResource(R.string.error_reserved_name)) }
                    } else if (hasCollision) {
                        { Text(stringResource(R.string.error_name_exists)) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        AnalyticsTracker.trackCreateFolderCancelled()
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                    TextButton(
                        onClick = {
                            AnalyticsTracker.trackCreateFolderConfirmed()
                            onCreate(trimmedName)
                        },
                        enabled = isValid,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onBackground
                        )
                    ) {
                        Text(stringResource(R.string.dialog_create))
                    }
                }
            }
        }
    }
}
