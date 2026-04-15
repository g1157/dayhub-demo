package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CliProxyPayloadParserTest {
    @Test
    fun parsesArrayPayload() {
        assertEquals(2, CliProxyPayloadParser.parseCredentialCount("""[{"id":1},{"id":2}]"""))
    }

    @Test
    fun parsesCountObject() {
        assertEquals(5, CliProxyPayloadParser.parseCredentialCount("""{"count":5}"""))
    }

    @Test
    fun parsesCredentialStatsFromFilesPayload() {
        val stats = CliProxyPayloadParser.parseCredentialStats(
            """
            {
              "files": [
                {"name": "a", "status": "ok"},
                {"name": "b", "status_message": "Unauthorized"},
                {"name": "c", "status_message": "quota exhausted"},
                {"name": "d", "disabled": true}
              ]
            }
            """.trimIndent(),
        )

        assertEquals(4, stats?.total)
        assertEquals(1, stats?.available)
        assertEquals(1, stats?.unauthorized)
        assertEquals(1, stats?.quotaExhausted)
        assertEquals(1, stats?.disabled)
    }

    @Test
    fun returnsNullForInvalidPayload() {
        assertNull(CliProxyPayloadParser.parseCredentialCount("not-json"))
    }
}
