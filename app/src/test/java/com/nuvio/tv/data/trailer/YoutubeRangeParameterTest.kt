package com.nuvio.tv.data.trailer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeRangeParameterTest {
    private fun asked(host: String, path: String?) = YoutubeChunkedDataSourceFactory.takesRangeParameter(host, path)

    @Test
    fun `a whole video file is asked for in ranges`() {
        assertTrue(asked("rr1---sn-abc.googlevideo.com", "/videoplayback"))
    }

    @Test
    fun `a streamed trailer's playlists and pieces are asked for as they are`() {
        assertFalse(asked("manifest.googlevideo.com", "/api/manifest/hls_playlist/id/abc/playlist/index.m3u8"))
        assertFalse(asked("rr1---sn-abc.googlevideo.com", "/videoplayback/id/abc/itag/301/playlist/index.m3u8/sq/0/file/seg.ts"))
    }

    @Test
    fun `other sites are left alone`() {
        assertFalse(asked("example.com", "/videoplayback"))
        assertFalse(asked("rr1---sn-abc.googlevideo.com", null))
    }
}
