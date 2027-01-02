
package com.nexo.community

import kotlinx.coroutines.CancellationException
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URL
import kotlin.math.max
import kotlin.math.min

private data class PreparedPhoto(
    val bytes: ByteArray,
    val bitmap: Bitmap
)

private enum class PhotoTarget {
    PROFILE,
    COVER
}

private fun decodePhoto(
    context: Context,
    uri: Uri
): Bitmap {

    val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= 28) {

        val source = ImageDecoder.createSource(
            context.contentResolver,
            uri
        )

        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }

    } else {

        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        }
    }

    return bitmap ?: throw IllegalStateException(
        "Android could not decode this image."
    )
}

private fun compressPhoto(bitmap: Bitmap): PreparedPhoto {

    val maxDimension = 1600

    val scale = min(
        1f,
        maxDimension.toFloat() /
            max(bitmap.width, bitmap.height)
    )

    val finalBitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
    } else {
        bitmap
    }

    var quality = 90

    while (true) {

        val output = ByteArrayOutputStream()

        finalBitmap.compress(
            Bitmap.CompressFormat.JPEG,
            quality,
            output
        )

        val bytes = output.toByteArray()

        if (bytes.size <= 1_800_000) {
            return PreparedPhoto(
                bytes = bytes,
                bitmap = finalBitmap
            )
        }

        if (quality > 50) {
            quality -= 10
        } else {

            val smaller = Bitmap.createScaledBitmap(
                finalBitmap,
                (finalBitmap.width * 0.8f).toInt().coerceAtLeast(1),
                (finalBitmap.height * 0.8f).toInt().coerceAtLeast(1),
                true
            )

            if (finalBitmap !== bitmap && finalBitmap !== smaller) {
                finalBitmap.recycle()
            }

            return compressPhoto(smaller)
        }
    }
}

private fun createCameraUri(context: Context): Uri {

    val values = ContentValues().apply {

        put(
            MediaStore.Images.Media.DISPLAY_NAME,
            "NEXO_${System.currentTimeMillis()}.jpg"
        )

        put(
            MediaStore.Images.Media.MIME_TYPE,
            "image/jpeg"
        )

        if (Build.VERSION.SDK_INT >= 29) {
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/NEXO"
            )
        }
    }

    return context.contentResolver.insert(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        values
    ) ?: throw IllegalStateException(
        "Unable to prepare the camera."
    )
}

