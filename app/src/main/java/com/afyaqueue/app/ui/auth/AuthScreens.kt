package com.afyaqueue.app.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.afyaqueue.app.domain.usecase.AuthValidation
import com.afyaqueue.app.navigation.AreaTransitions
import com.afyaqueue.app.ui.common.appViewModel
import com.afyaqueue.app.ui.components.BrandWordmark
import com.afyaqueue.app.ui.components.BreathingHalo
import com.afyaqueue.app.ui.components.FormField
import com.afyaqueue.app.ui.components.MessageDialog
import com.afyaqueue.app.ui.components.Note
import com.afyaqueue.app.ui.components.PrimaryButton
import com.afyaqueue.app.ui.components.SegmentedTabs
import com.afyaqueue.app.ui.components.TextLink
import com.afyaqueue.app.ui.components.pressable
import com.afyaqueue.app.ui.components.surfaceShadow
import com.afyaqueue.app.ui.theme.Afya
import com.afyaqueue.app.ui.theme.AfyaShape
import com.afyaqueue.app.ui.theme.AfyaType
import com.afyaqueue.app.ui.theme.IconSize
import com.afyaqueue.app.ui.theme.Mdi
import com.afyaqueue.app.ui.theme.Motion
import com.afyaqueue.app.ui.theme.Sizes
import com.afyaqueue.app.ui.theme.Spacing

private object AuthRoutes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT = "forgot"
}

/**
 * Signed out: Welcome → Sign In / Register / Forgot password. Sign In and
 * Register swap in place (the segmented control); the rest push. The email
 * typed on Sign In carries over to Forgot password, as in the reference.
 */
@Composable
fun AuthNav() {
    val nav = rememberNavController()
    val email = rememberSaveable { mutableStateOf("") }
    val transitions = androidx.compose.runtime.remember { AreaTransitions(setOf(AuthRoutes.LOGIN, AuthRoutes.REGISTER)) }
    NavHost(
        nav, startDestination = AuthRoutes.WELCOME,
        enterTransition = transitions.enter, exitTransition = transitions.exit,
        popEnterTransition = transitions.popEnter, popExitTransition = transitions.popExit,
    ) {
        composable(AuthRoutes.WELCOME) {
            WelcomeScreen(onGetStarted = { nav.navigate(AuthRoutes.REGISTER) }, onSignIn = { nav.navigate(AuthRoutes.LOGIN) })
        }
        composable(AuthRoutes.LOGIN) {
            SignInScreen(
                email = email,
                onBack = { nav.popBackStack() },
                onRegister = { nav.swapTo(AuthRoutes.REGISTER) },
                onForgot = { nav.navigate(AuthRoutes.FORGOT) },
            )
        }
        composable(AuthRoutes.REGISTER) {
            RegisterScreen(onBack = { nav.popBackStack() }, onSignIn = { nav.swapTo(AuthRoutes.LOGIN) })
        }
        composable(AuthRoutes.FORGOT) {
            ForgotPasswordScreen(email = email.value, onBack = {
                if (!nav.popBackStack()) nav.swapTo(AuthRoutes.LOGIN)
            })
        }
    }
}

/** router.replace: Sign In ↔ Register without growing the stack (Welcome stays beneath). */
private fun NavHostController.swapTo(route: String) = navigate(route) {
    popUpTo(AuthRoutes.WELCOME)
    launchSingleTop = true
}

/* ---------------- Welcome ---------------- */

/** First screen when signed out: identity, one promise, one action. */
@Composable
private fun WelcomeScreen(onGetStarted: () -> Unit, onSignIn: () -> Unit) {
    val c = Afya.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.gutter, end = Spacing.gutter, top = top + Spacing.lg, bottom = max(bottom, Spacing.md) + Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        BrandWordmark(Modifier.align(Alignment.CenterHorizontally))
        Box(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) { WelcomeIllustration() }
        Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                buildAnnotatedString {
                    append("Your health journey\n")
                    withStyle(SpanStyle(color = c.brandVivid)) { append("starts here") }
                },
                style = AfyaType.screenTitle,
                color = c.foreground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            )
            Text(
                "Book appointments and follow your place in the queue, all in one place.",
                style = AfyaType.body, color = c.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            PrimaryButton("Get Started", onGetStarted)
            AuthSwitch("Already have an account?", "Sign In", onSignIn)
        }
    }
}

/**
 * Welcome hero (reference WelcomeIllustration): layered peach circles
 * around a care mark with a breathing halo, and floating tiles for booking,
 * waiting time and the queue. Decorative only.
 */
