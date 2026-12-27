    LaunchedEffect(sessionAccountSlotId, sessionSupabaseClient) {
        sessionSupabaseClient.auth.sessionStatus.collect { status ->
            when (status) {

                is SessionStatus.Authenticated -> {
                    // Fail closed while checking whether this account has opted into MFA.
                    authUiState = AuthUiState.Loading
                    try {
                        evaluateMfaGate()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (securityError: Exception) {
                        mfaRequiredFactors = emptyList()
                        authUiState = AuthUiState.SecurityCheckFailed
                        NexoDiagnostics.record(
                            "mfa_security_check_failed",
                            "reason=${securityError::class.simpleName}"
                        )
                    }

                    val authenticatedUser = status.session.user
                    val authenticatedUserId = authenticatedUser?.id
                    if (!authenticatedUserId.isNullOrBlank() && saveableUiOwnerId != authenticatedUserId) {
                        saveableUiOwnerId = authenticatedUserId
                    }
                    if (!authenticatedUserId.isNullOrBlank() && rememberedAccountId != authenticatedUserId) {
                        NexoSupabase.rememberCurrentAccount(authenticatedUserId, authenticatedUser.email, sessionAccountSlotId)
                        rememberedAccountId = authenticatedUserId
                    }

                    val accountId = MessagingRepository.currentUserId()

                    if (
                        !accountId.isNullOrBlank() &&
                        themeOwnerId != accountId
                    ) {
                        themeOwnerId = accountId

                        dark = themePreferences.getBoolean(
                            "dark_mode_$accountId",
                            systemDark
                        )
                    }

                    if (authUiState == AuthUiState.SignedIn) {
                        NexoPushManager.syncToken(context.applicationContext)
                    }

                    if (authUiState == AuthUiState.SignedIn &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !notificationPermissionRequested
                    ) {
                        notificationPermissionRequested = true

                        if (
                            context.checkSelfPermission(
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            NexoDiagnostics.record("push_notification_permission_requested", "source=authenticated_session")
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        } else {
                            NexoDiagnostics.record("push_notification_permission_already_granted")
                        }
                    }
                }

                is SessionStatus.NotAuthenticated -> {

                    rememberedAccountId = null
                    mfaRequiredFactors = emptyList()
                    authUiState = AuthUiState.SignedOut

                    themeOwnerId = null
                    saveableUiOwnerId = null
                    dark = systemDark

                    selected = NexoTab.Home
                    editingProfile = false
                    editingPrivacySettings = false
                    selectedMemberUserId = null
                    selectedConversationId = null
                    selectedConversationUserName = ""
                    selectedConversationOtherUserId = null
                    selectedConversationIsGroup = false
                                            selectedConversationIsChannel = false
                    legalDocument = null
                }

                SessionStatus.Initializing -> {
                    // Initial app startup.
                }

                is SessionStatus.RefreshFailure -> {
                    // Do not leave the app on an infinite "Restoring your NEXO session" screen.
                    // A refresh can fail transiently; if a usable local session still exists,
                    // continue into the app and let the SDK retry refresh in the background.
                    if (sessionSupabaseClient.auth.currentSessionOrNull() != null) {
                        NexoDiagnostics.record("auth_restore_refresh_failed_with_local_session")
                        try {
                            evaluateMfaGate()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (securityError: Exception) {
                            mfaRequiredFactors = emptyList()
                            authUiState = AuthUiState.SecurityCheckFailed
                            NexoDiagnostics.record(
                                "mfa_security_check_failed",
                                "reason=${securityError::class.simpleName}"
                            )
                        }
                    } else {
                        NexoDiagnostics.record("auth_restore_refresh_failed_no_local_session")
                        rememberedAccountId = null
                        mfaRequiredFactors = emptyList()
                        authUiState = AuthUiState.SignedOut
                    }
                }
            }
        }
    }