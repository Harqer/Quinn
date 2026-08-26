package com.example.jetcaster.tv.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.musically.studio.ui.jetcaster.core.model.CategoryInfo
import com.musically.studio.ui.jetcaster.core.model.PodcastInfo
import com.example.jetcaster.tv.model.CategoryInfoList
import com.example.jetcaster.tv.model.CategorySelection
import com.example.jetcaster.tv.model.CategorySelectionList
import com.example.jetcaster.tv.model.PodcastList
import com.musically.studio.data.repository.DataConnectRepository
import com.musically.studio.network.MaveCategory
import com.musically.studio.network.MavePodcast
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SearchScreenViewModel @Inject constructor(
    private val dataConnectRepository: DataConnectRepository,
) : ViewModel() {

    private val keywordFlow = MutableStateFlow("")
    private val selectedCategoryListFlow = MutableStateFlow<List<CategoryInfo>>(emptyList())

    private val categoryInfoListFlow =
        dataConnectRepository.getCategories().map { list ->
            list.map { it.toCategoryInfo() }
        }

    private val searchConditionFlow =
        combine(
            keywordFlow,
            selectedCategoryListFlow,
            categoryInfoListFlow,
        ) { keyword: String, selectedCategories: List<CategoryInfo>, categories: List<CategoryInfo> ->
            val selected = selectedCategories.ifEmpty {
                categories
            }
            SearchCondition(keyword, selected)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val searchResultFlow = searchConditionFlow.flatMapLatest { condition ->
        if (condition.keyword.isNotBlank()) {
            kotlinx.coroutines.flow.flow {
                val list = dataConnectRepository.searchPodcasts(condition.keyword)
                emit(list.map { it.toPodcastInfo() })
            }
        } else {
            dataConnectRepository.getPodcasts().map { list ->
                list.map { it.toPodcastInfo() }
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    private val categorySelectionFlow =
        combine(
            categoryInfoListFlow,
            selectedCategoryListFlow,
        ) { categoryList: List<CategoryInfo>, selectedCategories: List<CategoryInfo> ->
            categoryList.map {
                CategorySelection(it, selectedCategories.contains(it))
            }
        }

    val uiStateFlow =
        combine(
            keywordFlow,
            categorySelectionFlow,
            searchResultFlow,
        ) { keyword: String, categorySelection: List<CategorySelection>, result: List<PodcastInfo> ->
            val podcastList = result
            when {
                result.isEmpty() -> SearchScreenUiState.Ready(keyword, categorySelection)
                else -> SearchScreenUiState.HasResult(keyword, categorySelection, podcastList)
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            SearchScreenUiState.Loading,
        )

    fun setKeyword(keyword: String) {
        keywordFlow.value = keyword
    }

    fun addCategoryToSelectedCategoryList(category: CategoryInfo) {
        val list = selectedCategoryListFlow.value
        if (!list.contains(category)) {
            selectedCategoryListFlow.value = list + listOf(category)
        }
    }

    fun removeCategoryFromSelectedCategoryList(category: CategoryInfo) {
        val list = selectedCategoryListFlow.value
        if (list.contains(category)) {
            val mutable = list.toMutableList()
            mutable.remove(category)
            selectedCategoryListFlow.value = mutable.toList()
        }
    }

    private fun MavePodcast.toPodcastInfo() = PodcastInfo(
        uri = id,
        title = name,
        author = publisher,
        imageUrl = imageUrl ?: "",
        description = description ?: "",
    )

    private fun MaveCategory.toCategoryInfo() = CategoryInfo(
        id = id,
        name = name,
    )
}

private data class SearchCondition(val keyword: String, val selectedCategories: List<CategoryInfo>)

sealed interface SearchScreenUiState {
    data object Loading : SearchScreenUiState
    data class Ready(val keyword: String, val categorySelectionList: CategorySelectionList) : SearchScreenUiState

    data class HasResult(val keyword: String, val categorySelectionList: CategorySelectionList, val result: PodcastList) :
        SearchScreenUiState
}
