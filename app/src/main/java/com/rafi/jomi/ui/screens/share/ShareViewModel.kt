package com.rafi.jomi.ui.screens.share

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
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.SettingsRepository
import com.rafi.jomi.data.units.DefaultProfiles
import com.rafi.jomi.data.units.UnitEngine
import com.rafi.jomi.data.units.UnitProfile
import com.rafi.jomi.math.FractionPart
import com.rafi.jomi.math.ShareError
import com.rafi.jomi.math.ShareMath
import com.rafi.jomi.math.ShareMode
import com.rafi.jomi.math.ShareResult
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

data class HeirInput(
    val id: Long,
    val name: String = "",
    val ratioText: String = "1",
    val numeratorText: String = "",
    val denominatorText: String = ""
)

data class ShareHeirUi(
    val id: Long,
    val name: String,
    val ratioText: String,
    val numeratorText: String,
    val denominatorText: String,
    val ratioError: Boolean = false,
    val numeratorError: Boolean = false,
    val denominatorError: Boolean = false,
    val formattedValue: String = NumberFormat.EM_DASH,
    val mixedText: String = NumberFormat.EM_DASH,
    val shareSqft: Double? = null
)

data class ShareUiState(
    val totalText: String = "",
    val totalError: Boolean = false,
    val unitId: String = "katha",
    val mode: ShareMode = ShareMode.EQUAL,
    val heirs: List<ShareHeirUi> = emptyList(),
    val activeProfile: UnitProfile = DefaultProfiles.DEFAULT,
    val banglaDigits: Boolean = true,
    val fractionSumError: Boolean = false,
    val totalAllocatedText: String = NumberFormat.EM_DASH,
    val totalAllocatedMixedText: String = NumberFormat.EM_DASH,
    val remainingText: String? = null,
    val remainingMixedText: String? = null,
    val fractionSumText: String? = null,
    val canSave: Boolean = false
)

