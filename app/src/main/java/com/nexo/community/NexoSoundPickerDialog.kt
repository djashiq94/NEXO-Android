package com.nexo.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun NexoSoundPickerDialog(
    visible: Boolean,
    initialCategory: NexoSoundCategory,
    selectedNotificationSound: String,
    selectedMessageSound: String,
    selectedCallSound: String,
    saving: Boolean = false,
    onSelectSound: (NexoSoundCategory, String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val context = LocalContext.current
    var activeCategory by rememberSaveable(visible, initialCategory) {
        mutableStateOf(initialCategory)
    }
    val playingPreviewKey by NexoSoundEngine.playingPreviewKey.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            NexoSoundEngine.stopPreview()
        }
    }

    val currentSelectedId = when (activeCategory) {
        NexoSoundCategory.NOTIFICATION -> NexoSoundCatalog.normalizeSoundId(
            NexoSoundCategory.NOTIFICATION,
            selectedNotificationSound
        )
        NexoSoundCategory.MESSAGE -> NexoSoundCatalog.normalizeSoundId(
            NexoSoundCategory.MESSAGE,
            selectedMessageSound
        )
        NexoSoundCategory.CALL -> NexoSoundCatalog.normalizeSoundId(
            NexoSoundCategory.CALL,
            selectedCallSound
        )
    }

    val options = NexoSoundCatalog.optionsFor(activeCategory)

    NexoAlertDialog(
        onDismissRequest = {
            NexoSoundEngine.stopPreview()
            onDismiss()
        },
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(NexoColors.BrandBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = NexoColors.BrandBlue
                )
            }
        },
        title = {
            Column {
                Text(
                    text = "Choose Sounds",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap the play button to preview and the tick row to set each tone",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexoSoundCategory.entries.forEach { category ->
                        val isTabSelected = category == activeCategory
                        val chipIcon = when (category) {
                            NexoSoundCategory.NOTIFICATION -> Icons.Rounded.NotificationsActive
                            NexoSoundCategory.MESSAGE -> Icons.Rounded.ChatBubbleOutline
                            NexoSoundCategory.CALL -> Icons.Rounded.Call
                        }
                        val shortLabel = when (category) {
                            NexoSoundCategory.NOTIFICATION -> "Alerts"
                            NexoSoundCategory.MESSAGE -> "Messages"
                            NexoSoundCategory.CALL -> "Calls"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    NexoSoundEngine.stopPreview()
                                    activeCategory = category
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isTabSelected) {
                                NexoColors.BrandBlue.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isTabSelected) NexoColors.BrandBlue else Color.Transparent
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isTabSelected) NexoColors.BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isTabSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isTabSelected) NexoColors.BrandBlue else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text(
                    text = activeCategory.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(options, key = { "${it.category.name}_${it.id}" }) { option ->
                        val isSelected = option.id == currentSelectedId
                        val key = NexoSoundCatalog.previewKey(activeCategory, option.id)
                        val isPlaying = playingPreviewKey == key
                        NexoSoundOptionRow(
                            option = option,
                            selected = isSelected,
                            playing = isPlaying,
                            enabled = !saving,
                            onPlayToggle = {
                                NexoSoundEngine.togglePreview(context, activeCategory, option.id)
                            },
                            onSelect = {
                                onSelectSound(activeCategory, option.id)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    NexoSoundEngine.stopPreview()
                    onDismiss()
                }
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun NexoSoundOptionRow(
    option: NexoSoundOption,
    selected: Boolean,
    playing: Boolean,
    enabled: Boolean,
    onPlayToggle: () -> Unit,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            NexoColors.BrandBlue.copy(alpha = 0.11f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                NexoColors.BrandBlue
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !option.isSilent, onClick = onPlayToggle)
                    .semantics {
                        contentDescription = when {
                            option.isSilent -> "${option.title}, muted"
                            playing -> "Stop ${option.title} preview"
                            else -> "Play ${option.title} preview"
                        }
                    },
                shape = CircleShape,
                color = when {
                    option.isSilent -> MaterialTheme.colorScheme.surfaceVariant
                    playing -> NexoColors.BrandBlue
                    selected -> NexoColors.BrandBlue.copy(alpha = 0.18f)
                    else -> MaterialTheme.colorScheme.surface
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (option.isSilent) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (playing) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = Color.White
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(11.dp),
                                tint = NexoColors.BrandBlue.copy(alpha = 0.85f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(21.dp),
                                tint = NexoColors.BrandBlue
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) NexoColors.BrandBlue else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (playing) "Playing preview…" else option.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (playing) NexoColors.BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (selected) "Selected" else "Not selected",
                modifier = Modifier.size(24.dp),
                tint = if (selected) {
                    NexoColors.BrandBlue
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                }
            )
        }
    }
}

@Composable
fun NexoStandaloneSoundPickerDialog(
    visible: Boolean,
    initialCategory: NexoSoundCategory,
    onDismiss: () -> Unit,
    onSaved: ((NexoNotificationPreferences) -> Unit)? = null
) {
    if (!visible) return
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var selections by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(NexoSoundPreferencesStore.getAllSelections(context))
    }
    var saving by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        selections = NexoSoundPreferencesStore.refreshFromBackendIfSignedIn(context)
    }

    NexoSoundPickerDialog(
        visible = visible,
        initialCategory = initialCategory,
        selectedNotificationSound = selections.notificationSound,
        selectedMessageSound = selections.messageSound,
        selectedCallSound = selections.callSound,
        saving = saving,
        onSelectSound = { category, soundId ->
            NexoSoundPreferencesStore.saveSelection(context, category, soundId)
            selections = NexoSoundPreferencesStore.getAllSelections(context)
            NexoPushManager.syncNotificationChannels(context)
            NexoSoundEngine.stopPreview()
            NexoSoundEngine.togglePreview(context, category, soundId)
            scope.launch {
                saving = true
                val result = NotificationPreferencesRepository.updateSound(category.columnName, soundId)
                if (result.success && result.data != null) {
                    NexoSoundPreferencesStore.syncFromPreferences(context, result.data)
                    NexoPushManager.syncNotificationChannels(context, result.data)
                    selections = NexoSoundPreferencesStore.getAllSelections(context)
                    onSaved?.invoke(result.data)
                }
                saving = false
            }
        },
        onDismiss = onDismiss
    )
}

