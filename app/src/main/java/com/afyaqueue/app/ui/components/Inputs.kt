package com.afyaqueue.app.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

/**
 * Labelled text input (reference FormField): label above, a 48dp field with
 * a 12dp radius and a visible 3:1 border, a leading outline icon that turns
 * orange on focus, the accent border on focus, an optional show/hide toggle
 * for passwords, and an inline error that also marks the field invalid.
 */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true,
    imeAction: ImeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    capitalization: KeyboardCapitalization = when (keyboardType) {
        KeyboardType.Email, KeyboardType.Password, KeyboardType.Uri, KeyboardType.Phone, KeyboardType.Number -> KeyboardCapitalization.None
        else -> if (password) KeyboardCapitalization.None else KeyboardCapitalization.Sentences
    },
    enabled: Boolean = true,
) {
    val c = Afya.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var revealed by rememberSaveable { mutableStateOf(false) }
    val invalid = error != null
    val borderColor by animateColorAsState(
        when {
            invalid -> c.danger
            focused -> c.accent
            else -> c.fieldBorder
        },
        tween(Motion.FAST), label = "field-border",
    )
    val borderWidth by animateDpAsState(if (focused || invalid) 1.5.dp else 1.dp, tween(Motion.FAST), label = "field-border-width")
    val iconTint by animateColorAsState(if (focused) c.brandVivid else c.muted, tween(Motion.FAST), label = "field-icon")
    val shape = AfyaShape.field

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            style = AfyaType.label,
            color = if (invalid) c.danger else c.foreground,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.accent, c.accent.copy(alpha = 0.3f))) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = singleLine,
                minLines = if (singleLine) 1 else 3,
                textStyle = AfyaType.detail.copy(color = c.foreground),
                cursorBrush = SolidColor(c.accent),
                interactionSource = source,
                visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    capitalization = capitalization,
                    autoCorrectEnabled = !password && keyboardType != KeyboardType.Email,
                    keyboardType = if (password) KeyboardType.Password else keyboardType,
                    imeAction = imeAction,
                ),
                keyboardActions = if (onImeAction == null) KeyboardActions.Default else KeyboardActions(
                    onDone = { onImeAction() }, onGo = { onImeAction() }, onSend = { onImeAction() },
                    onSearch = { onImeAction() }, onNext = { onImeAction() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = label
                        if (error != null) error(error)
                    },
                decorationBox = { inner ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.field)
                            .background(c.field, shape)
                            .border(borderWidth, borderColor, shape)
                            .padding(horizontal = Spacing.md),
                        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Icon(
                            icon, null, tint = iconTint,
                            modifier = Modifier
                                .padding(top = if (singleLine) 0.dp else 14.dp)
                                .size(IconSize.md),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .padding(vertical = if (singleLine) 0.dp else 10.dp),
                            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                        ) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(placeholder, style = AfyaType.detail, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            inner()
                        }
                        if (password) {
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .pressable(AfyaShape.pill, pressedScale = 0.9f) { revealed = !revealed }
                                    .semantics { contentDescription = if (revealed) "Hide password" else "Show password" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(if (revealed) Mdi.EyeOutline else Mdi.EyeOffOutline, null, tint = c.muted, modifier = Modifier.size(IconSize.md))
                            }
                        }
                    }
                },
            )
        }
        AnimatedVisibility(
            visible = error != null,
            enter = fadeIn(tween(Motion.FAST)) + expandVertically(tween(Motion.FAST)),
            exit = fadeOut(tween(Motion.FAST)) + shrinkVertically(tween(Motion.FAST)),
        ) {
            Text(error.orEmpty(), style = AfyaType.supportingTight, color = c.danger, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
}

/**
 * Single-select chips that scroll horizontally and bleed to the screen
 * edges (reference FilterChips): the selected chip is the CTA gradient, the
 * rest neutral cream. With [iconFor] and empty labels it becomes the icon
 * picker (admin service icon).
 */
@Composable
fun <T> ChoiceChips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconFor: ((T) -> ImageVector)? = null,
) {
    val c = Afya.colors
    Row(
        modifier
            .bleedHorizontally(Spacing.gutter)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            if (iconFor != null && label.isEmpty()) {
                // Icon-only choice: the tile, framed in orange when chosen.
                Box(
                    Modifier
                        .size(Sizes.tileSmall + 8.dp)
                        .pressable(AfyaShape.tile, role = Role.RadioButton, pressedScale = 0.94f) { onSelect(value) }
                        .background(if (on) c.accent else c.defaultFill)
                        .semantics { this.selected = on },
                    contentAlignment = Alignment.Center,
                ) { IconTile(iconFor(value), size = Sizes.tileSmall) }
            } else {
                Row(
                    Modifier
                        .height(Sizes.chip)
                        .pressable(AfyaShape.pill, role = Role.Tab, pressedScale = 0.96f) { onSelect(value) }
                        .background(if (on) Brush.horizontalGradient(listOf(c.ctaFrom, c.ctaTo)) else SolidColor(c.surfaceSecondary))
                        .padding(horizontal = Spacing.lg)
                        .semantics { this.selected = on },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (iconFor != null) Icon(iconFor(value), null, tint = if (on) c.onAccent else c.brandVivid, modifier = Modifier.size(IconSize.sm))
                    Text(
                        label,
                        style = AfyaType.detail.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (on) c.onAccent else c.foreground,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Rounded cream search field with a clear button (HeroUI SearchField as styled on Services). */
@Composable
fun SearchBox(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = Afya.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val border by animateColorAsState(if (focused) c.accent else c.border, tween(Motion.FAST), label = "search-border")
    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(c.accent, c.accent.copy(alpha = 0.3f))) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AfyaType.detail.copy(color = c.foreground),
            cursorBrush = SolidColor(c.accent),
            interactionSource = source,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = modifier
                .fillMaxWidth()
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(Sizes.field)
                        .background(c.surfaceSecondary, AfyaShape.pill)
                        .border(1.dp, border, AfyaShape.pill)
                        .padding(start = Spacing.md, end = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Icon(Mdi.Magnify, null, tint = c.muted, modifier = Modifier.size(IconSize.md))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(placeholder, style = AfyaType.detail, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                    if (value.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .pressable(AfyaShape.pill, pressedScale = 0.9f) { onValueChange("") }
                                .semantics { contentDescription = "Clear search" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Mdi.CloseCircleOutline, null, tint = c.muted, modifier = Modifier.size(IconSize.md)) }
                    }
                }
            },
        )
    }
}

/**
 * Equal-width segments (reference SegmentedTabs): cream track, the selected
 * segment light peach with orange text. The highlight glides between
 * segments.
 */
@Composable
fun <T> SegmentedTabs(segments: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Afya.colors
    val index = segments.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    Box(
        modifier
            .fillMaxWidth()
            .background(c.surfaceSecondary, AfyaShape.tile)
            .padding(2.dp),
    ) {
        // Sliding highlight behind the labels.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
            val gap = 4.dp
            val count = segments.size.coerceAtLeast(1)
            val segWidth = (maxWidth - gap * (count - 1)) / count
            // Decelerating tween (no spring overshoot), placed with offset: an
            // animated value must never feed padding, which rejects the
            // slightly negative positions an overshoot produces (crash
            // switching back to the first segment).
            val x by animateDpAsState((segWidth + gap) * index, tween(Motion.BASE, easing = Motion.standard), label = "segment")
            Box(
                Modifier
                    .offset { IntOffset(x.roundToPx(), 0) }
                    .size(segWidth, maxHeight)
                    .background(c.brandSubtle, AfyaShape.segment),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEachIndexed { i, (value, label) ->
                val on = i == index
                val color by animateColorAsState(if (on) c.onBrandSubtle else c.muted, tween(Motion.FAST), label = "segment-text")
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.segment)
                        .pressable(AfyaShape.segment, role = Role.Tab, pressedScale = 0.97f) { onSelect(value) }
                        .semantics { this.selected = on },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = AfyaType.supporting.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                        color = color, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Widens a child past its parent's horizontal padding (the reference's `-mx-4`). */
fun Modifier.bleedHorizontally(amount: Dp): Modifier = layout { measurable, constraints ->
    val extra = amount.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = (constraints.minWidth + extra).coerceAtLeast(0),
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
        ),
    )
    layout((placeable.width - extra).coerceAtLeast(0), placeable.height) { placeable.place(-amount.roundToPx(), 0) }
}

/**
 * A labelled dropdown in the FormField style: same 48dp field, border and
 * leading icon, a chevron that turns, and a menu of [options] (each with an
 * optional supporting line). Used where a choice needs room for a caption.
 */
@Composable
fun <T> SelectField(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    captionFor: (T) -> String? = { null },
    enabled: Boolean = true,
) {
    val c = Afya.colors
    var open by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(if (open) c.accent else c.fieldBorder, tween(Motion.FAST), label = "select-border")
    val borderWidth by animateDpAsState(if (open) 1.5.dp else 1.dp, tween(Motion.FAST), label = "select-border-width")
    val iconTint by animateColorAsState(if (open) c.brandVivid else c.muted, tween(Motion.FAST), label = "select-icon")
    val chevron by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, tween(Motion.FAST), label = "select-chevron")
    val shape = AfyaShape.field
    val current = options.firstOrNull { it.first == selected }?.second.orEmpty()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = AfyaType.label, color = c.foreground, modifier = Modifier.padding(horizontal = 6.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.field)
                    .background(c.field, shape)
                    .border(borderWidth, borderColor, shape)
                    .pressable(shape, enabled = enabled, role = Role.DropdownList, pressedScale = 0.99f) { open = true }
                    .semantics { contentDescription = "$label: $current" }
                    .padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(IconSize.md))
                Text(current, style = AfyaType.detail, color = if (enabled) c.foreground else c.muted, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Mdi.ChevronDown, null, tint = c.muted, modifier = Modifier.size(IconSize.md).graphicsLayer { rotationZ = chevron })
            }
            androidx.compose.material3.DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                shape = AfyaShape.tile,
                containerColor = c.surface,
            ) {
                options.forEach { (value, text) ->
                    val isSelected = value == selected
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text, style = AfyaType.detail.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal), color = c.foreground)
                                captionFor(value)?.let { Text(it, style = AfyaType.caption, color = c.muted) }
                            }
                        },
                        trailingIcon = if (isSelected) ({ Icon(Mdi.Check, null, tint = c.accent, modifier = Modifier.size(IconSize.md)) }) else null,
                        onClick = { open = false; if (!isSelected) onSelect(value) },
                        modifier = Modifier.semantics { this.selected = isSelected },
                    )
                }
            }
        }
    }
}
