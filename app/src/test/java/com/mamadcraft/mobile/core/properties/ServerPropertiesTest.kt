package com.mamadcraft.mobile.core.properties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerPropertiesTest {

    @Test
    fun `parses settings comments and blank lines`() {
        val props = ServerProperties.parse(
            """
            # main settings
            motd=A Minecraft Server

            server-port=25565
            """.trimIndent(),
        )
        assertEquals("A Minecraft Server", props["motd"])
        assertEquals("25565", props["server-port"])
        assertEquals(2, props.asMap().size)
    }

    @Test
    fun `set updates existing key in place and appends new keys`() {
        val props = ServerProperties.parse("a=1\nb=2\n")
        props.set("b", "9")
        props.set("c", "3")
        assertEquals("9", props["b"])
        assertEquals("3", props["c"])
        val text = props.serialize()
        // "b" stays before "c" in the output (order preserved).
        assertTrue(text.indexOf("b=9") < text.indexOf("c=3"))
    }

    @Test
    fun `values are escaped like vanilla`() {
        val props = ServerProperties.parse("motd=Hello\\: World\\=1\\\\x\n")
        assertEquals("Hello: World=1\\x", props["motd"])
        props.set("motd", "Back\\slash: and=equals")
        assertEquals("motd=Back\\\\slash\\: and\\=equals", props.serialize().trim())
    }

    @Test
    fun `round trip preserves content`() {
        val original = """
            # header
            gamemode=survival
            level-name=Mamad\: Test
            pvp=true
            """.trimIndent() + "\n"
        val reparsed = ServerProperties.parse(ServerProperties.parse(original).serialize())
        assertEquals(reparsed.serialize(), ServerProperties.parse(original).serialize())
        assertEquals("Mamad: Test", reparsed["level-name"])
    }

    @Test
    fun `newlines escape inside values`() {
        val props = ServerProperties.empty()
        props.set("motd", "line1\nline2")
        val text = props.serialize()
        assertTrue(text.contains("\\n"))
        val reparsed = ServerProperties.parse(text)
        assertEquals("line1\nline2", reparsed["motd"])
    }
}
