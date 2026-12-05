package com.nexo.community

data class NexoCommentReactionOption(
    val id: String,
    val label: String,
    val emoji: String
)

object NexoCommentReactions {
    val options = listOf(
        NexoCommentReactionOption("like", "Like", "👍"),
        NexoCommentReactionOption("love", "Love", "❤️"),
        NexoCommentReactionOption("care", "Care", "🤗"),
        NexoCommentReactionOption("haha", "Haha", "😂"),
        NexoCommentReactionOption("wow", "Wow", "😮"),
        NexoCommentReactionOption("sad", "Sad", "😢"),
        NexoCommentReactionOption("angry", "Angry", "😡")
    )

    val ids: Set<String> = options.map(NexoCommentReactionOption::id).toSet()

    fun find(id: String?): NexoCommentReactionOption? =
        id?.let { selected -> options.firstOrNull { it.id == selected } }
}
