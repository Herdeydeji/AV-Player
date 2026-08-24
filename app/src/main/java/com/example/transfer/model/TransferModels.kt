package com.example.transfer.model

data class DiscoveredDevice(
    val id: String,
    val name: String,
    val address: String,
    val status: String = "Ready to connect",
    val isConnected: Boolean = false
)

data class TransferItem(
    val id: String,
    val title: String,
    val mediaType: String, // "audio" or "video"
    val mimeType: String,
    val fileSize: Long,
    val durationMs: Long,
    val contentUriString: String,
    val filePath: String = "",
    val checksum: String = ""
)

data class TransferMetadata(
    val transferId: String,
    val senderDeviceName: String,
    val items: List<TransferItem>,
    val totalSize: Long,
    val verificationCode: String
)

enum class DuplicateResolution {
    REPLACE,
    KEEP_BOTH,
    SKIP
}

sealed class TransferState {
    object Idle : TransferState()
    object Discovering : TransferState()
    data class Connecting(val deviceName: String) : TransferState()
    data class WaitingConnectionAcceptance(val peerName: String, val isSender: Boolean) : TransferState()
    data class WaitingVerification(val code: String, val peerName: String, val isSender: Boolean) : TransferState()
    data class WaitingTransferConfirmation(val metadata: TransferMetadata) : TransferState()
    data class Transferring(
        val currentItemIndex: Int,
        val totalItems: Int,
        val currentItemName: String,
        val currentItemProgressBytes: Long,
        val currentItemSizeBytes: Long,
        val totalTransferredBytes: Long,
        val totalSizeBytes: Long,
        val speedBytesPerSec: Long,
        val isSender: Boolean,
        val peerName: String
    ) : TransferState()

    data class Completed(
        val totalItems: Int,
        val totalSizeBytes: Long,
        val isSender: Boolean,
        val peerName: String
    ) : TransferState()

    data class Error(val message: String) : TransferState()
}

data class TransferHistoryRecord(
    val id: Long = System.currentTimeMillis(),
    val peerName: String,
    val isSender: Boolean,
    val itemCount: Int,
    val totalBytes: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "Completed"
)
