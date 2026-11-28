
package com.nexo.community

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private data class PreparedPhoto(
    val bytes: ByteArray,
    val bitmap: Bitmap
)

private fun preparePhoto(
    context: Context,
    uri: Uri
): PreparedPhoto {

    // Read the selected Gallery image completely into memory.
    val imageBytes = context.contentResolver
        .openInputStream(uri)
        ?.use { it.readBytes() }
        ?: throw IllegalStateException(
            "Unable to read the selected image from Gallery."
        )

    require(imageBytes.isNotEmpty()) {
        "Gallery returned an empty image. Please select another photo."
    }

    // Read image dimensions without creating a full bitmap.
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }

    BitmapFactory.decodeByteArray(
        imageBytes,
        0,
        imageBytes.size,
        bounds
    )

    require(bounds.outWidth > 0 && bounds.outHeight > 0) {
        "Android could not recognize this image. Please try another JPG or PNG."
    }

    // Reduce memory usage for large photos.
    var sampleSize = 1

    while (
        bounds.outWidth / sampleSize > 2000 ||
        bounds.outHeight / sampleSize > 2000
    ) {
        sampleSize *= 2
    }

    var bitmap = BitmapFactory.decodeByteArray(
        imageBytes,
        0,
        imageBytes.size,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    ) ?: throw IllegalStateException(
        "Image data was received, but Android could not decode it. Please try another photo."
    )

    // Resize to a maximum dimension of 1600 pixels.
    val maxDimension = 1600

    if (bitmap.width > maxDimension || bitmap.height > maxDimension) {

        val scale = minOf(
            maxDimension.toFloat() / bitmap.width,
            maxDimension.toFloat() / bitmap.height
        )

        val resized = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )

        if (resized !== bitmap) {
            bitmap.recycle()
        }

        bitmap = resized
    }

    // Compress JPEG to remain below the 1.8 MB upload limit.
    var quality = 90
    var bytes: ByteArray

    while (true) {

        val output = ByteArrayOutputStream()

        bitmap.compress(
            Bitmap.CompressFormat.JPEG,
            quality,
            output
        )

        bytes = output.toByteArray()

        if (bytes.size <= 1_800_000) {
            break
        }

        if (quality > 50) {
            quality -= 10
        } else {

            val smaller = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * 0.8f).toInt().coerceAtLeast(1),
                (bitmap.height * 0.8f).toInt().coerceAtLeast(1),
                true
            )

            if (smaller !== bitmap) {
                bitmap.recycle()
            }

            bitmap = smaller
            quality = 80
        }
    }

    return PreparedPhoto(
        bytes = bytes,
        bitmap = bitmap
    )
}

