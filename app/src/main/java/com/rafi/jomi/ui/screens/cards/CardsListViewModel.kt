package com.rafi.jomi.ui.screens.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rafi.jomi.AppContainer
import com.rafi.jomi.core.NumberFormat
import com.rafi.jomi.data.db.LandCard
import com.rafi.jomi.data.db.LandCardRepository
import com.rafi.jomi.data.settings.DigitMode
import com.rafi.jomi.data.settings.SettingsRepository
import com.rafi.jomi.data.units.UnitEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class LandCardListItemUi(
    val card: LandCard,
    val formattedArea: String,
    val thumbnailPath: String?
)

data class CardsListUiState(
    val searchQuery: String = "",
    val cards: List<LandCardListItemUi> = emptyList()
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CardsListViewModel(
    private val landCardRepository: LandCardRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")

    private val cardsFlow = searchQueryFlow
        .debounce(150L)
        .flatMapLatest { query -> landCardRepository.observeCards(query) }

    val uiState: StateFlow<CardsListUiState> = combine(
        searchQueryFlow,
        cardsFlow,
        settingsRepository.activeProfile,
        settingsRepository.defaultAreaUnit,
        settingsRepository.digitMode
    ) { query, cards, profile, defaultUnitId, digitMode ->
        val banglaDigits = digitMode == DigitMode.BANGLA
        val unitLabel = UnitEngine.findUnit(defaultUnitId)?.labelBn.orEmpty()

        val items = cards.map { card ->
            val converted = UnitEngine.fromBase(card.areaSqft, defaultUnitId, profile)
            val formattedVal = NumberFormat.formatResult(converted, banglaDigits = banglaDigits)
            val formattedArea = if (unitLabel.isNotBlank()) "$formattedVal $unitLabel" else formattedVal
            val thumb = LandCardRepository.parseImagePaths(card.imagePaths).firstOrNull()
            LandCardListItemUi(
                card = card,
                formattedArea = formattedArea,
                thumbnailPath = thumb
            )
        }

        CardsListUiState(
            searchQuery = query,
            cards = items
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CardsListUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQueryFlow.value = query
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CardsListViewModel(
                    landCardRepository = AppContainer.landCardRepository,
                    settingsRepository = AppContainer.settingsRepository
                )
            }
        }
    }
}
