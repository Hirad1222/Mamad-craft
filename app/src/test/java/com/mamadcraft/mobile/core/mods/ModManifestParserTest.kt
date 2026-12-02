package com.mamadcraft.mobile.core.mods

import com.mamadcraft.mobile.core.model.ModType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModManifestParserTest {

    private fun jarOf(entries: Map<String, String>): ByteArrayInputStream {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return ByteArrayInputStream(buffer.toByteArray())
    }

    @Test
    fun `parses fabric mod json`() {
        val jar = jarOf(
            mapOf(
                "fabric.mod.json" to """
                    {"id":"mamadcore","name":"Mamad Core","version":"2.1.0",
                     "depends":{"fabricloader":">=0.15.0","minecraft":"~1.21.1"}}
                """.trimIndent(),
            ),
        )
        val manifest = ModManifestParser.parseJarStream(jar)
        assertNotNull(manifest)
        assertEquals(ModType.FABRIC, manifest!!.type)
        assertEquals("mamadcore", manifest.modId)
        assertEquals("Mamad Core", manifest.name)
        assertEquals("2.1.0", manifest.version)
        assertEquals("~1.21.1", manifest.mcVersionConstraint)
    }

    @Test
    fun `parses forge mods toml with minecraft dependency`() {
        val toml = """
            modLoader="javafml"
            loaderVersion="[48,)"

            [[mods]]
            modId="mamadtools"
            version="1.3.2"
            displayName="Mamad Tools"

            [[dependencies.mamadtools]]
            modId="forge"
            mandatory=true
            versionRange="[48,)"

            [[dependencies.minecraft]]
            modId="minecraft"
            mandatory=true
            versionRange="[1.20.1,1.21)"
        """.trimIndent()
        val manifest = ModManifestParser.parseForgeToml(toml, ModType.FORGE)
        assertEquals(ModType.FORGE, manifest!!.type)
        assertEquals("mamadtools", manifest.modId)
        assertEquals("Mamad Tools", manifest.name)
        assertEquals("1.3.2", manifest.version)
        assertEquals("[1.20.1,1.21)", manifest.mcVersionConstraint)
    }

    @Test
    fun `parses bukkit plugin yml`() {
        val yaml = """
            name: MamadEssentials
            version: 5.0.1
            main: ir.mamadcraft.essentials.EssentialsPlugin
            api-version: '1.20'
            commands:
              kit:
                description: Give a kit
        """.trimIndent()
        val manifest = ModManifestParser.parsePluginYaml(yaml, ModType.BUKKIT)
        assertEquals(ModType.BUKKIT, manifest!!.type)
        assertEquals("MamadEssentials", manifest.name)
        assertEquals("5.0.1", manifest.version)
        assertEquals("1.20", manifest.mcVersionConstraint)
    }

    @Test
    fun `jar without known manifest yields null`() {
        val jar = jarOf(mapOf("random/file.txt" to "hello"))
        assertNull(ModManifestParser.parseJarStream(jar))
    }

    @Test
    fun `simple yaml parser reads only top level scalars`() {
        val fields = ModManifestParser.parseSimpleYamlTopLevel(
            """
            name: A
            version: "1.0"
            nested:
              key: value
            commands:
              - one
            # comment: ignored
            """.trimIndent(),
        )
        assertEquals("A", fields["name"])
        assertEquals("1.0", fields["version"])
        assertNull(fields["nested"])
        assertNull(fields["commands"])
    }
}

class CompatibilityCheckerTest {

    @Test
    fun `minimum version extraction covers common syntaxes`() {
        assertEquals("1.21", CompatibilityChecker.minimumVersion(">=1.21"))
        assertEquals("1.20.1", CompatibilityChecker.minimumVersion("[1.20.1,)"))
        assertEquals("1.20", CompatibilityChecker.minimumVersion("1.20.x"))
        assertEquals(null, CompatibilityChecker.minimumVersion("*"))
        assertEquals(null, CompatibilityChecker.minimumVersion(""))
    }

    @Test
    fun `ge constraint compares numerically not lexicographically`() {
        assertEquals(0, CompatibilityChecker.compareVersions("1.21.4", "1.21.4"))
        assertTrue(CompatibilityChecker.compareVersions("1.9", "1.10") < 0)
        assertTrue(CompatibilityChecker.compareVersions("1.21.1", "1.21") > 0)
        assertTrue(CompatibilityChecker.compareVersions("1.20", "1.20.1") < 0)
    }

    @Test
    fun `compatibility verdicts are honest`() {
        val fabric = com.mamadcraft.mobile.core.model.ModManifest(
            type = ModType.FABRIC,
            modId = "m",
            mcVersionConstraint = ">=1.21",
        )
        assertEquals(
            CompatibilityLevel.OK,
            CompatibilityChecker.check("1.21.4", fabric).level,
        )
        assertEquals(
            CompatibilityLevel.INCOMPATIBLE,
            CompatibilityChecker.check("1.20.4", fabric).level,
        )

        val bukkit = com.mamadcraft.mobile.core.model.ModManifest(
            type = ModType.BUKKIT,
            modId = "p",
            mcVersionConstraint = "'1.20'",
        )
        assertEquals(CompatibilityLevel.OK, CompatibilityChecker.check("1.21.1", bukkit).level)

        val exact = com.mamadcraft.mobile.core.model.ModManifest(
            type = ModType.FABRIC,
            modId = "e",
            mcVersionConstraint = "1.21.4",
        )
        assertEquals(CompatibilityLevel.OK, CompatibilityChecker.check("1.21.4", exact).level)
        assertEquals(CompatibilityLevel.REVIEW, CompatibilityChecker.check("1.21.1", exact).level)

        assertEquals(CompatibilityLevel.UNKNOWN, CompatibilityChecker.check("1.21.4", null).level)
    }
}
