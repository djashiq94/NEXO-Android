
package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

private suspend fun loadNexoPrivatePhoto(
    path: String?
): Bitmap? {

    if (path.isNullOrBlank()) return null

    return try {

        val signedUrl =
            ProfileRepository.getPhotoSignedUrl(path)

        withContext(Dispatchers.IO) {

            URL(signedUrl).openConnection().apply {
                connectTimeout = 15000
                readTimeout = 15000
            }.getInputStream().use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }

    } catch (e: Exception) {
        null
    }
}

@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit = {}
) {

    var profile by remember {
        mutableStateOf<NexoProfile?>(null)
    }

    var profilePhoto by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var coverPhoto by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    val scope = rememberCoroutineScope()

    suspend fun loadProfile() {

        isLoading = true
        errorMessage = null
        profilePhoto = null
        coverPhoto = null

        try {

            val loaded =
                ProfileRepository.loadCurrentProfile()

            profile = loaded

            profilePhoto = loadNexoPrivatePhoto(
                loaded.profilePhotoUrl
            )

            coverPhoto = loadNexoPrivatePhoto(
                loaded.coverPhotoUrl
            )

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Unable to load your profile."

        } finally {

            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadProfile()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {

        // PAGE TITLE

        Text(
            text = "My Profile",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp
            )
        )

        when {

            // LOADING

            isLoading -> {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            // ERROR

            errorMessage != null -> {

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor =
                            MaterialTheme.colorScheme.errorContainer
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        Text(
                            text = errorMessage
                                ?: "Something went wrong.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )

                        Button(
                            onClick = {
                                scope.launch {
                                    loadProfile()
                                }
                            }
                        ) {
                            Text("Try Again")
                        }
                    }
                }
            }

            // PROFILE CONTENT

            profile != null -> {

                val member = profile!!

                // FULL-WIDTH COVER PHOTO

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    if (coverPhoto != null) {

                        Image(
                            bitmap = coverPhoto!!.asImageBitmap(),
                            contentDescription = "Cover photo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                    } else {

                        Text(
                            text = "Cover Photo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // PROFILE PHOTO AND MEMBER NAME

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.secondaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        if (profilePhoto != null) {

                            Image(
                                bitmap = profilePhoto!!.asImageBitmap(),
                                contentDescription = "Profile photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                        } else {

                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = "Profile photo placeholder",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier.height(12.dp)
                    )

                    Text(
                        text = "${member.firstName} ${member.lastName}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "@${member.username}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // EDIT PROFILE BUTTON

                Button(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 16.dp
                        )
                ) {

                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null
                    )

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )

                    Text("Edit Profile")
                }

                // MEMBER INFORMATION

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {

                        Text(
                            text = "About Me",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        ProfileInfoRow(
                            label = "NEXO Member ID",
                            value = member.memberId.toString()
                        )

                        ProfileInfoRow(
                            label = "Bio",
                            value = member.bio?.takeIf {
                                it.isNotBlank()
                            } ?: "No bio added yet"
                        )

                        ProfileInfoRow(
                            label = "City",
                            value = member.city?.takeIf {
                                it.isNotBlank()
                            } ?: "Not added"
                        )

                        ProfileInfoRow(
                            label = "Hometown",
                            value = member.hometown?.takeIf {
                                it.isNotBlank()
                            } ?: "Not added"
                        )

                        ProfileInfoRow(
                            label = "Member Status",
                            value = member.accountStatus.replaceFirstChar {
                                it.uppercase()
                            }
                        )
                    }
                }

                // ACTIVITY SECTION

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 16.dp
                        ),
                    shape = RoundedCornerShape(16.dp)
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        Text(
                            text = "My Activity",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Your posts, photos and activity will appear here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(
    label: String,
    value: String
) {

    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