@Composable
fun NexoNotificationSoundSettingsCard(
    preferences: NexoNotificationPreferences? = null,
    onPreferencesUpdated: ((NexoNotificationPreferences) -> Unit)? = null
) {
    val context = LocalContext.current
    var selections by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(NexoSoundPreferencesStore.getAllSelections(context))
    }
    var pickerCategory by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<NexoSoundCategory?>(null)
    }
    val playingPreviewKey by NexoSoundEngine.playingPreviewKey.collectAsState()

    androidx.compose.runtime.LaunchedEffect(preferences) {
        if (preferences != null) {
            NexoSoundPreferencesStore.syncFromPreferences(context, preferences)
            selections = NexoSoundPreferencesStore.getAllSelections(context)
        } else {
            selections = NexoSoundPreferencesStore.refreshFromBackendIfSignedIn(context)
        }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { NexoSoundEngine.stopPreview() }
    }

    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(NexoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(NexoColors.BrandBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = NexoColors.BrandBlue
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App Sounds & Ringtones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Preview with the music button and choose separate tones",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            NexoSoundCategory.entries.forEach { category ->
                val selectedId = when (category) {
                    NexoSoundCategory.NOTIFICATION -> selections.notificationSound
                    NexoSoundCategory.MESSAGE -> selections.messageSound
                    NexoSoundCategory.CALL -> selections.callSound
                }
                val option = NexoSoundCatalog.optionFor(category, selectedId)
                val previewKey = NexoSoundCatalog.previewKey(category, option.id)
                val isPlaying = playingPreviewKey == previewKey
                val catIcon = when (category) {
                    NexoSoundCategory.NOTIFICATION -> Icons.Rounded.NotificationsActive
                    NexoSoundCategory.MESSAGE -> Icons.Rounded.ChatBubbleOutline
                    NexoSoundCategory.CALL -> Icons.Rounded.Call
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            NexoSoundEngine.stopPreview()
                            pickerCategory = category
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = catIcon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = NexoColors.BrandBlue
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = NexoColors.BrandBlue
                                )
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoColors.BrandBlue,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !option.isSilent) {
                                    NexoSoundEngine.togglePreview(context, category, option.id)
                                },
                            shape = CircleShape,
                            color = when {
                                option.isSilent -> MaterialTheme.colorScheme.surfaceVariant
                                isPlaying -> NexoColors.BrandBlue
                                else -> NexoColors.BrandBlue.copy(alpha = 0.14f)
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        option.isSilent -> Icons.Rounded.VolumeOff
                                        isPlaying -> Icons.Rounded.Stop
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = "Preview ${category.title} sound",
                                    modifier = Modifier.size(18.dp),
                                    tint = when {
                                        option.isSilent -> MaterialTheme.colorScheme.onSurfaceVariant
                                        isPlaying -> Color.White
                                        else -> NexoColors.BrandBlue
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = {
                                NexoSoundEngine.stopPreview()
                                pickerCategory = category
                            }
                        ) {
                            Text("Choose", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    pickerCategory?.let { category ->
        NexoStandaloneSoundPickerDialog(
            visible = true,
            initialCategory = category,
            onDismiss = { pickerCategory = null },
            onSaved = { updated ->
                onPreferencesUpdated?.invoke(updated)
            }
        )
    }
}

