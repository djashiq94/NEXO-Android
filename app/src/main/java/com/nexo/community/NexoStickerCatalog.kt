package com.nexo.community

internal data class NexoStickerDefinition(
    val emoji: String,
    val name: String,
    val pack: String
)

internal val NEXO_STICKER_DEFINITIONS = listOf(
    NexoStickerDefinition("😀", "grinning smile happy", "Faces"),
    NexoStickerDefinition("😂", "laughing tears funny", "Faces"),
    NexoStickerDefinition("🥰", "smiling hearts love affection", "Faces"),
    NexoStickerDefinition("😍", "heart eyes love", "Faces"),
    NexoStickerDefinition("😎", "cool sunglasses", "Faces"),
    NexoStickerDefinition("🤔", "thinking curious", "Faces"),
    NexoStickerDefinition("😭", "crying tears sad", "Faces"),
    NexoStickerDefinition("😡", "angry frustrated", "Faces"),
    NexoStickerDefinition("🥳", "party celebration face", "Faces"),
    NexoStickerDefinition("🤗", "hug warm caring", "Faces"),
    NexoStickerDefinition("😴", "sleepy tired", "Faces"),
    NexoStickerDefinition("🤩", "star struck excited", "Faces"),
    NexoStickerDefinition("👍", "thumbs up approve yes", "Reactions"),
    NexoStickerDefinition("👎", "thumbs down disagree no", "Reactions"),
    NexoStickerDefinition("👏", "clap applause well done", "Reactions"),
    NexoStickerDefinition("🙌", "hands raised celebrate", "Reactions"),
    NexoStickerDefinition("🙏", "thanks please gratitude", "Reactions"),
    NexoStickerDefinition("🤝", "handshake deal agreement", "Reactions"),
    NexoStickerDefinition("❤️", "red heart love", "Symbols"),
    NexoStickerDefinition("🔥", "fire hot trending", "Celebrations"),
    NexoStickerDefinition("🎉", "party popper congratulations", "Celebrations"),
    NexoStickerDefinition("💯", "hundred points perfect", "Celebrations"),
    NexoStickerDefinition("✨", "sparkles shine", "Symbols"),
    NexoStickerDefinition("💐", "bouquet flowers", "Celebrations"),
    NexoStickerDefinition("🎂", "birthday cake", "Celebrations"),
    NexoStickerDefinition("🫶", "heart hands support", "Reactions"),
    NexoStickerDefinition("🌟", "glowing star", "Symbols")
)

internal val NEXO_STICKERS = NEXO_STICKER_DEFINITIONS.map { it.emoji }
internal val NEXO_STICKER_PACK_NAMES =
    listOf("All") + NEXO_STICKER_DEFINITIONS.map { it.pack }.distinct()

/** Case-insensitive sticker search across pack name, keywords and emoji itself. */
internal fun filterNexoStickers(
    query: String,
    selectedPack: String
): List<NexoStickerDefinition> {
    val cleanQuery = query.trim()
    return NEXO_STICKER_DEFINITIONS.filter { sticker ->
        (selectedPack == "All" || sticker.pack == selectedPack) &&
            (
                cleanQuery.isBlank() ||
                    sticker.emoji.contains(cleanQuery, ignoreCase = true) ||
                    sticker.name.contains(cleanQuery, ignoreCase = true) ||
                    sticker.pack.contains(cleanQuery, ignoreCase = true)
                )
    }
}
