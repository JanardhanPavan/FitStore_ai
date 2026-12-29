package com.fitstore.app

import com.fitstore.app.core.data.ReleaseFeed
import com.fitstore.app.core.data.UpdateModule
import com.fitstore.app.core.domain.Releases
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

val sampleApk = ByteArray(300_000) { (it % 251).toByte() }

fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

fun release(tag: String, name: String = "$tag.apk", draft: Boolean = false, pre: Boolean = true, digest: String = sha256(sampleApk), host: String = "https://github.com/${Releases.REPO}/releases/download") = """
    {"tag_name":"$tag","draft":$draft,"prerelease":$pre,
     "body":"Faster and tidier.\r\n\r\n## What's new\r\n- **Updates:** the app finds new versions by itself\r\n- Smoother rulers\r\n\r\n## Install\r\nDownload `$name` below.",
     "assets":[{"name":"$name","state":"uploaded","size":${sampleApk.size},"digest":"sha256:$digest","browser_download_url":"$host/$tag/$name"}]}
"""

/** Stands in for GitHub, so tests never touch the internet. */
object FakeReleases : ReleaseFeed {
    var list = "[]"
    var offline = false
    var file = sampleApk

    fun reset() { list = "[]"; offline = false; file = sampleApk }

    override fun releases(): String = if (offline) throw IOException("offline") else list
    override fun open(url: String): InputStream = if (offline) throw IOException("offline") else file.inputStream()
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [UpdateModule::class])
object FakeUpdateModule {
    @Provides fun feed(): ReleaseFeed = FakeReleases
}
