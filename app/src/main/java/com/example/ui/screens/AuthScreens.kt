package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UserProfile
import com.example.data.repository.RegisterResult
import com.example.ui.components.LumenGlassCard
import com.example.ui.localization.AppStrings
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLumenColors
import kotlinx.coroutines.launch

private fun isValidEmail(email: String): Boolean {
    val trimmed = email.trim()
    return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
}

@Composable
fun LoginScreen(
    isLiveBackend: Boolean,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onNavigateRegister: () -> Unit,
    onLogin: suspend (String, String) -> Result<UserProfile>,
    onSendPasswordReset: suspend (String) -> Result<Unit> = { Result.failure(IllegalStateException("Not supported")) },
    onResendConfirmation: suspend (String) -> Result<Unit> = { Result.failure(IllegalStateException("Not supported")) },
    onLoginSuccess: () -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var showResendBtn by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetLoading by remember { mutableStateOf(false) }
    var resetFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun submitLogin(targetEmail: String = email, targetPassword: String = password) {
        if (loading) return
        val cleanEmail = targetEmail.trim()
        if (!isValidEmail(cleanEmail)) {
            errorMsg = "Please enter a valid email address."
            infoMsg = null
            showResendBtn = false
            return
        }
        if (targetPassword.isBlank()) {
            errorMsg = "Please enter your password."
            infoMsg = null
            showResendBtn = false
            return
        }
        focusManager.clearFocus()
        scope.launch {
            loading = true
            errorMsg = null
            infoMsg = null
            showResendBtn = false
            try {
                onLogin(cleanEmail, targetPassword)
                    .onSuccess { onLoginSuccess() }
                    .onFailure { err ->
                        val msg = err.message?.takeIf { it.isNotBlank() } ?: "Invalid email or password."
                        errorMsg = msg
                        showResendBtn = isLiveBackend && msg.contains("confirm", ignoreCase = true)
                    }
            } catch (e: Exception) {
                errorMsg = e.message?.takeIf { it.isNotBlank() } ?: "Unable to sign in right now."
            } finally {
                loading = false
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { if (!resetLoading) showResetDialog = false },
            containerColor = c.bg2,
            title = {
                Text(
                    "Reset Password",
                    fontFamily = FrauncesFamily,
                    fontWeight = FontWeight.Bold,
                    color = c.text
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your registered email address and we will send you a password reset link.",
                        fontSize = 13.sp,
                        color = c.textMute
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it; resetFeedback = null },
                        label = { Text(strings.emailLabel) },
                        placeholder = { Text(strings.placeholderEmail) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    resetFeedback?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = if (ok) c.accent else c.danger,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !resetLoading,
                    onClick = {
                        val clean = resetEmail.trim()
                        if (!isValidEmail(clean)) {
                            resetFeedback = false to "Enter a valid email address."
                            return@Button
                        }
                        scope.launch {
                            resetLoading = true
                            resetFeedback = null
                            try {
                                onSendPasswordReset(clean)
                                    .onSuccess {
                                        resetFeedback = true to "Reset link sent! Check your inbox."
                                    }
                                    .onFailure {
                                        resetFeedback = false to (it.message ?: "Failed to send reset link.")
                                    }
                            } finally {
                                resetLoading = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White)
                ) {
                    if (resetLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Send Link")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetLoading,
                    onClick = { showResetDialog = false }
                ) {
                    Text("Close", color = c.textMute)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(c.accentSoft, c.info.copy(alpha = 0.16f))
                        )
                    )
                    .border(1.dp, c.accentGlow, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = strings.welcomeBack,
                    fontFamily = FrauncesFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(strings.signInSubtitle, fontSize = 13.sp, color = c.textMute, textAlign = TextAlign.Center)
            }

            LumenGlassCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Connection mode status pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isLiveBackend) c.accentSoft else c.warning.copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    if (isLiveBackend) c.accentGlow else c.warning.copy(alpha = 0.35f),
                                    CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiveBackend) Icons.Outlined.VerifiedUser else Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = if (isLiveBackend) c.accent else c.warning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isLiveBackend) "LIVE SERVER" else "OFFLINE PREVIEW",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLiveBackend) c.accent else c.warning
                            )
                        }

                        TextButton(
                            onClick = onBackHome,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                        ) {
                            Text(strings.goHome, fontSize = 11.sp, color = c.textMute)
                        }
                    }

                    AnimatedVisibility(visible = infoMsg != null) {
                        infoMsg?.let { msg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.accentSoft)
                                    .border(1.dp, c.accentGlow, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                                Text(msg, fontSize = 12.sp, color = c.accent, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    AnimatedVisibility(visible = errorMsg != null) {
                        errorMsg?.let { msg ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.danger.copy(alpha = 0.1f))
                                    .border(1.dp, c.danger.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(16.dp))
                                    Text(msg, fontSize = 12.sp, color = c.danger)
                                }
                                if (showResendBtn && isValidEmail(email)) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                loading = true
                                                try {
                                                    onResendConfirmation(email.trim())
                                                        .onSuccess {
                                                            errorMsg = null
                                                            showResendBtn = false
                                                            infoMsg = "Verification email resent! Please check your inbox."
                                                        }
                                                        .onFailure {
                                                            errorMsg = it.message ?: "Could not resend email."
                                                        }
                                                } finally {
                                                    loading = false
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                                    ) {
                                        Text("Resend verification email", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = c.accent)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMsg = null; infoMsg = null },
                        label = { Text(strings.emailLabel) },
                        placeholder = { Text(strings.placeholderEmail) },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null, tint = c.textFaint) },
                        singleLine = true,
                        enabled = !loading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocus.requestFocus() }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null; infoMsg = null },
                        label = { Text(strings.passwordLabel) },
                        placeholder = { Text("••••••••") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.textFaint) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = c.textMute
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !loading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitLogin() }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocus)
                            .testTag("login_password_input")
                    )

                    if (isLiveBackend) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "Forgot password?",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !loading) {
                                        resetEmail = email.trim()
                                        resetFeedback = null
                                        showResetDialog = true
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (!isLiveBackend) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "1-TAP PREVIEW LOGIN",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textFaint
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = !loading,
                                    onClick = {
                                        email = "demo@panelbazaar.bd"
                                        password = "password123"
                                        submitLogin("demo@panelbazaar.bd", "password123")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Customer", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.accent)
                                }
                                OutlinedButton(
                                    enabled = !loading,
                                    onClick = {
                                        email = "admin@panelbazaar.bd"
                                        password = "admin123"
                                        submitLogin("admin@panelbazaar.bd", "admin123")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Admin", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.info)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { submitLogin() },
                        enabled = !loading,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Signing in...")
                        } else {
                            Text(strings.signInBtn, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("New to Panel Bazaar? ", fontSize = 12.sp, color = c.textMute)
                        Text(
                            text = strings.createAccount,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent,
                            modifier = Modifier
                                .clickable(enabled = !loading) { onNavigateRegister() }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(
    initialReferrerId: String?,
    strings: AppStrings,
    onBackHome: () -> Unit,
    onNavigateLogin: () -> Unit,
    onRegister: suspend (String, String, String, String?) -> Result<RegisterResult>,
    onRegisterSuccess: () -> Unit
) {
    BackHandler { onBackHome() }
    val c = LocalLumenColors.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val refFocus = remember { FocusRequester() }

    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var referrerId by remember { mutableStateOf(initialReferrerId.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var confirmationMsg by remember { mutableStateOf<String?>(null) }

    fun submitRegister() {
        if (loading) return
        val cleanName = displayName.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            errorMsg = "Please enter your name (at least 2 characters)."
            return
        }
        if (!isValidEmail(cleanEmail)) {
            errorMsg = "Please enter a valid email address."
            return
        }
        if (password.length < 6) {
            errorMsg = "Password must be at least 6 characters."
            return
        }
        focusManager.clearFocus()
        scope.launch {
            loading = true
            errorMsg = null
            confirmationMsg = null
            try {
                onRegister(
                    cleanName,
                    cleanEmail,
                    password,
                    referrerId.trim().ifBlank { null }
                ).onSuccess { res ->
                    when (res) {
                        is RegisterResult.LoggedIn -> onRegisterSuccess()
                        is RegisterResult.ConfirmationRequired -> confirmationMsg = res.message
                    }
                }.onFailure { err ->
                    errorMsg = err.message?.takeIf { it.isNotBlank() } ?: "Registration failed."
                }
            } catch (e: Exception) {
                errorMsg = e.message?.takeIf { it.isNotBlank() } ?: "Unable to create account right now."
            } finally {
                loading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(c.accentSoft, c.info.copy(alpha = 0.16f))
                        )
                    )
                    .border(1.dp, c.accentGlow, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = strings.createAccount,
                    fontFamily = FrauncesFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    color = c.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(strings.registerSubtitle, fontSize = 13.sp, color = c.textMute, textAlign = TextAlign.Center)
            }

            LumenGlassCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!initialReferrerId.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.accentSoft)
                                .border(1.dp, c.accentGlow, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.CardGiftcard, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                            Text("Referred by friend — referral bonus eligible!", fontSize = 12.sp, color = c.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    AnimatedVisibility(visible = confirmationMsg != null) {
                        confirmationMsg?.let { msg ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.accentSoft)
                                    .border(1.dp, c.accentGlow, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.MarkEmailRead, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                                    Text(msg, fontSize = 12.5.sp, color = c.text, fontWeight = FontWeight.Medium)
                                }
                                Button(
                                    onClick = onNavigateLogin,
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    Text("Go to Sign In", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = errorMsg != null) {
                        errorMsg?.let { msg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.danger.copy(alpha = 0.1f))
                                    .border(1.dp, c.danger.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(16.dp))
                                Text(msg, fontSize = 12.sp, color = c.danger)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; errorMsg = null },
                        label = { Text(strings.displayName) },
                        placeholder = { Text(strings.placeholderDisplayName) },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = c.textFaint) },
                        singleLine = true,
                        enabled = !loading && confirmationMsg == null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(onNext = { emailFocus.requestFocus() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("register_name_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMsg = null },
                        label = { Text(strings.emailLabel) },
                        placeholder = { Text(strings.placeholderEmail) },
                        leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null, tint = c.textFaint) },
                        singleLine = true,
                        enabled = !loading && confirmationMsg == null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(emailFocus)
                            .testTag("register_email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text(strings.passwordLabel) },
                        placeholder = { Text(strings.placeholderMinPassword) },
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.textFaint) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = c.textMute
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !loading && confirmationMsg == null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(onNext = { refFocus.requestFocus() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocus)
                            .testTag("register_password_input")
                    )

                    OutlinedTextField(
                        value = referrerId,
                        onValueChange = { referrerId = it },
                        label = { Text("Referral ID (optional)") },
                        singleLine = true,
                        enabled = !loading && confirmationMsg == null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitRegister() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().focusRequester(refFocus)
                    )

                    if (confirmationMsg == null) {
                        Button(
                            onClick = { submitRegister() },
                            enabled = !loading,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("register_submit_button")
                        ) {
                            if (loading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creating account...")
                            } else {
                                Text(strings.completeRegBtn, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Already have an account? ", fontSize = 12.sp, color = c.textMute)
                        Text(
                            text = strings.signInBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.accent,
                            modifier = Modifier
                                .clickable(enabled = !loading) { onNavigateLogin() }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