@Composable
fun EditProfileScreen(
    onBack: () -> Unit = {},
    onSaved: () -> Unit = {}
) {

    val context = androidx.compose.ui.platform.LocalContext.current

    var profile by remember { mutableStateOf<NexoProfile?>(null) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var hometown by remember { mutableStateOf("") }

    var profilePhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var coverPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }

    var profilePreview by remember { mutableStateOf<Bitmap?>(null) }
    var coverPreview by remember { mutableStateOf<Bitmap?>(null) }

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingProfile by remember { mutableStateOf(false) }
    var isUploadingCover by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    suspend fun selectPhoto(
        uri: Uri,
        isProfile: Boolean
    ) {

        try {

            errorMessage = null
            successMessage = null

            val prepared = withContext(Dispatchers.IO) {
                preparePhoto(context, uri)
            }

            if (isProfile) {

                profilePreview?.recycle()

                profilePhotoBytes = prepared.bytes
                profilePreview = prepared.bitmap

                successMessage =
                    "Profile photo selected. Tap Upload Profile Photo."

            } else {

                coverPreview?.recycle()

                coverPhotoBytes = prepared.bytes
                coverPreview = prepared.bitmap

                successMessage =
                    "Cover photo selected. Tap Upload Cover Photo."
            }

        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Unable to prepare the selected image."
        }
    }

    // Profile photo picker.
    val profilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri != null) {
            scope.launch {
                selectPhoto(uri, true)
            }
        }
    }

    // Cover photo picker.
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri != null) {
            scope.launch {
                selectPhoto(uri, false)
            }
        }
    }

    // Load existing profile information.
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

            errorMessage = e.message
                ?: "Unable to load profile."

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

            // PROFILE PICTURE

            Text(
                text = "Profile Picture",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                if (profilePreview != null) {

                    Image(
                        bitmap = profilePreview!!.asImageBitmap(),
                        contentDescription = "Selected profile picture",
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                    )

                } else {

                    Surface(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {

                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No new photo")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    profilePicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploadingProfile && !isUploadingCover
            ) {
                Text("Choose Profile Picture")
            }

            Button(
                onClick = {

                    val bytes = profilePhotoBytes ?: return@Button

                    scope.launch {

                        isUploadingProfile = true
                        errorMessage = null
                        successMessage = null

                        try {

                            ProfileRepository.uploadProfilePhoto(bytes)

                            profilePhotoBytes = null

                            successMessage =
                                "Profile picture uploaded successfully."

                        } catch (e: Exception) {

                            errorMessage = e.message
                                ?: "Unable to upload profile picture."

                        } finally {

                            isUploadingProfile = false
                        }
                    }
                },
                enabled = profilePhotoBytes != null &&
                    !isUploadingProfile &&
                    !isUploadingCover,
                modifier = Modifier.fillMaxWidth()
            ) {

                if (isUploadingProfile) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )

                } else {

                    Text("Upload Profile Photo")
                }
            }

            HorizontalDivider()

            // COVER PHOTO

            Text(
                text = "Cover Photo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (coverPreview != null) {

                Image(
                    bitmap = coverPreview!!.asImageBitmap(),
                    contentDescription = "Selected cover photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                )

            } else {

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {

                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No new cover photo")
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    coverPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploadingProfile && !isUploadingCover
            ) {
                Text("Choose Cover Photo")
            }

            Button(
                onClick = {

                    val bytes = coverPhotoBytes ?: return@Button

                    scope.launch {

                        isUploadingCover = true
                        errorMessage = null
                        successMessage = null

                        try {

                            ProfileRepository.uploadCoverPhoto(bytes)

                            coverPhotoBytes = null

                            successMessage =
                                "Cover photo uploaded successfully."

                        } catch (e: Exception) {

                            errorMessage = e.message
                                ?: "Unable to upload cover photo."

                        } finally {

                            isUploadingCover = false
                        }
                    }
                },
                enabled = coverPhotoBytes != null &&
                    !isUploadingProfile &&
                    !isUploadingCover,
                modifier = Modifier.fillMaxWidth()
            ) {

                if (isUploadingCover) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )

                } else {

                    Text("Upload Cover Photo")
                }
            }

            HorizontalDivider()

            // PERSONAL INFORMATION

            Text(
                text = "Personal Information",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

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
                    Text(
                        "4–20 characters: lowercase letters, numbers, dots and underscores."
                    )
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

            // STATUS MESSAGES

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

            // SAVE PROFILE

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

                            errorMessage =
                                "First name and last name are required."
                        }

                        !cleanFirstName.matches(
                            Regex("^[A-Za-z][A-Za-z '-]*$")
                        ) -> {

                            errorMessage =
                                "Please enter a valid first name."
                        }

                        !cleanLastName.matches(
                            Regex("^[A-Za-z][A-Za-z '-]*$")
                        ) -> {

                            errorMessage =
                                "Please enter a valid last name."
                        }

                        !cleanUsername.matches(
                            Regex("^[a-z0-9._]{4,20}$")
                        ) -> {

                            errorMessage =
                                "Username must be 4–20 characters and use only lowercase letters, numbers, dots or underscores."
                        }

                        bio.length > 500 -> {

                            errorMessage =
                                "Bio cannot exceed 500 characters."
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

                                    successMessage =
                                        "Profile updated successfully."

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
                enabled = !isSaving &&
                    !isUploadingProfile &&
                    !isUploadingCover,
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
                enabled = !isSaving &&
                    !isUploadingProfile &&
                    !isUploadingCover,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }
}
