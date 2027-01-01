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
    var selectedFilter by rememberSaveable(currentUserId) { mutableStateOf(NexoEventsFilter.UPCOMING) }
    var refreshNonce by remember(currentUserId) { mutableIntStateOf(0) }
    var events by remember(currentUserId) { mutableStateOf<List<NexoEventItem>>(emptyList()) }
    var loading by remember(currentUserId) { mutableStateOf(true) }
    var errorMessage by remember(currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(currentUserId) { mutableStateOf<String?>(null) }
    var working by remember(currentUserId) { mutableStateOf(false) }
    var inFlightRsvpEventIds by remember(currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var showCreateDialog by rememberSaveable(currentUserId) { mutableStateOf(false) }
    var createSubmitError by remember(currentUserId) { mutableStateOf<String?>(null) }
    var cancelTarget by remember(currentUserId) { mutableStateOf<NexoEventItem?>(null) }
    var cancelSubmitError by remember(currentUserId) { mutableStateOf<String?>(null) }

    LaunchedEffect(openCreateInitially) {
        if (openCreateInitially) {
            createSubmitError = null
            showCreateDialog = true
            onInitialCreateConsumed()
        }
    }

    LaunchedEffect(currentUserId, selectedFilter, refreshNonce) {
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

    fun requestRefresh() {
        refreshNonce += 1
    }

    fun updateRsvp(eventId: String, tapped: NexoEventRsvpStatus) {
        if (eventId in inFlightRsvpEventIds) return
        val currentEvent = events.firstOrNull { it.eventId == eventId } ?: return
        val filterAtStart = selectedFilter
        val next = nextNexoEventRsvpStatus(currentEvent.viewerRsvp, tapped)
        inFlightRsvpEventIds = inFlightRsvpEventIds + eventId
        scope.launch {
            errorMessage = null
            statusBanner = null
            try {
                EventsRepository.setRsvp(eventId, next)
                    .onSuccess { result ->
                        events = applyNexoEventRsvpUpdate(events, eventId, result)
                        if (
                            selectedFilter == filterAtStart &&
                            (
                                (selectedFilter == NexoEventsFilter.GOING && result.viewerRsvp != "going") ||
                                (selectedFilter == NexoEventsFilter.INTERESTED && result.viewerRsvp != "interested")
                            )
                        ) {
                            events = events.filterNot { it.eventId == eventId }
                        }
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "RSVP could not be updated."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightRsvpEventIds = inFlightRsvpEventIds - eventId
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                onClick = {
                    createSubmitError = null
                    showCreateDialog = true
                },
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
                    val isPastTab = selectedFilter == NexoEventsFilter.PAST
                    val activeRsvp = NexoEventRsvpStatus.fromKey(event.viewerRsvp)
                    val rsvpInFlight = event.eventId in inFlightRsvpEventIds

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

                            if (!isCancelled && !isPastTab) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item(key = "rsvp-going") {
                                        FilterChip(
                                            selected = activeRsvp == NexoEventRsvpStatus.GOING,
                                            enabled = !rsvpInFlight,
                                            onClick = { updateRsvp(event.eventId, NexoEventRsvpStatus.GOING) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text("Going", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                    item(key = "rsvp-interested") {
                                        FilterChip(
                                            selected = activeRsvp == NexoEventRsvpStatus.INTERESTED,
                                            enabled = !rsvpInFlight,
                                            onClick = { updateRsvp(event.eventId, NexoEventRsvpStatus.INTERESTED) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text("Interested", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                    item(key = "rsvp-not-going") {
                                        FilterChip(
                                            selected = activeRsvp == NexoEventRsvpStatus.NOT_GOING,
                                            enabled = !rsvpInFlight,
                                            onClick = { updateRsvp(event.eventId, NexoEventRsvpStatus.NOT_GOING) },
                                            label = { Text("Can't go", maxLines = 1, softWrap = false) }
                                        )
                                    }
                                }
                            }

                            if (isHost && !isCancelled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            cancelSubmitError = null
                                            cancelTarget = event
                                        },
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
            submitError = createSubmitError,
            onClearError = { createSubmitError = null },
            onDismiss = {
                if (!working) {
                    showCreateDialog = false
                    createSubmitError = null
                }
            },
            onCreate = { title, description, location, isOnline, startsAtRaw, visibility ->
                scope.launch {
                    working = true
                    createSubmitError = null
                    statusBanner = null
                    try {
                        val parsedStart = parseNexoEventDateTimeInput(startsAtRaw)
                        if (parsedStart == null) {
                            createSubmitError = "Enter start date & time as YYYY-MM-DD HH:mm."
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
                            createSubmitError = null
                            statusBanner = "Event created! You're marked as Going."
                            if (selectedFilter != NexoEventsFilter.UPCOMING) {
                                selectedFilter = NexoEventsFilter.UPCOMING
                            } else {
                                requestRefresh()
                            }
                        }.onFailure { err ->
                            createSubmitError = err.message ?: "Event could not be created."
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
            onDismiss = {
                if (!working) {
                    cancelTarget = null
                    cancelSubmitError = null
                }
            },
            title = "Cancel event?",
            message = "Guests will see \"${target.title}\" marked as cancelled and can no longer RSVP.",
            confirmLabel = "Cancel event",
            dismissLabel = "Keep event",
            destructive = true,
            loading = working,
            errorMessage = cancelSubmitError,
            onConfirm = {
                scope.launch {
                    working = true
                    cancelSubmitError = null
                    try {
                        EventsRepository.cancelEvent(target.eventId)
                            .onSuccess {
                                cancelTarget = null
                                cancelSubmitError = null
                                statusBanner = "Event cancelled."
                                requestRefresh()
                            }
                            .onFailure { err ->
                                cancelSubmitError = err.message ?: "Event could not be cancelled."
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
    submitError: String?,
    onClearError: () -> Unit,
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
    val quickPresetFormatter = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
    }
    val defaultStart = remember {
        LocalDateTime.now()
            .plusDays(1)
            .withHour(18)
            .withMinute(0)
            .format(quickPresetFormatter)
    }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var isOnline by rememberSaveable { mutableStateOf(false) }
    var location by rememberSaveable { mutableStateOf("") }
    var startsAtText by rememberSaveable { mutableStateOf(defaultStart) }
    var visibility by rememberSaveable { mutableStateOf(NexoEventVisibility.FRIENDS) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: submitError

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
                displayedError?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                NexoOutlinedTextField(
                    value = title,
                    onValueChange = {
                        if (it.length <= 120) {
                            localError = null
                            onClearError()
                            title = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Event name") }
                )
                NexoOutlinedTextField(
                    value = startsAtText,
                    onValueChange = {
                        localError = null
                        onClearError()
                        startsAtText = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Starts (YYYY-MM-DD HH:mm)") }
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        AssistChip(
                            onClick = {
                                localError = null
                                onClearError()
                                startsAtText = computeNexoTonightEventPreset().format(quickPresetFormatter)
                            },
                            label = { Text("Tonight") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                localError = null
                                onClearError()
                                startsAtText = LocalDateTime.now()
                                    .plusDays(1).withHour(18).withMinute(0)
                                    .format(quickPresetFormatter)
                            },
                            label = { Text("Tomorrow") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                localError = null
                                onClearError()
                                startsAtText = LocalDateTime.now()
                                    .plusDays(7).withHour(11).withMinute(0)
                                    .format(quickPresetFormatter)
                            },
                            label = { Text("Next week") }
                        )
                    }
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
