package com.fitstore.app.core.data

import android.content.Context
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** One JSON file in the app's private folder. Writes happen in the background, one at a time. */
class JsonFile(context: Context, name: String, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, name)
    private val writing = Mutex()

    fun read(): String? = if (file.exists()) runCatching { file.readText() }.getOrNull() else null

    /** [text] runs on the main thread, so it sees the newest state. */
    fun write(text: String) {
        scope.launch {
            writing.withLock {
                withContext(Dispatchers.IO) {
                    // Written next to the old file first, so a full disk or a crash can't lose what was there.
                    runCatching {
                        val fresh = File(file.path + ".new")
                        fresh.writeText(text)
                        if (!fresh.renameTo(file)) error("rename failed")
                    }.onFailure { Log.w("JsonFile", "${file.name} could not be saved", it) }
                }
            }
        }
    }
}
