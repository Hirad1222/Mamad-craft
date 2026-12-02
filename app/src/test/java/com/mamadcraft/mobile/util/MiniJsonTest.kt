package com.mamadcraft.mobile.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniJsonTest {

    @Test
    fun `parses nested objects and arrays`() {
        val json = """
            {"version":{"name":"1.21.4","protocol":769},"players":{"online":3,"max":20},
             "description":{"text":"Hello ","extra":[{"text":"world"},{"text":"!"}]},
             "flags":[true,false,null]}
        """.trimIndent()
        val root = MiniJson.asMap(MiniJson.parse(json))!!
        val version = MiniJson.asMap(root["version"])!!
        assertEquals("1.21.4", MiniJson.str(version, "name"))
        assertEquals(769, MiniJson.int(version, "protocol"))
        val players = MiniJson.asMap(root["players"])!!
        assertEquals(3, MiniJson.int(players, "online"))
        assertEquals(20, MiniJson.int(players, "max"))
        val flags = MiniJson.asList(root["flags"])!!
        assertEquals(true, flags[0])
        assertEquals(false, flags[1])
        assertNull(flags[2])
    }

    @Test
    fun `handles string escapes including unicode`() {
        val json = """{"a":"line\nbreak","b":"quote\"inside","c":"\u00e9\u4e2d","d":"back\\slash","e":"tab\ttab"}"""
        val root = MiniJson.asMap(MiniJson.parse(json))!!
        assertEquals("line\nbreak", MiniJson.str(root, "a"))
        assertEquals("quote\"inside", MiniJson.str(root, "b"))
        assertEquals("\u00e9\u4e2d", MiniJson.str(root, "c"))
        assertEquals("back\\slash", MiniJson.str(root, "d"))
        assertEquals("tab\ttab", MiniJson.str(root, "e"))
    }

    @Test
    fun `numbers become long or double`() {
        val root = MiniJson.asMap(MiniJson.parse("""{"i":769,"f":1.5,"neg":-42,"exp":2e3}"""))!!
        assertEquals(769L, root["i"])
        assertEquals(1.5, root["f"] as Double, 0.0001)
        assertEquals(-42L, root["neg"])
        assertEquals(2000.0, root["exp"] as Double, 0.0001)
    }

    @Test
    fun `rejects malformed input`() {
        for (bad in listOf("{", "{\"a\":}", "[1,]", "\"unclosed", "{\"a\" 1}", "tru", "nope")) {
            val threw = try {
                MiniJson.parse(bad)
                false
            } catch (e: MiniJson.JsonParseException) {
                true
            }
            assertTrue("Should reject: $bad", threw)
        }
    }

    @Test
    fun `empty structures parse`() {
        val root = MiniJson.asMap(MiniJson.parse("""{"obj":{},"arr":[]}"""))!!
        assertTrue(MiniJson.asMap(root["obj"])!!.isEmpty())
        assertTrue(MiniJson.asList(root["arr"])!!.isEmpty())
    }
}
