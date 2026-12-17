package com.rcm.player.data

import androidx.sqlite.db.SimpleSQLiteQuery

internal fun catalogVideoQuery(
    sources: List<String>,
    folder: VideoFolder? = null,
    query: String = "",
    sort: VideoSort = VideoSort.NAME,
    ascending: Boolean = true,
    recent: Boolean = false,
    filtered: Boolean = false,
    favorites: Boolean = false,
    hideHidden: Boolean = false,
    resumable: Boolean = false,
): SimpleSQLiteQuery {
    val args = sources.toMutableList<Any>()
    val filters = mutableListOf(catalogStatus("v", filtered), bestSource(filtered))
    if (folder != null) {
        filters.add("v.volume = ? AND v.relativePath = ?")
        args.add(folder.volume)
        args.add(folder.relativePath)
    }
    val search = normalizeSearch(query.trim())
    if (search.isNotEmpty()) {
        filters.add("instr(v.searchName, ?) > 0")
        args.add(search)
    }
    if (recent) filters.add("p.lastPlayedAt > 0")
    if (hideHidden) filters.add("NOT ${catalogHidden()}")
    if (resumable) {
        filters.add("p.positionMs > 0 AND (p.durationMs <= 0 OR p.positionMs + 1500 < p.durationMs)")
    }
    if (favorites) filters.add("f.identity IS NOT NULL")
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
        ${sourceClause(sources)}
        SELECT v.uri, v.name, v.folderName, v.relativePath, v.volume, v.mimeType,
               v.sizeBytes, v.modifiedAt, v.durationMs, v.width, v.height, v.discoveredAt,
               CASE WHEN ${catalogHidden()} THEN 1 ELSE 0 END AS hidden,
               v.filterReasons,
               COALESCE(p.positionMs, 0) AS positionMs, COALESCE(p.lastPlayedAt, 0) AS lastPlayedAt,
               f.identity IS NOT NULL AS isFavorite
        FROM videos v LEFT JOIN video_playback p ON p.uri = v.uri
        LEFT JOIN video_favorites f ON f.identity = COALESCE('path:' || v.canonicalPath, 'uri:' || v.uri)
        WHERE ${filters.joinToString(" AND ")}
        ORDER BY $recentOrder$order $direction, v.searchName ASC, v.uri ASC
        ${if (resumable) "LIMIT 1" else ""}
        """.trimIndent(),
        args.toTypedArray(),
    )
}

internal fun catalogFolderQuery(sources: List<String>, includeFilteredFolders: Boolean, hideHidden: Boolean = false): SimpleSQLiteQuery {
    val visibility = catalogStatus("v", filtered = false)
    val eligible = if (includeFilteredFolders) {
        "(${catalogStatus("v", true)} OR $visibility)"
    } else {
        "$visibility AND ${bestSource(filtered = false)}"
    }
    // Com um único MAX, o SQLite retorna a URI da mesma linha que a data mais recente.
    val projection = if (includeFilteredFolders) {
        """
        MIN(v.folderName) AS name, NULL AS coverUri, 0 AS modifiedAt,
        SUM(CASE WHEN $visibility AND ${bestSource(filtered = false)} THEN 1 ELSE 0 END) AS count
        """.trimIndent()
    } else {
        "v.folderName AS name, v.uri AS coverUri, MAX(v.modifiedAt) AS modifiedAt, COUNT(*) AS count"
    }
    return SimpleSQLiteQuery(
        """
        ${sourceClause(sources)}
        SELECT v.volume, v.relativePath, $projection
        FROM videos v WHERE $eligible ${if (hideHidden) "AND NOT ${catalogHidden()}" else ""}
        GROUP BY v.volume, v.relativePath
        ORDER BY name COLLATE NOCASE, v.volume, v.relativePath
        """.trimIndent(),
        sources.toTypedArray(),
    )
}

private fun catalogHidden() = """
    (v.hidden OR EXISTS (
        SELECT 1 FROM videos h WHERE h.canonicalPath = v.canonicalPath
        AND h.sourceKey IN (SELECT sourceKey FROM available)
        AND h.outOfScope = 0 AND (h.hidden = 1 OR h.hasNomedia = 1)
    ))
""".trimIndent()

private fun sourceClause(sources: List<String>) =
    "WITH available(sourceKey) AS (VALUES ${sources.joinToString(",") { "(?)" }})"

private fun catalogStatus(alias: String, filtered: Boolean): String {
    val status = if (filtered) "$alias.filterList = 1" else "$alias.filterReasons = ''"
    return """
        $alias.sourceKey IN (SELECT sourceKey FROM available) AND $alias.outOfScope = 0 AND $status
        AND NOT EXISTS (
            SELECT 1 FROM videos h WHERE h.canonicalPath = $alias.canonicalPath
            AND h.sourceKey IN (SELECT sourceKey FROM available) AND h.outOfScope = 0
            AND h.hasNomedia = 1 AND instr(h.filterReasons, 'NOMEDIA_ANCESTOR') > 0
        )
    """.trimIndent()
}

private fun bestSource(filtered: Boolean): String {
    val canonicalPredecessor = if (filtered) {
        "(${catalogStatus("x", false)} OR (${catalogStatus("x", true)} AND ${higherPriority("x")}))"
    } else {
        "(${catalogStatus("x", false)} AND ${higherPriority("x")})"
    }
    return """
        NOT EXISTS (
            SELECT 1 FROM videos x
            WHERE x.uri <> v.uri AND $canonicalPredecessor
            AND x.canonicalPath = v.canonicalPath
        )
        AND NOT EXISTS (
            SELECT 1 FROM videos x
            WHERE x.sourceKey <> v.sourceKey AND $canonicalPredecessor
            AND x.fingerprint = v.fingerprint
            AND (x.canonicalPath IS NULL OR v.canonicalPath IS NULL)
            AND (
                SELECT COUNT(DISTINCT COALESCE(same.canonicalPath, same.uri)) FROM videos same
                WHERE same.fingerprint = v.fingerprint
                AND same.sourceKey IN (SELECT sourceKey FROM available)
                AND same.outOfScope = 0
            ) = 2
        )
    """.trimIndent()
}

private fun higherPriority(alias: String) =
    "($alias.sourceRank < v.sourceRank OR ($alias.sourceRank = v.sourceRank AND $alias.uri < v.uri))"
