package com.rcm.player.data.diagnostics

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal class LocalPlaybackDiagnostics(context: Context) {
    private val appContext = context.applicationContext
    private val file by lazy { AtomicFile(File(appContext.noBackupFilesDir, "playback-errors.bin")) }
    private val lock = Mutex()
    private val pending = Channel<PlaybackFailure>(MaxEvents, BufferOverflow.DROP_OLDEST)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            for (failure in pending) {
                try {
                    lock.withLock {
                        val batch = buildList {
                            add(failure)
                            while (size < MaxEvents) add(pending.tryReceive().getOrNull() ?: break)
                        }
                        write((read() + batch).takeLast(MaxEvents))
                    }
                } catch (_: IOException) {
                    // Falhas no armazenamento dos diagnósticos não interrompem a reprodução.
                }
            }
        }
    }

    fun record(errorCode: Int) {
        pending.trySend(PlaybackFailure(System.currentTimeMillis(), errorCode))
    }

    suspend fun exportTo(uri: Uri): Int = withContext(Dispatchers.IO) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException("Destino de diagnóstico inválido")
        val failures = lock.withLock { read() }
        val destination = appContext.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Destino de diagnóstico indisponível")
        destination.use { it.write(encodeFailures(failures)) }
        failures.size
    }

    private fun read(): List<PlaybackFailure> {
        return try {
            DataInputStream(file.openRead().buffered()).use { input ->
                if (input.readInt() != PlaybackDiagnosticsVersion) return emptyList()
                val count = input.readInt()
                if (count !in 0..MaxEvents) return emptyList()
                List(count) { PlaybackFailure(input.readLong(), input.readInt()) }
            }
        } catch (_: FileNotFoundException) {
            emptyList()
        } catch (_: EOFException) {
            emptyList()
        }
    }

    private fun write(failures: List<PlaybackFailure>) {
        val stream = file.startWrite()
        try {
            val output = DataOutputStream(stream.buffered())
            output.writeInt(PlaybackDiagnosticsVersion)
            output.writeInt(failures.size)
            failures.forEach { failure ->
                output.writeLong(failure.recordedAtMs)
                output.writeInt(failure.errorCode)
            }
            output.flush()
        } catch (failure: Throwable) {
            file.failWrite(stream)
            throw failure
        }
        file.finishWrite(stream)
    }

    private companion object {
        const val MaxEvents = 64
    }
}

internal data class PlaybackFailure(val recordedAtMs: Long, val errorCode: Int)

internal fun encodeFailures(failures: List<PlaybackFailure>): ByteArray {
    val entries = JSONArray()
    for (failure in failures) {
        entries.put(
            JSONObject()
                .put("recordedAt", Instant.ofEpochMilli(failure.recordedAtMs).toString())
                .put("errorCode", failure.errorCode),
        )
    }
    return JSONObject()
        .put("format", "com.rcm.player.playback-diagnostics")
        .put("version", PlaybackDiagnosticsVersion)
        .put("playbackErrors", entries)
        .toString(2)
        .toByteArray(Charsets.UTF_8)
}

private const val PlaybackDiagnosticsVersion = 1
