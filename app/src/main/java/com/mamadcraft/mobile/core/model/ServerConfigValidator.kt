package com.mamadcraft.mobile.core.model

/** Fields a validation error can refer to. */
enum class ValidationErrorField { NAME, PORT, RCON_PORT, PLAYERS, MEMORY, HOST, VERSION, MOTD }

data class ValidationError(
    val field: ValidationErrorField,
    val messageKey: String,
)

/**
 * Pure validation for server configurations. Returns every problem so the
 * editor can highlight all fields at once.
 */
object ServerConfigValidator {

    fun validate(instance: ServerInstance): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()

        if (instance.name.isBlank()) {
            errors += ValidationError(ValidationErrorField.NAME, "vname_required")
        } else if (instance.name.length > 48) {
            errors += ValidationError(ValidationErrorField.NAME, "vname_too_long")
        }

        if (instance.version.isBlank()) {
            errors += ValidationError(ValidationErrorField.VERSION, "vversion_required")
        }

        if (instance.port !in 1..65535) {
            errors += ValidationError(ValidationErrorField.PORT, "vport_range")
        }
        if (instance.rconPort !in 1..65535) {
            errors += ValidationError(ValidationErrorField.RCON_PORT, "vrcon_range")
        } else if (instance.rconPort == instance.port) {
            errors += ValidationError(ValidationErrorField.RCON_PORT, "vport_conflict")
        }

        if (instance.maxPlayers !in 1..1000) {
            errors += ValidationError(ValidationErrorField.PLAYERS, "vplayers_range")
        }

        if (instance.memoryMb !in 512..16384 || instance.memoryMb % 512 != 0) {
            errors += ValidationError(ValidationErrorField.MEMORY, "vmemory_range")
        }

        if (instance.runtime == ServerRuntime.REMOTE && instance.hostAddress.isNullOrBlank()) {
            errors += ValidationError(ValidationErrorField.HOST, "vhost_required")
        }

        if (instance.motd.length > 120) {
            errors += ValidationError(ValidationErrorField.MOTD, "vmotd_too_long")
        }

        return errors
    }
}
