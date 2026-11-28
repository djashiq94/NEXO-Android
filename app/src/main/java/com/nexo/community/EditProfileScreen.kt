
package com.nexo.community

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun EditProfileScreen(
    onBack: () -> Unit = {},
    onSaved: () -> Unit = {}
) {
    var profile by remember { mutableStateOf<NexoProfile?>(null) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var hometown by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val loaded = ProfileRepository.loadCurrentProfile()
            profile = loaded

            firstName = loaded.firstName
            lastName = loaded.lastName
            username = loaded.username
            bio = loaded.bio.orEmpty()
            city = loaded.city.orEmpty()
            hometown = loaded.hometown.orEmpty()
        } catch (e: Exception) {
            errorMessage = e.message ?: "Unable to load profile."
        } finally {
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Edit Profile",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        if (isLoading) {
            CircularProgressIndicator()
        } else if (profile == null) {
            Text(
                text = errorMessage ?: "Profile could not be loaded.",
                color = MaterialTheme.colorScheme.error
            )

            Button(onClick = onBack) {
                Text("Back")
            }
        } else {
            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = { Text("First Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = { Text("Last Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it.lowercase()
                },
                label = { Text("Username") },
                supportingText = {
                    Text("4–20 characters: lowercase letters, numbers, dots and underscores.")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("Current City") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = hometown,
                onValueChange = { hometown = it },
                label = { Text("Hometown") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            errorMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }

            successMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    errorMessage = null
                    successMessage = null

                    val cleanFirstName = firstName.trim()
                    val cleanLastName = lastName.trim()
                    val cleanUsername = username.trim().lowercase()

                    when {
                        cleanFirstName.isBlank() ||
                            cleanLastName.isBlank() -> {
                            errorMessage = "First name and last name are required."
                        }

                        !cleanFirstName.matches(
                            Regex("^[A-Za-z][A-Za-z '-]*$")
                        ) -> {
                            errorMessage = "Please enter a valid first name."
                        }

                        !cleanLastName.matches(
                            Regex("^[A-Za-z][A-Za-z '-]*$")
                        ) -> {
                            errorMessage = "Please enter a valid last name."
                        }

                        !cleanUsername.matches(
                            Regex("^[a-z0-9._]{4,20}$")
                        ) -> {
                            errorMessage = "Username must be 4–20 characters and use only lowercase letters, numbers, dots or underscores."
                        }

                        bio.length > 500 -> {
                            errorMessage = "Bio cannot exceed 500 characters."
                        }

                        else -> {
                            isSaving = true

                            scope.launch {
                                try {
                                    ProfileRepository.saveProfile(
                                        NexoProfileUpdate(
                                            firstName = cleanFirstName,
                                            lastName = cleanLastName,
                                            username = cleanUsername,
                                            bio = bio.trim().ifBlank { null },
                                            city = city.trim().ifBlank { null },
                                            hometown = hometown.trim().ifBlank { null }
                                        )
                                    )

                                    successMessage = "Profile updated successfully."
                                    onSaved()
                                } catch (e: Exception) {
                                    errorMessage = e.message
                                        ?: "Unable to save profile. Please try again."
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save Changes")
                }
            }

            OutlinedButton(
                onClick = onBack,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }
}
