package com.fitstore.app

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.fitstore.app.core.data.GitHubFeed
import com.fitstore.app.core.data.UpdateRepository
import com.fitstore.app.core.data.UpdateStep
import com.fitstore.app.core.domain.AppVersion
import com.fitstore.app.core.domain.Releases
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class UpdateTest {
    private val now = AppVersion(0, 1, 1)
    private val folder get() = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "updates")
    private fun repo() = UpdateRepository(ApplicationProvider.getApplicationContext(), FakeReleases, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private fun waitFor(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        throw AssertionError("Timed out")
    }

    @Before fun reset() = FakeReleases.reset()

    @Test
    fun `reads version names`() {
        assertEquals(AppVersion(0, 1, 0), AppVersion.parse("FitStore-0.1.0"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertNull(AppVersion.parse("latest"))
        assertNull(AppVersion.parse("FitStore-0.1"))
        assertTrue(AppVersion(0, 1, 10) > AppVersion(0, 1, 9))
        assertTrue(AppVersion(1, 0, 0) > AppVersion(0, 9, 9))
    }

    @Test
    fun `finds the newest release, also when it is a pre-release`() {
        val json = "[${release("FitStore-0.1.2")},${release("FitStore-0.1.10")},${release("FitStore-0.1.9", pre = false)},${release("FitStore-0.1.0")}]"
        val update = Releases.newest(json, now)!!
        assertEquals("0.1.10", "${update.version}")
        assertEquals(sampleApk.size.toLong(), update.bytes)
    }

    @Test
    fun `ignores what cannot be an update`() {
        fun none(vararg r: String) = assertNull(Releases.newest(r.joinToString(",", "[", "]"), now))
        none()
        none(release("FitStore-0.1.1"), release("FitStore-0.1.0"))
        none(release("FitStore-0.2.0", draft = true))
        none(release("FitStore-0.2.0", name = "notes.pdf"))
        none(release("nightly"))
        none(release("FitStore-0.2.0", host = "https://example.com/download"))
    }

    @Test
    fun `release notes become plain lines without the install part`() {
        val lines = Releases.notes("Hello **you**\n\n## What's new\n- One\n* Two `x`\n\n## Install\nDownload it.\n## More\nSee [here](https://a.b).")
        assertEquals(listOf("Hello you", "What's new", "One", "Two x", "More", "See here."), lines.map { it.text })
    }

    @Test
    fun `downloads the update and keeps the exact file`() {
        FakeReleases.list = "[${release("FitStore-9.0.0")}]"
        val repo = repo()
        repo.check()
        waitFor { repo.state.value.update != null }
        repo.download()
        waitFor { repo.state.value.step == UpdateStep.Ready }
        assertEquals("FitStore-9.0.0.apk", repo.state.value.file!!.name)
        assertArrayEquals(sampleApk, repo.state.value.file!!.readBytes())
        assertEquals(1f, repo.state.value.progress)
    }

    @Test
    fun `a damaged download is deleted and can be tried again`() {
        FakeReleases.list = "[${release("FitStore-9.0.0")}]"
        val repo = repo()
        repo.check()
        waitFor { repo.state.value.update != null }
        for (bad in listOf(sampleApk.copyOf(1000), sampleApk.copyOf().also { it[5] = 99 })) {
            FakeReleases.file = bad
            repo.download()
            waitFor { repo.state.value.problem != null }
            assertEquals(UpdateStep.Idle, repo.state.value.step)
            assertTrue(folder.listFiles().orEmpty().isEmpty())
        }
        FakeReleases.file = sampleApk
        repo.download()
        waitFor { repo.state.value.step == UpdateStep.Ready }
        assertNull(repo.state.value.problem)
    }

    @Test
    fun `no internet is quiet on its own and explained when asked`() {
        FakeReleases.offline = true
        val repo = repo()
        repo.check()
        waitFor { repo.state.value.step == UpdateStep.Idle }
        assertNull(repo.state.value.problem)
        repo.check(byHand = true)
        waitFor { repo.state.value.step == UpdateStep.Idle }
        assertNotNull(repo.state.value.problem)
        // A failed check does not block the next one.
        FakeReleases.offline = false
        repo.check()
        waitFor { repo.state.value.checked }
        assertNull(repo.state.value.problem)
    }

    @Test
    fun `an old download is cleaned up once the app is up to date`() {
        folder.mkdirs()
        File(folder, "FitStore-0.1.1.apk").writeText("old")
        val repo = repo()
        repo.check()
        waitFor { repo.state.value.checked }
        assertFalse(folder.exists())
    }

    @Test
    fun `the web part reads answers, follows redirects and reports errors`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/list") { it.sendResponseHeaders(200, 2); it.responseBody.use { b -> b.write("[]".toByteArray()) } }
        server.createContext("/moved") { it.responseHeaders.add("Location", "/list"); it.sendResponseHeaders(302, -1); it.close() }
        server.createContext("/busy") { it.sendResponseHeaders(403, -1); it.close() }
        server.start()
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            assertEquals("[]", GitHubFeed("$base/list").releases())
            assertEquals("[]", GitHubFeed("$base/moved").releases())
            assertThrows(IOException::class.java) { GitHubFeed("$base/busy").releases() }
        } finally {
            server.stop(0)
        }
    }
}
