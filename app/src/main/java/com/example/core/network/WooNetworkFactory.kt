package com.example.core.network

import com.example.core.common.AppError
import com.example.core.common.AppResult
import com.example.core.common.UrlValidator
import com.example.data.remote.WooCommerceApi
import com.example.data.remote.WordPressMediaApi
import com.example.domain.model.StoreConnection
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Builds hardened OkHttp + Retrofit clients for direct WooCommerce REST API v3 communication.
 * - Shared ConnectionPool & Dispatcher + cached per-store Retrofit clients to reuse Keep-Alive/HTTP2 connections.
 * - Mandatory HTTPS (allow cleartext only when explicitly running MockWebServer unit tests).
 * - HTTP Basic Auth attached via header (never query params / URL).
 * - Redirects disabled from leaking Authorization header to different hosts/schemes.
 * - Zero HTTP logging interceptor to guarantee no secrets or PII enter Logcat.
 */
object WooNetworkFactory {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val sharedConnectionPool = ConnectionPool(8, 3, TimeUnit.MINUTES)
    private val sharedDispatcher = Dispatcher().apply {
        maxRequests = 16
        maxRequestsPerHost = 4 // Gentle on WooCommerce shared WordPress hosting
    }

    private val wooApiCache = ConcurrentHashMap<String, WooCommerceApi>()
    private val wpMediaApiCache = ConcurrentHashMap<String, WordPressMediaApi>()

    fun evictStore(storeId: String) {
        if (storeId.isBlank()) return
        val prefix = "$storeId|"
        wooApiCache.keys.removeAll { it.startsWith(prefix) }
        wpMediaApiCache.keys.removeAll { it.startsWith(prefix) }
    }

    fun clearApiCache() {
        wooApiCache.clear()
        wpMediaApiCache.clear()
    }

    fun createOkHttpClient(
        originBaseUrl: String,
        username: String,
        password: String,
    ): OkHttpClient {
        val basicAuth = Credentials.basic(username, password, Charsets.UTF_8)
        val authAndSecurityInterceptor = Interceptor { chain ->
            val request = chain.request()
            val requestUrl = request.url.toString()
            val isSameOrigin = UrlValidator.isSameOrigin(originBaseUrl, requestUrl)
            val builder = request.newBuilder()
                .header("Accept", "application/json")
                .header("User-Agent", "WooManager-Android/1.0")
            if (isSameOrigin) {
                builder.header("Authorization", basicAuth)
            }
            chain.proceed(builder.build())
        }

        // Handle same-origin redirects manually while stripping credentials on cross-origin
        val safeRedirectInterceptor = Interceptor { chain ->
            var request = chain.request()
            var response = chain.proceed(request)
            var hops = 0
            while (response.code in listOf(301, 302, 303, 307, 308) && hops < 3) {
                val location = response.header("Location") ?: break
                val resolved = request.url.resolve(location) ?: break
                val sameOrigin = UrlValidator.isSameOrigin(originBaseUrl, resolved.toString())
                response.close()
                val nextBuilder = request.newBuilder().url(resolved)
                if (!sameOrigin) {
                    nextBuilder.removeHeader("Authorization")
                }
                if (response.code == 303) {
                    nextBuilder.method("GET", null)
                }
                request = nextBuilder.build()
                response = chain.proceed(request)
                hops++
            }
            response
        }

        return OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .dispatcher(sharedDispatcher)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(authAndSecurityInterceptor)
            .addInterceptor(safeRedirectInterceptor)
            .build()
    }

    fun createWooApi(connection: StoreConnection): WooCommerceApi {
        val normalized = connection.baseUrl.trimEnd('/') + "/"
        val cacheKey = "${connection.id}|$normalized|${connection.consumerKey.hashCode()}|${connection.consumerSecret.hashCode()}"
        return wooApiCache.getOrPut(cacheKey) {
            val apiBase = "${normalized}wp-json/wc/v3/"
            val client = createOkHttpClient(
                originBaseUrl = normalized,
                username = connection.consumerKey,
                password = connection.consumerSecret,
            )
            Retrofit.Builder()
                .baseUrl(apiBase)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(WooCommerceApi::class.java)
        }
    }

    fun createWooApiForTesting(baseUrl: String, consumerKey: String, consumerSecret: String): WooCommerceApi {
        val basicAuth = Credentials.basic(consumerKey, consumerSecret, Charsets.UTF_8)
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("Authorization", basicAuth)
                    .build()
                chain.proceed(req)
            }
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WooCommerceApi::class.java)
    }

    fun createWpMediaApi(connection: StoreConnection): WordPressMediaApi {
        val normalized = connection.baseUrl.trimEnd('/') + "/"
        val cacheKey = "${connection.id}|$normalized|${connection.wpUsername.hashCode()}|${connection.wpAppPassword.hashCode()}"
        return wpMediaApiCache.getOrPut(cacheKey) {
            val wpBase = "${normalized}wp-json/wp/v2/"
            val client = createOkHttpClient(
                originBaseUrl = normalized,
                username = connection.wpUsername,
                password = connection.wpAppPassword,
            )
            Retrofit.Builder()
                .baseUrl(wpBase)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(WordPressMediaApi::class.java)
        }
    }
}

