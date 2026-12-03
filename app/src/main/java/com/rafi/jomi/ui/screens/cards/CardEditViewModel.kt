package com.rafi.jomi.ui.screens.cards

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rafi.jomi.AppContainer
import com.rafi.jomi.core.BanglaDigits
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.db.LandCard
import com.rafi.jomi.data.db.LandCardRepository
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.SettingsRepository
import com.rafi.jomi.data.units.DefaultProfiles
import com.rafi.jomi.data.units.UnitEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CardEditUiState(
    val cardId: Long = 0L,
    val title: String = "",
    val mouza: String = "",
    val dagNo: String = "",
    val khatianNo: String = "",
    val areaText: String = "",
    val areaUnitId: String = "shotok",
    val profileId: String = DefaultProfiles.DEFAULT.id,
    val note: String = "",
    val imagePaths: List<String> = emptyList(),
    val titleError: Boolean = false,
    val areaError: Boolean = false,
    val isSaving: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val loadedCard: LandCard? = null
)

class CardEditViewModel(
    savedStateHandle: SavedStateHandle,
    private val landCardRepository: LandCardRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val cardId: Long = savedStateHandle.get<Long>("cardId") ?: 0L
    private val prefillSqft: Double? = savedStateHandle.get<String>("sqft")?.toDoubleOrNull()
    private val prefillProfileId: String? = savedStateHandle.get<String>("profileId")

    private val _uiState = MutableStateFlow(CardEditUiState(cardId = cardId))
    val uiState: StateFlow<CardEditUiState> = _uiState.asStateFlow()

    private val pendingDeletePaths = mutableListOf<String>()

    init {
        viewModelScope.launch {
            val defaultUnitId = settingsRepository.defaultAreaUnit.first()
            val activeProfile = settingsRepository.activeProfile.first()
            val banglaDigits = settingsRepository.digitMode.first() == DigitMode.BANGLA

            if (cardId > 0L) {
                val existing = landCardRepository.getById(cardId)
                if (existing != null) {
                    val unitId = defaultUnitId
                    val converted = UnitEngine.fromBase(existing.areaSqft, unitId, activeProfile)
                    val areaStr = NumberFormat.formatNumber(
                        value = converted,
                        maxDecimals = 4,
                        useGrouping = false,
                        banglaDigits = banglaDigits,
                        applySmallValueRule = false
                    )
                    _uiState.update {
                        it.copy(
                            title = existing.title,
                            mouza = existing.mouza,
                            dagNo = existing.dagNo,
                            khatianNo = existing.khatianNo,
                            areaText = areaStr,
                            areaUnitId = unitId,
                            profileId = existing.profileId,
                            note = existing.note,
                            imagePaths = LandCardRepository.parseImagePaths(existing.imagePaths),
                            loadedCard = existing
                        )
                    }
                    return@launch
                }
            }

            val initialUnitId = defaultUnitId
            val initialProfileId = prefillProfileId ?: activeProfile.id
            val initialAreaText = if (prefillSqft != null && prefillSqft > 0.0) {
                val converted = UnitEngine.fromBase(prefillSqft, initialUnitId, activeProfile)
                NumberFormat.formatNumber(
                    value = converted,
                    maxDecimals = 4,
                    useGrouping = false,
                    banglaDigits = banglaDigits,
                    applySmallValueRule = false
                )
            } else {
                ""
            }
            _uiState.update {
                it.copy(
                    areaText = initialAreaText,
                    areaUnitId = initialUnitId,
                    profileId = initialProfileId
                )
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value, titleError = false) }
    }

    fun onMouzaChange(value: String) {
        _uiState.update { it.copy(mouza = value) }
    }

    fun onDagNoChange(value: String) {
        _uiState.update { it.copy(dagNo = value) }
    }

    fun onKhatianNoChange(value: String) {
        _uiState.update { it.copy(khatianNo = value) }
    }

    fun onAreaChange(value: String) {
        _uiState.update { it.copy(areaText = value, areaError = false) }
    }

    fun onAreaUnitSelect(unitId: String) {
        _uiState.update { it.copy(areaUnitId = unitId) }
    }

    fun onNoteChange(value: String) {
        _uiState.update { it.copy(note = value) }
    }

    fun addImage(uri: Uri) {
        val currentCount = _uiState.value.imagePaths.size
        if (currentCount >= LandCardRepository.MAX_IMAGES) return
        viewModelScope.launch {
            val savedPath = landCardRepository.copyImageToCardsDir(uri) ?: return@launch
            _uiState.update { state ->
                if (state.imagePaths.size >= LandCardRepository.MAX_IMAGES) {
                    state
                } else {
                    state.copy(imagePaths = state.imagePaths + savedPath)
                }
            }
        }
    }

    fun removeImage(path: String) {
        _uiState.update { state ->
            state.copy(imagePaths = state.imagePaths.filterNot { it == path })
        }
        pendingDeletePaths.add(path)
    }

    fun setShowDeleteConfirm(show: Boolean) {
        _uiState.update { it.copy(showDeleteConfirm = show) }
    }

    fun save(onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return

        val trimmedTitle = current.title.trim()
        val parsedArea = BanglaDigits.parseDoubleOrNull(current.areaText)
        val hasTitleError = trimmedTitle.isEmpty()
        val hasAreaError = parsedArea == null || parsedArea <= 0.0

        if (hasTitleError || hasAreaError) {
            _uiState.update {
                it.copy(titleError = hasTitleError, areaError = hasAreaError)
            }
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val profile = settingsRepository.activeProfile.first()
            val areaSqft = UnitEngine.toBase(parsedArea!!, current.areaUnitId, profile)
            val now = System.currentTimeMillis()
            val card = LandCard(
                id = current.cardId,
                title = trimmedTitle,
                mouza = current.mouza.trim(),
                dagNo = current.dagNo.trim(),
                khatianNo = current.khatianNo.trim(),
                areaSqft = areaSqft,
                profileId = profile.id,
                note = current.note.trim(),
                imagePaths = LandCardRepository.joinImagePaths(current.imagePaths),
                createdAt = current.loadedCard?.createdAt ?: now,
                updatedAt = now
            )
            landCardRepository.saveCard(card)
            pendingDeletePaths.forEach { path ->
                landCardRepository.deleteImageFile(path)
            }
            pendingDeletePaths.clear()
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val card = _uiState.value.loadedCard ?: return
        viewModelScope.launch {
            landCardRepository.deleteCard(card)
            pendingDeletePaths.forEach { path ->
                landCardRepository.deleteImageFile(path)
            }
            pendingDeletePaths.clear()
            _uiState.update { it.copy(showDeleteConfirm = false) }
            onDeleted()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CardEditViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    landCardRepository = AppContainer.landCardRepository,
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
