package com.group29.eventapp.data.remote

import com.google.gson.Gson
import com.group29.eventapp.BuildConfig
import com.group29.eventapp.common.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Converter
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit

/**
 * Safely returns null for empty (0-byte) HTTP 200/204 responses so Gson never throws EOFException
 * (e.g. GET /api/v1/waitlist/offers/active or GET /api/v1/events/{id}/journey when null).
 */
private class NullOnEmptyConverterFactory : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit
    ): Converter<ResponseBody, *> {
        val delegate = retrofit.nextResponseBodyConverter<Any>(this, type, annotations)
        return Converter<ResponseBody, Any?> { body ->
            val contentLength = body.contentLength()
            if (contentLength == 0L) {
                null
            } else {
                val source = body.source()
                source.request(1)
                if (source.buffer.size == 0L) null else delegate.convert(body)
            }
        }
    }
}

class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (path.startsWith("/api/v1/auth/") && !path.endsWith("/logout")) {
            return chain.proceed(original)
        }
        val token = TokenStore.getAccessToken()
        val request = if (!token.isNullOrBlank()) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

class TokenAuthenticator(
    private val baseUrl: String,
    private val gson: Gson
) : Authenticator {

    private val lock = Any()
    private val plainClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    override fun authenticate(route: Route?, response: okhttp3.Response): Request? {
        if (response.request.url.encodedPath.startsWith("/api/v1/auth/")) return null
        if (responseCount(response) >= 2) return null

        synchronized(lock) {
            val latestToken = TokenStore.getAccessToken()
            val sentAuth = response.request.header("Authorization")
            if (!latestToken.isNullOrBlank() && sentAuth != "Bearer $latestToken") {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $latestToken")
                    .build()
            }

            val refreshToken = TokenStore.getRefreshToken() ?: run {
                SessionManager.logout()
                return null
            }

            val bodyJson = gson.toJson(RefreshTokenRequestDto(refreshToken))
            val refreshRequest = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/api/v1/auth/refresh")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            val refreshResponse = runCatching { plainClient.newCall(refreshRequest).execute() }.getOrNull()
                ?: return null

            refreshResponse.use { res ->
                if (!res.isSuccessful) {
                    if (res.code == 401 || res.code == 403) {
                        SessionManager.logout()
                    }
                    return null
                }
                val parsed = res.body?.string()?.let { raw ->
                    runCatching { gson.fromJson(raw, AuthResponseDto::class.java) }.getOrNull()
                } ?: run {
                    SessionManager.logout()
                    return null
                }

                TokenStore.saveSession(
                    accessToken = parsed.accessToken,
                    refreshToken = parsed.refreshToken,
                    userId = parsed.user.id,
                    userName = parsed.user.fullName,
                    userEmail = parsed.user.email,
                    role = parsed.user.role
                )
                SessionManager.setAuthenticatedSession(
                    userId = parsed.user.id,
                    name = parsed.user.fullName,
                    email = parsed.user.email,
                    role = parsed.user.role
                )

                return response.request.newBuilder()
                    .header("Authorization", "Bearer ${parsed.accessToken}")
                    .build()
            }
        }
    }

    private fun responseCount(response: okhttp3.Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}

object ApiClient {
    val gson: Gson = Gson()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor())
            .authenticator(TokenAuthenticator(BuildConfig.API_BASE_URL, gson))
            .addInterceptor(loggingInterceptor)
            .build()
    }

    val apiService: EventHubApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(NullOnEmptyConverterFactory())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(EventHubApiService::class.java)
    }

    fun extractErrorMessage(response: Response<*>, fallback: String = "Thao tác thất bại."): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { gson.fromJson(raw, ApiErrorDto::class.java) }.getOrNull()
            if (!parsed?.message.isNullOrBlank()) {
                return parsed!!.message!!
            }
        }
        return fallback
    }

    suspend fun fetchBinary(pathOrUrl: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = pathOrUrl.trim()
            val url = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "${BuildConfig.API_BASE_URL.trimEnd('/')}/${trimmed.trimStart('/')}"
            }
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { res ->
                if (res.isSuccessful) res.body?.bytes() else null
            }
        }.getOrNull()
    }
}
