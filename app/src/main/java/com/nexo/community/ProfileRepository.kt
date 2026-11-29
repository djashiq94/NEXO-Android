
    // =====================================================
    // ACCEPT / REJECT FRIEND REQUEST
    // =====================================================

    suspend fun acceptFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "accepted"
        )
    }

    suspend fun rejectFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "rejected"
        )
    }

    suspend fun respondFriendRequest(
        requestId: String,
        decision: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(requestId.isNotBlank()) {
            "Invalid friend request ID."
        }

        require(
            decision == "accepted" || decision == "rejected"
        ) {
            "Invalid friend request decision."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_respond_friend_request",
                parameters = buildJsonObject {
                    put("p_request_id", requestId)
                    put("p_decision", decision)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }
