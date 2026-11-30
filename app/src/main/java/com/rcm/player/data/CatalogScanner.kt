package com.rcm.player.data

import android.content.Context
import androidx.room.withTransaction
import com.rcm.player.data.filter.FilterConfig
import com.rcm.player.data.filter.FilterDecision
import com.rcm.player.data.filter.FilterInput
import com.rcm.player.data.filter.FilterPipeline
import com.rcm.player.data.filter.FilterStatus
import com.rcm.player.data.filter.ItemOverride
import com.rcm.player.data.filter.VideoTrack
import com.rcm.player.performance.PerformanceController
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal class CatalogScanner(
    private val database: VideoDatabase,
    context: Context,
    performance: PerformanceController,
) {
    private val dao get() = database.videoDao()
    private val metadataReader = VideoMetadataReader(context, performance)

    suspend fun store(
        batch: List<VideoRecord>,
        policy: ScanPolicy,
        force: Boolean,
        current: () -> Boolean,
    ) {
        val uris = batch.map { it.uri }
        val prior = dao.records(uris).associateBy { it.uri }
        val cached = dao.metadata(uris).associateBy { it.uri }
        val now = System.currentTimeMillis()
        val deferred = mutableListOf<VideoRecord>()
        val ready = batch.mapNotNull { raw ->
            val record = raw.copy(discoveredAt = prior[raw.uri]?.discoveredAt ?: now)
            val metadata = cached[record.uri]?.takeIf { it.validFor(record, force) }
            val candidate = record.enriched(metadata)
            val decision = policy.decide(candidate, metadata)
            if (decision.status == FilterStatus.NEEDS_METADATA) {
                deferred.add(record)
                null
            } else {
                candidate.classified(decision)
            }
        }
        persist(ready, prior, current)
        for (group in deferred.chunked(MetadataGroupSize)) {
            if (!current()) break
            val probes = coroutineScope { group.map { record -> async { metadataReader.read(record) } }.awaitAll() }
            val checked = group.zip(probes) { raw, metadata ->
                val video = raw.enriched(metadata)
                video.classified(policy.decide(video, metadata))
            }
            persist(checked, prior, current, probes)
        }
    }

    fun quickDecision(record: VideoRecord, config: FilterConfig): FilterDecision =
        ScanPolicy(config, emptyList(), emptyList()).decide(record, null)

    private suspend fun persist(
        records: List<VideoRecord>,
        prior: Map<String, VideoRecord>,
        current: () -> Boolean,
        metadata: List<VideoMetadataCache> = emptyList(),
    ) {
        if (records.isEmpty() || !current()) return
        val changes = records.distinctBy { it.uri }.filterNot { it == prior[it.uri] }
        if (changes.isEmpty() && metadata.isEmpty()) return
        database.withTransaction {
            if (!current()) return@withTransaction
            if (metadata.isNotEmpty()) dao.saveMetadata(metadata)
            if (changes.isNotEmpty()) dao.upsertVideos(changes)
        }
    }

    private fun VideoMetadataCache.validFor(record: VideoRecord, force: Boolean): Boolean =
        sizeBytes == record.sizeBytes && modifiedAt == record.modifiedAt &&
            readerVersion == VideoMetadataReader.ReaderVersion &&
            (!force || videoTrack != VideoTrack.UNCONFIRMED.name && modifiedAt > 0 && sizeBytes > 0)

    private fun VideoRecord.enriched(cached: VideoMetadataCache?): VideoRecord =
        if (cached == null) this else copy(
            durationMs = durationMs.takeIf { it > 0 } ?: cached.durationMs,
            width = width.takeIf { it > 0 } ?: cached.width,
            height = height.takeIf { it > 0 } ?: cached.height,
        )

    private fun VideoRecord.classified(decision: FilterDecision): VideoRecord = copy(
        hidden = decision.isHidden,
        filterReasons = decision.reasons.joinToString(",") { it.name },
        filterList = decision.status == FilterStatus.FILTERED && decision.canRevealInFilteredList,
        outOfScope = decision.status == FilterStatus.IGNORED || decision.status == FilterStatus.NEEDS_METADATA,
    )

    private companion object {
        const val MetadataGroupSize = 12
    }
}

internal data class ScanPolicy(
    val filters: FilterConfig,
    val rules: List<FolderRule>,
    val overrides: List<StoredOverride>,
) {
    private val pipeline = FilterPipeline(filters)
    private val rulesByVolume = rules.groupBy(FolderRule::volume)
    private val itemOverrides = overrides.associate { it.key to it.decision }

    fun accepts(volume: String, relativePath: String): Boolean =
        rulesByVolume[volume].orEmpty().none { rule ->
            pathBelow(relativePath, rule.relativePath) && (
                !rule.enabled || rule.excluded || !rule.recursive && relativePath != rule.relativePath
            )
        }

    fun decide(record: VideoRecord, metadata: VideoMetadataCache?): FilterDecision {
        val override = itemOverrides[record.overrideKey]?.let { value ->
            ItemOverride.entries.firstOrNull { it.name == value }
        } ?: ItemOverride.DEFAULT
        val track = metadata?.videoTrack?.let { value ->
            VideoTrack.entries.firstOrNull { it.name == value }
        } ?: VideoTrack.UNKNOWN
        val path = if (record.relativePath.isEmpty()) record.name else "${record.relativePath}/${record.name}"
        return pipeline.evaluate(
            FilterInput(
                displayName = record.name,
                relativePath = path,
                mimeType = record.mimeType,
                sizeBytes = record.sizeBytes.takeIf { it > 0 },
                durationMs = record.durationMs.takeIf { it > 0 },
                width = record.width.takeIf { it > 0 },
                height = record.height.takeIf { it > 0 },
                hasNomediaAncestor = record.hasNomedia,
                override = override,
                videoTrack = track,
                inScope = accepts(record.volume, record.relativePath),
                metadataInspected = metadata != null,
            ),
        )
    }
}

internal val VideoRecord.overrideKey get() = canonicalPath?.let { "path:$it" } ?: "uri:$uri"
