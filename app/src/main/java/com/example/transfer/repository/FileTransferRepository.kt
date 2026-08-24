package com.example.transfer.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.transfer.model.*
import com.example.transfer.network.TransferSocketManager
import com.example.transfer.p2p.WiFiDirectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

class FileTransferRepository(private val context: Context) {

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val prefs: SharedPreferences = context.getSharedPreferences("audity_transfer_prefs", Context.MODE_PRIVATE)

    val p2pManager = WiFiDirectManager(context)
    val socketManager = TransferSocketManager(context)

    private val _selectedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSongIds: StateFlow<Set<Long>> = _selectedSongIds.asStateFlow()

    private val _selectedVideoIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedVideoIds: StateFlow<Set<Long>> = _selectedVideoIds.asStateFlow()

    private val _pendingIncomingConnection = MutableStateFlow<Pair<String, String>?>(null) // peerName, code
    val pendingIncomingConnection: StateFlow<Pair<String, String>?> = _pendingIncomingConnection.asStateFlow()

    private val _pendingIncomingMetadata = MutableStateFlow<TransferMetadata?>(null)
    val pendingIncomingMetadata: StateFlow<TransferMetadata?> = _pendingIncomingMetadata.asStateFlow()

    private val _history = MutableStateFlow<List<TransferHistoryRecord>>(emptyList())
    val history: StateFlow<List<TransferHistoryRecord>> = _history.asStateFlow()

    var duplicateResolutionCallback: (suspend (item: TransferItem, existingFile: File) -> DuplicateResolution)? = null

    init {
        loadHistory()
    }

    fun toggleSongSelection(songId: Long) {
        val current = _selectedSongIds.value.toMutableSet()
        if (current.contains(songId)) {
            current.remove(songId)
        } else {
            current.add(songId)
        }
        _selectedSongIds.value = current
    }

    fun selectAllSongs(songs: List<Song>) {
        _selectedSongIds.value = songs.map { it.id }.toSet()
    }

    fun deselectAllSongs() {
        _selectedSongIds.value = emptySet()
    }

    fun toggleVideoSelection(videoId: Long) {
        val current = _selectedVideoIds.value.toMutableSet()
        if (current.contains(videoId)) {
            current.remove(videoId)
        } else {
            current.add(videoId)
        }
        _selectedVideoIds.value = current
    }

    fun selectAllVideos(videos: List<Video>) {
        _selectedVideoIds.value = videos.map { it.id }.toSet()
    }

    fun deselectAllVideos() {
        _selectedVideoIds.value = emptySet()
    }

    fun clearSelections() {
        _selectedSongIds.value = emptySet()
        _selectedVideoIds.value = emptySet()
    }

    fun preselectSingleSong(songId: Long) {
        _selectedSongIds.value = setOf(songId)
        _selectedVideoIds.value = emptySet()
    }

    fun preselectSingleVideo(videoId: Long) {
        _selectedVideoIds.value = setOf(videoId)
        _selectedSongIds.value = emptySet()
    }

    fun startDiscovery() {
        p2pManager.startDiscovery()
        socketManager.updateState(TransferState.Discovering)
    }

    fun startReceiverMode() {
        p2pManager.startDiscovery()
        socketManager.updateState(TransferState.Discovering)
        repositoryScope.launch {
            socketManager.startServer(
                deviceFriendlyName = p2pManager.getDeviceName(),
                onIncomingConnection = { senderName, code ->
                    _pendingIncomingConnection.value = Pair(senderName, code)
                    socketManager.updateState(
                        TransferState.WaitingConnectionAcceptance(peerName = senderName, isSender = false)
                    )
                },
                onIncomingMetadata = { meta ->
                    _pendingIncomingMetadata.value = meta
                }
            )
        }
    }

    fun generateVerificationCode(): String {
        val codeInt = Random.nextInt(1000, 9999)
        return codeInt.toString()
    }

    fun connectToDevice(device: DiscoveredDevice, songs: List<Song>, videos: List<Video>) {
        socketManager.updateState(TransferState.Connecting(device.name))
        val verificationCode = generateVerificationCode()

        p2pManager.connectToDevice(
            device = device,
            onSuccess = {
                repositoryScope.launch {
                    val info = p2pManager.connectionInfo.value
                    val hostAddress = info?.groupOwnerAddress?.hostAddress ?: "127.0.0.1"

                    val connected = socketManager.connectToServer(
                        hostAddress = hostAddress,
                        senderDeviceName = p2pManager.getDeviceName(),
                        verificationCode = verificationCode
                    )

                    if (connected) {
                        socketManager.updateState(
                            TransferState.WaitingVerification(
                                code = verificationCode,
                                peerName = device.name,
                                isSender = true
                            )
                        )

                        val accepted = socketManager.awaitConnectionResponse()
                        if (accepted) {
                            val items = createTransferItems(songs, videos)
                            val totalSize = items.sumOf { it.fileSize }
                            val metadata = TransferMetadata(
                                transferId = "trans_${System.currentTimeMillis()}",
                                senderDeviceName = p2pManager.getDeviceName(),
                                items = items,
                                totalSize = totalSize,
                                verificationCode = verificationCode
                            )

                            socketManager.sendMetadata(metadata)
                            val (transferAccepted, reason) = socketManager.awaitTransferConfirmation()

                            if (transferAccepted) {
                                socketManager.sendFiles(items, device.name)
                                addHistoryRecord(
                                    TransferHistoryRecord(
                                        peerName = device.name,
                                        isSender = true,
                                        itemCount = items.size,
                                        totalBytes = totalSize
                                    )
                                )
                            } else {
                                socketManager.updateState(
                                    TransferState.Error(if (reason.isNotEmpty()) reason else "Transfer declined by receiver")
                                )
                            }
                        } else {
                            socketManager.updateState(TransferState.Error("Connection declined by ${device.name}"))
                        }
                    } else {
                        socketManager.updateState(TransferState.Error("Failed to connect to ${device.name} socket"))
                    }
                }
            },
            onFailure = { error ->
                socketManager.updateState(TransferState.Error(error))
            }
        )
    }

