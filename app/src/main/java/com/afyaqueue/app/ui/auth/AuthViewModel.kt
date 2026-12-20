package com.afyaqueue.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.afyaqueue.app.data.repository.AuthRepository
import com.afyaqueue.app.domain.usecase.AuthErrors
import com.afyaqueue.app.domain.usecase.AuthValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val busy: Boolean = false,
    val error: String? = null,
    val resetSentTo: String? = null,
    /** Field → message, shown under each field after a submit attempt. */
    val fieldErrors: Map<String, String> = emptyMap(),
)

/** Sign in, register and password reset. Session restore is AppSession's job. */
class AuthViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    private fun run(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.value = AuthUiState(busy = true)
        viewModelScope.launch {
            try {
                block()
                _state.value = _state.value.copy(busy = false)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Only auth/network wording reaches this screen (AuthErrors).
                _state.value = AuthUiState(error = AuthErrors.message(e))
            }
        }
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    private fun invalid(errors: Map<String, String?>): Boolean {
        val shown = errors.filterValues { it != null }.mapValues { it.value!! }
        if (shown.isEmpty()) return false
        _state.value = AuthUiState(fieldErrors = shown)
        return true
    }

    fun signIn(email: String, password: String) {
        if (invalid(mapOf("email" to AuthValidation.email(email), "password" to AuthValidation.passwordPresent(password)))) return
        run { auth.signIn(email, password) }
    }

    fun register(fullName: String, phone: String, email: String, password: String, confirm: String) {
        if (invalid(
                mapOf(
                    "fullName" to AuthValidation.fullName(fullName), "phone" to AuthValidation.phone(phone),
                    "email" to AuthValidation.email(email), "password" to AuthValidation.newPassword(password),
                    "confirm" to AuthValidation.passwordMatch(password, confirm),
                )
            )
        ) return
        run { auth.register(fullName.trim(), phone.trim(), email.trim(), password) }
    }

    fun sendReset(email: String) {
        if (invalid(mapOf("email" to AuthValidation.email(email)))) return
        run {
            auth.sendPasswordReset(email)
            _state.value = AuthUiState(resetSentTo = email.trim())
        }
    }

    /** Clears the message for one field as soon as it's edited. */
    fun edited(field: String) {
        _state.value = _state.value.copy(error = null, fieldErrors = _state.value.fieldErrors - field)
    }
}
