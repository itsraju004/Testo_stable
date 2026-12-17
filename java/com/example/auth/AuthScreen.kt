package com.example.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.model.PurpoState
import com.example.ui.components.PurpoMascot
import com.example.R
import com.google.firebase.auth.PhoneAuthProvider
import com.example.ui.theme.LocalDarkTheme
import com.example.ui.theme.LocalSetDarkTheme
import com.example.ui.theme.LightOutline
import com.example.ui.theme.SemanticAmber
import com.example.ui.theme.SemanticCrimson
import com.example.ui.theme.SemanticEmerald
import com.example.ui.theme.TestoSlateMuted

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    val context = LocalContext.current
    val isDarkTheme = LocalDarkTheme.current
    val setDarkTheme = LocalSetDarkTheme.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isAutoSigningIn by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showPhoneLogin by rememberSaveable { mutableStateOf(false) }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var otpInput by rememberSaveable { mutableStateOf("") }
    var verificationId by rememberSaveable { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isPhoneBusy by remember { mutableStateOf(false) }

    fun sendCode(isResend: Boolean) {
        val number = normalizePhoneNumber(phoneInput)
        if (number == null) {
            errorMessage = "সঠিক মোবাইল নম্বর দিন (যেমন: 01712345678)।"
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = "ফোন ভেরিফিকেশন শুরু করা যায়নি। অ্যাপটি আবার খুলুন।"
            return
        }
        errorMessage = null
        isPhoneBusy = true
        startPhoneVerification(
            activity = activity,
            phoneNumber = number,
            resendToken = if (isResend) resendToken else null,
            codeSent = { id, token ->
                verificationId = id
                resendToken = token
                otpInput = ""
                isPhoneBusy = false
            },
            autoVerified = { credential ->
                signInWithPhoneCredential(
                    credential = credential,
                    scope = scope,
                    onSuccess = {
                        isPhoneBusy = false
                        onAuthSuccess()
                    },
                    onError = { msg ->
                        isPhoneBusy = false
                        errorMessage = msg
                    },
                )
            },
            failed = { msg ->
                isPhoneBusy = false
                errorMessage = msg
            },
        )
    }

    fun confirmCode() {
        val id = verificationId
        if (id == null) {
            errorMessage = "আগে ভেরিফিকেশন কোড পাঠান।"
            return
        }
        if (otpInput.trim().length < 6) {
            errorMessage = "৬ ডিজিটের কোডটি লিখুন।"
            return
        }
        errorMessage = null
        isPhoneBusy = true
        verifySmsCode(
            verificationId = id,
            code = otpInput,
            scope = scope,
            onSuccess = {
                isPhoneBusy = false
                onAuthSuccess()
            },
            onError = { msg ->
                isPhoneBusy = false
                errorMessage = msg
            },
        )
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAutoSigningIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isAutoSigningIn = false
            },
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isDarkTheme) "Dark" else "Light",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = setDarkTheme,
                )
            }

            // Brand Hero
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 18.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.testo_logo),
                        contentDescription = stringResource(id = R.string.cd_testo_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(230.dp)
                            .height(120.dp)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }

                Text(
                    text = "Master MCQs. Conquer Mock Tests.",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                // Purpo waves hello
                Spacer(modifier = Modifier.height(10.dp))
                PurpoMascot(
                    state = PurpoState.WELCOME,
                    size = 116.dp,
                    contentDescription = "পার্পো",
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Key features, icon + one or two words each
            FeatureGrid()

            Spacer(modifier = Modifier.height(24.dp))

            // Sign-In Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline,
                ),
                
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                    errorMessage = "Google সাইন-ইন সম্পন্ন হয়নি। আবার চেষ্টা করুন।"
                                }
                            )
                        },
                        enabled = !isLoading && !isAutoSigningIn && !isPhoneBusy,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            disabledContentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading || isAutoSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(id = R.string.signing_in),
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "G",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(id = R.string.sign_in_with_google),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!showPhoneLogin) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                showPhoneLogin = true
                            },
                            enabled = !isLoading && !isAutoSigningIn,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("phone_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ফোন নম্বর দিয়ে লগইন",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (verificationId == null) {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { input ->
                                        phoneInput = input.filter { c -> c.isDigit() || c == '+' }.take(16)
                                    },
                                    label = { Text("মোবাইল নম্বর") },
                                    placeholder = { Text("01XXXXXXXXX") },
                                    singleLine = true,
                                    enabled = !isPhoneBusy,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_number_field"),
                                )
                                Button(
                                    onClick = { sendCode(false) },
                                    enabled = !isPhoneBusy && phoneInput.isNotBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("send_otp_button"),
                                ) {
                                    if (isPhoneBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text("ভেরিফিকেশন কোড পাঠান")
                                }
                            } else {
                                Text(
                                    text = "আপনার নম্বরে ৬ ডিজিটের একটি কোড পাঠানো হয়েছে। কোডটি নিচে লিখুন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { input ->
                                        otpInput = input.filter { c -> c.isDigit() }.take(6)
                                    },
                                    label = { Text("ভেরিফিকেশন কোড") },
                                    singleLine = true,
                                    enabled = !isPhoneBusy,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_field"),
                                )
                                Button(
                                    onClick = { confirmCode() },
                                    enabled = !isPhoneBusy && otpInput.length == 6,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("verify_otp_button"),
                                ) {
                                    if (isPhoneBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Text("যাচাই করে লগইন করুন")
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    TextButton(
                                        onClick = { sendCode(true) },
                                        enabled = !isPhoneBusy,
                                    ) { Text("আবার কোড পাঠান") }
                                    TextButton(
                                        onClick = {
                                            verificationId = null
                                            otpInput = ""
                                            errorMessage = null
                                        },
                                        enabled = !isPhoneBusy,
                                    ) { Text("নম্বর বদলান") }
                                }
                            }
                            TextButton(
                                onClick = {
                                    showPhoneLogin = false
                                    verificationId = null
                                    otpInput = ""
                                    errorMessage = null
                                },
                                enabled = !isPhoneBusy,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) { Text("বাতিল করুন") }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onContinueAsGuest,
                        enabled = !isLoading && !isPhoneBusy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("continue_as_guest_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.continue_as_guest),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private data class AuthFeature(val icon: ImageVector, val label: String, val tint: Color)

/** The app's main features as a compact 3 x 2 grid of icon tiles (no long text on the login page). */
@Composable
private fun FeatureGrid() {
    val primary = MaterialTheme.colorScheme.primary
    val features = listOf(
        AuthFeature(Icons.Rounded.Quiz, "প্র্যাকটিস", primary),
        AuthFeature(Icons.Rounded.Timer, "মক টেস্ট", SemanticAmber),
        AuthFeature(Icons.Rounded.Bolt, "ব্যাটল", SemanticCrimson),
        AuthFeature(Icons.Rounded.EmojiEvents, "লিডারবোর্ড", SemanticEmerald),
        AuthFeature(Icons.Rounded.LocalFireDepartment, "স্ট্রিক", SemanticAmber),
        AuthFeature(Icons.Rounded.People, "বন্ধু", primary),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_feature_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        features.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { feature ->
                    FeatureTile(feature, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FeatureTile(feature: AuthFeature, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(feature.tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = feature.icon,
                    contentDescription = null,
                    tint = feature.tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = feature.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
