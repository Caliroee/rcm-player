package com.rcm.player.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["sourceKey", "mediaId"]),
        Index(value = ["canonicalPath"]),
        Index(value = ["fingerprint"]),
        Index(value = ["volume", "relativePath", "searchName"]),
        Index(value = ["searchName"]),
        Index(value = ["modifiedAt"]),
        Index(value = ["durationMs"]),
        Index(value = ["sizeBytes"]),
    ],
)
internal data class VideoRecord(
    @PrimaryKey val uri: String,
    val mediaId: Long,
    val name: String,
    val searchName: String,
    val folderName: String,
    val relativePath: String,
    val volume: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val discoveredAt: Long,
    @ColumnInfo(defaultValue = "''") val sourceKey: String = volume,
    @ColumnInfo(defaultValue = "0") val sourceRank: Int = 0,
    val canonicalPath: String? = null,
    val fingerprint: String? = videoFingerprint(name, sizeBytes, modifiedAt),
    val parentUri: String? = null,
    @ColumnInfo(defaultValue = "0") val hasNomedia: Boolean = false,
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
    @ColumnInfo(defaultValue = "''") val filterReasons: String = "",
    @ColumnInfo(defaultValue = "0") val filterList: Boolean = false,
    @ColumnInfo(defaultValue = "0") val outOfScope: Boolean = false,
) {
    fun item(playback: PlaybackState?) = VideoItem(
        uri = uri,
        name = name,
        folderName = folderName,
        relativePath = relativePath,
        volume = volume,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        modifiedAt = modifiedAt,
        durationMs = durationMs,
        width = width,
        height = height,
        positionMs = playback?.positionMs ?: 0,
        lastPlayedAt = playback?.lastPlayedAt ?: 0,
        discoveredAt = discoveredAt,
        hidden = hidden,
        filterReasons = filterReasons,
    )
}

@Entity(tableName = "scan_checkpoints")
internal data class ScanCheckpoint(
    @PrimaryKey val volume: String,
    val version: String,
    val generation: Long,
)

@Entity(tableName = "saf_roots")
internal data class SafRoot(
    @PrimaryKey val treeUri: String,
    val name: String,
    val volume: String,
    val relativePath: String,
)

@Entity(tableName = "folder_rules")
internal data class FolderRule(
    @PrimaryKey val key: String,
    val volume: String,
    val relativePath: String,
    val name: String,
    val enabled: Boolean = true,
    val recursive: Boolean = true,
    val excluded: Boolean = false,
)

@Entity(tableName = "filter_overrides")
internal data class StoredOverride(@PrimaryKey val key: String, val decision: String)

@Entity(tableName = "video_favorites")
internal data class FavoriteVideo(@PrimaryKey val identity: String)

@Entity(tableName = "video_metadata")
internal data class VideoMetadataCache(
    @PrimaryKey val uri: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val readerVersion: Int,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val videoTrack: String,
)

@Dao
internal interface VideoDao {
    @RawQuery(observedEntities = [VideoRecord::class, PlaybackState::class, FavoriteVideo::class])
    fun pagedVideos(query: SupportSQLiteQuery): PagingSource<Int, VideoItem>

    @RawQuery(observedEntities = [VideoRecord::class])
    fun folders(query: SupportSQLiteQuery): Flow<List<VideoFolder>>

    @RawQuery(observedEntities = [VideoRecord::class, PlaybackState::class])
    fun watchResumeCandidate(query: SupportSQLiteQuery): Flow<VideoItem?>

    @RawQuery
    suspend fun rows(query: SupportSQLiteQuery): List<VideoItem>

    @Query("SELECT uri FROM videos WHERE sourceKey = :source")
    suspend fun sourceUris(source: String): List<String>

    @Query("SELECT DISTINCT sourceKey FROM videos WHERE sourceRank = :rank")
    suspend fun sourceKeys(rank: Int): List<String>

    @Query("SELECT * FROM videos WHERE sourceKey = :source AND mediaId IN (:ids)")
    suspend fun mediaRecords(source: String, ids: List<Long>): List<VideoRecord>

    @Query("SELECT * FROM videos WHERE uri IN (:uris)")
    suspend fun records(uris: List<String>): List<VideoRecord>

    @Query("SELECT * FROM videos WHERE uri = :uri")
    suspend fun record(uri: String): VideoRecord?

    @Query("SELECT * FROM videos WHERE sourceKey = :source AND uri > :afterUri ORDER BY uri LIMIT :limit")
    suspend fun sourcePage(source: String, afterUri: String, limit: Int): List<VideoRecord>

    @Query("UPDATE videos SET outOfScope = 1 WHERE sourceKey = :source AND outOfScope = 0")
    suspend fun markUnconfirmed(source: String)

    @Query("SELECT * FROM videos WHERE canonicalPath = :path")
    suspend fun aliases(path: String): List<VideoRecord>

    @Query("SELECT * FROM videos WHERE fingerprint = :fingerprint")
    suspend fun matchingFingerprint(fingerprint: String): List<VideoRecord>

    @Upsert
    suspend fun upsertVideos(records: List<VideoRecord>)

    @Query("DELETE FROM videos WHERE uri IN (:uris)")
    suspend fun deleteVideos(uris: List<String>)

