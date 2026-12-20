package com.afyaqueue.app.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.afyaqueue.app.ui.theme.Mdi

/**
 * services.icon stores MaterialCommunityIcons ids (shared schema with the
 * reference app). Draw the exact same glyph; unknown ids fall back to the
 * medical bag, as the reference's asIcon does.
 */
fun serviceIcon(name: String): ImageVector = Mdi.byName(name)
