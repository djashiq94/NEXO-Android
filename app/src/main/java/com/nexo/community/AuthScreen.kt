package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(onAuthenticated: () -> Unit) {

    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isSuccessMessage by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(
            modifier = Modifier
                .size(76.dp)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF356AE6), Color(0xFF7652D6))
                    ),
                    RoundedCornerShape(22.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "∞",
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "NEXO",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Text(
            "Your World. Your People.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(32.dp))

        Text(
            if (isSignUp) "Create your account" else "Welcome back",
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                message = ""
            },
            label = { Text("Email address") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                message = ""
            },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (isSignUp) {
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    message = ""
                },
                label = { Text("Confirm password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                message = ""
                isSuccessMessage = false

                if (email.isBlank() || password.isBlank()) {
                    message = "Please enter your email and password."
                    return@Button
                }

                if (isSignUp && password.length < 8) {
                    message = "Use a password with at least 8 characters."
                    return@Button
                }

                if (isSignUp && password != confirmPassword) {
                    message = "Passwords do not match."
                    return@Button
                }

                scope.launch {
                    loading = true

                    try {
                        if (isSignUp) {

                            NexoSupabase.client.auth.signUpWith(
                                Email,
                                redirectUrl = "com.nexo.community://login-callback"
                            ) {
                                this.email = email.trim()
                                this.password = password
                            }

                            isSuccessMessage = true
                            message =
                                "Registration submitted. A verification email should arrive at ${email.trim()}. Open its verification link before signing in. Also check your Spam or Junk folder."

                        } else {

                            NexoSupabase.client.auth.signInWith(Email) {
                                this.email = email.trim()
                                this.password = password
                            }

                            onAuthenticated()
                        }

                    } catch (e: Exception) {

                        val errorText = e.message.orEmpty()

                        message = when {
                            errorText.contains(
                                "email not confirmed",
                                ignoreCase = true
                            ) ||
                            errorText.contains(
                                "email_not_confirmed",
                                ignoreCase = true
                            ) ||
                            errorText.contains(
                                "not confirmed",
                                ignoreCase = true
                            ) -> {
                                "Your email is not verified yet. Please open the verification link sent to your email before signing in."
                            }

                            errorText.contains(
                                "invalid login credentials",
                                ignoreCase = true
                            ) -> {
                                "Incorrect email or password. Please check your details."
                            }

                            else -> {
                                errorText.ifBlank {
                                    "Authentication failed. Please try again."
                                }
                            }
                        }

                        isSuccessMessage = false

                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    if (isSignUp) "Create Account" else "Sign In"
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!isSignUp) {

            TextButton(
                onClick = {
                    message = ""
                    isSuccessMessage = false

                    if (email.isBlank()) {
                        message = "Enter your email address first."
                    } else {
                        scope.launch {
                            loading = true

                            try {
                                NexoSupabase.client.auth.resetPasswordForEmail(
                                    email.trim()
                                )

                                message =
                                    "Password recovery email requested. Check your inbox and Spam folder."

                                isSuccessMessage = true

                            } catch (e: Exception) {
                                message = e.message
                                    ?: "Could not request password recovery."

                                isSuccessMessage = false

                            } finally {
                                loading = false
                            }
                        }
                    }
                },
                enabled = !loading
            ) {
                Text("Forgot password?")
            }
        }

        TextButton(
            onClick = {
                isSignUp = !isSignUp
                message = ""
                isSuccessMessage = false
                confirmPassword = ""
            },
            enabled = !loading
        ) {
            Text(
                if (isSignUp)
                    "Already have an account? Sign in"
                else
                    "New to NEXO? Create an account"
            )
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))

            Text(
                text = message,
                color = if (isSuccessMessage)
                    Color(0xFF16834A)
                else
                    MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
