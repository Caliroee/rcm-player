package com.rcm.player.player

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rcm.player.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

private val PreviewDispatcher = Dispatchers.IO.limitedParallelism(1)
private const val PreviewWidth = 192
private const val PreviewHeight = 192

@RequiresApi(27)
@Composable
internal fun SeekFramePreview(mediaId: String, positionMs: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val position by rememberUpdatedState(positionMs)
    var frame by remember(mediaId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(context, mediaId) {
        snapshotFlow { position / 500L * 500L }.conflate().collect { frameTime ->
            frame = withContext(PreviewDispatcher) {
                val uri = localPlaybackUri(Uri.parse(mediaId)) ?: return@withContext null
                try {
                    val retriever = MediaMetadataRetriever()
                    try {
                        if (uri.scheme == "file") retriever.setDataSource(requireNotNull(uri.path))
                        else retriever.setDataSource(context, uri)
                        retriever.getScaledFrameAtTime(
                            frameTime * 1_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, PreviewWidth, PreviewHeight,
                        )
                    } finally {
                        retriever.release()
                    }
                } catch (_: IOException) {
                    null
                } catch (_: RuntimeException) {
                    null
                }
            }
            delay(220)
        }
    }
    frame?.let { bitmap ->
        Surface(modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = stringResource(R.string.player_seek_preview),
                modifier = Modifier.size(width = 152.dp, height = 92.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
