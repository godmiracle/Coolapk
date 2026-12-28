package com.godmiracle.coolapk.ui.topic

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.godmiracle.coolapk.adapter.LoadingState
import com.godmiracle.coolapk.constant.Constants
import com.godmiracle.coolapk.logic.model.HomeFeedResponse
import com.godmiracle.coolapk.logic.model.LocalFollowType
import com.godmiracle.coolapk.logic.model.TopicBean
import com.godmiracle.coolapk.logic.repository.BlackListRepo
import com.godmiracle.coolapk.logic.repository.HistoryFavoriteRepo
import com.godmiracle.coolapk.logic.repository.LocalFollowRepo
import com.godmiracle.coolapk.logic.repository.NetworkRepo
import com.godmiracle.coolapk.ui.base.BaseAppViewModel
import com.godmiracle.coolapk.util.Event
import com.godmiracle.coolapk.util.PrefManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = TopicViewModel.Factory::class)
class TopicViewModel @AssistedInject constructor(
    @Assisted("url") var url: String,
    @Assisted("title") val title: String,
    @Assisted("id") var id: String,
    @Assisted("type") var type: String,
    blackListRepo: BlackListRepo,
    historyRepo: HistoryFavoriteRepo,
    networkRepo: NetworkRepo,
    private val localFollowRepo: LocalFollowRepo
) : BaseAppViewModel(blackListRepo, historyRepo, networkRepo) {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("url") url: String,
            @Assisted("title") title: String,
            @Assisted("id") id: String,
            @Assisted("type") type: String
        ): TopicViewModel
    }

    var subtitle: String? = null
    var avatar: String? = null
    var topicData: HomeFeedResponse.Data? = null
    var discussionSort: TopicSort = TopicSort.fromPreference(
        if (type == "product") PrefManager.defaultProductSort else PrefManager.defaultTopicSort
    )

    var isAInit: Boolean = true
    var isFollow: Boolean = false
    var tabSelected: Int? = null
    var topicList: ArrayList<TopicBean>? = null

    val blockState = MutableLiveData<Event<Boolean>>()
    val followState = MutableLiveData<Event<Boolean>>()

    fun fetchTopicLayout() {
        viewModelScope.launch(Dispatchers.IO) {
            networkRepo.getTopicLayout(url)
                .collect { result ->
                    val data = result.getOrNull()
                    if (data != null) {
                        if (!data.message.isNullOrEmpty()) {
                            activityState.postValue(LoadingState.LoadingError(data.message))
                            return@collect
                        } else if (data.data != null) {
                            topicData = data.data
                            id = data.data.id ?: ""
                            type = data.data.entityType
                            avatar = data.data.logo
                            subtitle = data.data.intro
                            getTopicList(data.data.tabList, data.data.selectedTab.toString())
                            checkFollow()
                            activityState.postValue(LoadingState.LoadingDone)
                        }
                    } else {
                        activityState.postValue(LoadingState.LoadingFailed(Constants.LOADING_FAILED))
                        result.exceptionOrNull()?.printStackTrace()
                    }
                }
        }
    }


    fun fetchProductLayout() {
        viewModelScope.launch(Dispatchers.IO) {
            networkRepo.getProductLayout(id)
                .collect { result ->
                    val data = result.getOrNull()
                    if (data != null) {
                        if (!data.message.isNullOrEmpty()) {
                            activityState.postValue(LoadingState.LoadingError(data.message))
                            return@collect
                        } else if (data.data != null) {
                            topicData = data.data
                            avatar = data.data.logo
                            subtitle = data.data.intro
                            getTopicList(data.data.tabList, data.data.selectedTab.toString())
                            checkFollow()
                            activityState.postValue(LoadingState.LoadingDone)
                        }
                    } else {
                        activityState.postValue(LoadingState.LoadingFailed(Constants.LOADING_FAILED))
                        result.exceptionOrNull()?.printStackTrace()
                    }
                }
        }
    }

    private fun getTopicList(tabList: List<HomeFeedResponse.TabList>?, selectedTab: String) {
        tabList?.map {
            TopicBean(it.url.toString(), it.title.toString())
        }?.let {
            topicList = ArrayList()
            topicList?.addAll(it)
        }
        val originalIndex = tabList?.indexOfFirst { it.pageName == selectedTab }
        // 优先真实的最新发布/热度栏目；只有真实讨论栏才使用现有手动排序。
        tabSelected = TopicReadingSelection.selectedIndex(
            topicList?.map { it.title }.orEmpty(), originalIndex, discussionSort
        )
    }

    fun toggleFollow() {
        val targetFollow = !isFollow
        viewModelScope.launch(Dispatchers.IO) {
            applyFollowState(targetFollow)
        }
        toastText.postValue(Event(if (targetFollow) "已加入本地关注" else "已移出本地关注"))
    }

    private fun checkTopic(title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            blockState.postValue(Event(blackListRepo.checkTopic(title)))
        }
    }

    private fun checkFollow() {
        viewModelScope.launch(Dispatchers.IO) {
            val localFollowed = localFollowType()?.let { followType ->
                localFollowTargetId()?.let { targetId ->
                    localFollowRepo.isFollowed(followType, targetId)
                }
            } ?: false
            isFollow = localFollowed
            if (localFollowed && !avatar.isNullOrBlank()) {
                localFollowRepo.updateAvatar(
                    localFollowType().orEmpty(),
                    localFollowTargetId().orEmpty(),
                    avatar.orEmpty()
                )
            }
            followState.postValue(Event(isFollow))
        }
    }

    private fun localFollowType(): String? = when (type) {
        LocalFollowType.TOPIC, LocalFollowType.PRODUCT -> type
        else -> null
    }

    private fun localFollowTargetId(): String? = when (type) {
        LocalFollowType.TOPIC -> url.replace("/t/", "").takeIf { it.isNotBlank() }
        LocalFollowType.PRODUCT -> id.takeIf { it.isNotBlank() }
        else -> null
    }

    private fun localFollowTitle(): String = when (type) {
        LocalFollowType.TOPIC -> url.replace("/t/", "")
        else -> title
    }

    private suspend fun applyFollowState(followed: Boolean) {
        isFollow = followed
        val followType = localFollowType()
        val targetId = localFollowTargetId()
        if (followType != null && targetId != null) {
            if (followed)
                localFollowRepo.save(followType, targetId, localFollowTitle(), avatar.orEmpty())
            else
                localFollowRepo.delete(followType, targetId)
        }
        followState.postValue(Event(followed))
    }

    override fun fetchData() {}

    fun checkMenuState() {
        checkTopic(title)
        checkFollow()
    }

}
