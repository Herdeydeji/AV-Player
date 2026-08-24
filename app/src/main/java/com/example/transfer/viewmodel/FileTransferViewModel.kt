package com.example.transfer.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.transfer.model.*
import com.example.transfer.repository.FileTransferRepository
import kotlinx.coroutines.flow.StateFlow

class FileTransferViewModel(application: Application) : AndroidViewModel(application) {

    val repository = FileTransferRepository(application)

    val selectedSongIds: StateFlow<Set<Long>> = repository.selectedSongIds
    val selectedVideoIds: StateFlow<Set<Long>> = repository.selectedVideoIds

    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = repository.p2pManager.discoveredDevices
    val transferState: StateFlow<TransferState> = repository.socketManager.transferState
    val pendingIncomingConnection: StateFlow<Pair<String, String>?> = repository.pendingIncomingConnection
    val pendingIncomingMetadata: StateFlow<TransferMetadata?> = repository.pendingIncomingMetadata
    val history: StateFlow<List<TransferHistoryRecord>> = repository.history

    val isWifiOn: StateFlow<Boolean> = repository.p2pManager.isWifiOn
    val isLocationOn: StateFlow<Boolean> = repository.p2pManager.isLocationOn
    val isPermissionGranted: StateFlow<Boolean> = repository.p2pManager.isPermissionGranted
    val p2pSupported: StateFlow<Boolean> = repository.p2pManager.p2pSupported

    fun checkDeviceSettings() = repository.p2pManager.checkDeviceSettings()
    fun openWifiSettings() = repository.p2pManager.openWifiSettings()
    fun openLocationSettings() = repository.p2pManager.openLocationSettings()
    fun openAppSettings() = repository.p2pManager.openAppSettings()

    fun getDeviceName(): String = repository.p2pManager.getDeviceName()

    fun toggleSongSelection(songId: Long) = repository.toggleSongSelection(songId)
    fun selectAllSongs(songs: List<Song>) = repository.selectAllSongs(songs)
    fun deselectAllSongs() = repository.deselectAllSongs()

    fun toggleVideoSelection(videoId: Long) = repository.toggleVideoSelection(videoId)
    fun selectAllVideos(videos: List<Video>) = repository.selectAllVideos(videos)
    fun deselectAllVideos() = repository.deselectAllVideos()

    fun preselectSingleSong(songId: Long) = repository.preselectSingleSong(songId)
    fun preselectSingleVideo(videoId: Long) = repository.preselectSingleVideo(videoId)

    fun startDiscovery() = repository.startDiscovery()
    fun startReceiverMode() = repository.startReceiverMode()

    fun connectToDevice(device: DiscoveredDevice, songs: List<Song>, videos: List<Video>) {
        repository.connectToDevice(device, songs, videos)
    }

    fun respondToIncomingConnection(accept: Boolean) {
        repository.respondToIncomingConnection(accept)
    }

    fun confirmIncomingTransfer(accept: Boolean, onCompleteScan: () -> Unit) {
        repository.confirmIncomingTransfer(accept, onCompleteScan)
    }

    fun cancelTransfer() {
        repository.cancelTransfer()
    }

    fun resetToIdle() {
        repository.cancelTransfer()
    }

    override fun onCleared() {
        super.onCleared()
        repository.cancelTransfer()
    }
}
