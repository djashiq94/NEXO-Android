package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.style.TextAlign
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoDesignSystemUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sharedActionControlsFollowForwardAndReverseKeyboardFocusOrder() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                val initialFocusRequester = remember { FocusRequester() }
                LaunchedEffect(initialFocusRequester) {
                    initialFocusRequester.requestFocus()
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoTextActionButton(
                        text = "First action",
                        modifier = Modifier.focusRequester(initialFocusRequester),
                        onClick = {}
                    )
                    NexoSettingsItem(
                        icon = Icons.Default.Edit,
                        title = "Privacy settings",
                        description = "Manage who can see your profile.",
                        onClick = {}
                    )
                    NexoPrimaryButton(
                        text = "Third action",
                        onClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val first = composeRule.onNodeWithText("First action")
        val settings = composeRule.onNodeWithText("Privacy settings")
        val third = composeRule.onNodeWithText("Third action")

        first.assertIsFocused()
        first.performKeyInput { pressKey(Key.Tab) }
        settings.assertIsFocused()
        settings.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Open Privacy settings",
            settings.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )

        settings.performKeyInput { pressKey(Key.Tab) }
        third.assertIsFocused()
        third.performKeyInput {
            withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) }
        }
        settings.assertIsFocused()
    }

    @Test
    fun chatStickerPickerButtonExposesActionLabelAndCallback() {
        var opened = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStickerPickerAction(
                    enabled = true,
                    onClick = { opened = true }
                )
            }
        }

        val button = composeRule.onNodeWithContentDescription("Open sticker picker")
        button.assertIsDisplayed()
        button.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        button.performClick()
        assertTrue(opened)
    }

    @Test
    fun sharedTextLinkExposesLabelledButtonAction() {
        var opened = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoTextLink(
                    text = "View Terms & Conditions",
                    actionLabel = "Open Terms & Conditions",
                    onClick = { opened = true }
                )
            }
        }
        val link = composeRule.onNodeWithText("View Terms & Conditions")
        link.assertIsDisplayed()
        link.assertWidthIsAtLeast(48.dp)
        link.assertHeightIsAtLeast(48.dp)
        link.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Open Terms & Conditions",
            link.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        link.performClick()
        assertTrue(opened)
    }

    @Test
    fun sharedRadioOptionIsOneSelectableAction() {
        var selected = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoRadioOption(
                    title = "Email verification",
                    supportingText = "member@example.com",
                    selected = selected,
                    onClick = { selected = true }
                )
            }
        }
        val option = composeRule.onNodeWithText("Email verification")
        option.assertIsDisplayed()
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        option.performClick()
        assertTrue(selected)
    }

    @Test
    fun countryOptionExposesOneLabelledButtonAction() {
        var selected = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoCountryOption(
                    name = "New Zealand",
                    region = "NZ",
                    callingCode = "+64",
                    onSelect = { selected = true }
                )
            }
        }
        val option = composeRule.onNodeWithText("New Zealand")
        option.assertIsDisplayed()
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Select New Zealand",
            option.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        option.performClick()
        assertTrue(selected)
    }

    @Test
    fun avatarUsesInitialsWhenNoPrivatePhotoIsAvailable() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAvatar(
                    imageUrl = null,
                    displayName = "Ashiqur Rahman",
                    modifier = Modifier.testTag("member-avatar"),
                    size = NexoSpacing.xxl
                )
            }
        }

        composeRule.onNodeWithText("AR").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ashiqur Rahman").assertIsDisplayed()
        composeRule.onNodeWithTag("member-avatar").assertIsDisplayed()
    }

    @Test
    fun avatarFallbackIconAnnouncesMemberName() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAvatar(
                    imageUrl = null,
                    displayName = "Morgan Lee",
                    fallbackIcon = Icons.Default.Edit
                )
            }
        }

        composeRule.onNodeWithContentDescription("Morgan Lee").assertIsDisplayed()
    }

    @Test
    fun explicitAvatarAccessibilityLabelIsTrimmedAndOverridesDisplayName() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAvatar(
                    imageUrl = null,
                    displayName = "Morgan Lee",
                    contentDescription = "  Member profile photo  "
                )
            }
        }

        composeRule.onNodeWithContentDescription("Member profile photo").assertIsDisplayed()
    }

    @Test
    fun blankAvatarNameUsesNonEmptyAccessibleFallback() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAvatar(
                    imageUrl = null,
                    displayName = " "
                )
            }
        }

        composeRule.onNodeWithContentDescription("NEXO member").assertIsDisplayed()
        composeRule.onNodeWithText("N").assertIsDisplayed()
    }

    @Test
    fun mediaLoadingPlaceholderExposesAccessibleProgressDescription() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.size(180.dp),
                    description = "Loading video in viewer",
                    containerColor = androidx.compose.ui.graphics.Color.Black,
                    indicatorColor = androidx.compose.ui.graphics.Color.White,
                    message = "Loading video…",
                    messageColor = androidx.compose.ui.graphics.Color.White
                )
            }
        }

        composeRule.onNodeWithContentDescription("Loading video in viewer")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Loading video…").assertIsDisplayed()
    }

    @Test
    fun sharedLinearProgressExposesAccessibleTaskDescription() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoLinearProgressIndicator(
                    description = "Loading post media",
                    modifier = Modifier.testTag("shared-linear-progress")
                )
            }
        }

        composeRule.onNodeWithContentDescription("Loading post media")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("shared-linear-progress")
            .assertIsDisplayed()
    }

    @Test
    fun sharedLoadingStateKeepsItsMessageVisible() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoLoadingState(
                    message = "Restoring your NEXO session...",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        composeRule.onNodeWithText("Restoring your NEXO session...")
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Restoring your NEXO session...")
            .assertIsDisplayed()
    }

    @Test
    fun inlineProgressIndicatorExposesAccessibleInPlaceTask() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoInlineProgressIndicator(
                    description = "Updating member relationship",
                    modifier = Modifier.testTag("inline-progress")
                )
            }
        }

        composeRule.onNodeWithContentDescription("Updating member relationship")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("inline-progress").assertIsDisplayed()
    }

    @Test
    fun sharedActionButtonsAnnounceLoadingStateToAccessibilityServices() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                androidx.compose.foundation.layout.Column {
                    NexoPrimaryButton(text = "Continue", onClick = {}, loading = true)
                    NexoOutlinedActionButton(text = "Save", onClick = {}, loading = true)
                    NexoTextActionButton(text = "Mark all read", onClick = {}, loading = true)
                }
            }
        }

        composeRule.onNodeWithText("Continue")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading"))
        composeRule.onNodeWithText("Save")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading"))
        composeRule.onNodeWithText("Mark all read")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading"))
    }

    @Test
    fun sharedPrimaryActionRemainsReachableAtTwoHundredPercentFontScale() {
        var clicked = false

        composeRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = 2f
                )
            ) {
                NexoTheme(darkMode = false) {
                    NexoPrimaryButton(
                        text = "Publish story",
                        onClick = { clicked = true }
                    )
                }
            }
        }

        val action = composeRule.onNodeWithText("Publish story")
        action.assertIsDisplayed()
        action.assertHasClickAction()
        action.performClick()
        composeRule.runOnIdle {
            assertTrue(clicked)
        }
    }

    @Test
    fun primaryButtonCannotBePressedWhileLoading() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoPrimaryButton(
                    text = "Continue",
                    onClick = {},
                    loading = true
                )
            }
        }

        composeRule.onNodeWithText("Continue")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun outlinedButtonCannotBePressedWhileLoading() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOutlinedActionButton(
                    text = "Loading action",
                    onClick = {},
                    loading = true,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = NexoSpacing.xs,
                        vertical = NexoSpacing.xxs
                    )
                )
            }
        }

        composeRule.onNodeWithText("Loading action")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun outlinedButtonPreservesCustomContentAndDisabledState() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOutlinedButton(
                    onClick = {},
                    enabled = false
                ) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.material3.Text("Saved account")
                        androidx.compose.material3.Text("member@example.test")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Saved account")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithText("member@example.test").assertIsDisplayed()
    }

    @Test
    fun sharedTextButtonPreservesItsFullContentSlotAndDisabledState() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoTextButton(
                    onClick = {},
                    enabled = false,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = NexoSpacing.xs,
                        vertical = NexoSpacing.xxs
                    )
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Shared text action icon")
                    androidx.compose.material3.Text("Shared text action")
                }
            }
        }

        composeRule.onNodeWithContentDescription("Shared text action icon").assertIsDisplayed()
        composeRule.onNodeWithText("Shared text action")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun textActionButtonCannotBePressedWhileLoading() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoTextActionButton(
                    text = "Mark all read",
                    onClick = {},
                    loading = true
                )
            }
        }

        composeRule.onNodeWithText("Mark all read")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun headlineAndLabelRolesUseApprovedNexoTypeScale() {
        var headlineSmallSize = 0f
        var labelMediumSize = 0f
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                headlineSmallSize = MaterialTheme.typography.headlineSmall.fontSize.value
                labelMediumSize = MaterialTheme.typography.labelMedium.fontSize.value
            }
        }

        composeRule.runOnIdle {
            assertEquals(20f, headlineSmallSize, 0.01f)
            assertEquals(12f, labelMediumSize, 0.01f)
        }
    }

    @Test
    fun sharedOutlinedTextFieldUsesThemeAcceptsInputAndKeepsTrailingAction() {
        lateinit var enteredValue: androidx.compose.runtime.MutableState<String>
        var trailingActionCount = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                enteredValue = remember { androidx.compose.runtime.mutableStateOf("") }
                NexoOutlinedTextField(
                    value = enteredValue.value,
                    onValueChange = { enteredValue.value = it },
                    modifier = Modifier.testTag("shared-outlined-field"),
                    label = { androidx.compose.material3.Text("NEXO form field") },
                    trailingIcon = {
                        NexoTextButton(onClick = { trailingActionCount++ }) {
                            androidx.compose.material3.Text("Clear input")
                        }
                    },
                    singleLine = true
                )
            }
        }

        composeRule.onNodeWithText("NEXO form field").assertIsDisplayed()
        composeRule.onNodeWithTag("shared-outlined-field").performTextInput("NEXO")
        composeRule.runOnIdle {
            assertEquals("NEXO", enteredValue.value)
        }
        composeRule.onNodeWithText("Clear input").performClick()
        composeRule.runOnIdle {
            assertEquals(1, trailingActionCount)
        }
    }


    @Test
    fun sharedOutlinedTextFieldAcceptsProgrammaticFocusAndKeyboardInput() {
        lateinit var enteredValue: androidx.compose.runtime.MutableState<String>
        val focusRequester = FocusRequester()
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                enteredValue = remember { androidx.compose.runtime.mutableStateOf("") }
                LaunchedEffect(focusRequester) {
                    focusRequester.requestFocus()
                }
                NexoOutlinedTextField(
                    value = enteredValue.value,
                    onValueChange = { enteredValue.value = it },
                    modifier = Modifier
                        .testTag("focusable-shared-field")
                        .focusRequester(focusRequester),
                    label = { androidx.compose.material3.Text("Focusable NEXO field") },
                    singleLine = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focusable-shared-field").assertIsFocused()
        composeRule.onNodeWithTag("focusable-shared-field").performTextInput("focused input")
        composeRule.runOnIdle {
            assertEquals("focused input", enteredValue.value)
        }
    }

    @Test
    fun sharedOutlinedTextFieldForwardsDoneImeAction() {
        var doneInvoked = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOutlinedTextField(
                    value = "",
                    onValueChange = {},
                    modifier = Modifier.testTag("ime-action-field"),
                    label = { androidx.compose.material3.Text("IME action field") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done
                    ),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onDone = { doneInvoked = true }
                    ),
                    singleLine = true
                )
            }
        }

        composeRule.onNodeWithTag("ime-action-field").performClick()
        composeRule.onNodeWithTag("ime-action-field").performImeAction()
        composeRule.runOnIdle {
            assertTrue(doneInvoked)
        }
    }

    @Test
    fun sharedAlertDialogRendersContentAndKeepsConfirmAction() {
        var confirmed = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAlertDialog(
                    onDismissRequest = {},
                    title = { androidx.compose.material3.Text("NEXO shared dialog") },
                    text = { androidx.compose.material3.Text("Dialog content remains visible.") },
                    confirmButton = {
                        NexoTextButton(onClick = { confirmed = true }) {
                            androidx.compose.material3.Text("Confirm dialog")
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithText("NEXO shared dialog")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithText("Dialog content remains visible.").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm dialog").performClick()
        composeRule.runOnIdle { assertTrue(confirmed) }
    }


    @Test
    fun sharedActionButtonsMeetFortyEightDpMinimumTouchTargets() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                androidx.compose.foundation.layout.Column {
                    NexoPrimaryButton(
                        text = "Primary touch target",
                        onClick = {},
                        modifier = Modifier.testTag("primary-touch-target")
                    )
                    NexoOutlinedActionButton(
                        text = "Outlined touch target",
                        onClick = {},
                        modifier = Modifier.testTag("outlined-touch-target")
                    )
                    NexoOutlinedButton(
                        onClick = {},
                        modifier = Modifier.testTag("custom-outlined-touch-target")
                    ) {
                        androidx.compose.material3.Text("Custom outlined")
                    }
                    NexoTextButton(
                        onClick = {},
                        modifier = Modifier.testTag("text-touch-target")
                    ) {
                        androidx.compose.material3.Text("Text action")
                    }
                    NexoTextActionButton(
                        text = "Inline text action",
                        onClick = {},
                        modifier = Modifier.testTag("inline-text-touch-target")
                    )
                    NexoIconActionButton(
                        image = Icons.Default.Edit,
                        contentDescription = "Edit member",
                        onClick = {},
                        modifier = Modifier.testTag("icon-touch-target")
                    )
                }
            }
        }

        listOf(
            "primary-touch-target",
            "outlined-touch-target",
            "custom-outlined-touch-target",
            "text-touch-target",
            "inline-text-touch-target",
            "icon-touch-target"
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithTag("icon-touch-target")
            .assertWidthIsAtLeast(48.dp)
    }


    @Test
    fun sharedOutlinedTextFieldRemainsUsableAtTwoHundredPercentFontScale() {
        lateinit var enteredValue: androidx.compose.runtime.MutableState<String>
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 2f
                )
            ) {
                NexoTheme(darkMode = false) {
                    enteredValue = remember { androidx.compose.runtime.mutableStateOf("") }
                    NexoOutlinedTextField(
                        value = enteredValue.value,
                        onValueChange = { enteredValue.value = it },
                        modifier = Modifier.fillMaxWidth().testTag("large-font-shared-field"),
                        label = { androidx.compose.material3.Text("Account email") },
                        supportingText = {
                            androidx.compose.material3.Text("Use the email linked to this NEXO account.")
                        },
                        singleLine = true
                    )
                }
            }
        }

        val field = composeRule.onNodeWithTag("large-font-shared-field")
        field.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        field.performTextInput("member@example.test")
        composeRule.runOnIdle {
            assertEquals("member@example.test", enteredValue.value)
        }
    }


    @Test
    fun sharedSurfaceCardRendersContentInLightAndDarkThemes() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoSurfaceCard {
                    androidx.compose.material3.Text("Light NEXO surface")
                }
            }
        }
        composeRule.onNodeWithText("Light NEXO surface").assertIsDisplayed()

        composeRule.setContent {
            NexoTheme(darkMode = true) {
                NexoSurfaceCard {
                    androidx.compose.material3.Text("Dark NEXO surface")
                }
            }
        }
        composeRule.onNodeWithText("Dark NEXO surface").assertIsDisplayed()
    }

    @Test
    fun emptyStateTitleExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoEmptyState(
                    title = "No groups yet",
                    message = "Create a group to get started."
                )
            }
        }

        composeRule.onNodeWithText("No groups yet")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun compactEmptyStateSupportsListItemLayoutAndOverrides() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoEmptyState(
                    title = "No feed posts",
                    message = "New posts will appear here.",
                    modifier = Modifier.testTag("compact-empty-state"),
                    titleStyle = MaterialTheme.typography.bodyMedium,
                    expandToFill = false,
                    titleWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            }
        }

        composeRule.onNodeWithTag("compact-empty-state").assertIsDisplayed()
        composeRule.onNodeWithText("No feed posts")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("New posts will appear here.").assertIsDisplayed()
    }

    @Test
    fun pageHeadingTextExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoHeadingText(
                    text = "Accessible page heading",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }

        composeRule.onNodeWithText("Accessible page heading")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun discoverScreenExposesPageAndSectionHeadings() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() }
                )
            }
        }

        composeRule.onNodeWithText("Discover NEXO")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("Incoming Friend Requests")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("Find People")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun discoverChannelSearchHeadingExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() }
                )
            }
        }

        composeRule.onNodeWithText("Public Channels").performClick()
        composeRule.onNodeWithText("Discover Public Channels")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun homeStoriesStripTitleExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoriesStrip(
                    stories = emptyList(),
                    currentUserId = null,
                    loading = false,
                    onCreateStory = {},
                    onOpenStories = {}
                )
            }
        }

        composeRule.onNodeWithText("Stories")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun mfaCheckFailureTitleExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMfaCheckFailedScreen(
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithText("We couldn't verify your security status")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }

    @Test
    fun sectionHeaderTitleExposesHeadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoSectionHeader(
                    title = "Privacy settings",
                    subtitle = "Choose who can see your profile."
                )
            }
        }

        composeRule.onNodeWithText("Privacy settings")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("Choose who can see your profile.").assertIsDisplayed()
    }

    @Test
    fun emptyStateKeepsTitleAndExplanationAccessible() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoEmptyState(
                    title = "No groups yet",
                    message = "Create a group to get started."
                )
            }
        }

        composeRule.onNodeWithText("No groups yet").assertIsDisplayed()
        composeRule.onNodeWithText("Create a group to get started.")
            .assertIsDisplayed()
    }

    @Test
    fun primaryButtonPreservesLeadingIconAndLabel() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoPrimaryButton(
                    text = "Edit profile",
                    onClick = {},
                    leadingIcon = {
                        Icon(Icons.Default.Edit, contentDescription = "Edit profile icon")
                    }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit profile icon").assertIsDisplayed()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
    }

    @Test
    fun outlinedButtonPreservesLeadingIconAndLabel() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOutlinedActionButton(
                    text = "Create post",
                    onClick = {},
                    leadingIcon = {
                        Icon(Icons.Default.Edit, contentDescription = "Create post icon")
                    }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Create post icon").assertIsDisplayed()
        composeRule.onNodeWithText("Create post").assertIsDisplayed()
    }

    @Test
    fun iconActionButtonRequiresAndExposesItsAccessibilityLabel() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoIconActionButton(
                    image = Icons.Default.Edit,
                    contentDescription = "Edit profile action",
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Edit profile action")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun iconActionButtonShowsUnreadBadgeWithoutLosingAccessibleCount() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoIconActionButton(
                    image = Icons.Default.Chat,
                    contentDescription = "Messages, 125 unread",
                    onClick = {},
                    badgeLabel = "99+"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Messages, 125 unread").assertIsDisplayed()
        composeRule.onNodeWithText("99+", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun iconActionButtonExposesLoadingStateAndDisablesDuplicateAction() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoIconActionButton(
                    image = Icons.Default.Edit,
                    contentDescription = "Send message",
                    onClick = {},
                    loading = true,
                    loadingDescription = "Sending message"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Send message")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Sending message"))
        composeRule.onNodeWithContentDescription("Sending message", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun responsiveWidthKeepsOuterSurfaceAndCentersBoundedContent() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .requiredWidth(1000.dp)
                        .nexoResponsiveWidth(maxWidth = 600.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("responsive-inner-content")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("responsive-inner-content")
            .assertWidthIsEqualTo(600.dp)
    }

    @Test
    fun adaptiveTwoPaneRendersPrimaryAndSecondaryContent() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAdaptiveTwoPane(
                    primary = { androidx.compose.material3.Text("Profile timeline") },
                    secondary = { androidx.compose.material3.Text("Featured profile content") }
                )
            }
        }

        composeRule.onNodeWithText("Profile timeline").assertIsDisplayed()
        composeRule.onNodeWithText("Featured profile content").assertIsDisplayed()
    }

    @Test
    fun postSkeletonExposesAccessibleLoadingState() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoPostCardSkeleton(description = "Loading home feed post")
            }
        }

        composeRule.onNodeWithContentDescription("Loading home feed post").assertIsDisplayed()
    }

    @Test
    fun listRowSkeletonExposesAccessibleLoadingSemantics() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoListRowSkeleton(description = "Loading conversations")
            }
        }

        composeRule.onNodeWithContentDescription("Loading conversations").assertIsDisplayed()
    }

    @Test
    fun mediaLoadingPlaceholderExposesAccessibleProgress() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.size(120.dp),
                    description = "Loading profile media"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Loading profile media").assertIsDisplayed()
    }

    @Test
    fun confirmationDialogRunsItsConfirmedAction() {
        var confirmed = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoConfirmationDialog(
                    visible = true,
                    onDismiss = {},
                    title = "Delete item?",
                    message = "This action cannot be undone.",
                    confirmLabel = "Delete item",
                    destructive = true,
                    onConfirm = { confirmed = true }
                )
            }
        }

        composeRule.onNodeWithText("Delete item").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun confirmationDialogLocksConfirmAndCancelWhileLoading() {
        var confirmed = false
        var dismissed = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoConfirmationDialog(
                    visible = true,
                    onDismiss = { dismissed = true },
                    title = "Leave group?",
                    message = "Your membership will end.",
                    confirmLabel = "Leave group",
                    dismissLabel = "Cancel",
                    destructive = true,
                    loading = true,
                    onConfirm = { confirmed = true }
                )
            }
        }

        val confirmAction = composeRule.onNodeWithText("Leave group")
        val dismissAction = composeRule.onNodeWithText("Cancel")
        composeRule.onNodeWithText("Leave group?").assertIsDisplayed()
        confirmAction.assertIsNotEnabled()
        confirmAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        confirmAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Loading")
        )
        dismissAction.assertIsNotEnabled()
        dismissAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertTrue(!confirmed)
        assertTrue(!dismissed)
    }

    @Test
    fun confirmationDialogIsAbsentWhenNotVisible() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoConfirmationDialog(
                    visible = false,
                    onDismiss = {},
                    title = "Hidden confirmation",
                    message = "This should not appear.",
                    onConfirm = {}
                )
            }
        }

        composeRule.onNodeWithText("Hidden confirmation").assertDoesNotExist()
    }

    @Test
    fun sharedErrorStateRetryActionRuns() {
        var retried = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoErrorState(
                    message = "Unable to load this section.",
                    onRetry = { retried = true }
                )
            }
        }

        composeRule.onNodeWithText("Unable to load this section.").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertTrue(retried)
    }

    @Test
    fun sharedErrorStateAnnouncesMessageAsPoliteLiveRegion() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoErrorState(
                    message = "Unable to load the profile. Try again.",
                    onRetry = {}
                )
            }
        }

        composeRule.onNodeWithText("Unable to load the profile. Try again.")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
    }

    @Test
    fun snackbarHostDisplaysSharedAppMessage() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                val hostState = remember { SnackbarHostState() }
                LaunchedEffect(hostState) {
                    hostState.showSnackbar("Shared NEXO snackbar")
                }
                NexoSnackbarHost(hostState = hostState)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Shared NEXO snackbar").assertIsDisplayed()
        composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        ).assertIsDisplayed()
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        ).assertIsDisplayed()
    }


    @Test
    fun bodyTextRespondsToSystemFontScaling() {
        var defaultHeight = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    androidx.compose.material3.Text(
                        "Accessible scalable text",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("font-scale-sample")
                    )
                }
            }
        }
        composeRule.waitForIdle()
        defaultHeight = composeRule.onNodeWithTag("font-scale-sample")
            .fetchSemanticsNode().size.height

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    androidx.compose.material3.Text(
                        "Accessible scalable text",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("font-scale-sample")
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val enlargedHeight = composeRule.onNodeWithTag("font-scale-sample")
            .fetchSemanticsNode().size.height

        assertTrue("Text height should increase at 200% font scale", enlargedHeight > defaultHeight)
    }


    @Test
    fun adaptiveTwoPaneUsesBookHingeBoundaryAndKeepsFlatLayoutStacked() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                CompositionLocalProvider(
                    LocalNexoFoldLayoutInfo provides NexoFoldLayoutInfo(
                        posture = NexoFoldPosture.BOOK,
                        isSeparating = true,
                        hingeWidth = 24.dp
                    )
                ) {
                    Box(Modifier.requiredWidth(560.dp)) {
                        NexoAdaptiveTwoPane(
                            modifier = Modifier.requiredWidth(560.dp),
                            primary = { Box(Modifier.size(20.dp).testTag("book-primary")) },
                            secondary = { Box(Modifier.size(20.dp).testTag("book-secondary")) }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bookPrimary = composeRule.onNodeWithTag("book-primary").fetchSemanticsNode().boundsInRoot
        val bookSecondary = composeRule.onNodeWithTag("book-secondary").fetchSemanticsNode().boundsInRoot
        assertTrue("At the 560dp book breakpoint, the secondary pane should be to the right", bookSecondary.left > bookPrimary.left)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                CompositionLocalProvider(LocalNexoFoldLayoutInfo provides NexoFoldLayoutInfo()) {
                    Box(Modifier.requiredWidth(560.dp)) {
                        NexoAdaptiveTwoPane(
                            modifier = Modifier.requiredWidth(560.dp),
                            primary = { Box(Modifier.size(20.dp).testTag("flat-primary")) },
                            secondary = { Box(Modifier.size(20.dp).testTag("flat-secondary")) }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val flatPrimary = composeRule.onNodeWithTag("flat-primary").fetchSemanticsNode().boundsInRoot
        val flatSecondary = composeRule.onNodeWithTag("flat-secondary").fetchSemanticsNode().boundsInRoot
        assertTrue("A 560dp flat layout should remain stacked", flatPrimary.top > flatSecondary.top)
    }

    @Test
    fun sharedInlineErrorSupportsCustomSurfaceColorAndAlignmentWithoutLosingAnnouncement() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoInlineError(
                    message = "Profile could not be loaded.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
            }
        }

        val error = composeRule.onNodeWithText("Profile could not be loaded.")
        error.assertIsDisplayed()
        error.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
        )
    }

    @Test
    fun sharedInlineErrorIsAnnouncedAsPoliteLiveRegion() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoInlineError("The update could not be saved.")
            }
        }

        composeRule.onNodeWithText("The update could not be saved.")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
    }

}
