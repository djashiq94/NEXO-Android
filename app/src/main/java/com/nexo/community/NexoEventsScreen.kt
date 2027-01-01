package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NexoEventsScreen(
    currentUserId: String? = PostsRepository.currentUserId(),
    openCreateInitially: Boolean = false,
    onInitialCreateConsumed: () -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedFilter by rememberSaveable { mutableStateOf(NexoEventsFilter.UPCOMING) }
    var events by remember { mutableStateOf<List<NexoEventItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<NexoEventItem?>(null) }

    LaunchedEffect(openCreateInitially) {
        if (openCreateInitially) {
            showCreateDialog = true
            onInitialCreateConsumed()
        }
    }

    suspend fun refresh() {
        loading = true
        errorMessage = null
        try {
            EventsRepository.loadEvents(selectedFilter)
                .onSuccess { events = it }
                .onFailure { err ->
                    errorMessage = err.message ?: "Events could not be loaded."
                }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedFilter) {
        refresh()
    }

    fun updateRsvp(event: NexoEventItem, tapped: NexoEventRsvpStatus) {
        val next = nextNexoEventRsvpStatus(event.viewerRsvp, tapped)
        scope.launch {
            errorMessage = null
            statusBanner = null
            try {
                EventsRepository.setRsvp(event.eventId, next)
                    .onSuccess { result ->
                        events = applyNexoEventRsvpUpdate(events, event.eventId, result)
                        if (
                            (selectedFilter == NexoEventsFilter.GOING && result.viewerRsvp != "going") ||
                            (selectedFilter == NexoEventsFilter.INTERESTED && result.viewerRsvp != "interested")
                        ) {
                            events = events.filterNot { it.eventId == event.eventId }
                        }
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "RSVP could not be updated."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Events",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = { showCreateDialog = true },
                enabled = !working
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Create")
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(NexoEventsFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) }
                )
            }
        }

        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading events")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusBanner?.let { banner ->
                item(key = "events-status-banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                item(key = "events-error-banner") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && events.isEmpty() && errorMessage == null) {
                item(key = "events-empty") {
                    NexoEmptyState(
                        title = "No ${selectedFilter.label.lowercase()} events",
                        message = if (selectedFilter == NexoEventsFilter.UPCOMING) {
                            "Create a community meetup, online session, or hangout to invite friends."
                        } else {
                            "Events matching ${selectedFilter.label} will appear here."
                        },
                        icon = Icons.Default.Event
                    )
                }
            } else {
                items(events, key = { it.eventId }) { event ->
                    val (monthText, dayText) = remember(event.startsAt) {
                        extractNexoEventMonthDay(event.startsAt)
                    }
                    val formattedTime = remember(event.startsAt) {
                        formatNexoEventDateTime(event.startsAt)
                    }
                    val isHost = currentUserId != null && event.creatorUserId == currentUserId
                    val isCancelled = event.status.equals("cancelled", ignoreCase = true)
                    val activeRsvp = NexoEventRsvpStatus.fromKey(event.viewerRsvp)

                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isCancelled) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier.width(56.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = monthText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCancelled) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            }
                                        )
                                        Text(
                                            text = dayText,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCancelled) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            }
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formattedTime,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isCancelled) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isCancelled) {
                                                MaterialTheme.colorScheme.errorContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = if (isCancelled) {
                                                    "Cancelled"
                                                } else {
                                                    event.visibility.replaceFirstChar { it.uppercase() }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCancelled) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (event.isOnline) Icons.Default.Videocam else Icons.Default.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = when {
                                                event.isOnline && event.locationText.isNotBlank() ->
                                                    "Online · ${event.locationText}"
                                                event.isOnline -> "Online event"
                                                event.locationText.isNotBlank() -> event.locationText
                                                else -> "Location TBA"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = "Hosted by ${event.hostName} · ${event.goingCount} going · ${event.interestedCount} interested",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (event.description.isNotBlank()) {
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!isCancelled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = activeRsvp == NexoEventRsvpStatus.GOING,
                                        onClick = { updateRsvp(event, NexoEventRsvpStatus.GOING) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Going") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = activeRsvp == NexoEventRsvpStatus.INTERESTED,
                                        onClick = { updateRsvp(event, NexoEventRsvpStatus.INTERESTED) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Interested") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = activeRsvp == NexoEventRsvpStatus.NOT_GOING,
                                        onClick = { updateRsvp(event, NexoEventRsvpStatus.NOT_GOING) },
                                        label = { Text("Can't go", maxLines = 1) }
                                    )
                                }
                            }

                            if (isHost && !isCancelled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { cancelTarget = event },
                                        enabled = !working
                                    ) {
                                        Icon(
                                            Icons.Default.Cancel,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cancel event", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NexoCreateEventDialog(
            working = working,
            onDismiss = { if (!working) showCreateDialog = false },
            onCreate = { title, description, location, isOnline, startsAtRaw, visibility ->
                scope.launch {
                    working = true
                    errorMessage = null
                    statusBanner = null
                    try {
                        val parsedStart = parseNexoEventDateTimeInput(startsAtRaw)
                        if (parsedStart == null) {
                            errorMessage = "Enter start date & time as YYYY-MM-DD HH:mm."
                            return@launch
                        }
                        EventsRepository.createEvent(
                            title = title,
                            description = description,
                            locationText = location,
                            isOnline = isOnline,
                            startsAtIso = parsedStart,
                            visibility = visibility
                        ).onSuccess {
                            showCreateDialog = false
                            statusBanner = "Event created! You're marked as Going."
                            selectedFilter = NexoEventsFilter.UPCOMING
                            refresh()
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Event could not be created."
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        working = false
                    }
                }
            }
        )
    }

    cancelTarget?.let { target ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!working) cancelTarget = null },
            title = "Cancel event?",
            message = "Guests will see \"${target.title}\" marked as cancelled and can no longer RSVP.",
            confirmLabel = "Cancel event",
            dismissLabel = "Keep event",
            destructive = true,
            loading = working,
            onConfirm = {
                scope.launch {
                    working = true
                    errorMessage = null
                    try {
                        EventsRepository.cancelEvent(target.eventId)
                            .onSuccess {
                                cancelTarget = null
                                statusBanner = "Event cancelled."
                                refresh()
                            }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Event could not be cancelled."
                            }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        working = false
                    }
                }
            }
        )
    }
}

