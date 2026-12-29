package com.fitstore.app.core.data

import android.content.Context
import android.os.SystemClock
import com.fitstore.app.BuildConfig
import com.fitstore.app.core.domain.AppUpdate
import com.fitstore.app.core.domain.AppVersion
import com.fitstore.app.core.domain.Releases
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where releases come from. Calls block, so use them off the main thread. */
interface ReleaseFeed {
    fun releases(): String
    fun open(url: String): InputStream
}

/** Reads the public release list. It needs no account and sends nothing about the person. */
class GitHubFeed(private val api: String = "https://api.github.com/repos/${Releases.REPO}/releases?per_page=20") : ReleaseFeed {
    override fun releases(): String = open(api).use { it.readBytes().decodeToString() }

    override fun open(url: String): InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "FitStore-Android")
        if (url == api) connection.setRequestProperty("Accept", "application/vnd.github+json")
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            throw IOException("GitHub answered $code")
        }
        return connection.inputStream
    }
}

@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    @Singleton
    fun feed(): ReleaseFeed = GitHubFeed()
}

enum class UpdateStep { Idle, Checking, Downloading, Ready }

data class UpdateState(
    val step: UpdateStep = UpdateStep.Idle,
    val update: AppUpdate? = null,
    val progress: Float = 0f,
    val file: File? = null,
    /** True after a check that reached GitHub. */
    val checked: Boolean = false,
    val problem: String? = null,
    /** "Later" hides the card on Home until the app is opened again. */
    val postponed: Boolean = false,
)

@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val feed: ReleaseFeed,
    @AppScope private val scope: CoroutineScope,
) {
    val current: AppVersion = checkNotNull(AppVersion.parse(BuildConfig.VERSION_NAME))
    val state = MutableStateFlow(UpdateState())

    private val folder = File(context.cacheDir, "updates")
    private var lastCheck: Long? = null

    /** Runs each time the app comes to the front, but asks GitHub at most every half hour unless [byHand]. */
    fun check(byHand: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (state.value.step != UpdateStep.Idle) return
        if (!byHand && lastCheck?.let { now - it < 30 * 60_000 } == true) return
        lastCheck = now
        state.update { it.copy(step = UpdateStep.Checking, problem = null) }
        scope.launch {
            try {
                val found = withContext(Dispatchers.IO) {
                    Releases.newest(feed.releases(), current).also { if (it == null) folder.deleteRecursively() }
                }
                state.update { it.copy(step = UpdateStep.Idle, update = found, checked = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                lastCheck = null
                // A check nobody asked for fails quietly, for example without internet.
                state.update { it.copy(step = UpdateStep.Idle, problem = if (byHand) "Couldn't reach GitHub. Check your internet and try again." else null) }
            }
        }
    }

    fun download() {
        val update = state.value.update ?: return
        if (state.value.step != UpdateStep.Idle) return
        state.update { it.copy(step = UpdateStep.Downloading, progress = 0f, problem = null) }
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetch(update) }
                state.update { it.copy(step = UpdateStep.Ready, file = file) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: DamagedDownload) {
                state.update { it.copy(step = UpdateStep.Idle, problem = "The download was damaged, so it was deleted. Try again.") }
            } catch (_: Exception) {
                state.update { it.copy(step = UpdateStep.Idle, problem = "The download stopped. Check your internet and free space, then try again.") }
            }
        }
    }

    fun postpone() = state.update { it.copy(postponed = true) }

    private suspend fun fetch(update: AppUpdate): File = withContext(Dispatchers.IO) {
        folder.deleteRecursively()
        folder.mkdirs()
        val part = File(folder, "download.part")
        val digest = MessageDigest.getInstance("SHA-256")
        var done = 0L
        try {
            feed.open(update.url).use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var shown = 0
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        done += read
                        val percent = if (update.bytes > 0) (done * 100 / update.bytes).toInt().coerceAtMost(100) else 0
                        if (percent != shown) {
                            shown = percent
                            state.update { it.copy(progress = percent / 100f) }
                        }
                    }
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            val whole = (update.bytes <= 0 || done == update.bytes) && (update.sha256 == null || update.sha256.equals(sha, ignoreCase = true))
            if (!whole) throw DamagedDownload()
            File(folder, "FitStore-${update.version}.apk").also { if (!part.renameTo(it)) throw IOException("Could not save the update") }
        } catch (e: Exception) {
            part.delete()
            throw e
        }
    }

    private class DamagedDownload : IOException()
}