@OptIn(FlowPreview::class)
class ShareViewModel(
    private val savedStateHandle: SavedStateHandle,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val totalFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_TOTAL) ?: "")
    private val unitIdFlow = MutableStateFlow(savedStateHandle.get<String>(KEY_UNIT) ?: DEFAULT_UNIT)
    private val modeFlow = MutableStateFlow(
        savedStateHandle.get<String>(KEY_MODE)?.let { runCatching { ShareMode.valueOf(it) }.getOrNull() }
            ?: ShareMode.EQUAL
    )
    private val heirsFlow = MutableStateFlow(
        decodeHeirs(savedStateHandle.get<String>(KEY_HEIRS)) ?: defaultHeirs()
    )
    private var nextHeirId: Long = (heirsFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L

    private val debouncedInputsFlow = combine(
        totalFlow,
        heirsFlow
    ) { total, heirs -> total to heirs }.debounce(150L)

    private val rawInputsFlow = combine(
        totalFlow,
        unitIdFlow,
        modeFlow,
        heirsFlow,
        debouncedInputsFlow
    ) { rawTotal, unitId, mode, rawHeirs, (debouncedTotal, debouncedHeirs) ->
        InputSnapshot(
            rawTotal = rawTotal,
            debouncedTotal = debouncedTotal,
            unitId = unitId,
            mode = mode,
            rawHeirs = rawHeirs,
            debouncedHeirs = debouncedHeirs
        )
    }

    val uiState: StateFlow<ShareUiState> = combine(
        rawInputsFlow,
        settingsRepository.activeProfile,
        settingsRepository.digitMode
    ) { snapshot, activeProfile, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA
        val unitId = snapshot.unitId
        val mode = snapshot.mode

        val totalVal = parsePositiveOrNull(snapshot.debouncedTotal)
        val totalError = snapshot.debouncedTotal.isNotBlank() && totalVal == null
        val totalSqft = totalVal?.let { UnitEngine.toBase(it, unitId, activeProfile) }

        val debouncedById = snapshot.debouncedHeirs.associateBy { it.id }
        val result = computeShareResult(
            mode = mode,
            totalSqft = totalSqft,
            heirs = snapshot.debouncedHeirs
        )

        val success = result as? ShareResult.Success
        val fractionSumError = (result as? ShareResult.Error)?.error == ShareError.FRACTION_SUM_EXCEEDS_ONE

        val heirUis = snapshot.rawHeirs.mapIndexed { index, raw ->
            val deb = debouncedById[raw.id] ?: raw
            val ratioVal = parseNonNegativeOrNull(deb.ratioText)
            val numVal = parseNonNegativeOrNull(deb.numeratorText)
            val denVal = parsePositiveOrNull(deb.denominatorText)

            val ratioErr = mode == ShareMode.RATIO && deb.ratioText.isNotBlank() && ratioVal == null
            val numErr = mode == ShareMode.FRACTION && deb.numeratorText.isNotBlank() && numVal == null
            val denErr = mode == ShareMode.FRACTION && deb.denominatorText.isNotBlank() && denVal == null

            val shareSqft = success?.sharesSqft?.getOrNull(index)
            val formattedValue = shareSqft?.let { sqft ->
                val inUnit = UnitEngine.fromBase(sqft, unitId, activeProfile)
                NumberFormat.formatResult(value = inUnit, banglaDigits = banglaDigits)
            } ?: NumberFormat.EM_DASH
            val mixedText = shareSqft?.let { sqft ->
                ShareMath.formatMixed(
                    sqft = sqft,
                    chosenUnitId = unitId,
                    profile = activeProfile,
                    banglaDigits = banglaDigits
                )
            } ?: NumberFormat.EM_DASH

            ShareHeirUi(
                id = raw.id,
                name = raw.name,
                ratioText = raw.ratioText,
                numeratorText = raw.numeratorText,
                denominatorText = raw.denominatorText,
                ratioError = ratioErr,
                numeratorError = numErr,
                denominatorError = denErr,
                formattedValue = formattedValue,
                mixedText = mixedText,
                shareSqft = shareSqft
            )
        }

        val totalAllocatedText = success?.let {
            val inUnit = UnitEngine.fromBase(it.totalAllocatedSqft, unitId, activeProfile)
            NumberFormat.formatResult(value = inUnit, banglaDigits = banglaDigits)
        } ?: NumberFormat.EM_DASH

        val totalAllocatedMixedText = success?.let {
            ShareMath.formatMixed(
                sqft = it.totalAllocatedSqft,
                chosenUnitId = unitId,
                profile = activeProfile,
                banglaDigits = banglaDigits
            )
        } ?: NumberFormat.EM_DASH

        val remainingText = if (mode == ShareMode.FRACTION && success != null) {
            val inUnit = UnitEngine.fromBase(success.remainingSqft, unitId, activeProfile)
            NumberFormat.formatResult(value = inUnit, banglaDigits = banglaDigits)
        } else {
            null
        }

        val remainingMixedText = if (mode == ShareMode.FRACTION && success != null) {
            ShareMath.formatMixed(
                sqft = success.remainingSqft,
                chosenUnitId = unitId,
                profile = activeProfile,
                banglaDigits = banglaDigits
            )
        } else {
            null
        }

        val fractionSumText = if (mode == ShareMode.FRACTION && success != null) {
            NumberFormat.formatResult(
                value = success.totalFraction,
                maxDecimals = 4,
                banglaDigits = banglaDigits
            )
        } else {
            null
        }

        ShareUiState(
            totalText = snapshot.rawTotal,
            totalError = totalError,
            unitId = unitId,
            mode = mode,
            heirs = heirUis,
            activeProfile = activeProfile,
            banglaDigits = banglaDigits,
            fractionSumError = fractionSumError,
            totalAllocatedText = totalAllocatedText,
            totalAllocatedMixedText = totalAllocatedMixedText,
            remainingText = remainingText,
            remainingMixedText = remainingMixedText,
            fractionSumText = fractionSumText,
            canSave = success != null
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ShareUiState()
    )

    fun onTotalChange(value: String) {
        savedStateHandle[KEY_TOTAL] = value
        totalFlow.value = value
    }

    fun selectUnit(unitId: String) {
        savedStateHandle[KEY_UNIT] = unitId
        unitIdFlow.value = unitId
    }

    fun selectMode(mode: ShareMode) {
        savedStateHandle[KEY_MODE] = mode.name
        modeFlow.value = mode
    }

    fun addHeir() {
        val updated = heirsFlow.value + HeirInput(id = nextHeirId++)
        updateHeirs(updated)
    }

    fun removeHeir(id: Long) {
        val current = heirsFlow.value
        if (current.size <= 1) return
        updateHeirs(current.filterNot { it.id == id })
    }

    fun updateHeirName(id: Long, name: String) {
        updateHeirs(heirsFlow.value.map { if (it.id == id) it.copy(name = name) else it })
    }

    fun updateHeirRatio(id: Long, ratio: String) {
        updateHeirs(heirsFlow.value.map { if (it.id == id) it.copy(ratioText = ratio) else it })
    }

    fun updateHeirNumerator(id: Long, numerator: String) {
        updateHeirs(heirsFlow.value.map { if (it.id == id) it.copy(numeratorText = numerator) else it })
    }

    fun updateHeirDenominator(id: Long, denominator: String) {
        updateHeirs(heirsFlow.value.map { if (it.id == id) it.copy(denominatorText = denominator) else it })
    }

    private fun updateHeirs(heirs: List<HeirInput>) {
        heirsFlow.value = heirs
        savedStateHandle[KEY_HEIRS] = encodeHeirs(heirs)
    }

    private fun computeShareResult(
        mode: ShareMode,
        totalSqft: Double?,
        heirs: List<HeirInput>
    ): ShareResult? {
        if (totalSqft == null || heirs.isEmpty()) return null
        return when (mode) {
            ShareMode.EQUAL -> ShareMath.equal(totalSqft, heirs.size)
            ShareMode.RATIO -> {
                val parts = heirs.map { parseNonNegativeOrNull(it.ratioText) ?: return null }
                ShareMath.ratio(totalSqft, parts)
            }
            ShareMode.FRACTION -> {
                val parts = heirs.map { heir ->
                    val num = parseNonNegativeOrNull(heir.numeratorText) ?: return null
                    val den = parsePositiveOrNull(heir.denominatorText) ?: return null
                    FractionPart(numerator = num, denominator = den)
                }
                ShareMath.fraction(totalSqft, parts)
            }
        }
    }

    private fun parsePositiveOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed > 0.0) parsed else null
    }

    private fun parseNonNegativeOrNull(text: String): Double? {
        if (text.isBlank()) return null
        val parsed = BanglaDigits.parseDoubleOrNull(text) ?: return null
        return if (parsed >= 0.0) parsed else null
    }

    private data class InputSnapshot(
        val rawTotal: String,
        val debouncedTotal: String,
        val unitId: String,
        val mode: ShareMode,
        val rawHeirs: List<HeirInput>,
        val debouncedHeirs: List<HeirInput>
    )

    companion object {
        private const val KEY_TOTAL = "share_total"
        private const val KEY_UNIT = "share_unit"
        private const val KEY_MODE = "share_mode"
        private const val KEY_HEIRS = "share_heirs"
        private const val DEFAULT_UNIT = "katha"

        private fun defaultHeirs(): List<HeirInput> = listOf(
            HeirInput(id = 1L),
            HeirInput(id = 2L)
        )

        private fun encodeHeirs(heirs: List<HeirInput>): String {
            return heirs.joinToString("\n") { heir ->
                val cleanName = heir.name.replace("\n", " ").replace("\t", " ")
                listOf(
                    heir.id.toString(),
                    cleanName,
                    heir.ratioText,
                    heir.numeratorText,
                    heir.denominatorText
                ).joinToString("\t")
            }
        }

        private fun decodeHeirs(encoded: String?): List<HeirInput>? {
            if (encoded.isNullOrBlank()) return null
            val list = encoded.split("\n").mapNotNull { line ->
                val cols = line.split("\t")
                if (cols.size < 5) return@mapNotNull null
                val id = cols[0].toLongOrNull() ?: return@mapNotNull null
                HeirInput(
                    id = id,
                    name = cols[1],
                    ratioText = cols[2],
                    numeratorText = cols[3],
                    denominatorText = cols[4]
                )
            }
            return list.ifEmpty { null }
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ShareViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
