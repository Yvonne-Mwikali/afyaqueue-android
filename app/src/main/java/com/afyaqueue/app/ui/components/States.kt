package com.afyaqueue.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

@Composable
fun LoadingState(title: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        CircularProgressIndicator(color = Afya.colors.brandVivid, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        IconTile(icon, size = 56.dp)
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        if (description != null) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) TextLink(actionLabel, onAction)
    }
}

/** Muted paragraph for inline errors and notes. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, error: Boolean = false) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium, color = if (error) Afya.colors.danger else Afya.colors.muted)
}

/** Heart-pulse mark + two-tone "AfyaQueue" wordmark. */
@Composable
fun BrandWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "AfyaQueue"; heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        androidx.compose.material3.Icon(Icons.Rounded.MonitorHeart, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(36.dp))
        Text(
            buildAnnotatedString {
                append("Afya")
                withStyle(SpanStyle(color = Afya.colors.brandVivid)) { append("Queue") }
            },
            style = MaterialTheme.typography.displaySmall,
        )
    }
}

/** Small orange eyebrow label above a title. */
@Composable
fun Eyebrow(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Afya.colors.brandText)
}
