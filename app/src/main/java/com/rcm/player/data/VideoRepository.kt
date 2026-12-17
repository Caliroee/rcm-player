package com.rcm.player.data

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.Room
import androidx.room.withTransaction
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.FilterReason
import com.rcm.player.data.filter.FilterStatus
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.performance.PerformanceController
import com.rcm.player.settings.HiddenVideoAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import androidx.sqlite.db.SimpleSQLiteQuery
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class VideoRepository internal constructor(
    context: Context,
    filterSettings: Flow<FilterConfig>,
    allFilesEnabled: Flow<Boolean>,
    performance: PerformanceController,
    private val hiddenAccess: Flow<HiddenVideoAccess>,
) {
    private val appContext = context.applicationContext
    private val database by lazy {
        Room.databaseBuilder(appContext, VideoDatabase::class.java, "videos.db")
            .addMigrations(CatalogMigration, FavoritesMigration)
            .build()
    }
    private val dao get() = database.videoDao()
    private val media = MediaStoreVideoSource(appContext)
    private val documents = DocumentTreeVideoSource(appContext)
    private val files = LocalFileVideoSource(appContext)
    private val fileActions = VideoFileActions(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanner by lazy { CatalogScanner(database, appContext, performance) }
    private val thumbnails by lazy { VideoThumbnailCache(appContext, performance, scope) }
    private val preferences = combine(filterSettings, allFilesEnabled, ::CatalogPreferences)
        .stateIn(scope, SharingStarted.Eagerly, null)
    private val scanLock = Mutex()
    private val scanRequests = Channel<Unit>(Channel.CONFLATED)
    private val accessLock = Any()
    private val access = MutableStateFlow(AccessScope(MediaAccess.NONE, 0))
    private val policyRevision = AtomicLong()
    private val historyRevision = AtomicLong()
    internal val playbackHistoryRevision get() = historyRevision.get()
    private val visibleSources = MutableStateFlow<List<String>>(emptyList())
    private val catalogScope = combine(
        visibleSources, hiddenAccess.map { it.locked }.distinctUntilChanged(),
    ) { sources, locked -> sources to locked }
    private val readableRoots = MutableStateFlow<Set<String>>(emptySet())
    private val mutableScanState = MutableStateFlow(ScanState())
    private val partialReady = MutableStateFlow(false)
    private val alternateAccess = MutableStateFlow(false)
    private var priorPolicy: ScanPolicy? = null
    private var observedTrees: Set<String> = emptySet()
    private val verifiedAlternates = mutableSetOf<String>()

    val scanState: StateFlow<ScanState> = mutableScanState.asStateFlow()
    val isPartialIndexReady: StateFlow<Boolean> = partialReady.asStateFlow()
    val hasAlternateAccess: StateFlow<Boolean> = alternateAccess.asStateFlow()
    val folders: Flow<List<VideoFolder>> = catalogScope.flatMapLatest { (sources, locked) ->
        if (sources.isEmpty()) flowOf(emptyList()) else dao.folders(catalogFolderQuery(sources, false, locked))
    }
    private val detectedFolders = catalogScope.flatMapLatest { (sources, locked) ->
        if (sources.isEmpty()) flowOf(emptyList()) else dao.folders(catalogFolderQuery(sources, true, locked))
    }
    private val folderScopes = combine(access, visibleSources) { scope, sources -> scope.permission to sources }
    val monitoredFolders: Flow<List<MonitoredFolder>> = combine(
        detectedFolders, dao.watchSafRoots(), dao.watchFolderRules(), readableRoots, folderScopes,
    ) { detected, roots, rules, active, (mediaAccess, sources) ->
        val rootByFolder = roots.associateBy { it.key }
        val ruleByFolder = rules.associateBy { it.key }
        val grantedRoots = roots.filter { it.treeUri in active }.groupBy(SafRoot::volume)
        val list = linkedMapOf<String, VideoFolder>()
        detected.forEach { list[it.key] = it }
        for (rule in rules) {
            val canSeeStoredPath = mediaAccess == MediaAccess.FULL && rule.volume in sources ||
                "files:${rule.volume}" in sources ||
                grantedRoots[rule.volume].orEmpty().any { pathBelow(rule.relativePath, it.relativePath) }
            if (canSeeStoredPath) list.putIfAbsent(rule.key, rule.asFolder())
        }
        roots.forEach { list.putIfAbsent(it.key, it.asFolder()) }
        val counts = mutableMapOf<String, Int>()
        for (folder in detected) {
            var path = folder.relativePath
            while (true) {
                val key = "${folder.volume}:$path"
                counts[key] = counts.getOrDefault(key, 0) + folder.count
                if (path.isEmpty()) break
                path = path.substringBeforeLast('/', "")
            }
        }
        list.values.map { folder ->
            val root = rootByFolder[folder.key]
            val rule = ruleByFolder[folder.key]
            val recursive = rule?.recursive ?: true
            val count = if (recursive) counts[folder.key] ?: 0 else folder.count
            MonitoredFolder(
                folder = folder.copy(count = count),
                enabled = rule?.enabled ?: true,
                recursive = recursive,
                excluded = rule?.excluded ?: false,
                treeUri = root?.treeUri,
                available = root == null || root.treeUri in active,
            )
        }.sortedWith(
            compareBy<MonitoredFolder> { it.treeUri == null }
                .thenBy { normalizeSearch(it.folder.name) },
        )
    }.flowOn(Dispatchers.Default)

    private val contentObserver = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            scanRequests.trySend(Unit)
        }
    }
    private val treeObserver = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            scanRequests.trySend(Unit)
        }
    }

    init {
        scope.launch {
            preferences.filterNotNull().collect {
                invalidatePolicy()
            }
        }
        scope.launch {
            runCatching {
                appContext.contentResolver.registerContentObserver(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, contentObserver,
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
            val shown = visibleSources.value
            if (current.permission != newAccess || newAccess == MediaAccess.PARTIAL) {
                partialReady.value = false
                visibleSources.value = emptyList()
                access.value = AccessScope(newAccess, current.revision + 1)
            } else if (shown.any(String::isAlternateSource)) {
                visibleSources.value = shown.filterNot(String::isAlternateSource)
                access.value = AccessScope(newAccess, current.revision + 1)
            }
            readableRoots.value = emptySet()
            alternateAccess.value = false
        }
        scanRequests.trySend(Unit)
    }

    fun videos(
        folder: VideoFolder? = null,
        query: String = "",
        sort: VideoSort = VideoSort.NAME,
        ascending: Boolean = true,
        recent: Boolean = false,
        favorites: Boolean = false,
    ): Flow<PagingData<VideoItem>> = catalogScope.flatMapLatest { (sources, locked) ->
        if (sources.isEmpty()) flowOf(PagingData.empty())
        else page(catalogVideoQuery(sources, folder, query, sort, ascending, recent, favorites = favorites, hideHidden = locked))
    }

    fun filteredVideos(): Flow<PagingData<FilteredVideo>> = catalogScope.flatMapLatest { (sources, locked) ->
        if (sources.isEmpty()) flowOf(PagingData.empty())
        else page(catalogVideoQuery(sources, filtered = true, hideHidden = locked)).map { data ->
            data.map { video ->
                val reasons = video.filterReasons.split(',').mapNotNull { value ->
                    FilterReason.entries.firstOrNull { it.name == value }
                }
                FilteredVideo(video, reasons)
            }
        }
    }

    internal val continueWatching = visibleSources.flatMapLatest { sources ->
        if (sources.isEmpty()) flowOf(null)
        else dao.watchResumeCandidate(catalogVideoQuery(sources, recent = true, hideHidden = true, resumable = true))
    }.distinctUntilChanged()

    internal suspend fun resumeCandidate(): VideoItem? = withContext(Dispatchers.IO) {
        val sources = withTimeoutOrNull(2_000) { visibleSources.first { it.isNotEmpty() } }
            ?: return@withContext null
        dao.rows(catalogVideoQuery(sources, recent = true, hideHidden = true, resumable = true)).firstOrNull()
    }

    private fun page(sql: SimpleSQLiteQuery) = Pager(
        config = PagingConfig(pageSize = 40, prefetchDistance = 12, enablePlaceholders = false),
        pagingSourceFactory = { dao.pagedVideos(sql) },
    ).flow

    suspend fun addFolder(uri: Uri, flags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION): Boolean =
        withContext(Dispatchers.IO) {
            val root = providerOrNull { documents.describe(uri) } ?: return@withContext false
            val read = flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
            if (read == 0) return@withContext false
            providerOrNull {
                appContext.contentResolver.takePersistableUriPermission(uri, read)
                if (flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0) {
                    providerOrNull {
                        appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    }
                }
                dao.saveRoot(root)
                invalidatePolicy()
                true
            } ?: false
        }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        synchronized(accessLock) {
            policyRevision.incrementAndGet()
            visibleSources.value = visibleSources.value - treeUri
            readableRoots.value = readableRoots.value - treeUri
        }
        scanLock.withLock {
            verifiedAlternates.remove(treeUri)
            database.withTransaction {
                dao.deleteRoot(treeUri)
                dao.deleteSource(treeUri)
            }
            providerOrNull {
                val uri = Uri.parse(treeUri)
                val mode = appContext.contentResolver.persistedUriPermissions.firstOrNull { it.uri == uri }?.let {
                    (if (it.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                        (if (it.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
                } ?: 0
                if (mode != 0) appContext.contentResolver.releasePersistableUriPermission(uri, mode)
            }
            invalidatePolicy()
        }
    }

    suspend fun setFolderEnabled(folder: VideoFolder, enabled: Boolean) =
        updateRule(folder) { it.copy(enabled = enabled, excluded = if (enabled) false else it.excluded) }

    suspend fun setFolderRecursive(folder: VideoFolder, recursive: Boolean) =
        updateRule(folder) { it.copy(recursive = recursive) }

    suspend fun setFolderExcluded(folder: VideoFolder, excluded: Boolean) =
        updateRule(folder) { it.copy(excluded = excluded) }

    private suspend fun updateRule(folder: VideoFolder, change: (FolderRule) -> FolderRule) {
        database.withTransaction {
            val rule = dao.folderRule(folder.key) ?: FolderRule(folder.key, folder.volume, folder.relativePath, folder.name)
            dao.saveFolderRule(change(rule))
        }
        invalidatePolicy()
    }

    suspend fun setOverride(uri: String, override: ItemOverride) {
        val record = dao.record(uri) ?: return
        val keys = (listOf(record) + matchingAliases(record)).map { it.overrideKey }.toSet()
        database.withTransaction {
            for (key in keys) {
                if (override == ItemOverride.DEFAULT) dao.deleteOverride(key)
                else dao.saveOverride(StoredOverride(key, override.name))
            }
        }
        invalidatePolicy()
    }

    suspend fun refresh(full: Boolean = false) = withContext(Dispatchers.IO) {
        scanLock.withLock {
            val settings = preferences.filterNotNull().first()
            val requestedScope = access.value
            val revision = policyRevision.get()
            val fence = {
                requestedScope == access.value && settings == preferences.value && revision == policyRevision.get()
            }
            val policy = ScanPolicy(settings.filter, dao.folderRules(), dao.overrides())
            val reclassify = priorPolicy != policy
            val roots = dao.safRoots()
            val readGrants = providerOrNull { documents.activePermissions() }.orEmpty()
            val activeRoots = roots.filter { root ->
                root.treeUri in readGrants && providerOrNull {
                    documents.describe(Uri.parse(root.treeUri)) != null
                } == true
            }
            val filePermission = settings.allFiles && files.hasAccess()
            readableRoots.value = activeRoots.mapTo(mutableSetOf(), SafRoot::treeUri)
            alternateAccess.value = activeRoots.any { policy.accepts(it.volume, it.relativePath) } || filePermission
            observeTrees(activeRoots)
            val available = visibleSources.value.toMutableSet()
            val mediaVolumes = if (requestedScope.permission == MediaAccess.NONE) emptyList()
            else providerOrNull { media.volumes() }.orEmpty()
            val mounts = if (filePermission) providerOrNull { files.mounts() }.orEmpty() else emptyList()
            val enabledTrees = activeRoots.filter { policy.accepts(it.volume, it.relativePath) }
            val desired = mediaVolumes + enabledTrees.map { it.treeUri } + mounts.map { it.sourceKey }
            val desiredSources = desired.toSet()
            available.retainAll(desiredSources)
            verifiedAlternates.retainAll(desiredSources)
            if (!reclassify) available.addAll(verifiedAlternates)
            publish(fence, available)
            if (desired.isEmpty()) {
                mutableScanState.value = ScanState()
                partialReady.value = requestedScope.permission == MediaAccess.PARTIAL
                return@withLock
            }

            mutableScanState.value = ScanState(running = true)
            var failed = false
            fun markVisible(key: String, visible: Boolean = true) {
                if (visible) available.add(key) else available.remove(key)
                publish(fence, available)
            }
            suspend fun attempt(key: String, action: suspend () -> Unit) {
                if (!fence()) return
                try {
                    action()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: ScanInvalidated) {
                    return
                } catch (_: Exception) {
                    failed = true
                    verifiedAlternates.remove(key)
                    markVisible(key, false)
                }
            }
            try {
                for (volume in mediaVolumes) {
                    attempt(volume) {
                        scanMediaVolume(volume, requestedScope.permission, policy, reclassify, full, fence) {
                            markVisible(volume)
                        }
                    }
                }
                for (root in enabledTrees) {
                    attempt(root.treeUri) {
                        val args = SourceScope(root.treeUri, safRoot = root, acceptsFolder = policy::accepts)
                        scanAlternate(documents, args, policy, full, root.treeUri in available, fence) {
                            markVisible(root.treeUri)
                        }
                        if (fence()) verifiedAlternates.add(root.treeUri)
                    }
                }
                for (mount in mounts) {
                    attempt(mount.sourceKey) {
                        val args = SourceScope(mount.sourceKey, mount = mount, acceptsFolder = policy::accepts)
                        scanAlternate(files, args, policy, full, mount.sourceKey in available, fence) {
                            markVisible(mount.sourceKey)
                        }
                        if (fence()) verifiedAlternates.add(mount.sourceKey)
                    }
                }
                if (fence() && !failed) priorPolicy = policy
            } finally {
                mutableScanState.value = mutableScanState.value.copy(running = false, failed = failed)
                if (requestedScope == access.value) {
                    partialReady.value = requestedScope.permission == MediaAccess.PARTIAL
                }
            }
        }
    }

    private suspend fun scanMediaVolume(
        volume: String,
        permission: MediaAccess,
        policy: ScanPolicy,
        reclassify: Boolean,
        full: Boolean,
        current: () -> Boolean,
        publish: () -> Unit,
    ) {
        val partial = permission == MediaAccess.PARTIAL
        val snapshot = media.snapshot(volume)
        val checkpoint = dao.checkpoint(volume)
        val since = checkpoint?.generation?.takeIf {
            !full && !partial && snapshot != null && snapshot.version == checkpoint.version && it <= snapshot.generation
        }
        if (since == null) {
            if (checkpoint != null) dao.clearCheckpoint(volume)
            // Em acesso parcial, nenhuma entrada em cache reaparece antes de uma leitura autorizada.
            if (partial || reclassify || checkpoint != null && checkpoint.version != snapshot?.version) {
                dao.markUnconfirmed(volume)
            }
        }
        val providerIds = media.ids(volume)
        if (!current()) return
        check(volume in media.volumes()) { "MediaStore volume became unavailable during scanning" }
        val removed = dao.sourceUris(volume).filter { uri -> uri.substringAfterLast('/').toLongOrNull() !in providerIds }
        for (batch in removed.chunked(ScanBatchSize)) dao.deleteVideos(batch)
        if (reclassify && since != null) {
            var after = ""
            while (current()) {
                val batch = dao.sourcePage(volume, after, ScanBatchSize)
                if (batch.isEmpty()) break
                scanner.store(batch, policy, full, current)
                after = batch.last().uri
            }
        }
        if (!current()) return
        publish()
        if (since != null && since == snapshot?.generation) return
        media.read(SourceScope(volume, since, snapshot?.generation)) { batch ->
            if (!current()) throw ScanInvalidated()
            scanner.store(batch, policy, full, current)
            progress(batch.size)
        }
        if (current() && snapshot != null && !partial) {
            check(media.snapshot(volume)?.version == snapshot.version) { "MediaStore version changed during scanning" }
            dao.updateCheckpoint(ScanCheckpoint(volume, snapshot.version, snapshot.generation))
        }
    }

    private suspend fun scanAlternate(
        source: VideoSource,
        args: SourceScope,
        policy: ScanPolicy,
        full: Boolean,
        previouslyVisible: Boolean,
        current: () -> Boolean,
        publish: () -> Unit,
    ) {
        if (!previouslyVisible) dao.markUnconfirmed(args.key)
        val seen = HashSet<String>()
        if (current()) publish()
        source.read(args) { batch ->
            if (!current()) throw ScanInvalidated()
            batch.mapTo(seen, VideoRecord::uri)
            scanner.store(batch, policy, full, current)
            progress(batch.size)
        }
        if (current()) {
            val removed = dao.sourceUris(args.key).filterNot { it in seen }
            for (batch in removed.chunked(ScanBatchSize)) dao.deleteVideos(batch)
            publish()
        }
    }

    private fun observeTrees(activeRoots: List<SafRoot>) {
        val requested = activeRoots.mapTo(mutableSetOf(), SafRoot::treeUri)
        if (observedTrees == requested) return
        runCatching { appContext.contentResolver.unregisterContentObserver(treeObserver) }
        for (root in activeRoots) {
            runCatching {
                appContext.contentResolver.registerContentObserver(documents.childrenUri(root), true, treeObserver)
            }
        }
        observedTrees = requested
    }

    private fun progress(count: Int) {
        mutableScanState.value = mutableScanState.value.copy(processed = mutableScanState.value.processed + count)
    }

    private fun publish(current: () -> Boolean, available: Set<String>) {
        synchronized(accessLock) {
            if (current()) visibleSources.value = available.sorted()
        }
    }

    private fun invalidatePolicy() {
        synchronized(accessLock) {
            policyRevision.incrementAndGet()
            visibleSources.value = emptyList()
        }
        scanRequests.trySend(Unit)
    }

    suspend fun findByUri(uri: Uri): VideoItem? = withContext(Dispatchers.IO) {
        val record = dao.record(uri.toString())?.takeIf(::available)
            ?: providerOrNull { media.find(uri) } ?: return@withContext null
        record.item(playback(record.uri))
    }

    suspend fun playlist(
        item: VideoItem,
        sort: VideoSort = VideoSort.NAME,
        ascending: Boolean = true,
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val sources = visibleSources.value
        val locked = hiddenAccess.first().locked
        val folder = VideoFolder(item.volume, item.relativePath, item.folderName, 0)
        val current = dao.record(item.uri)
        val aliases = current?.let { matchingAliases(it) }.orEmpty().mapTo(mutableSetOf(), VideoRecord::uri)
        val catalog = if (sources.isEmpty()) emptyList()
        else dao.rows(catalogVideoQuery(sources, folder, sort = sort, ascending = ascending, hideHidden = locked))
        val candidates = if (catalog.isNotEmpty() || current != null || Uri.parse(item.uri).authority != MediaStore.AUTHORITY) {
            catalog
        } else {
            val policy = preferences.filterNotNull().first().filter
            providerOrNull { media.folder(item) }.orEmpty()
                .filter {
                    val decision = scanner.quickDecision(it, policy)
                    it.relativePath == item.relativePath && decision.status == FilterStatus.VISIBLE && (!locked || !decision.isHidden)
                }
                .map { it.item(null) }
        }
        val comparator = when (sort) {
            VideoSort.NAME -> compareBy<VideoItem> { normalizeSearch(it.name) }
            VideoSort.DATE -> compareBy { it.modifiedAt }
            VideoSort.DURATION -> compareBy { it.durationMs }
            VideoSort.SIZE -> compareBy { it.sizeBytes }
        }.let { if (ascending) it else it.reversed() }
        (candidates.filterNot { it.uri == item.uri || it.uri in aliases } + item)
            .sortedWith(comparator.thenBy { normalizeSearch(it.name) }.thenBy { it.uri })
    }

    suspend fun adjacentSubtitles(item: VideoItem): List<Pair<String, Uri>> = withContext(Dispatchers.IO) {
        val record = dao.record(item.uri)
        val candidates = if (record == null) emptyList() else listOf(record) + matchingAliases(record)
        candidates.filter(::available).flatMap { candidate ->
            when (candidate.sourceRank) {
                SafRank -> candidate.parentUri?.let { providerOrNull { documents.subtitles(Uri.parse(it)) } }.orEmpty()
                LocalFilesRank -> providerOrNull { files.subtitles(Uri.parse(candidate.uri)) }.orEmpty()
                else -> emptyList()
            }
        }.distinctBy { it.second }
    }

    suspend fun playback(uri: String): PlaybackState? {
        val record = dao.record(uri)
        val aliases = record?.let { matchingAliases(it) }.orEmpty()
        return (listOf(uri) + aliases.map(VideoRecord::uri)).mapNotNull { dao.playback(it) }
            .maxByOrNull(PlaybackState::lastPlayedAt)
    }

    suspend fun savePlayback(
        uri: String,
        positionMs: Long,
        durationMs: Long,
        revision: Long,
        audioTrackId: String? = null,
        subtitleTrackId: String? = null,
        aspectRatio: String? = null,
    ) {
        val actualDuration = durationMs.coerceAtLeast(0)
        val actualPosition = positionMs.coerceIn(0, if (actualDuration > 0) actualDuration else Long.MAX_VALUE)
        val state = PlaybackState(
            uri, actualPosition, actualDuration, System.currentTimeMillis(), audioTrackId, subtitleTrackId, aspectRatio,
        )
        val record = dao.record(uri)
        val aliases = record?.let { matchingAliases(it) }.orEmpty()
        database.withTransaction {
            if (revision != historyRevision.get()) return@withTransaction
            dao.savePlayback(state)
            for (alias in aliases) dao.savePlayback(state.copy(uri = alias.uri))
        }
    }

    suspend fun clearPlaybackHistory() {
        database.withTransaction {
            dao.clearPlaybackHistory()
            historyRevision.incrementAndGet()
        }
    }

    suspend fun setFavorite(uri: String, favorite: Boolean) {
        val key = dao.record(uri)?.takeIf(::available)?.overrideKey ?: return
        if (favorite) dao.saveFavorite(FavoriteVideo(key)) else dao.removeFavorite(key)
    }

    internal suspend fun fileTargets(uris: List<String>): List<VideoFileTarget> = withContext(Dispatchers.IO) {
        uris.distinct().mapNotNull { id ->
            val record = dao.record(id)?.takeIf(::available)?.takeIf { it.filterReasons.isEmpty() } ?: return@mapNotNull null
            val uri = Uri.parse(id)
            val content = if (uri.scheme == "file") {
                matchingAliases(record).firstOrNull { Uri.parse(it.uri).scheme == "content" } ?: record
            } else record
            fileActions.target(content, Uri.parse(content.uri))
        }.distinctBy { it.uri }
    }

    internal suspend fun fileDetails(uri: String): VideoFileDetails? =
        dao.record(uri)?.takeIf(::available)?.let { fileActions.details(it) }

    internal suspend fun shareVideos(uris: List<String>): Intent? = withContext(Dispatchers.IO) {
        val targets = fileTargets(uris)
        if (targets.size != uris.size) null else fileActions.share(targets)
    }

    internal suspend fun renameVideo(uri: String, stem: String, approve: suspend (FileApproval) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val target = fileTargets(listOf(uri)).singleOrNull()?.takeIf { it.canRename } ?: return@withContext false
            val original = target.record
            val name = renamedVideoName(stem, original.name) ?: return@withContext false
            if (name == original.name) return@withContext true
            val (newUri, actualName) = fileActions.rename(target, name, approve) ?: return@withContext false
            database.withTransaction {
                val newPath = original.canonicalPath?.let { physicalVideoPath(original.volume, original.relativePath, actualName) }
                val oldKey = original.overrideKey
                val newKey = newPath?.let { "path:$it" } ?: "uri:$newUri"
                if (oldKey != newKey) {
                    if (dao.isFavorite(oldKey)) {
                        dao.saveFavorite(FavoriteVideo(newKey))
                        dao.removeFavorite(oldKey)
                    }
                    dao.itemOverride(oldKey)?.let {
                        if (dao.itemOverride(newKey) == null) dao.saveOverride(it.copy(key = newKey))
                        dao.deleteOverride(oldKey)
                    }
                }
                if (newUri != target.uri) {
                    val oldPlayback = dao.playback(original.uri)
                    val newPlayback = dao.playback(newUri.toString())
                    if (oldPlayback != null && (newPlayback == null || oldPlayback.lastPlayedAt > newPlayback.lastPlayedAt)) {
                        dao.savePlayback(oldPlayback.copy(uri = newUri.toString()))
                    }
                }
            }
            refresh()
            true
        }

    internal suspend fun removeVideos(ids: List<String>, mode: FileRemoval, approve: suspend (FileApproval) -> Boolean): Int {
        val targets = fileTargets(ids)
        if (targets.size != ids.size || targets.any { it.removal != mode }) return 0
        val count = fileActions.remove(targets, mode, approve)
        if (count > 0) refresh()
        return count
    }

    suspend fun clearThumbnailCache(): Boolean = thumbnails.clear()

    suspend fun thumbnail(item: VideoItem): Bitmap? = thumbnailFor(item.uri, featured = false)

    internal suspend fun thumbnailFor(uri: String, featured: Boolean): Bitmap? {
        val record = dao.record(uri)?.takeIf(::available) ?: return null
        val permission = access.value
        val revision = policyRevision.get()
        return thumbnails.load(record, featured).takeIf {
            permission == access.value && revision == policyRevision.get() && available(record)
        }
    }

    private fun available(record: VideoRecord): Boolean = record.sourceKey in visibleSources.value && !record.outOfScope

    private suspend fun matchingAliases(record: VideoRecord): List<VideoRecord> {
        val canonical = record.canonicalPath?.let { dao.aliases(it) }.orEmpty()
        val fallback = record.fingerprint?.let { dao.matchingFingerprint(it).filter(::available) }.orEmpty()
        val unambiguous = if (fallback.distinctBy { it.canonicalPath ?: it.uri }.size == 2) fallback.filter {
            it.sourceKey != record.sourceKey && (it.canonicalPath == null || record.canonicalPath == null)
        } else emptyList()
        return (canonical.filter(::available) + unambiguous).distinctBy { it.uri }.filter { it.uri != record.uri }
    }

    private inline fun <T> providerOrNull(action: () -> T): T? = try {
        action()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }

    private data class AccessScope(val permission: MediaAccess, val revision: Long)
    private data class CatalogPreferences(val filter: FilterConfig, val allFiles: Boolean)
    private class ScanInvalidated : Exception()
}

private fun String.isAlternateSource() = startsWith("content://") || startsWith("files:")

private val SafRoot.key get() = "$volume:$relativePath"
private fun SafRoot.asFolder() = VideoFolder(volume, relativePath, name, 0)
private fun FolderRule.asFolder() = VideoFolder(volume, relativePath, name, 0)
