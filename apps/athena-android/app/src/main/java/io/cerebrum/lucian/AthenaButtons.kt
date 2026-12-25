package io.cerebrum.lucian

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SolidButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val blue = MaterialTheme.colorScheme.primary
    MaterialButton(
        onClick = onClick, modifier = modifier, enabled = enabled,
        border = BorderStroke(1.dp, blue),
        colors = ButtonDefaults.buttonColors(containerColor = blue, contentColor = MaterialTheme.colorScheme.onPrimary),
        content = content,
    )
}

@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val blue = MaterialTheme.colorScheme.primary
    MaterialOutlinedButton(
        onClick = onClick, modifier = modifier, enabled = enabled,
        border = BorderStroke(1.dp, if (enabled) blue else blue.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Transparent, contentColor = blue),
        content = content,
    )
}

internal fun buttonTitle(label: String): String =
    label.split(" ").mapIndexed { index, word ->
        if (index > 0 && word.lowercase() in setOf("to", "from", "a", "an", "and", "or", "as", "the", "of")) word.lowercase()
        else word.split("-").joinToString("-") { part -> part.replaceFirstChar { it.uppercase() } }
    }.joinToString(" ")

@Composable
fun PageBack(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Health", tint = MaterialTheme.colorScheme.primary)
    }
}
