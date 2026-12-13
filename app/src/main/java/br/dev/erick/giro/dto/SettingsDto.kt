package br.dev.erick.giro.dto

/** Backup card on the settings screen (RF47). */
data class BackupState(
    val busy: Boolean = false,
    /** Message after an export or a failed restore, in pt-BR. */
    val message: String? = null,
    /** A restore finished: the app must restart to read the new data. */
    val restored: Boolean = false,
)
