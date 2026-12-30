package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun NexoPrivacyCheckupDialog(
    onDismiss: () -> Unit,
    onOpenPrivacySettings: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }

    val stepTitle = when (step) {
        0 -> "Audience and visibility"
        1 -> "Discovery and interactions"
        2 -> "Account security"
        else -> "Your information"
    }
    val stepDescription = when (step) {
        0 -> "Review who can see your profile, friend list, posts and Stories. Check your profile lock and the default audience selected for new content."
        1 -> "Review whether people can find you by name or username, who can follow you, and who can send you friend requests or messages."
        2 -> "Review multi-factor authentication, signed-in devices and Android app permissions. You can find these controls in the Security group on the Settings screen."
        else -> "Review the profile information you have shared and read the Privacy Policy. Data export and account deactivation or deletion workflows are not available yet; this checkup does not download or delete information."
    }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Checkup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                Text(
                    "Step ${step + 1} of 4",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(stepTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stepDescription, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (step == 0 || step == 1) {
                    NexoOutlinedActionButton(
                        text = "Open privacy settings",
                        onClick = {
                            onDismiss()
                            onOpenPrivacySettings()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                onClick = {
                    if (step < 3) step += 1 else onDismiss()
                }
            ) {
                Text(if (step < 3) "Next" else "Finish")
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
