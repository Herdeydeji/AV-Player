package com.example.transfer.network

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.util.Log
import com.example.transfer.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.MessageDigest
import kotlin.math.max

class TransferSocketManager(private val context: Context) {

    private val TAG = "TransferSocketManager"
    private val PORT = 8888
    private val BUFFER_SIZE = 65536 // 64 KB chunks

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var dataInputStream: DataInputStream? = null
    private var dataOutputStream: DataOutputStream? = null

    @Volatile
    private var isCancelled = false

    private val _transferState = MutableStateFlow<TransferState>(TransferState.Idle)
    val transferState: StateFlow<TransferState> = _transferState.asStateFlow()

    fun updateState(state: TransferState) {
        _transferState.value = state
    }

    suspend fun startServer(
        deviceFriendlyName: String,
        onIncomingConnection: (senderName: String, verificationCode: String) -> Unit,
        onIncomingMetadata: (metadata: TransferMetadata) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            closeAll()
            isCancelled = false
            serverSocket = ServerSocket(PORT).apply {
                reuseAddress = true
            }
            Log.d(TAG, "Server listening on port $PORT...")

            val socket = serverSocket?.accept() ?: return@withContext
            clientSocket = socket
            dataInputStream = DataInputStream(socket.getInputStream())
            dataOutputStream = DataOutputStream(socket.getOutputStream())

            // Read connection handshake request
            val header = dataInputStream?.readUTF() ?: ""
            val jsonHeader = JSONObject(header)
            val action = jsonHeader.optString("action")

            if (action == "CONNECT_REQUEST") {
                val senderName = jsonHeader.optString("senderName", "Nearby Smartshare Device")
                val code = jsonHeader.optString("code", "1234")

                withContext(Dispatchers.Main) {
                    onIncomingConnection(senderName, code)
                }
            }
        } catch (e: SocketException) {
            Log.d(TAG, "Server socket closed: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error in server thread", e)
            if (!isCancelled) {
                _transferState.value = TransferState.Error("Connection error: ${e.localizedMessage}")
            }
        }
    }

    suspend fun connectToServer(
        hostAddress: String,
        senderDeviceName: String,
        verificationCode: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            closeAll()
            isCancelled = false
            
            val targetHost = if (hostAddress.isEmpty() || hostAddress == "0.0.0.0") "127.0.0.1" else hostAddress
            
            val socket = Socket(InetAddress.getByName(targetHost), PORT)
            clientSocket = socket
            dataInputStream = DataInputStream(socket.getInputStream())
            dataOutputStream = DataOutputStream(socket.getOutputStream())

            // Send CONNECT_REQUEST
            val req = JSONObject().apply {
                put("action", "CONNECT_REQUEST")
                put("senderName", senderDeviceName)
                put("code", verificationCode)
            }
            dataOutputStream?.writeUTF(req.toString())
            dataOutputStream?.flush()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Client failed to connect to $hostAddress", e)
            false
        }
    }

    suspend fun sendConnectionAcceptance(accept: Boolean) = withContext(Dispatchers.IO) {
        try {
            val resp = JSONObject().apply {
                put("action", "CONNECT_RESPONSE")
                put("status", if (accept) "ACCEPTED" else "DECLINED")
            }
            dataOutputStream?.writeUTF(resp.toString())
            dataOutputStream?.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error sending connection acceptance", e)
        }
    }

    suspend fun awaitConnectionResponse(): Boolean = withContext(Dispatchers.IO) {
        try {
            val raw = dataInputStream?.readUTF() ?: return@withContext false
            val json = JSONObject(raw)
            json.optString("status") == "ACCEPTED"
        } catch (e: Exception) {
            Log.e(TAG, "Error awaiting connection response", e)
            false
        }
    }

    suspend fun sendMetadata(metadata: TransferMetadata) = withContext(Dispatchers.IO) {
        try {
            val jsonArray = JSONArray()
            metadata.items.forEach { item ->
                val itemJson = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("mediaType", item.mediaType)
                    put("mimeType", item.mimeType)
                    put("fileSize", item.fileSize)
                    put("durationMs", item.durationMs)
                    put("checksum", item.checksum)
                }
                jsonArray.put(itemJson)
            }

            val metaJson = JSONObject().apply {
                put("action", "METADATA")
                put("transferId", metadata.transferId)
                put("senderName", metadata.senderDeviceName)
                put("totalSize", metadata.totalSize)
                put("code", metadata.verificationCode)
                put("items", jsonArray)
            }

            dataOutputStream?.writeUTF(metaJson.toString())
            dataOutputStream?.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error sending transfer metadata", e)
        }
    }

    suspend fun awaitMetadata(): TransferMetadata? = withContext(Dispatchers.IO) {
        try {
            val raw = dataInputStream?.readUTF() ?: return@withContext null
            val json = JSONObject(raw)
            if (json.optString("action") != "METADATA") return@withContext null

            val transferId = json.optString("transferId")
            val senderName = json.optString("senderName")
            val totalSize = json.optLong("totalSize")
            val code = json.optString("code")

            val jsonArray = json.getJSONArray("items")
            val items = mutableListOf<TransferItem>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                items.add(
                    TransferItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        mediaType = obj.optString("mediaType"),
                        mimeType = obj.optString("mimeType"),
                        fileSize = obj.optLong("fileSize"),
                        durationMs = obj.optLong("durationMs"),
                        contentUriString = "",
                        checksum = obj.optString("checksum")
                    )
                )
            }

            TransferMetadata(
                transferId = transferId,
                senderDeviceName = senderName,
                items = items,
                totalSize = totalSize,
                verificationCode = code
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error awaiting metadata", e)
            null
        }
    }

    suspend fun sendTransferConfirmation(accepted: Boolean, reason: String = "") = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject().apply {
                put("action", "TRANSFER_RESPONSE")
                put("accepted", accepted)
                put("reason", reason)
            }
            dataOutputStream?.writeUTF(json.toString())
            dataOutputStream?.flush()
        } catch (e: Exception) {
            Log.e(TAG, "Error sending transfer confirmation", e)
        }
    }

    suspend fun awaitTransferConfirmation(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val raw = dataInputStream?.readUTF() ?: return@withContext Pair(false, "No response from receiver")
            val json = JSONObject(raw)
            val accepted = json.optBoolean("accepted", false)
            val reason = json.optString("reason", "")
            Pair(accepted, reason)
        } catch (e: Exception) {
            Log.e(TAG, "Error awaiting transfer confirmation", e)
            Pair(false, e.localizedMessage ?: "Connection error")
        }
    }

    fun checkAvailableStorageBytes(requiredBytes: Long): Boolean {
        return try {
            val stat = StatFs(context.cacheDir.absolutePath)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            availableBytes >= requiredBytes
        } catch (e: Exception) {
            true
        }
    }

    suspend fun sendFiles(
        items: List<TransferItem>,
        peerName: String
    ) = withContext(Dispatchers.IO) {
        try {
            isCancelled = false
            val totalSize = items.sumOf { it.fileSize }
            var overallTransferred = 0L

            items.forEachIndexed { index, item ->
                if (isCancelled) return@withContext

                // Open input stream for this item
                val inputStream: InputStream? = try {
                    if (item.filePath.isNotEmpty() && File(item.filePath).exists()) {
                        FileInputStream(File(item.filePath))
                    } else if (item.contentUriString.isNotEmpty()) {
                        context.contentResolver.openInputStream(Uri.parse(item.contentUriString))
                    } else null
                } catch (e: Exception) {
                    null
                }

                if (inputStream == null) {
                    Log.e(TAG, "Could not open stream for file: ${item.title}")
                    return@forEachIndexed
                }

                // Send START_FILE header
                val startHeader = JSONObject().apply {
                    put("action", "START_FILE")
                    put("itemIndex", index)
                    put("title", item.title)
                    put("mediaType", item.mediaType)
                    put("mimeType", item.mimeType)
                    put("fileSize", item.fileSize)
                }
                dataOutputStream?.writeUTF(startHeader.toString())
                dataOutputStream?.flush()

                val buffer = ByteArray(BUFFER_SIZE)
                var fileTransferred = 0L
                var lastTime = System.currentTimeMillis()
                var bytesInWindow = 0L
                var speed = 0L

                val digest = MessageDigest.getInstance("SHA-256")

                inputStream.use { stream ->
                    var bytesRead: Int
                    while (stream.read(buffer).also { bytesRead = it } != -1) {
                        if (isCancelled) {
                            stream.close()
                            return@withContext
                        }

                        dataOutputStream?.write(buffer, 0, bytesRead)
                        digest.update(buffer, 0, bytesRead)

                        fileTransferred += bytesRead
                        overallTransferred += bytesRead
                        bytesInWindow += bytesRead

                        val now = System.currentTimeMillis()
                        val diff = now - lastTime
                        if (diff >= 500) {
                            speed = (bytesInWindow * 1000) / max(1L, diff)
                            lastTime = now
                            bytesInWindow = 0L

                            _transferState.value = TransferState.Transferring(
                                currentItemIndex = index + 1,
                                totalItems = items.size,
                                currentItemName = item.title,
                                currentItemProgressBytes = fileTransferred,
                                currentItemSizeBytes = item.fileSize,
                                totalTransferredBytes = overallTransferred,
                                totalSizeBytes = totalSize,
                                speedBytesPerSec = speed,
                                isSender = true,
                                peerName = peerName
                            )
                        }
                    }
                }
                dataOutputStream?.flush()

                // Calculate & send checksum
                val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }
                val completeHeader = JSONObject().apply {
                    put("action", "FILE_COMPLETE")
                    put("checksum", sha256Hex)
                }
                dataOutputStream?.writeUTF(completeHeader.toString())
                dataOutputStream?.flush()
            }

            // Send ALL_COMPLETED
            val allCompleteHeader = JSONObject().apply {
                put("action", "ALL_COMPLETED")
            }
            dataOutputStream?.writeUTF(allCompleteHeader.toString())
            dataOutputStream?.flush()

            _transferState.value = TransferState.Completed(
                totalItems = items.size,
                totalSizeBytes = totalSize,
                isSender = true,
                peerName = peerName
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error in sendFiles stream", e)
            if (!isCancelled) {
                _transferState.value = TransferState.Error("Transfer interrupted: ${e.localizedMessage}")
            }
        }
    }

    suspend fun receiveFiles(
        metadata: TransferMetadata,
        onDuplicateCheck: suspend (item: TransferItem, existingFile: File) -> DuplicateResolution,
        onFileSaved: (savedFile: File, item: TransferItem) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            isCancelled = false
            val totalSize = metadata.totalSize
            var overallTransferred = 0L
            val totalItems = metadata.items.size

            val transfersDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "SmartshareTransfers"
            ).apply { mkdirs() }

            val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            val videoDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)

            for (i in 0 until totalItems) {
                if (isCancelled) return@withContext

                val startRaw = dataInputStream?.readUTF() ?: break
                val startHeader = JSONObject(startRaw)
                if (startHeader.optString("action") != "START_FILE") break

                val title = startHeader.optString("title", "Received_Media")
                val mediaType = startHeader.optString("mediaType", "audio")
                val mimeType = startHeader.optString("mimeType", "audio/mpeg")
                val fileSize = startHeader.optLong("fileSize", 0L)
                val matchingMetaItem = metadata.items.getOrNull(i) ?: TransferItem(
                    id = "$i",
                    title = title,
                    mediaType = mediaType,
                    mimeType = mimeType,
                    fileSize = fileSize,
                    durationMs = 0L,
                    contentUriString = ""
                )

                // Sanitize filename to prevent directory traversal
                val safeTitle = sanitizeFileName(title)
                val ext = getExtensionForMimeType(mimeType, mediaType)
                val fileName = if (safeTitle.endsWith(".$ext", ignoreCase = true)) safeTitle else "$safeTitle.$ext"

                val targetFolder = if (mediaType == "video") videoDir else musicDir
                if (!targetFolder.exists()) {
                    targetFolder.mkdirs()
                }

                var finalDestinationFile = File(targetFolder, fileName)

                // Check for duplicate
                if (finalDestinationFile.exists()) {
                    val resolution = onDuplicateCheck(matchingMetaItem, finalDestinationFile)
                    when (resolution) {
                        DuplicateResolution.SKIP -> {
                            // Skip receiving bytes by reading & discarding
                            skipBytesStream(fileSize)
                            overallTransferred += fileSize
                            continue
                        }
                        DuplicateResolution.KEEP_BOTH -> {
                            val nameWithoutExt = safeTitle.substringBeforeLast(".")
                            val newFileName = "${nameWithoutExt}_(1).$ext"
                            finalDestinationFile = File(targetFolder, newFileName)
                        }
                        DuplicateResolution.REPLACE -> {
                            finalDestinationFile.delete()
                        }
                    }
                }

                val tempFile = File(context.cacheDir, "temp_transfer_${System.currentTimeMillis()}.$ext")

                val buffer = ByteArray(BUFFER_SIZE)
                var fileReceived = 0L
                var lastTime = System.currentTimeMillis()
                var bytesInWindow = 0L
                var speed = 0L

                val digest = MessageDigest.getInstance("SHA-256")

                FileOutputStream(tempFile).use { fos ->
                    while (fileReceived < fileSize) {
                        if (isCancelled) {
                            tempFile.delete()
                            return@withContext
                        }

                        val toRead = minOf(BUFFER_SIZE.toLong(), fileSize - fileReceived).toInt()
                        val bytesRead = dataInputStream?.read(buffer, 0, toRead) ?: -1
                        if (bytesRead == -1) break

                        fos.write(buffer, 0, bytesRead)
                        digest.update(buffer, 0, bytesRead)

                        fileReceived += bytesRead
                        overallTransferred += bytesRead
                        bytesInWindow += bytesRead

                        val now = System.currentTimeMillis()
                        val diff = now - lastTime
                        if (diff >= 500) {
                            speed = (bytesInWindow * 1000) / max(1L, diff)
                            lastTime = now
                            bytesInWindow = 0L

                            _transferState.value = TransferState.Transferring(
                                currentItemIndex = i + 1,
                                totalItems = totalItems,
                                currentItemName = title,
                                currentItemProgressBytes = fileReceived,
                                currentItemSizeBytes = fileSize,
                                totalTransferredBytes = overallTransferred,
                                totalSizeBytes = totalSize,
                                speedBytesPerSec = speed,
                                isSender = false,
                                peerName = metadata.senderDeviceName
                            )
                        }
                    }
                }

                // Read FILE_COMPLETE header
                val completeRaw = dataInputStream?.readUTF() ?: ""
                val completeHeader = JSONObject(completeRaw)
                val expectedChecksum = completeHeader.optString("checksum")
                val actualChecksum = digest.digest().joinToString("") { "%02x".format(it) }

                if (expectedChecksum.isNotEmpty() && !expectedChecksum.equals(actualChecksum, ignoreCase = true)) {
                    Log.w(TAG, "Checksum mismatch for file $fileName. Expected $expectedChecksum got $actualChecksum")
                }

                // Copy temp file to final destination
                tempFile.copyTo(finalDestinationFile, overwrite = true)
                tempFile.delete()

                // Register with MediaScanner
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(finalDestinationFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )

                onFileSaved(finalDestinationFile, matchingMetaItem)
            }

            // Read ALL_COMPLETED if present
            try {
                dataInputStream?.readUTF()
            } catch (e: Exception) {
                // optional
            }

            _transferState.value = TransferState.Completed(
                totalItems = totalItems,
                totalSizeBytes = totalSize,
                isSender = false,
                peerName = metadata.senderDeviceName
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error receiving files", e)
            if (!isCancelled) {
                _transferState.value = TransferState.Error("Transfer interrupted: ${e.localizedMessage}")
            }
        }
    }

    private fun skipBytesStream(length: Long) {
        var remaining = length
        val buffer = ByteArray(BUFFER_SIZE)
        while (remaining > 0) {
            val toRead = minOf(BUFFER_SIZE.toLong(), remaining).toInt()
            val read = dataInputStream?.read(buffer, 0, toRead) ?: -1
            if (read == -1) break
            remaining -= read
        }
    }

    fun cancelTransfer() {
        isCancelled = true
        try {
            dataOutputStream?.writeUTF(JSONObject().apply { put("action", "CANCEL") }.toString())
            dataOutputStream?.flush()
        } catch (e: Exception) {
            // ignore
        }
        closeAll()
        _transferState.value = TransferState.Idle
    }

    fun closeAll() {
        try {
            dataInputStream?.close()
            dataOutputStream?.close()
            clientSocket?.close()
            serverSocket?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing sockets", e)
        } finally {
            dataInputStream = null
            dataOutputStream = null
            clientSocket = null
            serverSocket = null
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace("[\\\\/:*?\"<>|]".toRegex(), "_").trim()
    }

    private fun getExtensionForMimeType(mimeType: String, mediaType: String): String {
        return when {
            mimeType.contains("mp4") -> "mp4"
            mimeType.contains("mkv") -> "mkv"
            mimeType.contains("webm") -> "webm"
            mimeType.contains("avi") -> "avi"
            mimeType.contains("flac") -> "flac"
            mimeType.contains("wav") -> "wav"
            mimeType.contains("aac") -> "aac"
            mimeType.contains("m4a") -> "m4a"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("mp3") || mimeType.contains("mpeg") -> "mp3"
            mediaType == "video" -> "mp4"
            else -> "mp3"
        }
    }
}