@Composable
private fun WelcomeIllustration() {
    val c = Afya.colors
    Box(
        Modifier
            .size(288.dp)
            .semantics { invisibleToUser() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(256.dp).background(c.brandSubtle, CircleShape))
        Blob(Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = (-24).dp), 112.dp, 0.5f)
        Blob(Modifier.align(Alignment.BottomStart).offset(y = (-64).dp), 24.dp)
        Blob(Modifier.align(Alignment.TopEnd).offset(x = (-48).dp, y = 8.dp), 16.dp)
        BreathingHalo(184.dp)
        Box(
            Modifier
                .size(144.dp)
                .surfaceShadow(CircleShape)
                .background(c.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Mdi.Stethoscope, null, tint = c.brandVivid, modifier = Modifier.size(72.dp)) }
        FloatingTile(Mdi.CalendarMonthOutline, Modifier.align(Alignment.TopStart).offset(x = 8.dp, y = 96.dp))
        FloatingTile(Mdi.ClockOutline, Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 40.dp))
        FloatingTile(Mdi.AccountGroupOutline, Modifier.align(Alignment.BottomEnd).offset(y = (-48).dp))
    }
}

@Composable
private fun Blob(modifier: Modifier, size: Dp, alpha: Float = 1f) {
    Box(modifier.size(size).alpha(alpha).background(Afya.colors.brandBlob, CircleShape))
}

@Composable
private fun FloatingTile(icon: ImageVector, modifier: Modifier) {
    Box(
        modifier
            .size(Sizes.tile)
            .surfaceShadow(AfyaShape.tile)
            .background(Afya.colors.surface, AfyaShape.tile),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Afya.colors.brandVivid, modifier = Modifier.size(28.dp)) }
}

/* ---------------- Auth frame ---------------- */

/**
 * Shared frame for Sign In, Register and Forgot password (reference
 * AuthScreen): warm cream page with soft peach shapes top-right, brand row
 * with an orange back arrow, a short heading, then the form on a white
 * sheet. Scrolls and stays clear of the keyboard.
 */
@Composable
private fun AuthScreen(title: String, subtitle: String, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val c = Afya.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        Modifier
            .fillMaxSize()
            .background(c.surfaceSecondary)
            .imePadding(),
    ) {
        AuthBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.gutter, end = Spacing.gutter, top = top + Spacing.sm, bottom = max(bottom, Spacing.md) + Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Row(Modifier.height(Sizes.button), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    Box(
                        Modifier
                            .offset(x = (-12).dp)
                            .size(Sizes.button)
                            .pressable(CircleShape, pressedScale = 0.9f, onClick = onBack)
                            .semantics { contentDescription = "Back" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Mdi.ArrowLeft, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.lg)) }
                }
                BrandWordmark(if (onBack != null) Modifier.offset(x = (-12).dp) else Modifier)
            }
            Column(Modifier.padding(end = 96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = AfyaType.pageTitle, color = c.foreground, modifier = Modifier.semantics { heading() })
                Text(subtitle, style = AfyaType.supporting, color = c.muted)
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .surfaceShadow(AfyaShape.card)
                    .background(c.surface, AfyaShape.card)
                    .padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                content = content,
            )
        }
    }
}

/** Soft peach shapes in the top-right corner, standing in for the reference portrait. */
@Composable
private fun BoxScope.AuthBackdrop() {
    val c = Afya.colors
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .size(224.dp, 320.dp)
            .clipToBounds()
            .semantics { invisibleToUser() },
    ) {
        Box(Modifier.align(Alignment.TopEnd).offset(x = 80.dp, y = (-48).dp).size(256.dp).background(c.brandSubtle, CircleShape))
        Box(Modifier.align(Alignment.TopEnd).offset(x = 24.dp, y = 112.dp).size(144.dp).alpha(0.6f).background(c.brandBlob, CircleShape))
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-48).dp, y = 160.dp)
                .size(48.dp)
                .surfaceShadow(CircleShape)
                .background(c.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Mdi.Heart, null, tint = c.brandVivid, modifier = Modifier.size(IconSize.md)) }
    }
}

/** "Don't have an account? Register" footer link. */
@Composable
private fun AuthSwitch(prompt: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text("$prompt ", style = AfyaType.supporting, color = Afya.colors.muted)
        TextLink(action, onClick, Modifier, bold = true)
    }
}

@Composable
private fun SignInRegisterTabs(selected: String, onLogin: () -> Unit, onRegister: () -> Unit) {
    SegmentedTabs(
        listOf(AuthRoutes.LOGIN to "Sign In", AuthRoutes.REGISTER to "Register"),
        selected,
        onSelect = { if (it == AuthRoutes.LOGIN && selected != it) onLogin() else if (it == AuthRoutes.REGISTER && selected != it) onRegister() },
    )
}

/* ---------------- Screens ---------------- */

