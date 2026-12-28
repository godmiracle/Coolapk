package com.godmiracle.coolapk.ui.topic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.godmiracle.coolapk.adapter.FooterState
import com.godmiracle.coolapk.adapter.LoadingState
import com.godmiracle.coolapk.constant.Constants.LOADING_EMPTY
import com.godmiracle.coolapk.constant.Constants.LOADING_END
import com.godmiracle.coolapk.constant.Constants.LOADING_FAILED
import com.godmiracle.coolapk.logic.repository.BlackListRepo
import com.godmiracle.coolapk.logic.repository.HistoryFavoriteRepo
import com.godmiracle.coolapk.logic.repository.NetworkRepo
import com.godmiracle.coolapk.ui.base.BaseAppViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

class TopicContentViewModel @AssistedInject constructor(
    @Assisted("url") var url: String,
    @Assisted("title") var title: String,
    @Assisted("initialSort") initialSort: TopicSort,
    blackListRepo: BlackListRepo,
    historyRepo: HistoryFavoriteRepo,
    networkRepo: NetworkRepo
) : BaseAppViewModel(blackListRepo, historyRepo, networkRepo) {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("url") url: String,
            @Assisted("title") title: String,
            @Assisted("initialSort") initialSort: TopicSort,
        ): TopicContentViewModel
    }

    @Suppress("UNCHECKED_CAST")
    companion object {
        fun provideFactory(assistedFactory: Factory, url: String, title: String, initialSort: TopicSort)
                : ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return assistedFactory.create(url, title, initialSort) as T
            }
        }
    }

    private var fetchGeneration = 0L

    override fun fetchData() {
        val generation = ++fetchGeneration
        fetchJob?.cancel()
        val requestedUrl = url
        val requestedPage = page
        val requestedLast = lastItem
        val refreshing = isRefreshing
        val loadingMore = isLoadMore
        val initial = listSize <= 0
        val previous = if (refreshing) emptyList() else dataList.value.orEmpty()
        fetchJob = viewModelScope.launch {
            try {
                if (loadingMore) footerState.value = FooterState.Loading
                networkRepo.getDataList(requestedUrl, title, "", requestedLast, requestedPage)
                    .collect { result ->
                        if (generation != fetchGeneration) return@collect
                        val data = result.getOrNull()
                        val rows = data?.data
                        if (data == null) {
                            isEnd = true
                            if (initial) loadingState.value = LoadingState.LoadingFailed(LOADING_FAILED)
                            else footerState.value = FooterState.LoadingError(LOADING_FAILED)
                        } else if (!data.message.isNullOrEmpty()) {
                            if (initial) loadingState.value = LoadingState.LoadingError(data.message)
                            else footerState.value = FooterState.LoadingError(data.message)
                        } else if (!rows.isNullOrEmpty()) {
                            val additions = withContext(Dispatchers.IO) {
                                if (!refreshing && !loadingMore) emptyList()
                                else rows.filter {
                                    it.entityType in listOf("feed", "topic", "product", "user") &&
                                        !blackListRepo.checkUid(it.userInfo?.uid.toString()) &&
                                        !blackListRepo.checkTopic(it.tags + it.ttitle + it.relationRows?.getOrNull(0)?.title)
                                }
                            }
                            ensureActive()
                            if (generation != fetchGeneration) return@collect
                            lastItem = rows.last().id
                            page = requestedPage + 1
                            val seen = HashSet<Pair<String, String>>()
                            dataList.value = (previous + additions).filter { row ->
                                row.id.isNullOrBlank() || seen.add(row.entityType to row.id)
                            }
                            if (initial) loadingState.value = LoadingState.LoadingDone
                            else footerState.value = FooterState.LoadingDone
                        } else if (rows?.isEmpty() == true) {
                            isEnd = true
                            if (initial) loadingState.value = LoadingState.LoadingFailed(LOADING_EMPTY)
                            else {
                                if (refreshing) dataList.value = emptyList()
                                footerState.value = FooterState.LoadingEnd(LOADING_END)
                            }
                        } else {
                            if (initial) loadingState.value = LoadingState.LoadingFailed(LOADING_FAILED)
                            else footerState.value = FooterState.LoadingError(LOADING_FAILED)
                        }
                    }
            } finally {
                if (generation == fetchGeneration) {
                    isRefreshing = false
                    isLoadMore = false
                }
            }
        }
    }

    private val defaultUrl = url
    var sort: TopicSort = if (TopicReadingSelection.isDiscussion(title)) initialSort else TopicSort.DEFAULT
        private set
    init {
        // 初始化先于 Fragment 的首个 Loading 事件；不在首次进入时再发一次排序请求。
        url = TopicSortUrl.forSort(defaultUrl, sort)
    }
    private var fetchJob: Job? = null

    fun applySort(nextSort: TopicSort) {
        if (sort == nextSort)
            return

        sort = nextSort
        url = TopicSortUrl.forSort(defaultUrl, nextSort)
        ++fetchGeneration
        fetchJob?.cancel()
        dataList.value = emptyList()
        listSize = 0
        lastItem = null
        page = 1
        isEnd = false
        isRefreshing = false
        isLoadMore = false
        if (!isInit) loadingState.value = LoadingState.Loading
    }


}