private suspend fun loadSavedPhoto(
    path: String?,
    context: Context
): Bitmap? = withContext(Dispatchers.IO) {

    if (path.isNullOrBlank()) {
        return@withContext null
    }

    try {

        val signedUrl =
            ProfileRepository.getPhotoSignedUrl(path)

        URL(signedUrl).openStream().use { stream ->
            BitmapFactory.decodeStream(stream)
        }

    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private fun cropBitmap(
    source: Bitmap,
    viewport: IntSize,
    scale: Float,
    offsetX: Float,
    offsetY: Float
): Bitmap {

    require(
        viewport.width > 0 && viewport.height > 0
    )

    val baseScale = max(
        viewport.width.toFloat() / source.width,
        viewport.height.toFloat() / source.height
    )

    val totalScale = baseScale * scale

    val cropWidth = viewport.width / totalScale
    val cropHeight = viewport.height / totalScale

    val centerX =
        (viewport.width / 2f - offsetX) / totalScale

    val centerY =
        (viewport.height / 2f - offsetY) / totalScale

    val left = (centerX - cropWidth / 2f)
        .toInt()
        .coerceIn(0, source.width - 1)

    val top = (centerY - cropHeight / 2f)
        .toInt()
        .coerceIn(0, source.height - 1)

    val right = (centerX + cropWidth / 2f)
        .toInt()
        .coerceIn(left + 1, source.width)

    val bottom = (centerY + cropHeight / 2f)
        .toInt()
        .coerceIn(top + 1, source.height)

    return Bitmap.createBitmap(
        source,
        left,
        top,
        right - left,
        bottom - top
    )
}

@Composable
private fun PhotoCropDialog(
    source: Bitmap,
    isProfile: Boolean,
    onCancel: () -> Unit,
    onConfirm: (Bitmap) -> Unit
) {

    var scale by remember(source) {
        mutableFloatStateOf(1f)
    }

    var offsetX by remember(source) {
        mutableFloatStateOf(0f)
    }

    var offsetY by remember(source) {
        mutableFloatStateOf(0f)
    }

    var viewport by remember(source) {
        mutableStateOf(IntSize.Zero)
    }

    val aspectRatio = if (isProfile) {
        1f
    } else {
        16f / 9f
    }

    Dialog(
        onDismissRequest = onCancel
    ) {

        Surface(
            shape = RoundedCornerShape(NexoRadii.extraLarge),
            color = MaterialTheme.colorScheme.surface
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NexoSpacing.md),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Text(
                    text = if (isProfile) {
                        "Edit Profile Picture"
                    } else {
                        "Edit Cover Photo"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = if (isProfile) {
                        "Adjust your square profile picture. Drag to reposition or pinch to zoom."
                    } else {
                        "Adjust your wide landscape cover photo. Drag to reposition or pinch to zoom."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(
                            if (isProfile) {
                                CircleShape
                            } else {
                                RoundedCornerShape(NexoRadii.medium)
                            }
                        )
                        .onSizeChanged {
                            viewport = it
                        }
                        .pointerInput(source) {

                            detectTransformGestures {
                                    _, pan, zoom, _ ->

                                scale = (scale * zoom)
                                    .coerceIn(1f, 5f)

                                offsetX += pan.x
                                offsetY += pan.y
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {

                    Image(
                        bitmap = source.asImageBitmap(),
                        contentDescription = if (isProfile) {
                            "Square profile picture crop preview"
                        } else {
                            "Landscape cover photo crop preview"
                        },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )
                }

                Text(
                    text = if (isProfile) {
                        "Square profile picture preview"
                    } else {
                        "16:9 landscape cover preview"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text("Zoom")

                    Slider(
                        value = scale,
                        onValueChange = {
                            scale = it
                        },
                        valueRange = 1f..5f,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        "${scale.toInt()}x"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {

                    NexoOutlinedActionButton(
                        text = "Cancel",
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    )

                    NexoPrimaryButton(
                        text = "Use Photo",
                        onClick = {
                            if (viewport.width > 0 && viewport.height > 0) {
                                val cropped = cropBitmap(
                                    source = source,
                                    viewport = viewport,
                                    scale = scale,
                                    offsetX = offsetX,
                                    offsetY = offsetY
                                )
                                onConfirm(cropped)
                            }
                        },
                        enabled = viewport.width > 0 && viewport.height > 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun EditProfileScreen(
    onBack: () -> Unit = {},
    onSaved: () -> Unit = {},
    initialPhotoTarget: String? = null,
    onInitialPhotoTargetConsumed: () -> Unit = {}
) {

    val context =
        androidx.compose.ui.platform.LocalContext.current

    val scope = rememberCoroutineScope()

    var profile by remember {
        mutableStateOf<NexoProfile?>(null)
    }

    var firstName by remember {
        mutableStateOf("")
    }

    var lastName by remember {
        mutableStateOf("")
    }

    var username by remember {
        mutableStateOf("")
    }

    var bio by remember {
        mutableStateOf("")
    }

    var city by remember {
        mutableStateOf("")
    }

    var hometown by remember {
        mutableStateOf("")
    }

    var education by remember {
        mutableStateOf("")
    }

    var workplace by remember {
        mutableStateOf("")
    }

    var savedProfilePhoto by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var savedCoverPhoto by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var profilePhotoBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var coverPhotoBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var profilePreview by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var coverPreview by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var cropSource by remember {
        mutableStateOf<Bitmap?>(null)
    }

    var cropTarget by remember {
        mutableStateOf<PhotoTarget?>(null)
    }

    var sourceDialogTarget by remember {
        mutableStateOf<PhotoTarget?>(null)
    }

    LaunchedEffect(initialPhotoTarget) {
        when (initialPhotoTarget?.lowercase()) {
            "profile" -> {
                sourceDialogTarget = PhotoTarget.PROFILE
                onInitialPhotoTargetConsumed()
            }
            "cover" -> {
                sourceDialogTarget = PhotoTarget.COVER
                onInitialPhotoTargetConsumed()
            }
        }
    }

    // Keep the selected Gallery target until the picker returns.
    var galleryTarget by remember {
        mutableStateOf<PhotoTarget?>(null)
    }

    var cameraUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var cameraTarget by remember {
        mutableStateOf<PhotoTarget?>(null)
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var profileLoadAttempt by remember {
        mutableIntStateOf(0)
    }

    var profileLoadError by remember {
        mutableStateOf<String?>(null)
    }

    var isSaving by remember {
        mutableStateOf(false)
    }

    var isSavingPrivateDetails by remember {
        mutableStateOf(false)
    }

    var isUploadingProfile by remember {
        mutableStateOf(false)
    }

    var isUploadingCover by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var successMessage by remember {
        mutableStateOf<String?>(null)
    }

    suspend fun selectPhoto(
        uri: Uri,
        target: PhotoTarget
    ) {

        try {

            errorMessage = null
            successMessage = null

            val bitmap = withContext(Dispatchers.IO) {
                decodePhoto(context, uri)
            }

            cropSource = bitmap
            cropTarget = target

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Unable to open the selected photo."
        }
    }

    // GALLERY PICKER

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        val target = galleryTarget

        // Clear the target only after retrieving it.
        galleryTarget = null

        if (uri != null && target != null) {

            scope.launch {
                selectPhoto(uri, target)
            }

        } else if (uri != null) {

            errorMessage =
                "Please select Profile Picture or Cover Photo again."

        }
    }

    // CAMERA PICKER

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->

        val uri = cameraUri
        val target = cameraTarget

        if (success && uri != null && target != null) {

            scope.launch {
                selectPhoto(uri, target)
            }

        } else if (uri != null) {

            context.contentResolver.delete(
                uri,
                null,
                null
            )
        }

        cameraUri = null
        cameraTarget = null
    }

    fun launchCamera(target: PhotoTarget) {

        try {

            val uri = createCameraUri(context)

            cameraUri = uri
            cameraTarget = target

            cameraLauncher.launch(uri)

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {

            errorMessage = e.message
                ?: "Unable to open the camera."
        }
    }

    // LOAD EXISTING PROFILE AND PHOTOS

    LaunchedEffect(profileLoadAttempt) {

        isLoading = true
        profileLoadError = null

        try {

            val loaded =
                ProfileRepository.loadCurrentProfile()

            profile = loaded

            firstName = loaded.firstName
            lastName = loaded.lastName
            username = loaded.username
            bio = loaded.bio.orEmpty()
            city = loaded.city.orEmpty()
            hometown = loaded.hometown.orEmpty()

            try {
                val privateInfo = ProfileRepository.loadPrivateInfo()
                education = privateInfo.education.orEmpty()
                workplace = privateInfo.workplace.orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (privateInfoError: Exception) {
                errorMessage = privateInfoError.message
                    ?: "Private work and education details could not be loaded."
            }

            savedProfilePhoto = loadSavedPhoto(
                loaded.profilePhotoUrl,
                context
            )

            savedCoverPhoto = loadSavedPhoto(
                loaded.coverPhotoUrl,
                context
            )

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {

            profileLoadError = e.message
                ?: "Unable to load profile."

        } finally {

            isLoading = false
        }
    }

    // CAMERA / GALLERY SOURCE DIALOG

    sourceDialogTarget?.let { target ->

        NexoAlertDialog(
            onDismissRequest = {
                sourceDialogTarget = null
            },
            title = {
                Text(
                    if (target == PhotoTarget.PROFILE) {
                        "Profile Picture"
                    } else {
                        "Cover Photo"
                    }
                )
            },
            text = {
                Text(
                    "Choose how you want to add your photo."
                )
            },
            confirmButton = {

                NexoTextButton(
                    onClick = {
                        sourceDialogTarget = null
                        launchCamera(target)
                    }
                ) {
                    Text("Camera")
                }
            },
            dismissButton = {

                NexoTextButton(
                    onClick = {

                        // Save the target before closing the dialog.
                        galleryTarget = target
                        sourceDialogTarget = null

                        galleryPicker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }
                ) {
                    Text("Gallery")
                }
            }
        )
    }

    // PHOTO CROP EDITOR

    if (
        cropSource != null &&
        cropTarget != null
    ) {

        PhotoCropDialog(
            source = cropSource!!,
            isProfile = cropTarget == PhotoTarget.PROFILE,
            onCancel = {

                cropSource = null
                cropTarget = null
            },
            onConfirm = { cropped ->

                val selectedTarget = cropTarget

                scope.launch {

                    try {

                        val prepared = withContext(Dispatchers.IO) {
                            compressPhoto(cropped)
                        }

                        when (selectedTarget) {

                            PhotoTarget.PROFILE -> {

                                profilePreview = prepared.bitmap
                                profilePhotoBytes = prepared.bytes

                                successMessage =
                                    "Profile picture ready. Tap Upload Profile Photo."
                            }

                            PhotoTarget.COVER -> {

                                coverPreview = prepared.bitmap
                                coverPhotoBytes = prepared.bytes

                                successMessage =
                                    "Cover photo ready. Tap Upload Cover Photo."
                            }

                            null -> {
                                errorMessage =
                                    "Unable to identify the photo type."
                            }
                        }

                        errorMessage = null

                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {

                        errorMessage = e.message
                            ?: "Unable to prepare the cropped photo."

                    } finally {

                        cropSource = null
                        cropTarget = null
                    }
                }
            }
        )
    }

    // MAIN SCREEN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(NexoSpacing.md),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        NexoHeadingText(
            "Edit Profile",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        if (isLoading) {

            NexoLoadingState(message = "Loading your profile…")

        } else if (profile == null) {

            NexoErrorState(
                message = profileLoadError ?: "Profile could not be loaded.",
                onRetry = {
                    if (!isLoading) profileLoadAttempt += 1
                }
            )

            NexoTextButton(onClick = onBack) {
                Text("Back")
            }

        } else {

            // PROFILE PICTURE

            NexoHeadingText(
                "Profile Picture",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                val displayedProfilePhoto =
                    profilePreview ?: savedProfilePhoto

                if (displayedProfilePhoto != null) {

                    Image(
                        bitmap = displayedProfilePhoto.asImageBitmap(),
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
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
                            Text("No photo")
                        }
                    }
                }
            }

            NexoOutlinedActionButton(
                text = "Change Profile Picture",
                onClick = { sourceDialogTarget = PhotoTarget.PROFILE },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploadingProfile && !isUploadingCover
            )

            NexoPrimaryButton(
                text = "Upload Profile Photo",
                onClick = {
                    val bytes = profilePhotoBytes ?: return@NexoPrimaryButton

                    scope.launch {
                        isUploadingProfile = true
                        errorMessage = null
                        successMessage = null

                        try {
                            ProfileRepository.uploadProfilePhoto(bytes)
                            profile = ProfileRepository.loadCurrentProfile()
                            savedProfilePhoto = loadSavedPhoto(
                                profile?.profilePhotoUrl,
                                context
                            )
                            profilePhotoBytes = null
                            profilePreview = null
                            successMessage = "Profile picture uploaded successfully."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Unable to upload profile picture."
                        } finally {
                            isUploadingProfile = false
                        }
                    }
                },
                enabled = profilePhotoBytes != null && !isUploadingProfile && !isUploadingCover,
                loading = isUploadingProfile,
                modifier = Modifier.fillMaxWidth()
            )

            NexoDivider()

            // COVER PHOTO

            NexoHeadingText(
                "Cover Photo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            val displayedCoverPhoto =
                coverPreview ?: savedCoverPhoto

            if (displayedCoverPhoto != null) {

                Image(
                    bitmap = displayedCoverPhoto.asImageBitmap(),
                    contentDescription = "Cover photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(NexoRadii.medium))
                )

            } else {

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(NexoRadii.medium)
                ) {

                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No cover photo")
                    }
                }
            }

            NexoOutlinedActionButton(
                text = "Change Cover Photo",
                onClick = { sourceDialogTarget = PhotoTarget.COVER },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploadingProfile && !isUploadingCover
            )

            NexoPrimaryButton(
                text = "Upload Cover Photo",
                onClick = {
                    val bytes = coverPhotoBytes ?: return@NexoPrimaryButton

                    scope.launch {
                        isUploadingCover = true
                        errorMessage = null
                        successMessage = null

                        try {
                            ProfileRepository.uploadCoverPhoto(bytes)
                            profile = ProfileRepository.loadCurrentProfile()
                            savedCoverPhoto = loadSavedPhoto(
                                profile?.coverPhotoUrl,
                                context
                            )
                            coverPhotoBytes = null
                            coverPreview = null
                            successMessage = "Cover photo uploaded successfully."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Unable to upload cover photo."
                        } finally {
                            isUploadingCover = false
                        }
                    }
                },
                enabled = coverPhotoBytes != null && !isUploadingProfile && !isUploadingCover,
                loading = isUploadingCover,
                modifier = Modifier.fillMaxWidth()
            )

            NexoDivider()

            // PERSONAL INFORMATION

            NexoHeadingText(
                "Personal Information",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            NexoOutlinedTextField(
                value = firstName,
                onValueChange = {
                    firstName = it
                },
                label = {
                    Text("First Name")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedTextField(
                value = lastName,
                onValueChange = {
                    lastName = it
                },
                label = {
                    Text("Last Name")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedTextField(
                value = username,
                onValueChange = {
                    username = it.lowercase()
                },
                label = {
                    Text("Username")
                },
                supportingText = {
                    Text(
                        "4–20 characters: lowercase letters, numbers, dots and underscores."
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedTextField(
                value = bio,
                onValueChange = {
                    bio = it
                },
                label = {
                    Text("Bio")
                },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedTextField(
                value = city,
                onValueChange = {
                    city = it
                },
                label = {
                    Text("Current City")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedTextField(
                value = hometown,
                onValueChange = {
                    hometown = it
                },
                label = {
                    Text("Hometown")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            NexoDivider()

            NexoHeadingText(
                "Work & Education",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "These details are private by default. Choose their audience in Privacy Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NexoOutlinedTextField(
                value = workplace,
                onValueChange = { workplace = it },
                label = { Text("Workplace") },
                singleLine = true,
                supportingText = { Text("Up to 160 characters") },
                modifier = Modifier.fillMaxWidth()
            )
            NexoOutlinedTextField(
                value = education,
                onValueChange = { education = it },
                label = { Text("Education") },
                singleLine = true,
                supportingText = { Text("Up to 160 characters") },
                modifier = Modifier.fillMaxWidth()
            )
            NexoPrimaryButton(
                text = "Save Work & Education",
                onClick = {
                    val cleanWorkplace = workplace.trim()
                    val cleanEducation = education.trim()
                    when {
                        cleanWorkplace.length > 160 || cleanEducation.length > 160 -> {
                            errorMessage = "Workplace and education must each be 160 characters or fewer."
                        }
                        else -> scope.launch {
                            isSavingPrivateDetails = true
                            errorMessage = null
                            successMessage = null
                            try {
                                val saved = ProfileRepository.savePrivateProfileDetails(
                                    education = cleanEducation.ifBlank { null },
                                    workplace = cleanWorkplace.ifBlank { null }
                                )
                                education = saved.education.orEmpty()
                                workplace = saved.workplace.orEmpty()
                                successMessage = "Work and education details saved."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (exception: Exception) {
                                errorMessage = exception.message
                                    ?: "Unable to save work and education details."
                            } finally {
                                isSavingPrivateDetails = false
                            }
                        }
                    }
                },
                enabled = !isSavingPrivateDetails && !isSaving,
                loading = isSavingPrivateDetails,
                modifier = Modifier.fillMaxWidth()
            )

            // STATUS MESSAGES

            errorMessage?.let {
                NexoInlineError(it, modifier = Modifier.fillMaxWidth())
            }

            successMessage?.let {

                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // SAVE PROFILE DETAILS

            NexoPrimaryButton(
                text = "Save Changes",
                onClick = {

                    errorMessage = null
                    successMessage = null

                    val cleanFirstName =
                        firstName.trim()

                    val cleanLastName =
                        lastName.trim()

                    val cleanUsername =
                        username.trim().lowercase()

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

                                } catch (cancelled: CancellationException) {
                                    throw cancelled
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
                loading = isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            NexoOutlinedActionButton(
                text = "Cancel",
                onClick = onBack,
                enabled = !isSaving && !isUploadingProfile && !isUploadingCover,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