@Composable
private fun NexoCreateEventDialog(
    working: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        description: String,
        location: String,
        isOnline: Boolean,
        startsAtRaw: String,
        visibility: NexoEventVisibility
    ) -> Unit
) {
    val defaultStart = remember {
        LocalDateTime.now()
            .plusDays(1)
            .withHour(18)
            .withMinute(0)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US))
    }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isOnline by remember { mutableStateOf(false) }
    var location by remember { mutableStateOf("") }
    var startsAtText by remember { mutableStateOf(defaultStart) }
    var visibility by remember { mutableStateOf(NexoEventVisibility.FRIENDS) }
    var localError by remember { mutableStateOf<String?>(null) }

    val quickPresetFormatter = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
    }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create event") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                localError?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                NexoOutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Event name") }
                )
                NexoOutlinedTextField(
                    value = startsAtText,
                    onValueChange = { startsAtText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Starts (YYYY-MM-DD HH:mm)") }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            startsAtText = LocalDateTime.now()
                                .withHour(19).withMinute(0)
                                .format(quickPresetFormatter)
                        },
                        label = { Text("Tonight") }
                    )
                    AssistChip(
                        onClick = {
                            startsAtText = LocalDateTime.now()
                                .plusDays(1).withHour(18).withMinute(0)
                                .format(quickPresetFormatter)
                        },
                        label = { Text("Tomorrow") }
                    )
                    AssistChip(
                        onClick = {
                            startsAtText = LocalDateTime.now()
                                .plusDays(7).withHour(11).withMinute(0)
                                .format(quickPresetFormatter)
                        },
                        label = { Text("Next week") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Online event",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = isOnline,
                        onCheckedChange = { isOnline = it },
                        enabled = !working
                    )
                }
                NexoOutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 160) location = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(if (isOnline) "Meeting platform or note (optional)" else "Location")
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoEventVisibility.entries.forEach { option ->
                        FilterChip(
                            selected = visibility == option,
                            onClick = { visibility = option },
                            leadingIcon = if (option == NexoEventVisibility.PUBLIC) {
                                { Icon(Icons.Default.Public, null, Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                NexoOutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 3000) description = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("Description (optional)") }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !working,
                onClick = {
                    val parsed = parseNexoEventDateTimeInput(startsAtText)
                    val validation = validateNexoEventDraft(
                        title = title,
                        description = description,
                        locationText = location,
                        isOnline = isOnline,
                        startsAtIso = parsed
                    )
                    if (validation != null) {
                        localError = validation
                        return@Button
                    }
                    localError = null
                    onCreate(title, description, location, isOnline, startsAtText, visibility)
                }
            ) {
                Text(if (working) "Creating…" else "Create event")
            }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
