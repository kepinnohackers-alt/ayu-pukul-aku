package com.example.ui.cloud

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.firebase.CameraPreset
import com.example.firebase.PresetRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PresetsUiState {
    data object Loading : PresetsUiState
    data class Success(val presets: List<CameraPreset>) : PresetsUiState
    data class Error(val message: String) : PresetsUiState
}

class CloudPresetsViewModel(
    private val repository: PresetRepository,
    private val currentUserId: String
) : ViewModel() {

    val presetsState: StateFlow<PresetsUiState> = repository.observePresets(currentUserId)
        .map<List<CameraPreset>, PresetsUiState> { PresetsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud presets", rootError)
            emit(PresetsUiState.Error(rootError.message ?: "Gagal memuat preset cloud"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PresetsUiState.Loading
        )

    private val _actionStatus = MutableStateFlow<String?>(null)
    val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

    fun savePreset(preset: CameraPreset) {
        viewModelScope.launch {
            val result = repository.savePreset(preset)
            _actionStatus.value = result.fold(
                onSuccess = { "Preset '${preset.name}' disinkronkan ke Firebase Cloud." },
                onFailure = { err -> "Gagal menyimpan preset: ${err.localizedMessage ?: "Error"}" }
            )
        }
    }

    fun deletePreset(presetId: String) {
        viewModelScope.launch {
            val result = repository.deletePreset(presetId)
            result.onFailure { err ->
                _actionStatus.value = "Gagal menghapus preset: ${err.localizedMessage ?: "Error"}"
            }
        }
    }

    fun clearStatus() {
        _actionStatus.value = null
    }

    companion object {
        private const val TAG = "CloudPresetsVM"

        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudPresetsViewModel(PresetRepository(db), currentUserId)
            }
        }
    }
}
