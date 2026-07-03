package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.TokViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    viewModel: TokViewModel,
    modifier: Modifier = Modifier
) {
    var isSignUpMode by remember { mutableStateOf(false) }
    var showCustomForm by remember { mutableStateOf(false) }
    
    var username by remember { mutableStateOf("") }
    var emailOrPhone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Background and full-screen container
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1C1B1F)) // Geometric Balance dark base
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        // Glowing orbital planet animation in the background to add high-fidelity visual flair
        BackgroundGeometricOrbit()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp)
                .widthIn(max = 450.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Logo & Branding section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 24.dp)
            ) {
                // Sleek Custom Animated Logo reflecting the TokVerify brand
                BrandedGeometricLogo()

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isSignUpMode) "Sign Up for TokVerify" else "Log In to TokVerify",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFE6E1E5),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Verify your account at 0 followers and get immediate access to the elite creator feed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE6E1E5).copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Body Area with animation
            AnimatedContent(
                targetState = showCustomForm,
                transitionSpec = {
                    slideInHorizontally { width -> if (targetState) width else -width } + fadeIn() togetherWith
                            slideOutHorizontally { width -> if (targetState) -width else width } + fadeOut()
                },
                label = "LoginFormTransition"
            ) { isFormVisible ->
                if (isFormVisible) {
                    // Custom credentials login
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Username field
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it.replace(" ", "_").lowercase()
                                errorMessage = ""
                            },
                            label = { Text("Username") },
                            placeholder = { Text("e.g. epic_creator") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = "Username icon")
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFD0BCFF),
                                unfocusedBorderColor = Color(0xFF49454F),
                                focusedLabelColor = Color(0xFFD0BCFF),
                                unfocusedLabelColor = Color(0xFFE6E1E5).copy(alpha = 0.6f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_field"),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (isSignUpMode) {
                            OutlinedTextField(
                                value = emailOrPhone,
                                onValueChange = {
                                    emailOrPhone = it
                                    errorMessage = ""
                                },
                                label = { Text("Email or Phone") },
                                leadingIcon = {
                                    Icon(Icons.Default.Email, contentDescription = "Email icon")
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFD0BCFF),
                                    unfocusedBorderColor = Color(0xFF49454F),
                                    focusedLabelColor = Color(0xFFD0BCFF),
                                    unfocusedLabelColor = Color(0xFFE6E1E5).copy(alpha = 0.6f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Password field
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = ""
                            },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = "Lock icon")
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFD0BCFF),
                                unfocusedBorderColor = Color(0xFF49454F),
                                focusedLabelColor = Color(0xFFD0BCFF),
                                unfocusedLabelColor = Color(0xFFE6E1E5).copy(alpha = 0.6f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_field"),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                keyboardController?.hide()
                            })
                        )

                        if (errorMessage.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                if (username.isBlank()) {
                                    errorMessage = "Please enter a valid username."
                                    return@Button
                                }
                                if (password.length < 4) {
                                    errorMessage = "Password must be at least 4 characters."
                                    return@Button
                                }

                                isSubmitting = true
                                coroutineScope.launch {
                                    delay(1200) // Realistic interactive logging-in delay
                                    viewModel.login(username)
                                    isSubmitting = false
                                }
                            },
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFD0BCFF),
                                contentColor = Color(0xFF381E72)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_submit_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = Color(0xFF381E72),
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Text(
                                    text = if (isSignUpMode) "Sign Up" else "Log In",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Return back button
                        TextButton(
                            onClick = { showCustomForm = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD0BCFF))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Go back", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Other login methods")
                            }
                        }
                    }
                } else {
                    // Standard Social Buttons list
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SocialLoginButton(
                            icon = Icons.Default.Person,
                            text = "Use Phone / Email / Username",
                            tag = "use_credentials_button",
                            onClick = { showCustomForm = true }
                        )

                        SocialLoginButton(
                            icon = Icons.Default.GppGood,
                            text = "Continue with Google",
                            tag = "google_login_button",
                            onClick = {
                                isSubmitting = true
                                coroutineScope.launch {
                                    delay(1000)
                                    viewModel.login("verified_googler")
                                    isSubmitting = false
                                }
                            }
                        )

                        SocialLoginButton(
                            icon = Icons.Default.Face,
                            text = "Continue with Facebook",
                            tag = "facebook_login_button",
                            onClick = {
                                isSubmitting = true
                                coroutineScope.launch {
                                    delay(1000)
                                    viewModel.login("social_star")
                                    isSubmitting = false
                                }
                            }
                        )

                        SocialLoginButton(
                            icon = Icons.Default.Verified,
                            text = "Continue with Apple",
                            tag = "apple_login_button",
                            onClick = {
                                isSubmitting = true
                                coroutineScope.launch {
                                    delay(1000)
                                    viewModel.login("apple_zero_hero")
                                    isSubmitting = false
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Footer Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSignUpMode) "Already have an account? " else "Don't have an account? ",
                    color = Color(0xFFE6E1E5).copy(alpha = 0.6f),
                    fontSize = 14.sp
                )
                Text(
                    text = if (isSignUpMode) "Log in" else "Sign up",
                    color = Color(0xFFD0BCFF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable {
                            isSignUpMode = !isSignUpMode
                            showCustomForm = false
                            errorMessage = ""
                        }
                        .testTag("auth_mode_switcher")
                )
            }
        }
    }
}

@Composable
fun SocialLoginButton(
    icon: ImageVector,
    text: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .clickable { onClick() }
            .testTag(tag),
        color = Color(0xFF49454F), // Geometric Surface color
        border = BorderStroke(1.dp, Color(0xFFE6E1E5).copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = if (icon == Icons.Default.Verified) Color(0xFF2196F3) else Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = text,
                color = Color(0xFFE6E1E5),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            // Empty placeholder to balance spacing
            Spacer(modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun BrandedGeometricLogo() {
    val infiniteTransition = rememberInfiniteTransition(label = "LogoGlow")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "LogoScale"
    )

    Box(
        modifier = Modifier
            .size(100.dp)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Cyan background pulse
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0xFF2196F3).copy(alpha = 0.15f * scale),
                radius = size.minDimension / 2
            )
            drawCircle(
                color = Color(0xFFD0BCFF),
                radius = size.minDimension / 2.3f,
                style = Stroke(width = 3.dp.toPx())
            )
            
            // Sleek Inner Play triangle
            val trianglePath = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.42f, size.height * 0.35f)
                lineTo(size.width * 0.65f, size.height * 0.5f)
                lineTo(size.width * 0.42f, size.height * 0.65f)
                close()
            }
            drawPath(
                path = trianglePath,
                color = Color.White
            )

            // Overlaid badge representing the Zero Follower verified state
            drawCircle(
                color = Color(0xFF2196F3),
                radius = size.minDimension / 10f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.72f)
            )
        }
    }
}

@Composable
fun BackgroundGeometricOrbit() {
    val infiniteTransition = rememberInfiniteTransition(label = "BackgroundParticles")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OrbitAngle"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        // Draw multiple ambient orbits
        drawCircle(
            color = Color(0xFFD0BCFF).copy(alpha = 0.05f),
            radius = size.minDimension * 0.4f,
            style = Stroke(width = 1.dp.toPx())
        )

        drawCircle(
            color = Color(0xFF2196F3).copy(alpha = 0.03f),
            radius = size.minDimension * 0.6f,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
