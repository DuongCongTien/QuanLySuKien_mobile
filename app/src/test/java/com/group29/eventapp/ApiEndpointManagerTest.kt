package com.group29.eventapp

import com.group29.eventapp.data.remote.ApiEndpointManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiEndpointManagerTest {

    @Test
    fun emulatorCandidates_prioritizeEmulatorBridgeFirst() {
        val candidates = ApiEndpointManager.resolveCandidates(
            isEmulator = true,
            configuredApiBaseUrl = "http://10.0.2.2:8080/",
            usbBaseUrl = "http://127.0.0.1:8080/",
            lanBaseUrl = "http://192.168.1.25:8080/",
            customOverrideUrl = null
        )
        assertEquals(
            listOf(
                "http://10.0.2.2:8080/",
                "http://127.0.0.1:8080/",
                "http://192.168.1.25:8080/"
            ),
            candidates
        )
    }

    @Test
    fun physicalPhoneCandidates_prioritizeUsbThenLanIpWithoutEditingCode() {
        val candidates = ApiEndpointManager.resolveCandidates(
            isEmulator = false,
            configuredApiBaseUrl = "http://10.0.2.2:8080/",
            usbBaseUrl = "http://127.0.0.1:8080/",
            lanBaseUrl = "http://192.168.1.25:8080/",
            customOverrideUrl = null
        )
        assertEquals(
            listOf(
                "http://127.0.0.1:8080/",
                "http://192.168.1.25:8080/",
                "http://10.0.2.2:8080/"
            ),
            candidates
        )
    }

    @Test
    fun customOverrideOrProductionHttps_takesHighestPriority() {
        val fromUser = ApiEndpointManager.resolveCandidates(
            isEmulator = false,
            configuredApiBaseUrl = "http://10.0.2.2:8080/",
            usbBaseUrl = "http://127.0.0.1:8080/",
            lanBaseUrl = "http://192.168.1.25:8080/",
            customOverrideUrl = "192.168.100.8:8080"
        )
        assertEquals("http://192.168.100.8:8080/", fromUser.first())

        val fromProdConfig = ApiEndpointManager.resolveCandidates(
            isEmulator = false,
            configuredApiBaseUrl = "https://api.smarteventhub.vn/",
            usbBaseUrl = "http://127.0.0.1:8080/",
            lanBaseUrl = "http://192.168.1.25:8080/",
            customOverrideUrl = null
        )
        assertEquals("https://api.smarteventhub.vn/", fromProdConfig.first())
    }

    @Test
    fun resolveUrl_rewritesRelativeAndLoopbackUrlsToActiveHost() {
        val phoneBase = "http://192.168.1.25:8080/"

        assertEquals(
            "http://192.168.1.25:8080/api/v1/media/cover.jpg",
            ApiEndpointManager.resolveUrl("/api/v1/media/cover.jpg", phoneBase)
        )
        assertEquals(
            "http://192.168.1.25:8080/api/v1/media/cover.jpg",
            ApiEndpointManager.resolveUrl("http://10.0.2.2:8080/api/v1/media/cover.jpg", phoneBase)
        )
        assertEquals(
            "http://192.168.1.25:8080/api/v1/media/cover.jpg",
            ApiEndpointManager.resolveUrl("http://localhost:8080/api/v1/media/cover.jpg", phoneBase)
        )
        assertEquals(
            "https://images.unsplash.com/photo-123.jpg",
            ApiEndpointManager.resolveUrl("https://images.unsplash.com/photo-123.jpg", phoneBase)
        )
        assertNull(ApiEndpointManager.resolveUrl("   ", phoneBase))
    }
}