    fun respondToIncomingConnection(accept: Boolean) {
        val pending = _pendingIncomingConnection.value
        _pendingIncomingConnection.value = null
        repositoryScope.launch {
            socketManager.sendConnectionAcceptance(accept)
            if (accept && pending != null) {
                socketManager.updateState(
                    TransferState.WaitingVerification(
                        code = pending.second,
                        peerName = pending.first,
                        isSender = false
                    )
                )

                val meta = socketManager.awaitMetadata()
                if (meta != null) {
                    _pendingIncomingMetadata.value = meta
                    socketManager.updateState(TransferState.WaitingTransferConfirmation(meta))
                } else {
                    socketManager.updateState(TransferState.Error("Failed to read transfer metadata"))
                }
            } else {
                socketManager.updateState(TransferState.Idle)
            }
        }
    }

    fun confirmIncomingTransfer(accept: Boolean, onCompleteScan: () -> Unit) {
        val meta = _pendingIncomingMetadata.value
        _pendingIncomingMetadata.value = null

        if (meta == null) {
            socketManager.updateState(TransferState.Idle)
            return
        }

        if (!accept) {
            repositoryScope.launch {
                socketManager.sendTransferConfirmation(false, "Transfer declined by user")
                socketManager.updateState(TransferState.Idle)
            }
            return
        }

        // Check storage
        if (!socketManager.checkAvailableStorageBytes(meta.totalSize)) {
            repositoryScope.launch {
                socketManager.sendTransferConfirmation(false, "Insufficient storage space")
                socketManager.updateState(TransferState.Error("Not enough storage space to receive these files."))
            }
            return
        }

        repositoryScope.launch {
            socketManager.sendTransferConfirmation(true, "OK")

            socketManager.receiveFiles(
                metadata = meta,
                onDuplicateCheck = { item, existingFile ->
                    duplicateResolutionCallback?.invoke(item, existingFile) ?: DuplicateResolution.KEEP_BOTH
                },
                onFileSaved = { savedFile, item ->
                    // Individual file saved
                }
            )

            addHistoryRecord(
                TransferHistoryRecord(
                    peerName = meta.senderDeviceName,
                    isSender = false,
                    itemCount = meta.items.size,
                    totalBytes = meta.totalSize
                )
            )

            onCompleteScan()
        }
    }

    private fun createTransferItems(songs: List<Song>, videos: List<Video>): List<TransferItem> {
        val items = mutableListOf<TransferItem>()

        val songMap = songs.associateBy { it.id }
        _selectedSongIds.value.forEach { id ->
            val song = songMap[id]
            if (song != null) {
                items.add(
                    TransferItem(
                        id = "song_${song.id}",
                        title = song.title,
                        mediaType = "audio",
                        mimeType = "audio/mpeg",
                        fileSize = song.fileSize,
                        durationMs = song.duration,
                        contentUriString = song.contentUri.toString(),
                        filePath = song.folderPath + "/" + song.fileName
                    )
                )
            }
        }

        val videoMap = videos.associateBy { it.id }
        _selectedVideoIds.value.forEach { id ->
            val video = videoMap[id]
            if (video != null) {
                items.add(
                    TransferItem(
                        id = "video_${video.id}",
                        title = video.title,
                        mediaType = "video",
                        mimeType = video.mimeType.ifEmpty { "video/mp4" },
                        fileSize = video.sizeBytes,
                        durationMs = video.durationMs,
                        contentUriString = video.contentUri.toString(),
                        filePath = video.folderPath + "/" + video.title
                    )
                )
            }
        }

        return items
    }

    fun cancelTransfer() {
        socketManager.cancelTransfer()
        p2pManager.disconnect()
        _pendingIncomingConnection.value = null
        _pendingIncomingMetadata.value = null
    }

    private fun loadHistory() {
        try {
            val jsonStr = prefs.getString("transfer_history", "[]") ?: "[]"
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<TransferHistoryRecord>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    TransferHistoryRecord(
                        id = obj.optLong("id"),
                        peerName = obj.optString("peerName"),
                        isSender = obj.optBoolean("isSender"),
                        itemCount = obj.optInt("itemCount"),
                        totalBytes = obj.optLong("totalBytes"),
                        timestamp = obj.optLong("timestamp"),
                        status = obj.optString("status")
                    )
                )
            }
            _history.value = list
        } catch (e: Exception) {
            _history.value = emptyList()
        }
    }

    private fun addHistoryRecord(record: TransferHistoryRecord) {
        val current = _history.value.toMutableList()
        current.add(0, record)
        _history.value = current
        try {
            val jsonArray = JSONArray()
            current.take(50).forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("peerName", item.peerName)
                    put("isSender", item.isSender)
                    put("itemCount", item.itemCount)
                    put("totalBytes", item.totalBytes)
                    put("timestamp", item.timestamp)
                    put("status", item.status)
                }
                jsonArray.put(obj)
            }
            prefs.edit().putString("transfer_history", jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
