package com.midknight.pixelnotes.features.updates.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.midknight.pixelnotes.features.updates.data.GitHubUpdateService
import kotlinx.coroutines.flow.StateFlow

class AppUpdateViewModel(
    private val service: GitHubUpdateService,
    private val preferencesStore: AppUpdatePreferencesStore
) : ViewModel() {
    val controller = AppUpdateController(
        service = service,
        preferencesStore = preferencesStore,
        scope = viewModelScope
    )

    val state: StateFlow<AppUpdateState> = controller.state

    override fun onCleared() {
        controller.dispose()
        super.onCleared()
    }
}

class AppUpdateViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppUpdateViewModel::class.java)) {
            val appContext = context.applicationContext
            @Suppress("UNCHECKED_CAST")
            return AppUpdateViewModel(
                service = GitHubUpdateService.createDefault(appContext),
                preferencesStore = SharedPreferencesAppUpdateStore(appContext)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
