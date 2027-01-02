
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.SubcomposeAsyncImage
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()
    val screenBg = if (dark) Color(0xFF18191A) else Color.White
    val subtleSurface = if (dark) Color(0xFF242526) else Color(0xFFF0F2F5)
    val mutedText = if (dark) Color(0xFFB0B3B8) else Color(0xFF65676B)
    val fbBlue = Color(0xFF0866FF)

    var profile by remember { mutableStateOf<NexoProfile?>(null) }
    var privateInfo by remember { mutableStateOf<NexoPrivateInfo?>(null) }
    var privacy by remember { mutableStateOf<NexoProfilePrivacy?>(null) }
    var aboutDetails by remember { mutableStateOf(NexoProfileAboutDetails()) }
    var extendedDetails by remember { mutableStateOf(NexoProfileExtendedDetails()) }
    var highlights by remember { mutableStateOf<List<NexoFeaturedContent>>(emptyList()) }
    var groupNames by remember { mutableStateOf<List<String>>(emptyList()) }

    var savedProfilePhoto by remember { mutableStateOf<Bitmap?>(null) }
    var savedCoverPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var cropSource by remember { mutableStateOf<Bitmap?>(null) }
    var cropTarget by remember { mutableStateOf<PhotoTarget?>(null) }
    var sourceDialogTarget by remember { mutableStateOf<PhotoTarget?>(null) }
    var galleryTarget by remember { mutableStateOf<PhotoTarget?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraTarget by remember { mutableStateOf<PhotoTarget?>(null) }

    var isLoading by remember { mutableStateOf(true) }
    var profileLoadAttempt by remember { mutableIntStateOf(0) }
    var profileLoadError by remember { mutableStateOf<String?>(null) }
    var isUploadingProfile by remember { mutableStateOf(false) }
    var isUploadingCover by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var hasSavedAnyEdit by remember { mutableStateOf(false) }

    var activeSectionModal by remember { mutableStateOf<NexoEditSectionModal?>(null) }
    var editingLinkItem by remember { mutableStateOf<Pair<Boolean, NexoProfileLink?>?>(null) }
    var editingExperienceItem by remember { mutableStateOf<Pair<String, NexoProfileExperienceItem?>?>(null) }
    var showHighlightsDialog by remember { mutableStateOf(false) }
    var showActionButtonDialog by remember { mutableStateOf(false) }

    // Collapsible sections matching Screenshots 1-3 (expanded by default)
    var introExpanded by remember { mutableStateOf(true) }
    var categoryExpanded by remember { mutableStateOf(true) }
    var personalExpanded by remember { mutableStateOf(true) }
    var linksExpanded by remember { mutableStateOf(true) }
    var communitiesExpanded by remember { mutableStateOf(true) }
    var offersExpanded by remember { mutableStateOf(true) }
    var workExpanded by remember { mutableStateOf(true) }
    var educationExpanded by remember { mutableStateOf(true) }
    var hobbiesExpanded by remember { mutableStateOf(true) }
    var interestsExpanded by remember { mutableStateOf(true) }
    var travelExpanded by remember { mutableStateOf(true) }
    var contactExpanded by remember { mutableStateOf(true) }
    var badgesExpanded by remember { mutableStateOf(true) }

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

    suspend fun reloadExtendedSections(userId: String) {
        ProfileRepository.loadExtendedProfileDetails(userId).onSuccess { extendedDetails = it }
        ProfileRepository.loadProfileAboutDetails(userId).onSuccess { aboutDetails = it }
        ProfileFeaturedRepository.loadFeatured(userId).onSuccess { highlights = it }
    }

    suspend fun selectPhoto(uri: Uri, target: PhotoTarget) {
        try {
            errorMessage = null
            statusBanner = null
            val bitmap = withContext(Dispatchers.IO) { decodePhoto(context, uri) }
            cropSource = bitmap
            cropTarget = target
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            errorMessage = e.message ?: "Unable to open the selected photo."
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = galleryTarget
        galleryTarget = null
        if (uri != null && target != null) {
            scope.launch { selectPhoto(uri, target) }
        } else if (uri != null) {
            errorMessage = "Please select Profile Picture or Cover Photo again."
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        val target = cameraTarget
        if (success && uri != null && target != null) {
            scope.launch { selectPhoto(uri, target) }
        } else if (uri != null) {
            context.contentResolver.delete(uri, null, null)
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
            errorMessage = e.message ?: "Unable to open the camera."
        }
    }

    LaunchedEffect(profileLoadAttempt) {
        isLoading = true
        profileLoadError = null
        try {
            val loaded = ProfileRepository.loadCurrentProfile()
            profile = loaded
            privateInfo = runCatching { ProfileRepository.loadPrivateInfo() }.getOrElse { emptyNexoPrivateInfo(loaded.id) }
            privacy = runCatching { ProfileRepository.loadPrivacySettings() }.getOrElse { defaultNexoProfilePrivacy(loaded.id) }
            reloadExtendedSections(loaded.id)
            runCatching {
                GroupRepository.loadMyGroups()
                    .mapNotNull { it.conversation.title?.trim()?.takeIf(String::isNotEmpty) }
                    .take(4)
            }.onSuccess { groupNames = it }
            savedProfilePhoto = loadSavedPhoto(loaded.profilePhotoUrl, context)
            savedCoverPhoto = loadSavedPhoto(loaded.coverPhotoUrl, context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            profileLoadError = e.message ?: "Unable to load profile."
        } finally {
            isLoading = false
        }
    }

    // CAMERA / GALLERY PICKER DIALOG
    sourceDialogTarget?.let { target ->
        NexoAlertDialog(
            onDismissRequest = { sourceDialogTarget = null },
            title = { Text(if (target == PhotoTarget.PROFILE) "Profile Picture" else "Cover Photo") },
            text = { Text("Choose how you want to add your photo.") },
            confirmButton = {
                NexoTextButton(
                    onClick = {
                        sourceDialogTarget = null
                        launchCamera(target)
                    }
                ) { Text("Camera") }
            },
            dismissButton = {
                NexoTextButton(
                    onClick = {
                        galleryTarget = target
                        sourceDialogTarget = null
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) { Text("Gallery") }
            }
        )
    }

    // PHOTO CROP EDITOR (Auto-uploads right upon Use Photo like native Facebook)
    if (cropSource != null && cropTarget != null) {
        PhotoCropDialog(
            source = cropSource!!,
            isProfile = cropTarget == PhotoTarget.PROFILE,
            onCancel = {
                cropSource = null
                cropTarget = null
            },
            onConfirm = { cropped ->
                val selectedTarget = cropTarget
                cropSource = null
                cropTarget = null
                scope.launch {
                    try {
                        val prepared = withContext(Dispatchers.IO) { compressPhoto(cropped) }
                        when (selectedTarget) {
                            PhotoTarget.PROFILE -> {
                                isUploadingProfile = true
                                errorMessage = null
                                statusBanner = "Updating profile picture…"
                                ProfileRepository.uploadProfilePhoto(prepared.bytes)
                                val updated = ProfileRepository.loadCurrentProfile()
                                profile = updated
                                savedProfilePhoto = prepared.bitmap
                                statusBanner = "Profile picture updated."
                                hasSavedAnyEdit = true
                            }
                            PhotoTarget.COVER -> {
                                isUploadingCover = true
                                errorMessage = null
                                statusBanner = "Updating cover photo…"
                                ProfileRepository.uploadCoverPhoto(prepared.bytes)
                                val updated = ProfileRepository.loadCurrentProfile()
                                profile = updated
                                savedCoverPhoto = prepared.bitmap
                                statusBanner = "Cover photo updated."
                                hasSavedAnyEdit = true
                            }
                            null -> Unit
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        statusBanner = null
                        errorMessage = e.message ?: "Unable to upload photo."
                    } finally {
                        isUploadingProfile = false
                        isUploadingCover = false
                    }
                }
            }
        )
    }

    val currentProfile = profile
    val currentPrivate = privateInfo
    val currentPrivacy = privacy

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBg)
    ) {
        // TOP HEADER (Matches Facebook "Edit profile" bar)
        Surface(color = screenBg) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (hasSavedAnyEdit) onSaved() else onBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Edit profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(48.dp))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    NexoLoadingState(message = "Loading your profile…")
                }
            }

            currentProfile == null -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NexoErrorState(
                        message = profileLoadError ?: "Profile could not be loaded.",
                        onRetry = { if (!isLoading) profileLoadAttempt += 1 }
                    )
                    NexoTextButton(onClick = onBack) { Text("Back") }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    errorMessage?.let { err ->
                        NexoInlineError(
                            message = err,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    statusBanner?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = fbBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    // 1. COVER + OVERLAPPING AVATAR HERO (Matches Screenshot 1!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .height(238.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(subtleSurface)
                                .clickable(enabled = !isUploadingCover && !isUploadingProfile) {
                                    sourceDialogTarget = PhotoTarget.COVER
                                }
                        ) {
                            if (savedCoverPhoto != null) {
                                Image(
                                    bitmap = savedCoverPhoto!!.asImageBitmap(),
                                    contentDescription = "Cover photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Tap to add cover photo", color = mutedText, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (isUploadingCover) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    NexoInlineProgressIndicator(description = "Uploading cover", size = 28.dp)
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (dark) Color(0xFF3A3B3C) else Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                                    .size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Change cover photo",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Overlapping avatar bottom-left
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp)
                                .size(110.dp)
                                .clickable(enabled = !isUploadingCover && !isUploadingProfile) {
                                    sourceDialogTarget = PhotoTarget.PROFILE
                                }
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = screenBg,
                                border = BorderStroke(3.5.dp, screenBg),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (savedProfilePhoto != null) {
                                    Image(
                                        bitmap = savedProfilePhoto!!.asImageBitmap(),
                                        contentDescription = "Profile picture",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(subtleSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = "No photo",
                                            tint = mutedText,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }
                            }
                            if (isUploadingProfile) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.4f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    NexoInlineProgressIndicator(description = "Uploading profile photo", size = 24.dp)
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB),
                                border = BorderStroke(2.dp, screenBg),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Change profile picture",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2. INTRO
                    EditProfileAccordionHeader(
                        title = "Intro",
                        expanded = introExpanded,
                        onToggle = { introExpanded = !introExpanded }
                    )
                    if (introExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.WavingHand,
                            title = "Bio",
                            subtitle = currentProfile.bio?.trim()?.takeIf { it.isNotEmpty() } ?: "Describe yourself…",
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Bio }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.PushPin,
                            title = "Pinned details",
                            subtitle = buildPinnedIntroSummary(currentProfile, aboutDetails, extendedDetails.experienceItems),
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.PinnedDetails }
                        )
                    }

                    // 3. CATEGORY
                    EditProfileAccordionHeader(
                        title = "Category",
                        expanded = categoryExpanded,
                        onToggle = { categoryExpanded = !categoryExpanded }
                    )
                    if (categoryExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.Category,
                            title = aboutDetails.category.ifBlank { "Digital creator" },
                            subtitle = if (aboutDetails.category.isBlank()) "Choose your profile category" else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Category }
                        )
                    }

                    // 4. PERSONAL DETAILS
                    EditProfileAccordionHeader(
                        title = "Personal details",
                        expanded = personalExpanded,
                        onToggle = { personalExpanded = !personalExpanded }
                    )
                    if (personalExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.Badge,
                            title = "${currentProfile.firstName} ${currentProfile.lastName}".trim(),
                            subtitle = "@${currentProfile.username}",
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.BasicIdentity }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.LocationOn,
                            title = currentProfile.city?.trim()?.takeIf { it.isNotEmpty() } ?: "Add current city",
                            audienceVisibility = aboutDetails.cityVisibility,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.City }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.Home,
                            title = currentProfile.hometown?.trim()?.takeIf { it.isNotEmpty() } ?: "Add hometown",
                            audienceVisibility = aboutDetails.hometownVisibility,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Hometown }
                        )
                        val bdaySplit = splitBirthdayForFacebookDisplay(currentPrivate?.dateOfBirth)
                        val dobVis = currentPrivacy?.dobVisibility ?: "only_me"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeSectionModal = NexoEditSectionModal.Birthday }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(Icons.Default.Cake, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (bdaySplit != null) {
                                    Text(bdaySplit.first, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    AudienceTinyIcon(visibility = "public", tint = mutedText)
                                    bdaySplit.second?.let { year ->
                                        Text(year, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        AudienceTinyIcon(visibility = dobVis, tint = mutedText)
                                    }
                                } else {
                                    Text("Add birthday", style = MaterialTheme.typography.bodyMedium, color = mutedText)
                                }
                            }
                            Icon(Icons.Default.Edit, contentDescription = "Edit birthday", tint = mutedText, modifier = Modifier.size(20.dp))
                        }

                        val relText = formatRelationshipSummary(aboutDetails.relationshipStatus, aboutDetails.relationshipPartner)
                        EditProfileDetailRow(
                            icon = Icons.Default.FavoriteBorder,
                            title = relText,
                            subtitle = aboutDetails.relationshipPartner.takeIf { it.isNotBlank() },
                            audienceVisibility = if (aboutDetails.relationshipStatus.isNotBlank()) aboutDetails.relationshipVisibility else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Relationship }
                        )

                        EditProfileDetailRow(
                            icon = Icons.Default.People,
                            title = "Family",
                            subtitle = formatFamilySummary(aboutDetails.familyMembers),
                            audienceVisibility = if (aboutDetails.familyMembers.isNotEmpty()) aboutDetails.familyVisibility else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Family }
                        )

                        EditProfileDetailRow(
                            icon = Icons.Default.Person,
                            title = currentPrivate?.gender?.trim()?.takeIf { it.isNotEmpty() } ?: "Add gender",
                            audienceVisibility = aboutDetails.genderVisibility,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Gender }
                        )

                        EditProfileDetailRow(
                            icon = Icons.Default.Translate,
                            title = formatDotListSummary(aboutDetails.languages, "Add languages"),
                            audienceVisibility = if (aboutDetails.languages.isNotEmpty()) aboutDetails.languagesVisibility else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Languages }
                        )
                    }

                    // 5. HIGHLIGHTS (Screenshot 2)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showHighlightsDialog = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Highlights",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit highlights",
                            tint = mutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        item(key = "create-highlight") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (dark) Color(0xFF263951) else Color(0xFFE7F3FF),
                                modifier = Modifier
                                    .width(102.dp)
                                    .height(156.dp)
                                    .clickable { showHighlightsDialog = true }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Spacer(Modifier.height(14.dp))
                                    Icon(
                                        imageVector = Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        tint = fbBlue,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Create\nhighlight",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fbBlue,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        items(highlights, key = { it.featuredId ?: it.sourceId }) { item ->
                            Box(
                                modifier = Modifier
                                    .width(102.dp)
                                    .height(156.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(subtleSurface)
                                    .clickable { showHighlightsDialog = true }
                            ) {
                                if (!item.mediaUrl.isNullOrBlank()) {
                                    SubcomposeAsyncImage(
                                        model = item.mediaUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                                            )
                                        )
                                )
                                Text(
                                    text = item.title.ifBlank { "Highlights" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                )
                            }
                        }
                    }

                    // 6. LINKS (Screenshot 2)
                    EditProfileAccordionHeader(
                        title = "Links",
                        expanded = linksExpanded,
                        onToggle = { linksExpanded = !linksExpanded }
                    )
                    if (linksExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.Link,
                            title = "Links",
                            subtitle = buildProfileLinksSummary(extendedDetails.links),
                            audienceVisibility = extendedDetails.links.firstOrNull()?.visibility ?: "public",
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.LinksHub }
                        )
                    }

                    // 7. COMMUNITIES (Screenshot 2)
                    EditProfileAccordionHeader(
                        title = "Communities",
                        expanded = communitiesExpanded,
                        onToggle = { communitiesExpanded = !communitiesExpanded }
                    )
                    if (communitiesExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.Groups,
                            title = "NEXO groups",
                            subtitle = if (groupNames.isEmpty()) "Facebook & NEXO groups you belong to"
                            else groupNames.joinToString(" · "),
                            mutedText = mutedText,
                            showEditPencil = false,
                            onEditClick = {}
                        )
                    }

                    // 8. OFFERS (Screenshot 2)
                    EditProfileAccordionHeader(
                        title = "Offers",
                        expanded = offersExpanded,
                        onToggle = { offersExpanded = !offersExpanded }
                    )
                    if (offersExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.LocalOffer,
                            title = aboutDetails.promoOfferTitle.ifBlank { "Promotions or affiliate links" },
                            subtitle = aboutDetails.promoOfferUrl,
                            mutedText = mutedText,
                            showEditPencil = aboutDetails.promoOfferTitle.isNotBlank(),
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Offer }
                        )
                    }

                    // 9. WORK (Screenshot 2)
                    EditProfileAccordionHeader(
                        title = "Work",
                        expanded = workExpanded,
                        onToggle = { workExpanded = !workExpanded }
                    )
                    if (workExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.Work,
                            title = "Work experience",
                            mutedText = mutedText,
                            showEditPencil = false,
                            onEditClick = { editingExperienceItem = "work" to null }
                        )
                        val workItems = extendedDetails.experienceItems.filter { it.entryType == "work" }
                        if (workItems.isEmpty() && !currentPrivate?.workplace.isNullOrBlank()) {
                            EditProfileDetailRow(
                                icon = Icons.Default.Apartment,
                                title = currentPrivate?.workplace.orEmpty(),
                                subtitle = "Workplace",
                                audienceVisibility = currentPrivacy?.workplaceVisibility ?: "only_me",
                                mutedText = mutedText,
                                onEditClick = {
                                    editingExperienceItem = "work" to NexoProfileExperienceItem(
                                        entryType = "work",
                                        organization = currentPrivate?.workplace.orEmpty(),
                                        isCurrent = true,
                                        visibility = "public"
                                    )
                                }
                            )
                        }
                        workItems.forEach { work ->
                            val subParts = listOfNotNull(
                                work.roleOrDegree?.takeIf { it.isNotBlank() },
                                work.subtitle?.takeIf { it.isNotBlank() } ?: if (work.isCurrent) "Present" else null
                            )
                            EditProfileDetailRow(
                                icon = Icons.Default.Apartment,
                                title = work.organization,
                                subtitle = subParts.joinToString(" · ").ifBlank { null },
                                audienceVisibility = work.visibility,
                                mutedText = mutedText,
                                onEditClick = { editingExperienceItem = "work" to work }
                            )
                        }
                    }

                    // 10. EDUCATION (Screenshots 2 & 3)
                    EditProfileAccordionHeader(
                        title = "Education",
                        expanded = educationExpanded,
                        onToggle = { educationExpanded = !educationExpanded }
                    )
                    if (educationExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.School,
                            title = "High school or college",
                            mutedText = mutedText,
                            showEditPencil = false,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.EducationTypeChooser }
                        )
                        val colleges = extendedDetails.experienceItems.filter {
                            it.entryType == "education" && !isHighSchoolItem(it)
                        }
                        val highSchools = extendedDetails.experienceItems.filter { isHighSchoolItem(it) }
                        if (colleges.isEmpty() && highSchools.isEmpty() && !currentPrivate?.education.isNullOrBlank()) {
                            EditProfileDetailRow(
                                icon = Icons.Default.School,
                                title = "Studied at ${currentPrivate?.education}",
                                audienceVisibility = currentPrivacy?.educationVisibility ?: "only_me",
                                mutedText = mutedText,
                                onEditClick = {
                                    editingExperienceItem = "education" to NexoProfileExperienceItem(
                                        entryType = "education",
                                        organization = currentPrivate?.education.orEmpty(),
                                        visibility = "public"
                                    )
                                }
                            )
                        }
                        colleges.forEach { edu ->
                            EditProfileDetailRow(
                                icon = Icons.Default.School,
                                title = "Studied at ${edu.organization}",
                                subtitle = edu.subtitle?.takeIf { it.isNotBlank() } ?: edu.roleOrDegree?.takeIf { it.isNotBlank() },
                                audienceVisibility = edu.visibility,
                                mutedText = mutedText,
                                onEditClick = { editingExperienceItem = "education" to edu }
                            )
                        }
                        highSchools.forEach { hs ->
                            EditProfileDetailRow(
                                icon = Icons.Default.Apartment,
                                title = "Went to ${hs.organization}",
                                subtitle = hs.subtitle?.takeIf { it.isNotBlank() } ?: hs.roleOrDegree?.takeIf { it.isNotBlank() },
                                audienceVisibility = hs.visibility,
                                mutedText = mutedText,
                                onEditClick = { editingExperienceItem = "high_school" to hs }
                            )
                        }
                    }

                    // 11. HOBBIES (Screenshot 3)
                    EditProfileAccordionHeader(
                        title = "Hobbies",
                        expanded = hobbiesExpanded,
                        onToggle = { hobbiesExpanded = !hobbiesExpanded }
                    )
                    if (hobbiesExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.GridView,
                            title = "Hobbies",
                            subtitle = formatDotListSummary(aboutDetails.hobbies, "Add your hobbies"),
                            audienceVisibility = if (aboutDetails.hobbies.isNotEmpty()) aboutDetails.hobbiesVisibility else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Hobbies }
                        )
                    }

                    // 12. INTERESTS (Screenshot 3)
                    EditProfileAccordionHeader(
                        title = "Interests",
                        expanded = interestsExpanded,
                        onToggle = { interestsExpanded = !interestsExpanded }
                    )
                    if (interestsExpanded) {
                        listOf(
                            Triple(Icons.Default.MusicNote, "Music", "music" to aboutDetails.interestsMusic),
                            Triple(Icons.Default.Tv, "TV shows", "tv" to aboutDetails.interestsTv),
                            Triple(Icons.Default.Videocam, "Movies", "movies" to aboutDetails.interestsMovies),
                            Triple(Icons.Default.SportsEsports, "Games", "games" to aboutDetails.interestsGames),
                            Triple(Icons.Default.EmojiEvents, "Sports teams and athletes", "sports" to aboutDetails.interestsSports)
                        ).forEach { (icon, title, keyVal) ->
                            EditProfileDetailRow(
                                icon = icon,
                                title = title,
                                subtitle = keyVal.second.takeIf { it.isNotBlank() },
                                mutedText = mutedText,
                                showEditPencil = keyVal.second.isNotBlank(),
                                onEditClick = { activeSectionModal = NexoEditSectionModal.Interest(keyVal.first, title) }
                            )
                        }
                    }

                    // 13. TRAVEL (Screenshot 3)
                    EditProfileAccordionHeader(
                        title = "Travel",
                        expanded = travelExpanded,
                        onToggle = { travelExpanded = !travelExpanded }
                    )
                    if (travelExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.LocationOn,
                            title = "Places",
                            subtitle = aboutDetails.placesLived.takeIf { it.isNotBlank() },
                            mutedText = mutedText,
                            showEditPencil = aboutDetails.placesLived.isNotBlank(),
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Interest("places", "Places you've traveled") }
                        )
                    }

                    // 14. CONTACT INFO (Screenshot 3)
                    EditProfileAccordionHeader(
                        title = "Contact info",
                        expanded = contactExpanded,
                        onToggle = { contactExpanded = !contactExpanded }
                    )
                    if (contactExpanded) {
                        val socialSummary = extendedDetails.links
                            .map { it.label.ifBlank { it.platform } }
                            .ifEmpty { listOf(currentProfile.username) }
                            .joinToString(" · ")
                        EditProfileDetailRow(
                            icon = Icons.Default.AlternateEmail,
                            title = "Social media",
                            subtitle = socialSummary,
                            audienceVisibility = aboutDetails.socialHandlesVisibility,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.LinksHub }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.Phone,
                            title = currentPrivate?.mobileNumber?.trim()?.takeIf { it.isNotEmpty() } ?: "Add phone number",
                            audienceVisibility = if (!currentPrivate?.mobileNumber.isNullOrBlank()) aboutDetails.phoneVisibility else null,
                            mutedText = mutedText,
                            onEditClick = { activeSectionModal = NexoEditSectionModal.Phone }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.Email,
                            title = aboutDetails.contactEmail.ifBlank { "Add email" },
                            audienceVisibility = if (aboutDetails.contactEmail.isNotBlank()) aboutDetails.contactEmailVisibility else null,
                            mutedText = mutedText,
                            showEditPencil = aboutDetails.contactEmail.isNotBlank(),
                            onEditClick = { activeSectionModal = NexoEditSectionModal.ContactEmail }
                        )
                        EditProfileDetailRow(
                            icon = Icons.Default.VideoLibrary,
                            title = "Media kit",
                            subtitle = extendedDetails.preferences.actionButtonLabel.takeIf { it.isNotBlank() },
                            mutedText = mutedText,
                            showEditPencil = extendedDetails.preferences.actionButtonLabel.isNotBlank(),
                            onEditClick = { showActionButtonDialog = true }
                        )
                    }

                    // 15. BADGES (Screenshot 3)
                    EditProfileAccordionHeader(
                        title = "Badges",
                        expanded = badgesExpanded,
                        onToggle = { badgesExpanded = !badgesExpanded }
                    )
                    if (badgesExpanded) {
                        EditProfileDetailRow(
                            icon = Icons.Default.VerifiedUser,
                            title = buildEarnedBadgesSummary(currentProfile),
                            mutedText = mutedText,
                            showEditPencil = false,
                            onEditClick = {}
                        )
                    }
                }
            }
        }
    }

    // Active Modal Editors
    if (currentProfile != null && currentPrivate != null && currentPrivacy != null) {
        activeSectionModal?.let { modal ->
            EditProfileSectionModalDialog(
                modal = modal,
                profile = currentProfile,
                privateInfo = currentPrivate,
                privacy = currentPrivacy,
                aboutDetails = aboutDetails,
                links = extendedDetails.links,
                experienceItems = extendedDetails.experienceItems,
                onDismiss = { activeSectionModal = null },
                onProfileSaved = { updated ->
                    profile = updated
                    statusBanner = "Profile updated."
                    hasSavedAnyEdit = true
                },
                onPrivateInfoSaved = {
                    privateInfo = it
                    statusBanner = "Details saved."
                    hasSavedAnyEdit = true
                },
                onPrivacySaved = {
                    privacy = it
                    hasSavedAnyEdit = true
                },
                onAboutSaved = {
                    aboutDetails = it
                    statusBanner = "Details saved."
                    hasSavedAnyEdit = true
                },
                onOpenLinkEditor = { editingLinkItem = true to it },
                onOpenExperienceEditor = { entryType, exp -> editingExperienceItem = entryType to exp }
            )
        }

        editingLinkItem?.let { (_, editingLink) ->
            NexoProfileLinkDialog(
                editingLink = editingLink,
                onDismiss = { editingLinkItem = null },
                onSaved = {
                    editingLinkItem = null
                    hasSavedAnyEdit = true
                    scope.launch { reloadExtendedSections(currentProfile.id) }
                }
            )
        }

        editingExperienceItem?.let { (entryType, item) ->
            NexoProfileExperienceDialog(
                entryType = entryType,
                editingItem = item,
                onDismiss = { editingExperienceItem = null },
                onSaved = {
                    editingExperienceItem = null
                    hasSavedAnyEdit = true
                    scope.launch { reloadExtendedSections(currentProfile.id) }
                }
            )
        }

        if (showHighlightsDialog) {
            NexoProfileHighlightsManagerDialog(
                memberUserId = currentProfile.id,
                initialItems = highlights,
                onDismiss = { showHighlightsDialog = false },
                onChanged = {
                    highlights = it
                    hasSavedAnyEdit = true
                }
            )
        }

        if (showActionButtonDialog) {
            NexoProfileActionButtonDialog(
                preferences = extendedDetails.preferences,
                onDismiss = { showActionButtonDialog = false },
                onSaved = {
                    showActionButtonDialog = false
                    hasSavedAnyEdit = true
                    scope.launch { reloadExtendedSections(currentProfile.id) }
                }
            )
        }
    }
}

@Composable
private fun EditProfileAccordionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun EditProfileDetailRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    audienceVisibility: String? = null,
    mutedText: Color,
    showEditPencil: Boolean = true,
    onEditClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!audienceVisibility.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 1.dp)
                ) {
                    AudienceTinyIcon(visibility = audienceVisibility, tint = mutedText)
                    Text(
                        text = formatEditProfileAudienceLabel(audienceVisibility),
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedText
                    )
                }
            }
        }
        if (showEditPencil) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit $title",
                tint = mutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AudienceTinyIcon(
    visibility: String,
    tint: Color
) {
    val icon = when (visibility.lowercase()) {
        "public" -> Icons.Default.Public
        "only_me" -> Icons.Default.Lock
        else -> Icons.Default.People
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(13.dp)
    )
}
