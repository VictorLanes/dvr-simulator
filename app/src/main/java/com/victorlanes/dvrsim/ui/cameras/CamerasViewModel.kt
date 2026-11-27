package com.victorlanes.dvrsim.ui.cameras

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.victorlanes.dvrsim.App
import com.victorlanes.dvrsim.data.db.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CamerasViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as App).repo

    val channels: StateFlow<List<Channel>> =
        repo.channelsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(channel: Channel) = viewModelScope.launch { repo.saveChannel(channel) }
    fun delete(channel: Channel) = viewModelScope.launch { repo.deleteChannel(channel) }
    fun loadPreset() = viewModelScope.launch { repo.loadTestPreset() }
}
