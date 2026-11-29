
package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight

@Composable
fun SettingsScreen(
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean,
    logoutError: String?,
    onDismissLogoutError: () -> Unit,
    onOpenPrivacySettings: () -> Unit = {}
) {
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version 0.2.0",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
