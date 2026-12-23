package dev.hridaya.kubenexus.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.domain.model.LogPasteSettings
import dev.hridaya.kubenexus.domain.usecase.UploadLogsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val uploadLogs: UploadLogsUseCase,
) : ViewModel() {

    val logPasteSettings: StateFlow<LogPasteSettings> =
        uploadLogs.settings.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            LogPasteSettings.DEFAULT
        )

    suspend fun detectLogPasteServer(host: String) = uploadLogs.detect(host)

    fun saveLogPasteSettings(settings: LogPasteSettings) {
        viewModelScope.launch { uploadLogs.save(settings) }
    }
}
