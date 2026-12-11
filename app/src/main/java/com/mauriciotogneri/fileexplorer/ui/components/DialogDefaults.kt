package com.mauriciotogneri.fileexplorer.ui.components

import androidx.compose.ui.window.DialogProperties

/**
 * Every dialog in the app closes only through its own buttons: neither a tap outside it nor the back
 * button dismisses it, so a stray tap never throws away what the user typed or chose. Pass it as
 * `properties` to each dialog; `scripts/check_tests.py` fails on one that does not. Bottom sheets are
 * not dialogs and keep their usual dismissal.
 */
val ButtonsOnlyDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false
)
