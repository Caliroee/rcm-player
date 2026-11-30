package com.rcm.player.settings

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal class SettingsBackup(context: Context, private val repository: SettingsRepository) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        requireDocumentUri(uri)
        val document = SettingsBackupCodec.encode(repository.settings.first())
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Documento indisponível")
        stream.use { it.write(document) }
    }

    suspend fun restoreFrom(uri: Uri) = withContext(Dispatchers.IO) {
        requireDocumentUri(uri)
        val stream = resolver.openInputStream(uri) ?: throw IOException("Documento indisponível")
        val decoded = stream.use(SettingsBackupCodec::decode)
        repository.update { current -> decoded.copy(useAllFiles = current.useAllFiles) }
    }

    private fun requireDocumentUri(uri: Uri) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority.isNullOrBlank()) {
            throw IOException("URI de documento inválida")
        }
    }
}
