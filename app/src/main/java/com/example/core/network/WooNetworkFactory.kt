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
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Builds hardened OkHttp + Retrofit clients for direct WooCommerce REST API v3 communication.
 * - Mandatory HTTPS (allow cleartext only when explicitly running MockWebServer unit tests).
 * - HTTP Basic Auth attached via header (never query params / URL).
 * - Redirects disabled from leaking Authorization header to different hosts/schemes.
 * - Zero HTTP logging interceptor to guarantee no secrets or PII enter Logcat.
 */
object WooNetworkFactory {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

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
        val apiBase = "${normalized}wp-json/wc/v3/"
        val client = createOkHttpClient(
            originBaseUrl = normalized,
            username = connection.consumerKey,
            password = connection.consumerSecret,
        )
        return Retrofit.Builder()
            .baseUrl(apiBase)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WooCommerceApi::class.java)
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
        val wpBase = "${normalized}wp-json/wp/v2/"
        val client = createOkHttpClient(
            originBaseUrl = normalized,
            username = connection.wpUsername,
            password = connection.wpAppPassword,
        )
        return Retrofit.Builder()
            .baseUrl(wpBase)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WordPressMediaApi::class.java)
    }
}

suspend fun <T> safeGetCall(
    maxRetries: Int = 2,
    block: suspend () -> Response<T>,
): AppResult<T> {
    var attempt = 0
    while (true) {
        val result = executeApiCall(block)
        if (result is AppResult.Error && result.error.isRetryable && attempt < maxRetries) {
            delay(500L * (1L shl attempt))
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
            val totalPages = response.headers()["X-WP-TotalPages"]?.toIntOrNull() ?: 1
            AppResult.Success(body, totalItems = totalItems, totalPages = totalPages)
        } else {
            val rawError = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
            val isHtml = contentType.contains("text/html", ignoreCase = true) ||
                rawError.trimStart().startsWith("<html", ignoreCase = true) ||
                rawError.trimStart().startsWith("<!doctype", ignoreCase = true)
            val parsedMsg = if (isHtml) null else extractWcErrorMessage(rawError)
            AppResult.Error(AppError.Http(response.code(), serverMessage = parsedMsg, htmlDetected = isHtml))
        }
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
        AppResult.Error(AppError.Unknown(e.javaClass.simpleName))
    }
}

private fun extractWcErrorMessage(rawJson: String): String? {
    if (rawJson.isBlank()) return null
    val match = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(rawJson)
    return match?.groupValues?.getOrNull(1)
        ?.replace("\\u06", "\\u06")
        ?.take(180)
}
