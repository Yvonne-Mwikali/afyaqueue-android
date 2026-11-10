package com.afyaqueue.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * services.icon stores MaterialCommunityIcons names (shared schema with the
 * reference app). Map the ones in use to Material Symbols; anything else
 * falls back to the medical bag.
 */
fun serviceIcon(name: String): ImageVector = when {
    name.contains("heart") -> Icons.Rounded.MonitorHeart
    name.contains("tooth") -> Icons.Rounded.Healing
    name.contains("baby") || name.contains("child") || name.contains("human-child") -> Icons.Rounded.ChildCare
    name.contains("flask") || name.contains("test-tube") -> Icons.Rounded.Science
    name.contains("microscope") || name.contains("dna") || name.contains("ribbon") -> Icons.Rounded.Biotech
    name.contains("brain") || name.contains("head") -> Icons.Rounded.Psychology
    name.contains("eye") -> Icons.Rounded.Visibility
    name.contains("needle") || name.contains("vaccine") -> Icons.Rounded.Vaccines
    name.contains("skin") || name.contains("spa") || name.contains("hand") -> Icons.Rounded.Spa
    name.contains("hospital") -> Icons.Rounded.LocalHospital
    name.contains("pulse") -> Icons.Rounded.Favorite
    else -> Icons.Rounded.MedicalServices
}
