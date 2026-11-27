package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Room on each side of a dialog, so it never runs into the screen edges. */
val DialogMargin = 24.dp

/**
 * The app's AlertDialog (0.80.14): Material 3's, but with [DialogMargin] on both sides. The stock
 * one sized itself by the platform's dialog width, which on these phones is the whole screen, so
 * every dialog ran from edge to edge. Files in this package call this one simply by leaving out
 * the `androidx.compose.material3.AlertDialog` import.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismissRequest,
    confirmButton = confirmButton,
    // The margin goes outside the dialog's own 280–560dp width, so it stays clear of both edges.
    modifier = Modifier.padding(horizontal = DialogMargin).then(modifier),
    dismissButton = dismissButton,
    icon = icon,
    title = title,
    text = text,
    properties = DialogProperties(
        dismissOnBackPress = properties.dismissOnBackPress,
        dismissOnClickOutside = properties.dismissOnClickOutside,
        securePolicy = properties.securePolicy,
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = properties.decorFitsSystemWindows,
    ),
)
