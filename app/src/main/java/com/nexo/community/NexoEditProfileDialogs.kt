package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val FbEditBlue = Color(0xFF0866FF)

internal sealed interface NexoEditSectionModal {
    data object Bio : NexoEditSectionModal
    data object PinnedDetails : NexoEditSectionModal
    data object Category : NexoEditSectionModal
    data object BasicIdentity : NexoEditSectionModal
    data object City : NexoEditSectionModal
    data object Hometown : NexoEditSectionModal
    data object Birthday : NexoEditSectionModal
    data object Relationship : NexoEditSectionModal
    data object Family : NexoEditSectionModal
    data object Gender : NexoEditSectionModal
    data object Languages : NexoEditSectionModal
    data object LinksHub : NexoEditSectionModal
    data object Offer : NexoEditSectionModal
    data object EducationTypeChooser : NexoEditSectionModal
    data object Hobbies : NexoEditSectionModal
    data class Interest(val key: String, val title: String) : NexoEditSectionModal
    data object Phone : NexoEditSectionModal
    data object ContactEmail : NexoEditSectionModal
}

@Composable
internal fun AudiencePickerChips(
    selectedVisibility: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Audience",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("public", "Public", Icons.Default.Public),
                Triple("friends", "Your friends", Icons.Default.People),
                Triple("only_me", "Only me", Icons.Default.Lock)
            ).forEach { (key, label, icon) ->
                FilterChip(
                    selected = selectedVisibility.equals(key, ignoreCase = true),
                    onClick = { onSelect(key) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditProfileSectionModalDialog(
    modal: NexoEditSectionModal,
    profile: NexoProfile,
    privateInfo: NexoPrivateInfo,
    privacy: NexoProfilePrivacy,
    aboutDetails: NexoProfileAboutDetails,
    links: List<NexoProfileLink>,
    experienceItems: List<NexoProfileExperienceItem>,
    onDismiss: () -> Unit,
    onProfileSaved: (NexoProfile) -> Unit,
    onPrivateInfoSaved: (NexoPrivateInfo) -> Unit,
    onPrivacySaved: (NexoProfilePrivacy) -> Unit,
    onAboutSaved: (NexoProfileAboutDetails) -> Unit,
    onOpenLinkEditor: (NexoProfileLink?) -> Unit,
    onOpenExperienceEditor: (String, NexoProfileExperienceItem?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember(modal) { mutableStateOf(false) }
    var error by remember(modal) { mutableStateOf<String?>(null) }

    when (modal) {
        NexoEditSectionModal.Bio -> {
            var draft by remember { mutableStateOf(profile.bio.orEmpty()) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Edit bio") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoOutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 500) draft = it },
                            label = { Text("Describe yourself") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("${draft.length}/500", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val saved = ProfileRepository.saveProfile(
                                        NexoProfileUpdate(
                                            firstName = profile.firstName,
                                            lastName = profile.lastName,
                                            username = profile.username,
                                            bio = draft.trim().ifBlank { null },
                                            city = profile.city,
                                            hometown = profile.hometown
                                        )
                                    )
                                    onProfileSaved(saved)
                                    onDismiss()
                                } catch (c: CancellationException) { throw c }
                                catch (e: Exception) { error = e.message ?: "Unable to save bio." }
                                finally { busy = false }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.PinnedDetails -> {
            val candidates = remember(profile, experienceItems, aboutDetails) {
                buildList {
                    experienceItems.forEach { exp ->
                        val label = when {
                            exp.entryType == "work" && !exp.roleOrDegree.isNullOrBlank() -> "${exp.roleOrDegree} at ${exp.organization}"
                            exp.entryType == "work" -> exp.organization
                            isHighSchoolItem(exp) -> "Went to ${exp.organization}"
                            else -> "Studied at ${exp.organization}"
                        }
                        if (label.isNotBlank()) add(label)
                    }
                    profile.city?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Lives in $it") }
                    profile.hometown?.trim()?.takeIf { it.isNotEmpty() }?.let { add("From $it") }
                    if (aboutDetails.relationshipStatus.isNotBlank()) {
                        add(formatRelationshipSummary(aboutDetails.relationshipStatus, aboutDetails.relationshipPartner))
                    }
                }.distinct()
            }
            var selected by remember {
                mutableStateOf(
                    aboutDetails.pinnedDetailKeys.ifEmpty { candidates.take(5) }.toSet()
                )
            }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Pinned details") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Choose details to highlight in your Intro.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (candidates.isEmpty()) {
                            Text("Add Work, Education, City, or Hometown below first.")
                        } else {
                            candidates.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selected = if (item in selected) selected - item else selected + item
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item in selected,
                                        onCheckedChange = { checked ->
                                            selected = if (checked) selected + item else selected - item
                                        }
                                    )
                                    Text(item, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(pinnedDetailKeys = selected.toList().take(12))
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save pinned details." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Category -> {
            var categoryDraft by remember { mutableStateOf(aboutDetails.category) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Profile category") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexoOutlinedTextField(
                            value = categoryDraft,
                            onValueChange = { if (it.length <= 80) categoryDraft = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexoProfileCategoryPresets.forEach { preset ->
                                FilterChip(
                                    selected = categoryDraft.equals(preset, ignoreCase = true),
                                    onClick = { categoryDraft = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(category = categoryDraft.trim())
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save category." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.BasicIdentity -> {
            var fName by remember { mutableStateOf(profile.firstName) }
            var lName by remember { mutableStateOf(profile.lastName) }
            var uname by remember { mutableStateOf(profile.username) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Edit name & username") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoOutlinedTextField(value = fName, onValueChange = { fName = it }, label = { Text("First Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        NexoOutlinedTextField(value = lName, onValueChange = { lName = it }, label = { Text("Last Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        NexoOutlinedTextField(
                            value = uname,
                            onValueChange = { uname = it.lowercase() },
                            label = { Text("Username") },
                            supportingText = { Text("4–20 characters: lowercase letters, numbers, dots, underscores") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            val cleanF = fName.trim()
                            val cleanL = lName.trim()
                            val cleanU = uname.trim().lowercase()
                            when {
                                cleanF.isBlank() || cleanL.isBlank() -> error = "First name and last name are required."
                                !cleanF.matches(Regex("^[A-Za-z][A-Za-z '-]*$")) -> error = "Please enter a valid first name."
                                !cleanL.matches(Regex("^[A-Za-z][A-Za-z '-]*$")) -> error = "Please enter a valid last name."
                                !cleanU.matches(Regex("^[a-z0-9._]{4,20}$")) -> error = "Username must be 4–20 valid characters."
                                else -> scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        val saved = ProfileRepository.saveProfile(
                                            NexoProfileUpdate(
                                                firstName = cleanF,
                                                lastName = cleanL,
                                                username = cleanU,
                                                bio = profile.bio,
                                                city = profile.city,
                                                hometown = profile.hometown
                                            )
                                        )
                                        onProfileSaved(saved)
                                        onDismiss()
                                    } catch (c: CancellationException) { throw c }
                                    catch (e: Exception) { error = e.message ?: "Unable to update profile." }
                                    finally { busy = false }
                                }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.City, NexoEditSectionModal.Hometown -> {
            val isCity = modal == NexoEditSectionModal.City
            var valueDraft by remember { mutableStateOf(if (isCity) profile.city.orEmpty() else profile.hometown.orEmpty()) }
            var visibility by remember { mutableStateOf(if (isCity) aboutDetails.cityVisibility else aboutDetails.hometownVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text(if (isCity) "Current city" else "Hometown") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoOutlinedTextField(
                            value = valueDraft,
                            onValueChange = { if (it.length <= 120) valueDraft = it },
                            label = { Text(if (isCity) "City, Country" else "Hometown") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val savedProfile = ProfileRepository.saveProfile(
                                        NexoProfileUpdate(
                                            firstName = profile.firstName,
                                            lastName = profile.lastName,
                                            username = profile.username,
                                            bio = profile.bio,
                                            city = if (isCity) valueDraft.trim().ifBlank { null } else profile.city,
                                            hometown = if (!isCity) valueDraft.trim().ifBlank { null } else profile.hometown
                                        )
                                    )
                                    onProfileSaved(savedProfile)
                                    val nextAbout = if (isCity) aboutDetails.copy(cityVisibility = visibility)
                                    else aboutDetails.copy(hometownVisibility = visibility)
                                    ProfileRepository.upsertProfileAboutDetails(nextAbout)
                                        .onSuccess { onAboutSaved(it) }
                                    onDismiss()
                                } catch (c: CancellationException) { throw c }
                                catch (e: Exception) { error = e.message ?: "Unable to save location." }
                                finally { busy = false }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Birthday -> {
            var dobDraft by remember { mutableStateOf(privateInfo.dateOfBirth.orEmpty()) }
            var visibility by remember { mutableStateOf(privacy.dobVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Birthday") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoOutlinedTextField(
                            value = dobDraft,
                            onValueChange = { dobDraft = it.take(10) },
                            label = { Text("Birth date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            val cleanDob = dobDraft.trim().ifBlank { null }
                            if (cleanDob != null && !cleanDob.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) {
                                error = "Enter date in YYYY-MM-DD format."
                                return@NexoPrimaryButton
                            }
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val savedPriv = ProfileRepository.savePrivateInfo(
                                        NexoPrivateInfoUpdate(
                                            dateOfBirth = cleanDob,
                                            gender = privateInfo.gender,
                                            education = privateInfo.education,
                                            workplace = privateInfo.workplace,
                                            mobileNumber = privateInfo.mobileNumber
                                        )
                                    )
                                    onPrivateInfoSaved(savedPriv)
                                    val savedPrivacy = ProfileRepository.savePrivacySettings(
                                        NexoProfilePrivacyUpdate(
                                            profileVisibility = privacy.profileVisibility,
                                            dobVisibility = visibility,
                                            friendListVisibility = privacy.friendListVisibility,
                                            workplaceVisibility = privacy.workplaceVisibility,
                                            educationVisibility = privacy.educationVisibility,
                                            onlineStatusVisibility = privacy.onlineStatusVisibility,
                                            lastActiveVisibility = privacy.lastActiveVisibility,
                                            friendRequestPermission = privacy.friendRequestPermission,
                                            followingPermission = privacy.followingPermission,
                                            allowNameDiscovery = privacy.allowNameDiscovery,
                                            allowUsernameDiscovery = privacy.allowUsernameDiscovery,
                                            profileLocked = privacy.profileLocked,
                                            defaultPostVisibility = privacy.defaultPostVisibility,
                                            defaultStoryVisibility = privacy.defaultStoryVisibility,
                                            whoCanPostOnProfile = privacy.whoCanPostOnProfile,
                                            whoCanTagMe = privacy.whoCanTagMe,
                                            reviewProfilePostsBeforeAppearing = privacy.reviewProfilePostsBeforeAppearing,
                                            reviewTagsBeforeAppearing = privacy.reviewTagsBeforeAppearing
                                        )
                                    )
                                    onPrivacySaved(savedPrivacy)
                                    onDismiss()
                                } catch (c: CancellationException) { throw c }
                                catch (e: Exception) { error = e.message ?: "Unable to save birthday." }
                                finally { busy = false }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Relationship -> {
            var statusDraft by remember { mutableStateOf(aboutDetails.relationshipStatus) }
            var partnerDraft by remember { mutableStateOf(aboutDetails.relationshipPartner) }
            var visibility by remember { mutableStateOf(aboutDetails.relationshipVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Relationship") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexoRelationshipStatusPresets.forEach { preset ->
                                FilterChip(
                                    selected = statusDraft.equals(preset, ignoreCase = true),
                                    onClick = { statusDraft = if (statusDraft == preset) "" else preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        if (statusDraft.isNotBlank() && statusDraft != "Single" && statusDraft != "Prefer not to say") {
                            NexoOutlinedTextField(
                                value = partnerDraft,
                                onValueChange = { partnerDraft = it.take(100) },
                                label = { Text("Partner name (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(
                                        relationshipStatus = statusDraft.trim(),
                                        relationshipPartner = partnerDraft.trim(),
                                        relationshipVisibility = visibility
                                    )
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save relationship." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Family -> {
            var members by remember { mutableStateOf(aboutDetails.familyMembers) }
            var nameDraft by remember { mutableStateOf("") }
            var relationDraft by remember { mutableStateOf("Sister") }
            var visibility by remember { mutableStateOf(aboutDetails.familyVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Family members") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        members.forEachIndexed { idx, member ->
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(member.name, fontWeight = FontWeight.SemiBold)
                                        Text(member.relation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { members = members.filterIndexed { i, _ -> i != idx } }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove family member")
                                    }
                                }
                            }
                        }
                        NexoOutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(80) },
                            label = { Text("Family member name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexoOutlinedTextField(
                                value = relationDraft,
                                onValueChange = { relationDraft = it.take(40) },
                                label = { Text("Relationship") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            NexoOutlinedActionButton(
                                text = "Add",
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                onClick = {
                                    val cleanName = nameDraft.trim()
                                    if (cleanName.isNotEmpty() && members.size < 20) {
                                        members = members + NexoProfileFamilyMember(cleanName, relationDraft.trim().ifBlank { "Family" })
                                        nameDraft = ""
                                    }
                                }
                            )
                        }
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(familyMembers = members, familyVisibility = visibility)
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save family members." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Gender -> {
            var genderDraft by remember { mutableStateOf(privateInfo.gender.orEmpty()) }
            var visibility by remember { mutableStateOf(aboutDetails.genderVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Gender") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexoGenderPresets.forEach { preset ->
                                FilterChip(
                                    selected = genderDraft.equals(preset, ignoreCase = true),
                                    onClick = { genderDraft = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        NexoOutlinedTextField(
                            value = genderDraft,
                            onValueChange = { genderDraft = it.take(40) },
                            label = { Text("Custom or preferred gender") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val savedPriv = ProfileRepository.savePrivateInfo(
                                        NexoPrivateInfoUpdate(
                                            dateOfBirth = privateInfo.dateOfBirth,
                                            gender = genderDraft.trim().ifBlank { null },
                                            education = privateInfo.education,
                                            workplace = privateInfo.workplace,
                                            mobileNumber = privateInfo.mobileNumber
                                        )
                                    )
                                    onPrivateInfoSaved(savedPriv)
                                    ProfileRepository.upsertProfileAboutDetails(
                                        aboutDetails.copy(genderVisibility = visibility)
                                    ).onSuccess { onAboutSaved(it) }
                                    onDismiss()
                                } catch (c: CancellationException) { throw c }
                                catch (e: Exception) { error = e.message ?: "Unable to save gender." }
                                finally { busy = false }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Languages -> {
            var selected by remember { mutableStateOf(aboutDetails.languages) }
            var customLang by remember { mutableStateOf("") }
            var visibility by remember { mutableStateOf(aboutDetails.languagesVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Languages") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (NexoLanguagePresets + selected).distinct().forEach { lang ->
                                val isSel = lang in selected
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selected = if (isSel) selected - lang else (selected + lang).take(20) },
                                    label = { Text(lang) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexoOutlinedTextField(
                                value = customLang,
                                onValueChange = { customLang = it.take(40) },
                                label = { Text("Add another language") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            NexoOutlinedActionButton(
                                text = "Add",
                                onClick = {
                                    val clean = customLang.trim()
                                    if (clean.isNotEmpty() && clean !in selected && selected.size < 20) {
                                        selected = selected + clean
                                        customLang = ""
                                    }
                                }
                            )
                        }
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(languages = selected, languagesVisibility = visibility)
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save languages." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Hobbies -> {
            var selected by remember { mutableStateOf(aboutDetails.hobbies) }
            var customHobby by remember { mutableStateOf("") }
            var visibility by remember { mutableStateOf(aboutDetails.hobbiesVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Hobbies") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (NexoHobbyPresets + selected).distinct().forEach { hobby ->
                                val isSel = hobby in selected
                                FilterChip(
                                    selected = isSel,
                                    onClick = { selected = if (isSel) selected - hobby else (selected + hobby).take(24) },
                                    label = { Text(hobby) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexoOutlinedTextField(
                                value = customHobby,
                                onValueChange = { customHobby = it.take(40) },
                                label = { Text("Custom hobby") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            NexoOutlinedActionButton(
                                text = "Add",
                                onClick = {
                                    val clean = customHobby.trim()
                                    if (clean.isNotEmpty() && clean !in selected && selected.size < 24) {
                                        selected = selected + clean
                                        customHobby = ""
                                    }
                                }
                            )
                        }
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(hobbies = selected, hobbiesVisibility = visibility)
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save hobbies." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.LinksHub -> {
            NexoAlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Links & Social media") },
                text = {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (links.isEmpty()) {
                            Text("No links added yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            links.forEach { link ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        onDismiss()
                                        onOpenLinkEditor(link)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${link.platform} · ${formatEditProfileAudienceLabel(link.visibility)}", fontWeight = FontWeight.SemiBold)
                                            Text(link.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(Icons.Default.Edit, contentDescription = "Edit link", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Add link",
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            onDismiss()
                            onOpenLinkEditor(null)
                        }
                    )
                },
                dismissButton = { NexoTextButton(onClick = onDismiss) { Text("Close") } }
            )
        }

        NexoEditSectionModal.EducationTypeChooser -> {
            NexoAlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Add education") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoOutlinedActionButton(
                            text = "Add College / University",
                            onClick = {
                                onDismiss()
                                onOpenExperienceEditor("education", null)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        NexoOutlinedActionButton(
                            text = "Add High School",
                            onClick = {
                                onDismiss()
                                onOpenExperienceEditor("high_school", null)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Offer -> {
            var titleDraft by remember { mutableStateOf(aboutDetails.promoOfferTitle) }
            var urlDraft by remember { mutableStateOf(aboutDetails.promoOfferUrl.orEmpty()) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Promotions or affiliate links") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoOutlinedTextField(
                            value = titleDraft,
                            onValueChange = { titleDraft = it.take(140) },
                            label = { Text("Promotion title or code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        NexoOutlinedTextField(
                            value = urlDraft,
                            onValueChange = { urlDraft = it.take(500) },
                            label = { Text("Offer URL (optional, https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(
                                        promoOfferTitle = titleDraft.trim(),
                                        promoOfferUrl = urlDraft.trim().ifBlank { null }
                                    )
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save offer." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        is NexoEditSectionModal.Interest -> {
            val initialVal = remember(modal, aboutDetails) {
                when (modal.key) {
                    "music" -> aboutDetails.interestsMusic
                    "tv" -> aboutDetails.interestsTv
                    "movies" -> aboutDetails.interestsMovies
                    "games" -> aboutDetails.interestsGames
                    "sports" -> aboutDetails.interestsSports
                    else -> aboutDetails.placesLived
                }
            }
            var draft by remember(modal) { mutableStateOf(initialVal) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text(modal.title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoOutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(300) },
                            label = { Text("Separate multiple items with · or commas") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                val next = when (modal.key) {
                                    "music" -> aboutDetails.copy(interestsMusic = draft.trim())
                                    "tv" -> aboutDetails.copy(interestsTv = draft.trim())
                                    "movies" -> aboutDetails.copy(interestsMovies = draft.trim())
                                    "games" -> aboutDetails.copy(interestsGames = draft.trim())
                                    "sports" -> aboutDetails.copy(interestsSports = draft.trim())
                                    else -> aboutDetails.copy(placesLived = draft.trim())
                                }
                                ProfileRepository.upsertProfileAboutDetails(next)
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.Phone -> {
            var phoneDraft by remember { mutableStateOf(privateInfo.mobileNumber.orEmpty()) }
            var visibility by remember { mutableStateOf(aboutDetails.phoneVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Mobile number") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoOutlinedTextField(
                            value = phoneDraft,
                            onValueChange = { phoneDraft = it.take(30) },
                            label = { Text("Phone number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    val savedPriv = ProfileRepository.savePrivateInfo(
                                        NexoPrivateInfoUpdate(
                                            dateOfBirth = privateInfo.dateOfBirth,
                                            gender = privateInfo.gender,
                                            education = privateInfo.education,
                                            workplace = privateInfo.workplace,
                                            mobileNumber = phoneDraft.trim().ifBlank { null }
                                        )
                                    )
                                    onPrivateInfoSaved(savedPriv)
                                    ProfileRepository.upsertProfileAboutDetails(
                                        aboutDetails.copy(phoneVisibility = visibility)
                                    ).onSuccess { onAboutSaved(it) }
                                    onDismiss()
                                } catch (c: CancellationException) { throw c }
                                catch (e: Exception) { error = e.message ?: "Unable to save phone number." }
                                finally { busy = false }
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }

        NexoEditSectionModal.ContactEmail -> {
            var emailDraft by remember { mutableStateOf(aboutDetails.contactEmail) }
            var visibility by remember { mutableStateOf(aboutDetails.contactEmailVisibility) }
            NexoAlertDialog(
                onDismissRequest = { if (!busy) onDismiss() },
                title = { Text("Contact email") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoOutlinedTextField(
                            value = emailDraft,
                            onValueChange = { emailDraft = it.take(160) },
                            label = { Text("Email address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AudiencePickerChips(selectedVisibility = visibility, onSelect = { visibility = it })
                        error?.let { NexoInlineError(it) }
                    }
                },
                confirmButton = {
                    NexoPrimaryButton(
                        text = "Save",
                        loading = busy,
                        containerColor = FbEditBlue,
                        contentColor = Color.White,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.upsertProfileAboutDetails(
                                    aboutDetails.copy(contactEmail = emailDraft.trim(), contactEmailVisibility = visibility)
                                )
                                    .onSuccess { onAboutSaved(it); onDismiss() }
                                    .onFailure { error = it.message ?: "Unable to save email." }
                                busy = false
                            }
                        }
                    )
                },
                dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
            )
        }
    }
}
