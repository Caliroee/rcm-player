package com.rcm.player.data

import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class VideoRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy {
        Room.databaseBuilder(appContext, VideoDatabase::class.java, "videos.db").build()
    }
    private val dao get() = database.videoDao()
    private val source: VideoSource = MediaStoreVideoSource(appContext)
    private val thumbnails by lazy { VideoThumbnailCache(appContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanLock = Mutex()
    private val scanRequests = Channel<Unit>(Channel.CONFLATED)
    private val accessLock = Any()
    private val access = MutableStateFlow(AccessScope(MediaAccess.NONE, 0))
    private val visibleVolumes = MutableStateFlow<List<String>>(emptyList())
    private val mutableScanState = MutableStateFlow(ScanState())
    private val partialReady = MutableStateFlow(false)

    val scanState: StateFlow<ScanState> = mutableScanState.asStateFlow()
    val isPartialIndexReady: StateFlow<Boolean> = partialReady.asStateFlow()
    val folders: Flow<List<VideoFolder>> = visibleVolumes.flatMapLatest { volumes ->
        if (volumes.isEmpty()) flowOf(emptyList()) else dao.folders(volumes)
    }

    private val contentObserver = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            scanRequests.trySend(Unit)
        }
    }

    init {
        scope.launch {
            runCatching {
                appContext.contentResolver.registerContentObserver(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    true,
                    contentObserver,
                )
            }
            for (request in scanRequests) {
                delay(250)
                refresh()
            }
        }
    }

    fun setMediaAccess(newAccess: MediaAccess) {
        synchronized(accessLock) {
            val current = access.value
            if (current.permission != newAccess || newAccess == MediaAccess.PARTIAL) {
                partialReady.value = false
                visibleVolumes.value = emptyList()
                access.value = AccessScope(newAccess, current.revision + 1)
            }
        }
        scanRequests.trySend(Unit)
    }

    fun videos(
        folder: VideoFolder? = null,
        query: String = "",
        sort: VideoSort = VideoSort.NAME,
        ascending: Boolean = true,
        recent: Boolean = false,
    ): Flow<PagingData<VideoItem>> = visibleVolumes.flatMapLatest { volumes ->
        val available = if (folder != null) volumes.filter { it == folder.volume } else volumes
        if (available.isEmpty()) {
            flowOf(PagingData.empty())
        } else {
            val sql = videoQuery(available, folder, query, sort, ascending, recent)
            Pager(
                config = PagingConfig(pageSize = 40, prefetchDistance = 12, enablePlaceholders = false),
                pagingSourceFactory = { dao.pagedVideos(sql) },
            ).flow
        }
    }

    suspend fun refresh(full: Boolean = false) = withContext(Dispatchers.IO) {
        scanLock.withLock {
            val requestedScope = access.value
            if (requestedScope.permission == MediaAccess.NONE) {
                mutableScanState.value = ScanState()
                return@withLock
            }
            mutableScanState.value = ScanState(running = true)
            var failed = false
            try {
                val volumes = source.volumes()
                val partial = requestedScope.permission == MediaAccess.PARTIAL
                val available = (if (partial) emptyList() else volumes).toMutableList()
                publishVisible(requestedScope, available)
                for (volume in volumes) {
                    if (requestedScope != access.value) break
                    try {
                        if (partial) {
                            reconcile(volume, requestedScope)
                            if (requestedScope != access.value) break
                            available.add(volume)
                            publishVisible(requestedScope, available)
                        }
                        scanVolume(volume, requestedScope, full, partial)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        failed = true
                        available.remove(volume)
                        publishVisible(requestedScope, available)
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                failed = true
                publishVisible(requestedScope, emptyList())
            } finally {
                mutableScanState.value = mutableScanState.value.copy(running = false, failed = failed)
                synchronized(accessLock) {
                    if (requestedScope == access.value && requestedScope.permission == MediaAccess.PARTIAL) {
                        partialReady.value = true
                    }
                }
            }
        }
    }

    suspend fun findByUri(uri: Uri): VideoItem? = withContext(Dispatchers.IO) {
        val record = providerOrNull { source.find(uri) } ?: return@withContext null
        record.item(dao.playback(record.uri))
    }

    suspend fun playlist(
        item: VideoItem,
        sort: VideoSort = VideoSort.NAME,
        ascending: Boolean = true,
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val current = providerOrNull { source.find(Uri.parse(item.uri)) } ?: return@withContext listOf(item)
        val candidates = providerOrNull { source.folder(current.item(null)) }.orEmpty()
        val ordering = when (sort) {
            VideoSort.NAME -> compareBy<VideoRecord> { it.searchName }
            VideoSort.DATE -> compareBy { it.modifiedAt }
            VideoSort.DURATION -> compareBy { it.durationMs }
            VideoSort.SIZE -> compareBy { it.sizeBytes }
        }
        val sorted = if (ascending) ordering else ordering.reversed()
        (candidates + current).distinctBy { it.uri }
            .sortedWith(sorted.thenBy { it.searchName }.thenBy { it.uri })
            .map { if (it.uri == item.uri) item else it.item(null) }
    }

    suspend fun playback(uri: String): PlaybackState? = dao.playback(uri)

    suspend fun savePlayback(
        uri: String,
        positionMs: Long,
        durationMs: Long,
        audioTrackId: String? = null,
        subtitleTrackId: String? = null,
        aspectRatio: String? = null,
    ) {
        val actualDuration = durationMs.coerceAtLeast(0)
        val actualPosition = positionMs.coerceIn(0, if (actualDuration > 0) actualDuration else Long.MAX_VALUE)
        dao.savePlayback(
            PlaybackState(
                uri,
                actualPosition,
                actualDuration,
                System.currentTimeMillis(),
                audioTrackId,
                subtitleTrackId,
                aspectRatio,
            ),
        )
    }

    suspend fun thumbnail(item: VideoItem): Bitmap? {
        val requestedScope = access.value
        if (item.volume !in visibleVolumes.value) return null
        val bitmap = thumbnails.load(item)
        return bitmap.takeIf { requestedScope == access.value && item.volume in visibleVolumes.value }
    }

    private suspend fun scanVolume(volume: String, requestedScope: AccessScope, full: Boolean, partial: Boolean) {
        val snapshot = source.snapshot(volume)
        val checkpoint = dao.checkpoint(volume)
        val since = checkpoint?.generation?.takeIf {
            !full && !partial && snapshot != null && snapshot.version == checkpoint.version && it <= snapshot.generation
        }
        if (since != null && since == snapshot?.generation) {
            reconcile(volume, requestedScope)
            return
        }
        if (checkpoint != null && (since == null || partial)) dao.clearCheckpoint(volume)
        source.read(volume, since, snapshot?.generation) { batch ->
            if (requestedScope == access.value) {
                storeBatch(volume, batch)
                mutableScanState.value = mutableScanState.value.copy(
                    processed = mutableScanState.value.processed + batch.size,
                )
            }
        }
        if (requestedScope != access.value) return
        if (!partial) reconcile(volume, requestedScope)
        if (requestedScope != access.value) return
        if (snapshot != null && !partial) {
            check(source.snapshot(volume)?.version == snapshot.version) { "MediaStore version changed during scanning" }
            dao.updateCheckpoint(ScanCheckpoint(volume, snapshot.version, snapshot.generation))
        }
    }

    private suspend fun storeBatch(volume: String, batch: List<VideoRecord>) {
        database.withTransaction {
            val previous = dao.records(volume, batch.map { it.mediaId }).associateBy { it.mediaId }
            val discovered = System.currentTimeMillis()
            val changed = batch.mapNotNull { record ->
                val stored = previous[record.mediaId]
                val candidate = record.copy(discoveredAt = stored?.discoveredAt ?: discovered)
                candidate.takeUnless { it == stored }
            }
            if (changed.isNotEmpty()) dao.upsertVideos(changed)
        }
    }

    private suspend fun reconcile(volume: String, requestedScope: AccessScope) {
        val providerIds = source.ids(volume)
        if (requestedScope != access.value) return
        check(volume in source.volumes()) { "MediaStore volume became unavailable during scanning" }
        database.withTransaction {
            if (requestedScope != access.value) return@withTransaction
            val removed = dao.ids(volume).filterNot { it in providerIds }
            // Uma leitura parcial e o checkpoint anterior não podem coexistir no catálogo confirmado.
            if (requestedScope.permission == MediaAccess.PARTIAL) dao.clearCheckpoint(volume)
            for (batch in removed.chunked(MediaStoreVideoSource.SCAN_BATCH_SIZE)) dao.deleteVideos(volume, batch)
        }
    }

    private fun publishVisible(requestedScope: AccessScope, available: List<String>) {
        synchronized(accessLock) {
            if (requestedScope == access.value) visibleVolumes.value = available.toList()
        }
    }

    private inline fun <T> providerOrNull(action: () -> T): T? = try {
        action()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }

    private data class AccessScope(val permission: MediaAccess, val revision: Long)
}

private fun videoQuery(
    volumes: List<String>,
    folder: VideoFolder?,
    query: String,
    sort: VideoSort,
    ascending: Boolean,
    recent: Boolean,
): SimpleSQLiteQuery {
    val args = volumes.toMutableList<Any>()
    val filters = mutableListOf("v.volume IN (${volumes.joinToString(",") { "?" }})")
    if (folder != null) {
        filters.add("v.relativePath = ?")
        args.add(folder.relativePath)
    }
    val search = normalizeSearch(query.trim())
    if (search.isNotEmpty()) {
        filters.add("instr(v.searchName, ?) > 0")
        args.add(search)
    }
    if (recent) filters.add("p.lastPlayedAt > 0")
    val order = when (sort) {
        VideoSort.NAME -> "v.searchName"
        VideoSort.DATE -> "v.modifiedAt"
        VideoSort.DURATION -> "v.durationMs"
        VideoSort.SIZE -> "v.sizeBytes"
    }
    val direction = if (ascending) "ASC" else "DESC"
    val recentOrder = if (recent) "p.lastPlayedAt DESC, " else ""
    return SimpleSQLiteQuery(
        """
        SELECT v.uri, v.name, v.folderName, v.relativePath, v.volume, v.mimeType,
               v.sizeBytes, v.modifiedAt, v.durationMs, v.width, v.height, v.discoveredAt,
               COALESCE(p.positionMs, 0) AS positionMs, COALESCE(p.lastPlayedAt, 0) AS lastPlayedAt
        FROM videos v LEFT JOIN video_playback p ON p.uri = v.uri
        WHERE ${filters.joinToString(" AND ")}
        ORDER BY $recentOrder$order $direction, v.searchName ASC, v.uri ASC
        """.trimIndent(),
        args.toTypedArray(),
    )
}
