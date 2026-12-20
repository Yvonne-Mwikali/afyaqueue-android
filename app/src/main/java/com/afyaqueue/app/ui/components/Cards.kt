package com.afyaqueue.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Radius
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/**
 * White card (reference: `rounded-3xl border border-border bg-surface p-4
 * shadow-surface`): 18dp corners, warm hairline, soft lift in light mode.
 */
@Composable
fun AfyaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = Spacing.lg,
    elevated: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = AfyaShape.card
    Column(
        modifier
            .fillMaxWidth()
            .then(if (elevated) Modifier.surfaceShadow(shape) else Modifier)
            .pressableIf(onClick, shape)
            .background(Afya.colors.surface)
            .border(1.dp, Afya.colors.border, shape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

/**
 * The lead card (reference: `rounded-3xl bg-linear-to-r from-hero-from
 * to-hero-to p-4`): cream → peach, no border.
 */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Afya.colors
    val shape = AfyaShape.card
    Column(
        modifier
            .fillMaxWidth()
            .pressableIf(onClick, shape)
            .background(Brush.horizontalGradient(listOf(c.heroFrom, c.heroTo)))
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

/**
 * Rounded-square tile with an outline icon (reference IconTile): warm
 * cream → peach gradient and a vivid orange glyph, or the Oncology pink.
 * 56dp (md, 28dp glyph) or 40dp (sm, 20dp glyph); other sizes scale.
 */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = Sizes.tileSmall, pink: Boolean = false) {
    val c = Afya.colors
    val radius = if (size >= Sizes.tile) Radius.xxl else Radius.xl
    Box(
        modifier
            .size(size)
            .background(
                if (pink) Brush.linearGradient(listOf(c.tintPink, c.tintPink))
                else Brush.linearGradient(listOf(c.tileFrom, c.tileTo)),
                RoundedCornerShape(radius),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (pink) c.onTintPink else c.brandVivid, modifier = Modifier.size(size * 0.5f))
    }
}

/** Initials avatar (HeroUI Avatar, soft accent): peach circle, orange initials. */
@Composable
fun InitialsAvatar(initials: String, size: Dp = Sizes.avatar, ring: Boolean = false) {
    val c = Afya.colors
    Box(
        Modifier
            .size(size)
            .background(c.brandSubtle, CircleShape)
            .then(if (ring) Modifier.border(2.dp, c.brandSubtle, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            style = (if (size >= Sizes.avatarLarge) AfyaType.cardPrimary else AfyaType.supporting).copy(fontWeight = FontWeight.SemiBold),
            color = c.onBrandSubtle,
        )
    }
}

enum class Tone { Neutral, Accent, Success, Warning, Muted, Danger }

/**
 * The one status treatment (reference StatusText): a small dot plus short
 * text, never a heavy pill. Status is never colour alone: always a label.
 */
@Composable
fun StatusPill(text: String, tone: Tone = Tone.Neutral) {
    val c = Afya.colors
    val (dot, fg) = when (tone) {
        Tone.Accent -> c.brandVivid to c.brandText
        Tone.Success -> c.success to c.success
        Tone.Warning -> c.warning to c.foreground
        Tone.Danger -> c.danger to c.danger
        Tone.Muted -> c.separator to c.muted
        Tone.Neutral -> c.muted to c.muted
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).background(dot, CircleShape))
        Text(text, style = AfyaType.caption.copy(fontWeight = FontWeight.Medium), color = fg, maxLines = 1)
    }
}

/**
 * A row (HeroUI ListGroup.Item): 16dp padding, optional icon tile, title
 * (16 medium) and muted description, optional trailing, muted chevron
 * when tappable.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = Color.Unspecified,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.row)
            .pressableIf(onClick, pressedScale = 0.99f)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        if (icon != null) IconTile(icon, size = Sizes.tileSmall)
        Column(Modifier.weight(1f)) {
            Text(
                title, style = AfyaType.rowTitle,
                color = if (titleColor == Color.Unspecified) Afya.colors.foreground else titleColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = AfyaType.supportingTight, color = Afya.colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
        if (onClick != null) {
            Icon(Mdi.ChevronRight, contentDescription = null, tint = Afya.colors.muted, modifier = Modifier.size(IconSize.md))
        }
    }
}

/**
 * Section label and a quiet grouped list (reference profile Group): 14
 * semibold muted label, hairline outline, no shadow.
 */
@Composable
fun GroupedList(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (title != null) {
            Text(
                title,
                style = AfyaType.supporting.copy(fontWeight = FontWeight.SemiBold),
                color = Afya.colors.muted,
                modifier = Modifier
                    .padding(horizontal = Spacing.xs)
                    .semantics { heading() },
            )
        }
        val shape = AfyaShape.card
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Afya.colors.surface)
                .border(1.dp, Afya.colors.border, shape),
            content = content,
        )
    }
}

/** Icon + text rows in a cream box ("when and where" summaries). */
@Composable
fun SummaryBox(rows: List<Pair<ImageVector, String>>) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Afya.colors.surfaceSecondary, AfyaShape.tile)
            .padding(horizontal = Spacing.md, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(IconSize.md))
                Text(text, style = AfyaType.detail, color = Afya.colors.foreground, modifier = Modifier.widthIn(max = 600.dp))
            }
        }
    }
}
