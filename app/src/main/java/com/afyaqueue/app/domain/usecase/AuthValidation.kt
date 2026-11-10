package com.afyaqueue.app.domain.usecase

/** Auth form validators: short patient-facing messages, or null when fine (reference: validation.ts). */
object AuthValidation {
    const val PASSWORD_MIN_LENGTH = 8
    private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun fullName(value: String): String? {
        val name = value.trim()
        if (name.isEmpty()) return "Enter your full name."
        if (name.split(Regex("\\s+")).size < 2) return "Enter your first and last name."
        return null
    }

    fun email(value: String): String? {
        val email = value.trim()
        if (email.isEmpty()) return "Enter your email address."
        if (!EMAIL.matches(email)) return "Enter a valid email address."
        return null
    }

    fun phone(value: String): String? {
        if (value.isBlank()) return "Enter your phone number."
        val digits = value.replace(Regex("[\\s()-]"), "").removePrefix("+")
        return if (Regex("^\\d{9,15}$").matches(digits)) null else "Enter a valid phone number."
    }

    /** Sign-in only checks presence; strength applies when creating a password. */
    fun passwordPresent(value: String): String? = if (value.isEmpty()) "Enter your password." else null

    fun newPassword(value: String): String? = when {
        value.isEmpty() -> "Create a password."
        value.length < PASSWORD_MIN_LENGTH -> "Use at least $PASSWORD_MIN_LENGTH characters."
        else -> null
    }

    fun passwordMatch(password: String, confirm: String): String? = when {
        confirm.isEmpty() -> "Confirm your password."
        confirm != password -> "Passwords do not match."
        else -> null
    }
}
