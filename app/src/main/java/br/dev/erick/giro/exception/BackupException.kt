package br.dev.erick.giro.exception

/** A backup that cannot be restored; [message] is shown to the rider as is (pt-BR). */
class BackupException(message: String) : Exception(message)
