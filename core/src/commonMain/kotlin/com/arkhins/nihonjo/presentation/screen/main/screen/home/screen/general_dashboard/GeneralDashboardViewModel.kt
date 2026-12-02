package com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import com.arkhins.nihonjo.core.RefreshableData
import com.arkhins.nihonjo.presentation.LifecycleAwareViewModel
import com.arkhins.nihonjo.presentation.LifecycleState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.GeneralDashboardScreenContract.ScreenState
import com.arkhins.nihonjo.presentation.screen.main.screen.home.screen.general_dashboard.use_case.SubscribeOnGeneralDashboardScreenDataUseCase

class GeneralDashboardViewModel(
    viewModelScope: CoroutineScope,
    subscribeOnScreenDataUseCase: SubscribeOnGeneralDashboardScreenDataUseCase
) : GeneralDashboardScreenContract.ViewModel,
    LifecycleAwareViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)

    override val state: StateFlow<ScreenState> = _state
    override val lifecycleState = MutableStateFlow(LifecycleState.Hidden)

    init {
        subscribeOnScreenDataUseCase(viewModelScope, lifecycleState)
            .onEach { refreshableData ->
                when (refreshableData) {
                    is RefreshableData.Loading -> _state.value = ScreenState.Loading
                    is RefreshableData.Loaded -> _state.value = refreshableData.value
                }
            }
            .launchIn(viewModelScope)
    }

}