@Composable
private fun SignInScreen(email: MutableState<String>, onBack: () -> Unit, onRegister: () -> Unit, onForgot: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val state by vm.state.collectAsStateWithLifecycle()
    var password by rememberSaveable { mutableStateOf("") }
    val submit = { vm.signIn(email.value.trim(), password) }
    AuthScreen("Welcome back", "Sign in to manage your appointments and follow your queue.", onBack) {
        SignInRegisterTabs(AuthRoutes.LOGIN, onLogin = {}, onRegister = onRegister)
        FormField(
            "Email", email.value, { email.value = it; vm.edited("email") }, Mdi.EmailOutline,
            placeholder = "you@example.com", keyboardType = KeyboardType.Email, error = state.fieldErrors["email"],
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FormField(
                "Password", password, { password = it; vm.edited("password") }, Mdi.LockOutline,
                placeholder = "Enter your password", password = true, error = state.fieldErrors["password"],
                imeAction = ImeAction.Go, onImeAction = submit,
            )
            TextLink(
                "Forgot password?",
                onForgot,
                Modifier.align(Alignment.End),
            )
        }
        PrimaryButton(if (state.busy) "Signing in…" else "Sign In", submit, loading = state.busy)
        AuthSwitch("Don't have an account?", "Register", onRegister)
    }
    state.error?.let { MessageDialog("Couldn't sign in", it, vm::clearError) }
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
    val submit = { vm.register(name, phone, email, password, confirm) }
    AuthScreen("Create your account", "Book visits and follow your place in the queue.", onBack) {
        SignInRegisterTabs(AuthRoutes.REGISTER, onLogin = onSignIn, onRegister = {})
        FormField(
            "Full name", name, { name = it; vm.edited("fullName") }, Mdi.AccountOutline,
            placeholder = "Your full name", capitalization = KeyboardCapitalization.Words, error = state.fieldErrors["fullName"],
        )
        FormField(
            "Phone number", phone, { phone = it; vm.edited("phone") }, Mdi.PhoneOutline,
            placeholder = "e.g. 0712 345 678", keyboardType = KeyboardType.Phone, error = state.fieldErrors["phone"],
        )
        FormField(
            "Email", email, { email = it; vm.edited("email") }, Mdi.EmailOutline,
            placeholder = "you@example.com", keyboardType = KeyboardType.Email, error = state.fieldErrors["email"],
        )
        FormField(
            "Password", password, { password = it; vm.edited("password") }, Mdi.LockOutline,
            placeholder = "At least ${AuthValidation.PASSWORD_MIN_LENGTH} characters", password = true, error = state.fieldErrors["password"],
        )
        FormField(
            "Confirm password", confirm, { confirm = it; vm.edited("confirm") }, Mdi.LockCheckOutline,
            placeholder = "Re-enter your password", password = true, error = state.fieldErrors["confirm"],
            imeAction = ImeAction.Go, onImeAction = submit,
        )
        PrimaryButton(if (state.busy) "Creating account…" else "Create Account", submit, loading = state.busy)
        AuthSwitch("Already have an account?", "Sign In", onSignIn)
    }
    state.error?.let { MessageDialog("Couldn't create your account", it, vm::clearError) }
}

@Composable
private fun ForgotPasswordScreen(email: String, onBack: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val state by vm.state.collectAsStateWithLifecycle()
    // Starts from the email typed on Sign In.
    var value by rememberSaveable { mutableStateOf(email) }
    val sent = state.resetSentTo
    AnimatedContent(
        sent,
        transitionSpec = { fadeIn(tween(Motion.BASE, easing = Motion.standard)) togetherWith fadeOut(tween(Motion.FAST)) },
        label = "reset",
    ) { sentTo ->
        if (sentTo != null) {
            AuthScreen("Check your email", "Follow the link in the email to choose a new password.", onBack) {
                Text(
                    "If an account exists for $sentTo, we've sent password reset instructions.",
                    style = AfyaType.body, color = Afya.colors.foreground,
                )
                Text("It can take a few minutes to arrive. Check your spam folder too.", style = AfyaType.supporting, color = Afya.colors.muted)
                PrimaryButton("Back to Sign In", onBack)
            }
        } else {
            val submit = { vm.sendReset(value) }
            AuthScreen("Reset your password", "Enter the email you use for AfyaQueue and we'll send you a reset link.", onBack) {
                FormField(
                    "Email", value, { value = it; vm.edited("email") }, Mdi.EmailOutline,
                    placeholder = "you@example.com", keyboardType = KeyboardType.Email, error = state.fieldErrors["email"],
                    imeAction = ImeAction.Send, onImeAction = submit,
                )
                state.error?.let { Note(it, error = true) }
                PrimaryButton(if (state.busy) "Sending…" else "Send reset link", submit, loading = state.busy)
            }
        }
    }
}
