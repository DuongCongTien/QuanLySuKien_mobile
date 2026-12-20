package com.group29.eventapp.data.remote

import android.content.Context
import android.os.Build
import com.group29.eventapp.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Automatically selects and fails over the backend base URL so the exact same APK/build runs
 * seamlessly on BOTH Android Studio Emulator (10.0.2.2) and physical Android phones
 * (USB adb reverse 127.0.0.1 or Wi-Fi LAN IP auto-detected at build time), without manual edits.
 */
object ApiEndpointManager {

    private const val PREFS_NAME = "eventhub_endpoint_prefs"
    private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
    private const val DEFAULT_EMULATOR_URL = "http://10.0.2.2:8080/"

    private val probeExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var customBaseUrlOverride: String? = null

    @Volatile
    private var activeBaseUrl: String = computeInitialBaseUrl()

    val currentBaseUrl: String
        get() = activeBaseUrl

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = normalizeBaseUrl(prefs.getString(KEY_CUSTOM_BASE_URL, null))
        customBaseUrlOverride = saved
        activeBaseUrl = computeInitialBaseUrl()
        warmUpAsync()
    }

    fun getCustomBaseUrl(): String? = customBaseUrlOverride

    fun setCustomBaseUrl(context: Context, rawUrl: String?): Boolean {
        val normalized = normalizeBaseUrl(rawUrl)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (normalized == null) {
            prefs.edit().remove(KEY_CUSTOM_BASE_URL).apply()
            customBaseUrlOverride = null
            activeBaseUrl = computeInitialBaseUrl()
            warmUpAsync()
            return true
        }
        if (normalized.toHttpUrlOrNull() == null) return false
        prefs.edit().putString(KEY_CUSTOM_BASE_URL, normalized).apply()
        customBaseUrlOverride = normalized
        activeBaseUrl = normalized
        return true
    }

    fun getCandidateBaseUrls(): List<String> = resolveCandidates(
        isEmulator = isRunningOnEmulator(),
        configuredApiBaseUrl = BuildConfig.API_BASE_URL,
        usbBaseUrl = BuildConfig.USB_API_BASE_URL,
        lanBaseUrl = BuildConfig.LAN_API_BASE_URL,
        customOverrideUrl = customBaseUrlOverride
    )

    internal fun resolveCandidates(
        isEmulator: Boolean,
        configuredApiBaseUrl: String,
        usbBaseUrl: String,
        lanBaseUrl: String,
        customOverrideUrl: String?
    ): List<String> {
        val ordered = LinkedHashSet<String>()
        fun add(raw: String?) {
            normalizeBaseUrl(raw)?.let { ordered.add(it) }
        }

        add(customOverrideUrl)

        val configuredNorm = normalizeBaseUrl(configuredApiBaseUrl)
        val isCustomConfigured = configuredNorm != null && configuredNorm != DEFAULT_EMULATOR_URL
        if (isCustomConfigured) {
            add(configuredNorm)
        }

        if (isEmulator) {
            add(configuredNorm ?: DEFAULT_EMULATOR_URL)
            add(usbBaseUrl)
            add(lanBaseUrl)
        } else {
            // Physical phone: prefer USB adb reverse (127.0.0.1, fails fast in ~2ms if no USB),
            // then PC Wi-Fi LAN IP captured at build time, then fallback default.
            add(usbBaseUrl)
            add(lanBaseUrl)
            add(configuredNorm ?: DEFAULT_EMULATOR_URL)
        }

        if (ordered.isEmpty()) {
            ordered.add(DEFAULT_EMULATOR_URL)
        }
        return ordered.toList()
    }

    fun isRunningOnEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
        val model = Build.MODEL.orEmpty().lowercase()
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val device = Build.DEVICE.orEmpty().lowercase()
        val product = Build.PRODUCT.orEmpty().lowercase()
        val hardware = Build.HARDWARE.orEmpty().lowercase()

        return fingerprint.startsWith("generic")
            || fingerprint.startsWith("unknown")
            || fingerprint.contains("emulator")
            || model.contains("google_sdk")
            || model.contains("emulator")
            || model.contains("android sdk built for")
            || manufacturer.contains("genymotion")
            || hardware.contains("goldfish")
            || hardware.contains("ranchu")
            || product.contains("sdk_gphone")
            || product.contains("google_sdk")
            || product.contains("emulator")
            || product.contains("simulator")
            || (brand.startsWith("generic") && device.startsWith("generic"))
    }

    fun normalizeBaseUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    fun resolveUrl(rawUrl: String?, baseUrl: String = currentBaseUrl): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) return trimmed

        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
            val targetBase = baseUrl.toHttpUrlOrNull() ?: return trimmed
            val host = parsed.host.lowercase()
            // Rewrite local dev loopback hosts (e.g. saved from emulator/backend localhost) to active base URL
            return if (host == "10.0.2.2" || host == "localhost" || host == "127.0.0.1") {
                parsed.newBuilder()
                    .scheme(targetBase.scheme)
                    .host(targetBase.host)
                    .port(targetBase.port)
                    .build()
                    .toString()
            } else {
                trimmed
            }
        }
        return "${baseUrl.trimEnd('/')}/${trimmed.trimStart('/')}"
    }

    internal fun markReachable(baseUrl: String) {
        normalizeBaseUrl(baseUrl)?.let { activeBaseUrl = it }
    }

    private fun computeInitialBaseUrl(): String = getCandidateBaseUrls().first()

    /**
     * Quickly probes candidates on app startup so physical phones on Wi-Fi switch from
     * 127.0.0.1 -> LAN IP before the user even taps Login or loads event covers.
     */
    fun warmUpAsync() {
        val candidates = getCandidateBaseUrls()
        if (candidates.size <= 1) return
        probeExecutor.execute {
            val probeClient = OkHttpClient.Builder()
                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                .readTimeout(2500, TimeUnit.MILLISECONDS)
                .callTimeout(3000, TimeUnit.MILLISECONDS)
                .build()
            for (candidate in candidates) {
                val healthUrl = "${candidate.trimEnd('/')}/actuator/health"
                val reachable = runCatching {
                    val req = Request.Builder().url(healthUrl).get().build()
                    probeClient.newCall(req).execute().use { res ->
                        res.code in 200..499
                    }
                }.getOrDefault(false)
                if (reachable) {
                    activeBaseUrl = candidate
                    return@execute
                }
            }
        }
    }
}

