package com.librarium.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librarium.app.domain.backup.BackupPreview
import com.librarium.app.domain.backup.BackupSummary
import com.librarium.app.domain.backup.ImportMode
import com.librarium.app.domain.backup.ImportSummary
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.repository.BackupRepository
import com.librarium.app.domain.repository.StatisticsRepository
import com.librarium.app.domain.repository.WorkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUiState(
    val works: Int = 0,
    val completedRecords: Int = 0,
    val activeRecords: Int = 0,
    val busy: Boolean = false,
)

sealed interface SettingsEvent {
    data class Exported(val summary: BackupSummary) : SettingsEvent
    data class PreviewReady(val preview: BackupPreview) : SettingsEvent
    data class Imported(val summary: ImportSummary) : SettingsEvent
    data class ShowError(val error: DomainError) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    workRepository: WorkRepository,
    statisticsRepository: StatisticsRepository,
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val busy = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        workRepository.observeLibrary(),
        statisticsRepository.observeStatistics(),
        busy,
    ) { library, statistics, busy ->
        SettingsUiState(
            works = library.size,
            completedRecords = statistics.completedRecords,
            activeRecords = statistics.activeRecords,
            busy = busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    val events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)

    fun export(uri: Uri) = runBackup {
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw DomainException(DomainError.IO_ERROR)
        output.use { stream ->
            val summary = withContext(Dispatchers.IO) { backupRepository.exportTo(stream) }
            events.emit(SettingsEvent.Exported(summary))
        }
    }

    fun inspect(uri: Uri) = runBackup {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw DomainException(DomainError.IO_ERROR)
        input.use { stream ->
            val preview = withContext(Dispatchers.IO) { backupRepository.inspect(stream) }
            events.emit(SettingsEvent.PreviewReady(preview))
        }
    }

    fun restore(uri: Uri, mode: ImportMode) = runBackup {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw DomainException(DomainError.IO_ERROR)
        input.use { stream ->
            val summary = withContext(Dispatchers.IO) { backupRepository.restore(stream, mode) }
            events.emit(SettingsEvent.Imported(summary))
        }
    }

    private fun runBackup(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                block()
            } catch (exception: Exception) {
                events.emit(
                    SettingsEvent.ShowError((exception as? DomainException)?.error ?: DomainError.IO_ERROR),
                )
            } finally {
                busy.value = false
            }
        }
    }
}
