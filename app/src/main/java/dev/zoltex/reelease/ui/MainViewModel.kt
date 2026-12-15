package dev.zoltex.reelease.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.zoltex.reelease.app
import dev.zoltex.reelease.data.DmMode
import dev.zoltex.reelease.data.Locales
import dev.zoltex.reelease.data.Settings
import dev.zoltex.reelease.data.Stats
import dev.zoltex.reelease.data.TargetApp
import dev.zoltex.reelease.pause.PauseController
import dev.zoltex.reelease.pause.ServiceCheck
import dev.zoltex.reelease.service.ReeleaseService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.app

    val settings: StateFlow<Settings?> = app.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val stats: StateFlow<Stats?> = app.stats.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val installed: Map<TargetApp, String?> = TargetApp.entries.associateWith { it.installedPackage(application.packageManager) }

    private val serviceEnabled = MutableStateFlow(isServiceEnabled())
    val serviceActive: StateFlow<Boolean> = combine(serviceEnabled, ReeleaseService.isRunning) { enabled, running -> enabled && running }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val serviceEnabledNow: StateFlow<Boolean> = serviceEnabled.asStateFlow()

    private val homeRequests = Channel<Unit>(Channel.CONFLATED)
    val homeRequest: Flow<Unit> = homeRequests.receiveAsFlow()

    fun requestHome() {
        homeRequests.trySend(Unit)
    }

    fun refreshService() {
        serviceEnabled.value = isServiceEnabled()
    }

    fun chooseLanguage(tag: String) {
        viewModelScope.launch { app.settings.setLanguage(tag) }
        Locales.apply(tag)
    }

    fun selectApps(selected: Set<TargetApp>) = viewModelScope.launch { app.settings.selectApps(selected) }

    fun completeOnboarding() = viewModelScope.launch { app.settings.completeOnboarding() }

    fun setAppEnabled(target: TargetApp, enabled: Boolean) = viewModelScope.launch { app.settings.setAppEnabled(target, enabled) }

    fun setReelsTab(on: Boolean) = viewModelScope.launch { app.settings.setInstagramReelsTab(on) }

    fun setExplore(on: Boolean) = viewModelScope.launch { app.settings.setInstagramExplore(on) }

    fun setFeedReels(on: Boolean) = viewModelScope.launch { app.settings.setInstagramFeedReels(on) }

    fun setFeedVideosOnly(on: Boolean) = viewModelScope.launch { app.settings.setInstagramFeedVideosOnly(on) }

    fun dismissChanged(target: TargetApp) = viewModelScope.launch { app.settings.dismissChanged(target) }

    fun setDmMode(mode: DmMode) = viewModelScope.launch { app.settings.setInstagramDmMode(mode) }

    fun startPause(minutes: Int, reason: String) = viewModelScope.launch { PauseController.start(app, minutes, reason) }

    fun markNotificationAsked() = viewModelScope.launch { app.settings.markNotificationAsked() }

    private fun isServiceEnabled(): Boolean = ServiceCheck.isEnabled(app)
}
