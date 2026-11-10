package com.afyaqueue.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.components.AfyaScreen
import com.afyaqueue.app.ui.components.BrandWordmark
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.Gap
import com.afyaqueue.app.ui.components.GhostButton
import com.afyaqueue.app.ui.components.HeroCard
import com.afyaqueue.app.ui.components.IconTile
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.ScreenHeader
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.Spacing

/** Signed out: Welcome → Sign in / Register / Forgot password. */
@Composable
fun AuthNav() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "welcome") {
        composable("welcome") {
            WelcomeScreen(onGetStarted = { nav.navigate("register") }, onSignIn = { nav.navigate("login") })
        }
        composable("login") {
            SignInScreen(
                onBack = { nav.popBackStack() },
                onRegister = { nav.navigate("register") { popUpTo("welcome") } },
                onForgot = { nav.navigate("forgot") },
            )
        }
        composable("register") {
            RegisterScreen(onBack = { nav.popBackStack() }, onSignIn = { nav.navigate("login") { popUpTo("welcome") } })
        }
        composable("forgot") { ForgotPasswordScreen(onBack = { nav.popBackStack() }) }
    }
}

@Composable
private fun WelcomeScreen(onGetStarted: () -> Unit, onSignIn: () -> Unit) {
    AfyaScreen(footer = {
        PrimaryButton("Get Started", onGetStarted)
        GhostButton("Already have an account? Log In", onSignIn)
    }) {
        Gap(Spacing.lg)
        BrandWordmark(Modifier.align(Alignment.CenterHorizontally))
        HeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                IconTile(Icons.Rounded.CalendarMonth)
                IconTile(Icons.Rounded.Schedule)
                IconTile(Icons.Rounded.Groups)
            }
            Text(
                buildAnnotatedString {
                    append("Your health journey\n")
                    withStyle(SpanStyle(color = Afya.colors.brandVivid)) { append("starts here") }
                },
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                "Book appointments, track live queues and access quality healthcare, all in one place.",
                style = MaterialTheme.typography.bodyLarge,
                color = Afya.colors.muted,
            )
        }
    }
}

@Composable
private fun SignInScreen(onBack: () -> Unit, onRegister: () -> Unit, onForgot: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val state by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    AfyaScreen(
        header = { ScreenHeader("Log In", onBack) },
        footer = { PrimaryButton(if (state.busy) "Signing in…" else "Sign In", { vm.signIn(email, password) }, loading = state.busy) },
    ) {
        Text("Welcome back", style = MaterialTheme.typography.headlineSmall)
        Note("Sign in to book, check in and follow your queue.")
        FormField("Email", email, { email = it; vm.edited("email") }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, error = state.fieldErrors["email"])
        FormField("Password", password, { password = it; vm.edited("password") }, Icons.Rounded.Lock, password = true, error = state.fieldErrors["password"])
        state.error?.let { Note(it, error = true) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextLink("Forgot password?", onForgot)
            TextLink("Create account", onRegister)
        }
    }
}

@Composable
private fun RegisterScreen(onBack: () -> Unit, onSignIn: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val state by vm.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    AfyaScreen(
        header = { ScreenHeader("Create Account", onBack) },
        footer = { PrimaryButton("Create Account", { vm.register(name, phone, email, password, confirm) }, loading = state.busy) },
    ) {
        Text("Join AfyaQueue", style = MaterialTheme.typography.headlineSmall)
        Note("Your account works as a patient at any hospital on AfyaQueue.")
        FormField("Full name", name, { name = it; vm.edited("fullName") }, Icons.Rounded.Person, error = state.fieldErrors["fullName"])
        FormField("Phone", phone, { phone = it; vm.edited("phone") }, Icons.Rounded.Phone, keyboardType = KeyboardType.Phone, placeholder = "e.g. +254 700 000 000", error = state.fieldErrors["phone"])
        FormField("Email", email, { email = it; vm.edited("email") }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, error = state.fieldErrors["email"])
        FormField("Password", password, { password = it; vm.edited("password") }, Icons.Rounded.Lock, password = true, error = state.fieldErrors["password"])
        FormField("Confirm password", confirm, { confirm = it; vm.edited("confirm") }, Icons.Rounded.Lock, password = true, error = state.fieldErrors["confirm"])
        state.error?.let { Note(it, error = true) }
        TextLink("Already have an account? Log In", onSignIn)
    }
}

@Composable
private fun ForgotPasswordScreen(onBack: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val state by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    AfyaScreen(
        header = { ScreenHeader("Reset Password", onBack) },
        footer = {
            if (state.resetSentTo == null) PrimaryButton("Send reset link", { vm.sendReset(email) }, loading = state.busy)
            else PrimaryButton("Back to Log In", onBack)
        },
    ) {
        if (state.resetSentTo != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                IconTile(Icons.Rounded.Email, size = 64.dp)
                Gap(Spacing.md)
                Text("Check your email", style = MaterialTheme.typography.titleLarge)
                Gap(Spacing.sm)
                Text(
                    "If an account exists for ${state.resetSentTo}, a link to reset the password is on its way.",
                    style = MaterialTheme.typography.bodyMedium, color = Afya.colors.muted, textAlign = TextAlign.Center,
                )
            }
        } else {
            Note("Enter the email you registered with and we'll send a link to choose a new password.")
            FormField("Email", email, { email = it; vm.edited("email") }, Icons.Rounded.Email, keyboardType = KeyboardType.Email, error = state.fieldErrors["email"])
            state.error?.let { Note(it, error = true) }
        }
    }
}

