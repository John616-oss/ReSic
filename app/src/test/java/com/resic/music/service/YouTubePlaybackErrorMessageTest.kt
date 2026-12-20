package com.resic.music.service

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubePlaybackErrorMessageTest {
    @Test
    fun mapsEmbeddingErrorsToActionableMessage() {
        assertEquals(
            "This video doesn't allow playback in the app. Try another result.",
            youtubePlaybackErrorMessage("101")
        )
        assertEquals(
            "This video doesn't allow playback in the app. Try another result.",
            youtubePlaybackErrorMessage("150")
        )
    }

    @Test
    fun mapsUnavailableAndNetworkErrors() {
        assertEquals(
            "This video is unavailable, private, or removed.",
            youtubePlaybackErrorMessage("100")
        )
        assertEquals(
            "No internet connection to play YouTube Music.",
            youtubePlaybackErrorMessage("WebView -2: net::ERR_INTERNET_DISCONNECTED")
        )
    }
}
