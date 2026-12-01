package com.rcm.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoFileNameTest {
    @Test fun preservesTheExtensionAndAccents() {
        assertEquals("Vídeo novo.MP4", renamedVideoName(" Vídeo novo ", "Vídeo antigo.MP4"))
        assertEquals("Novo", renamedVideoName("Novo", "Sem extensão"))
    }

    @Test fun rejectsPathsAndInvalidNames() {
        for (name in listOf("", "..", "subpasta/arquivo", "diretório\\arquivo", "nome\ninválido")) {
            assertNull(renamedVideoName(name, "Vídeo.mp4"))
        }
    }

    @Test fun countsUtf8BytesIncludingTheExtension() {
        assertEquals("é".repeat(125) + ".mp4", renamedVideoName("é".repeat(125), "Vídeo.mp4"))
        assertNull(renamedVideoName("é".repeat(126), "Vídeo.mp4"))
    }
}