    @Query("DELETE FROM videos WHERE sourceKey = :source")
    suspend fun deleteSource(source: String)

    @Query("SELECT * FROM saf_roots")
    fun watchSafRoots(): Flow<List<SafRoot>>

    @Query("SELECT * FROM saf_roots")
    suspend fun safRoots(): List<SafRoot>

    @Upsert
    suspend fun saveRoot(root: SafRoot)

    @Query("DELETE FROM saf_roots WHERE treeUri = :treeUri")
    suspend fun deleteRoot(treeUri: String)

    @Query("SELECT * FROM folder_rules")
    fun watchFolderRules(): Flow<List<FolderRule>>

    @Query("SELECT * FROM folder_rules")
    suspend fun folderRules(): List<FolderRule>

    @Query("SELECT * FROM folder_rules WHERE `key` = :key")
    suspend fun folderRule(key: String): FolderRule?

    @Upsert
    suspend fun saveFolderRule(rule: FolderRule)

    @Query("SELECT * FROM filter_overrides")
    suspend fun overrides(): List<StoredOverride>

    @Query("DELETE FROM filter_overrides WHERE `key` = :key")
    suspend fun deleteOverride(key: String)

    @Upsert
    suspend fun saveOverride(override: StoredOverride)

    @Query("SELECT * FROM video_metadata WHERE uri IN (:uris)")
    suspend fun metadata(uris: List<String>): List<VideoMetadataCache>

    @Upsert
    suspend fun saveMetadata(records: List<VideoMetadataCache>)

    @Query("SELECT * FROM scan_checkpoints WHERE volume = :volume")
    suspend fun checkpoint(volume: String): ScanCheckpoint?

    @Upsert
    suspend fun updateCheckpoint(checkpoint: ScanCheckpoint)

    @Query("DELETE FROM scan_checkpoints WHERE volume = :volume")
    suspend fun clearCheckpoint(volume: String)

    @Query("SELECT * FROM video_playback WHERE uri = :uri")
    suspend fun playback(uri: String): PlaybackState?

    @Upsert
    suspend fun savePlayback(state: PlaybackState)

    @Query("UPDATE video_playback SET positionMs = 0, lastPlayedAt = 0 WHERE positionMs != 0 OR lastPlayedAt != 0")
    suspend fun clearPlaybackHistory()

    @Upsert
    suspend fun saveFavorite(favorite: FavoriteVideo)

    @Query("SELECT EXISTS(SELECT 1 FROM video_favorites WHERE identity = :identity)")
    suspend fun isFavorite(identity: String): Boolean

    @Query("SELECT * FROM filter_overrides WHERE `key` = :identity")
    suspend fun itemOverride(identity: String): StoredOverride?

    @Query("DELETE FROM video_favorites WHERE identity = :identity")
    suspend fun removeFavorite(identity: String)
}

@Database(
    entities = [
        VideoRecord::class, ScanCheckpoint::class, PlaybackState::class,
        SafRoot::class, FolderRule::class, StoredOverride::class, VideoMetadataCache::class, FavoriteVideo::class,
    ],
    version = 3,
    exportSchema = true,
)
internal abstract class VideoDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
}

internal val FavoritesMigration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS video_favorites (identity TEXT NOT NULL PRIMARY KEY)")
    }
}

internal val CatalogMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE videos ADD COLUMN sourceKey TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE videos ADD COLUMN sourceRank INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE videos ADD COLUMN canonicalPath TEXT")
        db.execSQL("ALTER TABLE videos ADD COLUMN fingerprint TEXT")
        db.execSQL("ALTER TABLE videos ADD COLUMN parentUri TEXT")
        db.execSQL("ALTER TABLE videos ADD COLUMN hasNomedia INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE videos ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE videos ADD COLUMN filterReasons TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE videos ADD COLUMN filterList INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE videos ADD COLUMN outOfScope INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE videos SET sourceKey = volume, outOfScope = 1")
        db.execSQL("DROP INDEX index_videos_volume_mediaId")
        db.execSQL("CREATE INDEX index_videos_sourceKey_mediaId ON videos (sourceKey, mediaId)")
        db.execSQL("CREATE INDEX index_videos_canonicalPath ON videos (canonicalPath)")
        db.execSQL("CREATE INDEX index_videos_fingerprint ON videos (fingerprint)")
        db.execSQL("DELETE FROM scan_checkpoints")
        db.execSQL("CREATE TABLE saf_roots (treeUri TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, volume TEXT NOT NULL, relativePath TEXT NOT NULL)")
        db.execSQL("CREATE TABLE folder_rules (`key` TEXT NOT NULL PRIMARY KEY, volume TEXT NOT NULL, relativePath TEXT NOT NULL, name TEXT NOT NULL, enabled INTEGER NOT NULL, recursive INTEGER NOT NULL, excluded INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE filter_overrides (`key` TEXT NOT NULL PRIMARY KEY, decision TEXT NOT NULL)")
        db.execSQL("CREATE TABLE video_metadata (uri TEXT NOT NULL PRIMARY KEY, sizeBytes INTEGER NOT NULL, modifiedAt INTEGER NOT NULL, readerVersion INTEGER NOT NULL, durationMs INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, videoTrack TEXT NOT NULL)")
    }
}
