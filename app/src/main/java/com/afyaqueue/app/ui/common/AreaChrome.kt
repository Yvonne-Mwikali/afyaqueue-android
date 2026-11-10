package com.afyaqueue.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.domain.model.initialsFrom

/** What every tab header needs from its area: the bell and the profile avatar. */
data class AreaChrome(val initials: String, val onBell: () -> Unit, val onProfile: () -> Unit)

/** Name and initials for headers: the profile, else the account itself. "" when unknown. */
@Composable
fun accountIdentity(): Triple<String, String, String> {
    val s by container().session.state.collectAsStateWithLifecycle()
    val name = s.profile?.fullName?.ifBlank { null } ?: s.user?.displayName.orEmpty()
    val email = s.profile?.email?.ifBlank { null } ?: s.user?.email.orEmpty()
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val initials = ((words.firstOrNull()?.take(1) ?: "") + (if (words.size > 1) words.last().take(1) else ""))
        .uppercase().ifBlank { email.take(1).uppercase() }
    return Triple(name, email, initials)
}

/** Doctor initials skip the "Dr." title. */
fun doctorInitials(name: String) = initialsFrom(name)
