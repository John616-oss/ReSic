package com.resic.music.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor


class PersistentTtlCache<T>(
    private val storageKey: String,
    private val storage: ProtectionStorage,
    private val gson: Gson,
    private val clock: ProtectionClock,
    private val valueType: java.lang.reflect.Type,
    private val maxEntries: Int = 60
) {
    private data class CacheEnvelope(
        val jsonValue: String,
        val storedAtMs: Long,
        val expiresAtMs: Long,
        val staleUntilMs: Long
    )

    private val lock = Any()
    private val memory = LinkedHashMap<String, CacheEnvelope>()
    private var hydrated = false

    private fun hydrateLocked() {
        if (hydrated) return
        hydrated = true
        val raw = storage.getString(storageKey) ?: return
        val type = object : TypeToken<Map<String, CacheEnvelope>>() {}.type
        val parsed = runCatching { gson.fromJson<Map<String, CacheEnvelope>>(raw, type) }.getOrNull() ?: return
        val now = clock.nowMs()
        parsed.forEach { (k, v) ->
            if (v.staleUntilMs > now) {
                memory[k] = v
            }
        }
    }

    private fun persistLocked() {
        val now = clock.nowMs()
        val kept = memory.entries
            .filter { it.value.staleUntilMs > now }
            .sortedByDescending { it.value.storedAtMs }
            .take(maxEntries)
        memory.clear()
        kept.forEach { memory[it.key] = it.value }
        storage.putString(storageKey, gson.toJson(memory))
    }

    fun getFresh(key: String): T? = synchronized(lock) {
        hydrateLocked()
        val env = memory[key] ?: return null
        if (env.expiresAtMs > clock.nowMs()) {
            runCatching { gson.fromJson<T>(env.jsonValue, valueType) }.getOrNull()
        } else {
            null
        }
    }

    fun getStale(key: String): T? = synchronized(lock) {
        hydrateLocked()
        val env = memory[key] ?: return null
        if (env.staleUntilMs > clock.nowMs()) {
            runCatching { gson.fromJson<T>(env.jsonValue, valueType) }.getOrNull()
        } else {
            memory.remove(key)
            null
        }
    }

    fun put(key: String, value: T, ttlMs: Long, staleTtlMs: Long = ttlMs * 6L) = synchronized(lock) {
        hydrateLocked()
        val now = clock.nowMs()
        memory[key] = CacheEnvelope(
            jsonValue = gson.toJson(value),
            storedAtMs = now,
            expiresAtMs = now + ttlMs,
            staleUntilMs = now + maxOf(ttlMs, staleTtlMs)
        )
        persistLocked()
    }

    fun clear() = synchronized(lock) {
        memory.clear()
        hydrated = true
        storage.remove(storageKey)
    }
}

class ApiProtectionInterceptor(
    private val coordinator: ApiProtectionCoordinator
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host.lowercase(Locale.ROOT)
        val provider = when {
            host.contains("googleapis.com") -> ApiProvider.YOUTUBE_MUSIC
            host.contains("lrclib.net") -> ApiProvider.LRCLIB
            else -> null
        } ?: return chain.proceed(request)

        coordinator.assertAllowedSync(provider, request.url.toString())
        return chain.proceed(request)
    }
}

fun createSanitizedHttpLoggingInterceptor(): HttpLoggingInterceptor =
    HttpLoggingInterceptor { message ->
        Log.d("ReSicHttp", ApiProtectionUtils.sanitizeUrlForLogs(message))
    }.apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

@Singleton
class ApiProtectionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    val gson: Gson
) {
    private val storage = SharedPreferencesProtectionStorage(context)

    val coordinator: ApiProtectionCoordinator = ApiProtectionCoordinator(
        storage = storage,
        gson = gson,
        clock = SystemProtectionClock,
        isOnline = { isNetworkConnected() }
    )

    private fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun <T> createCache(storageKey: String, valueType: java.lang.reflect.Type, maxEntries: Int = 60): PersistentTtlCache<T> =
        PersistentTtlCache(
            storageKey = storageKey,
            storage = storage,
            gson = gson,
            clock = SystemProtectionClock,
            valueType = valueType,
            maxEntries = maxEntries
        )
}
