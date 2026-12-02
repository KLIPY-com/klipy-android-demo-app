package com.klipy.demoapp.presentation.features.conversation

import com.klipy.demoapp.domain.models.Category
import com.klipy.demoapp.domain.models.MediaItem
import com.klipy.demoapp.presentation.features.conversation.model.ClipMessage
import com.klipy.demoapp.presentation.features.conversation.model.GifMessage
import com.klipy.demoapp.presentation.features.conversation.model.MediaType
import com.klipy.demoapp.presentation.features.conversation.model.MessageUiModel
import com.klipy.demoapp.presentation.features.conversation.model.TextMessage

data class ConversationViewState(
    val conversationId: String?,
    val title: String = getConversationTitle(conversationId),
    val messages: List<MessageUiModel> = getMockMessages(conversationId),
    val messageText: String = "",
    val isLoading: Boolean = false,
    val categories: List<Category>? = null,
    val chosenCategory: Category? = null,
    val mediaTypes: List<MediaType>? = null,
    val chosenMediaType: MediaType? = null,
    val searchInput: String = "",
    val lastSearchedInput: String = "",
    val mediaItems: List<MediaItem> = emptyList(),
    val selectedMediaItem: MediaItem? = null,
    val playingClip: ClipMessage? = null
)

private fun getConversationTitle(conversationId: String?): String {
    return when (conversationId) {
        "0" -> "KLIPY"
        "1" -> "John Brown"
        "2" -> "Sarah \uD83D\uDC85\uD83C\uDFFB"
        "3" -> "Alex"
        else -> ""
    }
}

private fun getMockMessages(conversationId: String?): List<MessageUiModel> {
    return when (conversationId) {
        "0" -> mockMessages1
        "1" -> mockMessages2
        "2" -> mockMessages3
        "3" -> mockMessages4
        else -> emptyList()
    }
}

private val mockMessages1 = listOf(
    TextMessage(
        text = "Hey! I’m using this demo app to help me with the integration to KLIPY.",
        isFromCurrentUser = true
    ),
    TextMessage(
        text = "Hi! Welcome to the KLIPY Demo App.",
        isFromCurrentUser = false
    ),
    TextMessage(
        text = "Feel free to use all the fun content",
        isFromCurrentUser = false
    ),
    GifMessage(
        // https://klipy.com/gifs/waving-lizard
        url = "https://static.klipy.com/ii/2fd1ee858360694ebc7272832a866c2b/f2/92/OKXGHwmicHlGyo.gif",
        width = 374,
        height = 352,
        isFromCurrentUser = false
    ),
)

private val mockMessages2 = listOf(
    TextMessage(
        text = "Hey John",
        isFromCurrentUser = true
    ),
    GifMessage(
        // https://klipy.com/gifs/pengu-pudgy-1186
        url = "https://static.klipy.com/ii/9ed0121ed465c12e1f3dda331ed33f0e/62/09/bL0QLSb11pfNL4s.gif",
        width = 300,
        height = 300,
        isFromCurrentUser = true
    ),
    TextMessage(
        text = "Hi, how’s it going?",
        isFromCurrentUser = false
    ),
    GifMessage(
        // https://klipy.com/gifs/hey-1132
        url = "https://static.klipy.com/ii/da290b156d64898341638f3c299e7478/54/7a/CZ3GlylB.gif",
        width = 498,
        height = 417,
        isFromCurrentUser = false
    ),
    TextMessage(
        text = "All good!",
        isFromCurrentUser = true
    )
)

private val mockMessages3 = listOf(
    TextMessage(
        text = "Please remind me about my appointment time",
        isFromCurrentUser = true
    ),
    TextMessage(
        text = "at 4",
        isFromCurrentUser = false
    ),
    GifMessage(
        url = "https://static.klipy.com/ii/d7aec6f6f171607374b2065c836f92f4/0a/3a/kiKi6leN.gif",
        width = 640,
        height = 400,
        isFromCurrentUser = false
    ),
    GifMessage(
        // https://klipy.com/gifs/family-guy-peter-G5b
        url = "https://static.klipy.com/ii/4493325008d34b7bf8cd6813cd5c1619/80/c7/KFvxYu82mTmvoE.gif",
        width = 498,
        height = 498,
        isFromCurrentUser = false
    ),
)

private val mockMessages4 = listOf(
    TextMessage(
        text = "hey, how’s it going?",
        isFromCurrentUser = false
    ),
    GifMessage(
        // https://klipy.com/gifs/sadhamstergirl-5
        url = "https://static.klipy.com/ii/4493325008d34b7bf8cd6813cd5c1619/17/b6/DxfGyO6pIdcGtcki9Q.gif",
        width = 240,
        height = 238,
        isFromCurrentUser = true
    ),
    GifMessage(
        // https://klipy.com/gifs/miss-you-i-miss-you-39
        url = "https://static.klipy.com/ii/935d7ab9d8c6202580a668421940ec81/f6/e4/9UlQbxIb.gif",
        width = 286,
        height = 369,
        isFromCurrentUser = false
    ),
)
