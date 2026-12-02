package com.rcm.player.player

import androidx.media3.common.PlaybackException
import com.rcm.player.R
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackErrorTest {
    @Test fun distinguishesDeviceLimitsFromDecoderFailures() {
        assertEquals(R.string.player_codec_unsupported, playbackErrorLabel(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED))
        assertEquals(R.string.player_codec_unsupported, playbackErrorLabel(PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES))
        assertEquals(R.string.player_codec_error, playbackErrorLabel(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
    }

    @Test fun directsAudioFileAndContainerFailuresToDifferentActions() {
        assertEquals(R.string.player_audio_output_error, playbackErrorLabel(PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED))
        assertEquals(R.string.player_file_unreadable, playbackErrorLabel(PlaybackException.ERROR_CODE_IO_NO_PERMISSION))
        assertEquals(R.string.player_container_error, playbackErrorLabel(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED))
    }
}
