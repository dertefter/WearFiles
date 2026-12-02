package com.dertefter.wearfiles

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.IBinder
import android.provider.OpenableColumns
import com.dertefter.wearfiles.data.AppLogger
import com.dertefter.wearfiles.data.TransferAck
import com.dertefter.wearfiles.data.TransferAckRegistry
import com.dertefter.wearfiles.data.TransferItem
import com.dertefter.wearfiles.data.TransferProtocol
import com.dertefter.wearfiles.data.TransferRepository
import com.dertefter.wearfiles.data.TransferStatus
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

class FileTransferService : Service() {

    companion object {
        private const val ACK_TIMEOUT_MS = 120_000L
        private const val ACK_POLL_INTERVAL_MS = 150L
        private const val CHANNEL_CLOSED_ACK_GRACE_MS = 3_000L
    }

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private lateinit var notificationHelper: NotificationHelper
    private val processing = AtomicBoolean(false)

    private class TransferCancelledException(message: String) : Exception(message)

    private fun log(message: String) {
        scope.launch {
            AppLogger(this@FileTransferService).log(message)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        log("Service created")
        notificationHelper = NotificationHelper(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (val action = intent?.action) {
            "CANCEL_TRANSFER" -> {
                val id = intent.getStringExtra("item_id")
                if (id != null) {
                    TransferRepository.removeItem(id)
                    log("File transfer cancelled for item_id=$id")
                } else {
                    log("CANCEL_TRANSFER received with null item_id")
                }
                return START_NOT_STICKY
            }
            "ADD_TRANSFER" -> {
                @Suppress("DEPRECATION") val uri = intent.getParcelableExtra<Uri>("file_uri")
                val fileName = intent.getStringExtra("file_name") ?: getString(R.string.file_default_name)
                val nodeId = intent.getStringExtra("target_node_id")
                if (uri != null && nodeId != null) {
                    val newItem = TransferItem(
                        id = UUID.randomUUID().toString(),
                        targetNodeId = nodeId,
                        uri = uri,
                        fileName = fileName
                    )
                    TransferRepository.addItem(newItem)
                    log("File transfer added to queue: $fileName")
                    startProcessing()
                } else {
                    log("Failed to add transfer: uri or target_node_id is null")
                }
            }
            else -> {
                log("Unknown or null action received: $action")
            }
        }
        return START_NOT_STICKY
    }

    private fun startProcessing() {
        if (!processing.compareAndSet(false, true)) {
            return
        }
        log("Starting transfer loop in foreground service")

        val notification = notificationHelper.getNotification(getString(R.string.notification_file_queue), TransferStatus.SENDING)
        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

        scope.launch {
            try {
                while (true) {
                    val nextItem = TransferRepository.queue.firstOrNull { it.status == TransferStatus.PENDING } ?: break

                    try {
                        processItem(nextItem)
                    } catch (e: TransferCancelledException) {
                        log("Item ${nextItem.fileName} cancelled: ${e.message}")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log("Error processing item ${nextItem.fileName}: ${e.message}")
                        TransferRepository.updateItem(nextItem.id) { it.copy(status = TransferStatus.ERROR) }
                        notificationHelper.showTransferNotification(nextItem.fileName, TransferStatus.ERROR)
                    }
                }
            } finally {
                processing.set(false)
            }

            if (!isActive) return@launch

            if (TransferRepository.queue.any { it.status == TransferStatus.PENDING }) {
                startProcessing()
            } else {
                log("No more pending transfers in queue. Stopping foreground service.")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private suspend fun processItem(item: TransferItem) {
        if (TransferRepository.queue.none { it.id == item.id }) {
            log("Item ${item.id} no longer exists in queue, skipping")
            return
        }

        log("Starting transfer for ${item.fileName}")

        TransferRepository.updateItem(item.id) { it.copy(status = TransferStatus.SENDING) }
        
        val nodeId = item.targetNodeId
        val channelClient = Wearable.getChannelClient(this)
        val totalSize = queryFileSize(item.uri)

        val channelPath = "${TransferProtocol.CHANNEL_PATH_PREFIX}/${item.id}/$totalSize/${Uri.encode(item.fileName)}"
        log("Opening channel to node $nodeId for ${item.fileName}")
        
        val ack = TransferAckRegistry.register(item.id)
        val channelClosed = AtomicBoolean(false)
        val channelCallback = object : ChannelClient.ChannelCallback() {
            override fun onChannelClosed(channel: ChannelClient.Channel, closeReason: Int, appSpecificErrorCode: Int) {
                channelClosed.set(true)
                log("Channel closed during transfer of ${item.fileName} (reason=$closeReason)")
            }
        }
        var channel: ChannelClient.Channel? = null
        var cancelled = false

        try {
            val openedChannel = channelClient.openChannel(nodeId, channelPath).await()
                ?: throw IOException("Channel $channelPath to node $nodeId was not opened")
            channel = openedChannel
            log("Channel opened successfully for ${item.fileName}")
            channelClient.registerChannelCallback(openedChannel, channelCallback).await()

            val outputStream = try {
                channelClient.getOutputStream(openedChannel).await()
            } catch (e: Exception) {
                log("Failed to get channel output stream: ${e.message}")
                throw e
            }

            val inputStream = contentResolver.openInputStream(item.uri)
            if (inputStream == null) {
                val errorMsg = getString(R.string.error_input_stream)
                log("Failed to open input stream for ${item.fileName}")
                throw Exception(errorMsg)
            }

            val buffer = ByteArray(32768)
            var bytesWritten = 0L
            var lastUpdate = 0L

            withContext(Dispatchers.IO) {
                inputStream.use { input ->
                    outputStream.use { output ->
                        var bytes = input.read(buffer)
                        while (bytes != -1) {
                            if (TransferRepository.queue.none { it.id == item.id }) {
                                log("Transfer cancelled during write loop for ${item.fileName}")
                                throw TransferCancelledException(getString(R.string.error_canceled))
                            }

                            output.write(buffer, 0, bytes)
                            bytesWritten += bytes
                            
                            val progress = if (totalSize > 0) (bytesWritten * 100 / totalSize).toInt() else 0
                            val currentTime = System.currentTimeMillis()
                            if (currentTime - lastUpdate > 300) { 
                                TransferRepository.updateItem(item.id) { it.copy(progress = progress) }
                                notificationHelper.showTransferNotification(item.fileName, TransferStatus.SENDING, progress)
                                lastUpdate = currentTime
                            }
                            bytes = input.read(buffer)
                        }
                        output.flush()
                    }
                }
            }
            log("Stream completed for ${item.fileName} ($bytesWritten bytes)")

            val ackResult = awaitAck(item.id, ack, channelClosed)
            cancelled = ackResult == TransferAck.CANCELLED
            val status = when (ackResult) {
                TransferAck.SUCCESS -> TransferStatus.SUCCESS
                TransferAck.ERROR -> TransferStatus.ERROR
                TransferAck.CANCELLED -> null
                null -> if (totalSize <= 0 || bytesWritten == totalSize) TransferStatus.SUCCESS else TransferStatus.ERROR
            }
            log("Transfer finished for ${item.fileName} (status=$status, ack=$ackResult)")

            if (status != null && TransferRepository.queue.any { it.id == item.id }) {
                TransferRepository.updateItem(item.id) {
                    it.copy(progress = if (status == TransferStatus.SUCCESS) 100 else it.progress, status = status)
                }
                notificationHelper.showTransferNotification(item.fileName, status)
                if (status == TransferStatus.SUCCESS) {
                    log("File transfer success: ${item.fileName}")
                } else {
                    log("File transfer error for ${item.fileName}")
                }
            }

        } catch (_: TransferCancelledException) {
            cancelled = true
            log("File transfer cancelled: ${item.fileName}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("File transfer error for ${item.fileName}: ${e.message}")
            throw e
        } finally {
            if (channel != null) {
                try {
                    channelClient.unregisterChannelCallback(channel, channelCallback).await()
                } catch (e: Exception) {
                    if (e is CancellationException) {
                        currentCoroutineContext().ensureActive()
                    }
                    log("Failed to unregister channel callback: ${e.message}")
                }
            }
            TransferAckRegistry.unregister(item.id)
            if (channel != null) {
                try {
                    if (cancelled) {
                        channelClient.close(channel, TransferProtocol.CLOSE_CODE_CANCELLED).await()
                    } else {
                        channelClient.close(channel).await()
                    }
                    log("Channel closed successfully for ${item.fileName} (cancelled=$cancelled)")
                } catch (e: Exception) {
                    if (e is CancellationException) {
                        currentCoroutineContext().ensureActive()
                    }
                    log("Error closing channel for ${item.fileName}: ${e.message}")
                }
            }
        }
    }

    private suspend fun awaitAck(
        itemId: String,
        ack: CompletableDeferred<TransferAck>,
        channelClosed: AtomicBoolean
    ): TransferAck? {
        val deadline = System.currentTimeMillis() + ACK_TIMEOUT_MS
        var closedAt: Long? = null
        while (System.currentTimeMillis() < deadline) {
            if (ack.isCompleted) return ack.await()
            if (TransferRepository.queue.none { it.id == itemId }) return TransferAck.CANCELLED
            if (channelClosed.get()) {
                val sinceClosed = closedAt ?: System.currentTimeMillis().also { closedAt = it }
                if (System.currentTimeMillis() - sinceClosed > CHANNEL_CLOSED_ACK_GRACE_MS) return TransferAck.ERROR
            }
            delay(ACK_POLL_INTERVAL_MS.milliseconds)
        }
        return if (ack.isCompleted) ack.await() else null
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst()) cursor.getLong(sizeIndex) else -1L
            } ?: -1L
        } catch (e: Exception) {
            log("Failed to query file size: ${e.message}")
            -1L
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        log("Service destroying, cancelling supervisor job")
        job.cancel()
    }
}
