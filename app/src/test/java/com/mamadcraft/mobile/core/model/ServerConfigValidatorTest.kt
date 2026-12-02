package com.mamadcraft.mobile.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerConfigValidatorTest {

    private fun validInstance(): ServerInstance = ServerInstance(
        id = "test",
        name = "Mamad Craft",
        version = "1.21.4",
        port = 25565,
        rconPort = 25575,
        maxPlayers = 10,
        memoryMb = 2048,
    )

    @Test
    fun `valid configuration passes`() {
        assertTrue(ServerConfigValidator.validate(validInstance()).isEmpty())
    }

    @Test
    fun `blank name is rejected`() {
        val errors = ServerConfigValidator.validate(validInstance().copy(name = "  "))
        assertEquals(1, errors.size)
        assertEquals(ValidationErrorField.NAME, errors[0].field)
        assertEquals("vname_required", errors[0].messageKey)
    }

    @Test
    fun `invalid ports and conflicts are rejected`() {
        val errors = ServerConfigValidator.validate(validInstance().copy(port = 0))
        assertTrue(errors.any { it.field == ValidationErrorField.PORT })

        val conflict = ServerConfigValidator.validate(validInstance().copy(rconPort = 25565))
        assertTrue(conflict.any { it.field == ValidationErrorField.RCON_PORT && it.messageKey == "vport_conflict" })

        val outOfRange = ServerConfigValidator.validate(validInstance().copy(rconPort = 70000))
        assertTrue(outOfRange.any { it.field == ValidationErrorField.RCON_PORT && it.messageKey == "vrcon_range" })
    }

    @Test
    fun `players memory and host rules are enforced`() {
        assertTrue(
            ServerConfigValidator.validate(validInstance().copy(maxPlayers = 1001))
                .any { it.field == ValidationErrorField.PLAYERS },
        )
        assertTrue(
            ServerConfigValidator.validate(validInstance().copy(memoryMb = 1000))
                .any { it.field == ValidationErrorField.MEMORY },
        )
        assertTrue(
            ServerConfigValidator.validate(validInstance().copy(memoryMb = 1537))
                .any { it.field == ValidationErrorField.MEMORY },
        )
        val remoteNoHost = validInstance().copy(runtime = ServerRuntime.REMOTE, hostAddress = null)
        val errors = ServerConfigValidator.validate(remoteNoHost)
        assertTrue(errors.any { it.field == ValidationErrorField.HOST && it.messageKey == "vhost_required" })
        assertNotNull(errors.firstOrNull())
    }

    @Test
    fun `remote server with host passes`() {
        val remote = validInstance().copy(runtime = ServerRuntime.REMOTE, hostAddress = "mc.example.com")
        assertTrue(ServerConfigValidator.validate(remote).isEmpty())
    }

    @Test
    fun `blank version is rejected`() {
        val errors = ServerConfigValidator.validate(validInstance().copy(version = ""))
        assertEquals(ValidationErrorField.VERSION, errors[0].field)
        assertNull(null)
    }

    @Test
    fun `long motd is rejected`() {
        val errors = ServerConfigValidator.validate(validInstance().copy(motd = "x".repeat(121)))
        assertTrue(errors.any { it.field == ValidationErrorField.MOTD })
    }
}
