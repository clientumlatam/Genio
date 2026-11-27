package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PublishedBusinessRepository
import com.example.domain.model.ColorCodeCatalog
import com.example.domain.model.ColorCodeItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ColorGuideViewModel(
  private val repository: PublishedBusinessRepository,
) : ViewModel() {

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _selectedCategory = MutableStateFlow<String?>(null)
  val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

  private val _showFavoritesOnly = MutableStateFlow(false)
  val showFavoritesOnly: StateFlow<Boolean> = _showFavoritesOnly.asStateFlow()

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  val favoriteColors: StateFlow<List<ColorCodeItem>> =
    repository.favoriteColors
      .map { entities -> entities.map { it.toColorCodeItem() } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val favoriteColorIds: StateFlow<Set<String>> =
    repository.favoriteColorIds
      .map { it.toSet() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

  val predictiveSuggestions: StateFlow<List<ColorCodeItem>> =
    _searchQuery
      .map { query ->
        if (query.isBlank()) emptyList()
        else ColorCodeCatalog.searchPredictive(query).take(4)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val filteredColors: StateFlow<List<ColorCodeItem>> =
    combine(
        _searchQuery,
        _selectedCategory,
        _showFavoritesOnly,
        favoriteColors,
        favoriteColorIds,
      ) { query, category, favoritesOnly, savedList, savedIds ->
        val baseSource =
          if (favoritesOnly) {
            savedList
          } else {
            ColorCodeCatalog.items
          }
        val categoryFiltered =
          if (category == null) baseSource
          else baseSource.filter { it.category == category }

        // Aplicar búsqueda predictiva en tiempo real priorizando coincidencias en nombres y códigos
        val ranked = ColorCodeCatalog.searchPredictive(query, categoryFiltered)
        if (query.isBlank() && !favoritesOnly) {
          // Mantener favoritos primero o el orden curado del catálogo
          ranked
        } else {
          ranked
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ColorCodeCatalog.items)

  fun onSearchQueryChange(query: String) {
    _searchQuery.value = query
  }

  fun clearSearch() {
    _searchQuery.value = ""
  }

  fun selectCategory(category: String?) {
    _selectedCategory.value = category
  }

  fun setShowFavoritesOnly(favoritesOnly: Boolean) {
    _showFavoritesOnly.value = favoritesOnly
  }

  fun toggleFavorite(item: ColorCodeItem) {
    val currentlyFav = favoriteColorIds.value.contains(item.id)
    viewModelScope.launch {
      repository.toggleFavoriteColor(item, currentlyFav)
      _feedbackMessage.value =
        if (currentlyFav) {
          "\"${item.name}\" quitado de tus colores favoritos"
        } else {
          "\"${item.name}\" (${item.code}) guardado en favoritos"
        }
    }
  }

  fun notifyCodeCopied(item: ColorCodeItem) {
    _feedbackMessage.value = "Copiado ${item.code} (${item.hex})"
  }

  fun clearFeedbackMessage() {
    _feedbackMessage.value = null
  }

  class Factory(
    private val repository: PublishedBusinessRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return ColorGuideViewModel(repository = repository) as T
    }
  }
}