/**
 * Rewrites every OkHttp request to [ApiEndpointManager.currentBaseUrl] and transparently
 * fails over across candidates (10.0.2.2 <-> 127.0.0.1 <-> PC LAN IP) if a connection error occurs.
 */
class DynamicBaseUrlInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val origHost = original.url.host.lowercase()
        val isBackendTarget = origHost == "10.0.2.2"
            || origHost == "127.0.0.1"
            || origHost == "localhost"
            || isConfiguredBackendHost(origHost)

        if (!isBackendTarget) {
            return chain.proceed(original)
        }

        val candidates = buildAttemptOrder()
        val canRetryBody = original.body == null || !original.body!!.isOneShot()
        var lastException: IOException? = null

        for ((index, candidate) in candidates.withIndex()) {
            val targetUrl = candidate.toHttpUrlOrNull() ?: continue
            val rewrittenUrl = original.url.newBuilder()
                .scheme(targetUrl.scheme)
                .host(targetUrl.host)
                .port(targetUrl.port)
                .build()
            val rewrittenReq = original.newBuilder().url(rewrittenUrl).build()

            try {
                val response = chain.proceed(rewrittenReq)
                ApiEndpointManager.markReachable(candidate)
                return response
            } catch (ioe: IOException) {
                lastException = ioe
                if (!canRetryBody || index == candidates.lastIndex) {
                    throw ioe
                }
            }
        }
        throw lastException ?: IOException("Không thể kết nối đến máy chủ Backend.")
    }

    private fun buildAttemptOrder(): List<String> {
        val ordered = LinkedHashSet<String>()
        ordered.add(ApiEndpointManager.currentBaseUrl)
        ordered.addAll(ApiEndpointManager.getCandidateBaseUrls())
        return ordered.toList()
    }

    private fun isConfiguredBackendHost(host: String): Boolean {
        val knownHosts = ApiEndpointManager.getCandidateBaseUrls()
            .mapNotNull { it.toHttpUrlOrNull()?.host?.lowercase() }
        return host in knownHosts
    }
}
