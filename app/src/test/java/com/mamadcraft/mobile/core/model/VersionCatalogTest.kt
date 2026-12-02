package com.mamadcraft.mobile.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCatalogTest {

    @Test
    fun `java software have curated versions`() {
        for (software in listOf(
            ServerSoftware.VANILLA,
            ServerSoftware.PAPER,
            ServerSoftware.SPIGOT,
            ServerSoftware.FABRIC,
            ServerSoftware.FORGE,
        )) {
            assertTrue(
                "No versions for $software",
                VersionCatalog.versionsFor(ServerEdition.JAVA, software).isNotEmpty(),
            )
        }
    }

    @Test
    fun `bedrock has its own list`() {
        assertEquals(
            VersionCatalog.bedrockVersions,
            VersionCatalog.versionsFor(ServerEdition.BEDROCK, ServerSoftware.BEDROCK_DEDICATED),
        )
    }

    @Test
    fun `plugin directories map to software`() {
        assertEquals("plugins", VersionCatalog.pluginDirName(ServerSoftware.PAPER))
        assertEquals("plugins", VersionCatalog.pluginDirName(ServerSoftware.SPIGOT))
        assertEquals("mods", VersionCatalog.pluginDirName(ServerSoftware.FABRIC))
        assertEquals("mods", VersionCatalog.pluginDirName(ServerSoftware.FORGE))
        assertNull(VersionCatalog.pluginDirName(ServerSoftware.VANILLA))
        assertNull(VersionCatalog.pluginDirName(ServerSoftware.BEDROCK_DEDICATED))
    }

    @Test
    fun `default ports follow convention`() {
        assertEquals(25565, VersionCatalog.defaultPort(ServerEdition.JAVA))
        assertEquals(19132, VersionCatalog.defaultPort(ServerEdition.BEDROCK))
        assertEquals(25575, VersionCatalog.defaultRconPort(ServerEdition.JAVA))
        assertEquals(25575, VersionCatalog.defaultRconPort(ServerEdition.BEDROCK))
    }

    @Test
    fun `world directories differ per edition`() {
        assertEquals(listOf("world", "world_nether", "world_the_end"), VersionCatalog.worldDirectories(ServerEdition.JAVA))
        assertEquals(listOf("worlds"), VersionCatalog.worldDirectories(ServerEdition.BEDROCK))
    }
}
