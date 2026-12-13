package br.dev.erick.giro.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.dev.erick.giro.dto.BackupState
import br.dev.erick.giro.exception.BackupException
import br.dev.erick.giro.service.BackupService
import br.dev.erick.giro.service.RecordingSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Save everything to a zip and bring it back (RF47). */
class BackupViewModel(
    private val backup: BackupService,
    private val recording: RecordingSessionService,
    private val resolver: ContentResolver,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    fun suggestedName(): String = BackupService.fileName(System.currentTimeMillis())

    fun export(target: Uri) = run("Backup salvo") {
        val out = resolver.openOutputStream(target, "wt") ?: throw BackupException("Não deu para abrir o arquivo")
        out.use { backup.export(it) }
    }

    fun restore(source: Uri) {
        if (recording.isActive) {
            _state.update { it.copy(message = "Pare a gravação antes de restaurar um backup") }
            return
        }
        run(null) {
            val input = resolver.openInputStream(source) ?: throw BackupException("Não deu para abrir o arquivo")
            input.use { backup.restore(it) }
            _state.update { it.copy(restored = true) }
        }
    }

    fun restart() = backup.restartApp()

    fun dismiss() = _state.update { it.copy(message = null) }

    private fun run(done: String?, block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = try {
                block()
                done
            } catch (e: BackupException) {
                e.message
            } catch (e: Exception) {
                "Algo deu errado: ${e.message ?: e.javaClass.simpleName}"
            }
            _state.update { it.copy(busy = false, message = message) }
        }
    }

    companion object {
        val Factory = containerFactory { c, _ -> BackupViewModel(c.backup, c.recording, c.context.contentResolver) }
    }
}