internal const val MAX_INLINE_RETRY_AFTER_MS = 2_000L

suspend fun <T> safeGetCall(
    maxRetries: Int = 1,
    delayFn: suspend (Long) -> Unit = { delay(it) },
    block: suspend () -> Response<T>,
): AppResult<T> {
    var attempt = 0
    while (true) {
        val result = executeApiCall(block)
        if (result is AppResult.Error && result.error.isRetryable && attempt < maxRetries) {
            val retryAfterSec = (result.error as? AppError.Http)?.retryAfterSeconds
            val delayMs = if (retryAfterSec != null && retryAfterSec > 0L) {
                val requestedMs = retryAfterSec * 1_000L
                if (requestedMs > MAX_INLINE_RETRY_AFTER_MS) {
                    // Do not block or hammer a rate-limited server when Retry-After exceeds our inline bound.
                    return result
                }
                requestedMs
            } else {
                650L * (1L shl attempt)
            }
            delayFn(delayMs)
            attempt++
            continue
        }
        return result
    }
}

/**
 * Write operations (POST/PUT/DELETE, refunds, order creation) must NEVER be retried blindly.
 */
suspend fun <T> safeWriteCall(
    block: suspend () -> Response<T>,
): AppResult<T> = executeApiCall(block)

private suspend fun <T> executeApiCall(
    block: suspend () -> Response<T>,
): AppResult<T> {
    return try {
        val response = block()
        val contentType = response.headers()["Content-Type"].orEmpty()
        if (response.isSuccessful) {
            if (contentType.contains("text/html", ignoreCase = true)) {
                return AppResult.Error(AppError.Http(response.code(), htmlDetected = true))
            }
            val body = response.body() ?: return AppResult.Error(AppError.InvalidJson())
            val totalItems = response.headers()["X-WP-Total"]?.toIntOrNull() ?: 0
            val totalPagesHeader = response.headers()["X-WP-TotalPages"]?.toIntOrNull()
            val totalPages = totalPagesHeader ?: 1
            AppResult.Success(
                data = body,
                totalItems = totalItems,
                totalPages = totalPages,
                hasTotalPagesHeader = totalPagesHeader != null,
            )
        } else {
            val rawError = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
            val isHtml = contentType.contains("text/html", ignoreCase = true) ||
                rawError.trimStart().startsWith("<html", ignoreCase = true) ||
                rawError.trimStart().startsWith("<!doctype", ignoreCase = true)
            val parsedMsg = if (isHtml) null else extractWcErrorMessage(rawError)
            val retryAfterSeconds = parseRetryAfterSeconds(response.headers()["Retry-After"])
            AppResult.Error(
                AppError.Http(
                    code = response.code(),
                    serverMessage = parsedMsg,
                    htmlDetected = isHtml,
                    retryAfterSeconds = retryAfterSeconds,
                )
            )
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: SSLException) {
        AppResult.Error(AppError.SslError())
    } catch (e: UnknownHostException) {
        AppResult.Error(AppError.DnsError())
    } catch (e: SocketTimeoutException) {
        AppResult.Error(AppError.Timeout(isRead = true))
    } catch (e: ConnectException) {
        AppResult.Error(AppError.Timeout(isRead = false))
    } catch (e: JsonDataException) {
        AppResult.Error(AppError.InvalidJson())
    } catch (e: JsonEncodingException) {
        AppResult.Error(AppError.InvalidJson())
    } catch (e: IOException) {
        AppResult.Error(AppError.NoInternet())
    } catch (e: Exception) {
        AppResult.Error(AppError.Unknown(DiagnosticSanitizer.sanitize(e.javaClass.simpleName)))
    }
}

internal fun parseRetryAfterSeconds(headerValue: String?): Long? {
    val clean = headerValue?.trim().orEmpty()
    if (clean.isEmpty()) return null
    val seconds = clean.toLongOrNull() ?: return null
    return seconds.takeIf { it > 0L }?.coerceAtMost(3600L)
}

internal fun extractWcErrorMessage(rawJson: String): String? {
    if (rawJson.isBlank()) return null
    val fromMoshi = runCatching {
        val map = WooNetworkFactory.moshi.adapter(Map::class.java).fromJson(rawJson)
        map?.get("message") as? String
    }.getOrNull()
    val rawMessage = fromMoshi ?: Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(rawJson)?.groupValues?.getOrNull(1)
    if (rawMessage.isNullOrBlank()) return null
    return DiagnosticSanitizer.sanitize(rawMessage).take(180).takeIf { it.isNotBlank() }
}
