package app.xenon.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xenon.android.BuildConfig
import app.xenon.android.R
import app.xenon.android.ui.theme.LocalXenonColors

@Composable
fun LoginScreen(
    isLoading: Boolean,
    isAuthenticating: Boolean,
    initialUsername: String,
    errorMessage: String?,
    onClearError: () -> Unit,
    onContinue: (String, String) -> Unit
) {
    val c = LocalXenonColors.current
    val focusManager = LocalFocusManager.current
    var username by remember(initialUsername) { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }

    val canSubmit = username.trim().removePrefix("@").length >= 3 && password.length >= 6 && !isAuthenticating

    val bgBrush = Brush.verticalGradient(
        colors = if (c.isDark) {
            listOf(Color(0xFF0A141A), Color(0xFF0F1E24), Color(0xFF0B141A))
        } else {
            listOf(Color(0xFFE8ECEF), Color(0xFFF4F6F8), Color(0xFFEAECEF))
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 14 }
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (c.isDark) 14.dp else 10.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.28f)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.bgHeader)
                    .border(1.dp, c.border, RoundedCornerShape(20.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.xenon_logo),
                    contentDescription = "Xenon Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(if (isLoading) 64.dp else 74.dp)
                        .shadow(6.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "XENON MESSENGER",
                    color = c.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(Modifier.height(6.dp))

                if (isLoading) {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator(
                        color = c.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Starting secure session...",
                        color = c.textMuted,
                        fontSize = 13.5.sp
                    )
                } else {
                    Text(
                        text = "Welcome back",
                        color = c.textPrimary,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Sign in with your username and password. New accounts are created automatically.",
                        color = c.textMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(22.dp))

                    OutlinedTextField(
                        value = username,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isLetterOrDigit() || it == '_' || it == '@' }
                                .removePrefix("@")
                                .take(20)
                            username = filtered
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Username", color = c.textMuted) },
                        placeholder = { Text("yourname", color = c.textMuted.copy(alpha = 0.7f)) },
                        leadingIcon = {
                            Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        enabled = !isAuthenticating,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedContainerColor = c.bgInput,
                            unfocusedContainerColor = c.bgInput,
                            cursorColor = c.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Password", color = c.textMuted) },
                        placeholder = { Text("Minimum 6 characters", color = c.textMuted.copy(alpha = 0.7f)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = c.textMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        },
                        singleLine = true,
                        enabled = !isAuthenticating,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                if (canSubmit) onContinue(username, password)
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedContainerColor = c.bgInput,
                            unfocusedContainerColor = c.bgInput,
                            cursorColor = c.accent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = c.danger,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.danger.copy(alpha = 0.12f))
                                .border(1.dp, c.danger.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onContinue(username, password)
                        },
                        enabled = canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent,
                            contentColor = Color.White,
                            disabledContainerColor = c.accent.copy(alpha = 0.35f),
                            disabledContentColor = Color.White.copy(alpha = 0.65f)
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        if (isAuthenticating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = "Continue",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = c.border, thickness = 0.75.dp)
                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Password-protected · No email required",
                            color = c.textMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = c.textMuted.copy(alpha = 0.65f),
                        fontSize = 10.5.sp
                    )
                }
            }
        }
    }
}
