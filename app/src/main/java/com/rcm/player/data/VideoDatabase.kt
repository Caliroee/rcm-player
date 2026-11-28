package com.rcm.player.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["volume", "mediaId"], unique = true),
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
    )
}

@Entity(tableName = "scan_checkpoints")
internal data class ScanCheckpoint(
    @PrimaryKey val volume: String,
    val version: String,
    val generation: Long,
)

@Dao
internal interface VideoDao {
    @RawQuery(observedEntities = [VideoRecord::class, PlaybackState::class])
    fun pagedVideos(query: SupportSQLiteQuery): PagingSource<Int, VideoItem>

    @Query(
        """
        SELECT volume, relativePath, MIN(folderName) AS name, COUNT(*) AS count
        FROM videos WHERE volume IN (:volumes)
        GROUP BY volume, relativePath
        ORDER BY name COLLATE NOCASE, volume, relativePath
        """,
    )
    fun folders(volumes: List<String>): Flow<List<VideoFolder>>

    @Query("SELECT mediaId FROM videos WHERE volume = :volume")
    suspend fun ids(volume: String): List<Long>

    @Query("SELECT * FROM videos WHERE volume = :volume AND mediaId IN (:ids)")
    suspend fun records(volume: String, ids: List<Long>): List<VideoRecord>

    @Upsert
    suspend fun upsertVideos(records: List<VideoRecord>)

    @Query("DELETE FROM videos WHERE volume = :volume AND mediaId IN (:ids)")
    suspend fun deleteVideos(volume: String, ids: List<Long>)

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
}

@Database(
    entities = [VideoRecord::class, ScanCheckpoint::class, PlaybackState::class],
    version = 1,
    exportSchema = true,
)
internal abstract class VideoDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
}
