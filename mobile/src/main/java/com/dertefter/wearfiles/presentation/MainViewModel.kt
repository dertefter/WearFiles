package com.dertefter.wearfiles.presentation

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dertefter.wearfiles.WearableFileSender
import com.dertefter.wearfiles.data.AppLogger
import com.dertefter.wearfiles.data.TransferRepository
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.AvailabilityException
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.time.Duration.Companion.seconds

class MainViewModel(application: Application) : AndroidViewModel(application) {

    var sharedUris by mutableStateOf<List<Uri>>(emptyList())
        private set

    var showGooglePlayServicesDialog by mutableStateOf(false)
        private set

    private val sender = WearableFileSender(application)

    init {
        checkGooglePlayServices()
        monitorConnection()
    }

    private fun checkGooglePlayServices() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val logger = AppLogger(context)
            val isAvailable = try {
                GoogleApiAvailability.getInstance()
                    .checkApiAvailability(Wearable.getDataClient(context)).await()
                GoogleApiAvailability.getInstance()
                    .checkApiAvailability(Wearable.getCapabilityClient(context)).await()
                true
            } catch (_: AvailabilityException) {
                false
            } catch (_: Exception) {
                ensureActive()
                false
            }
            showGooglePlayServicesDialog = !isAvailable
            if (isAvailable) {
                logger.log("Google Play Services check: Success")
            } else {
                logger.log("Google Play Services check: Failed / Unavailable")
            }
        }
    }

    fun dismissGooglePlayServicesDialog() {
        showGooglePlayServicesDialog = false
    }

    private fun monitorConnection() {
        viewModelScope.launch {
            while (true) {
                sender.checkConnection()
                delay(3.seconds)
            }
        }
    }

    fun updateSharedUris(uris: List<Uri>) {
        sharedUris = uris
    }

    fun onNodeSelected(nodeId: String) {
        TransferRepository.selectedNodeId = nodeId
    }
}
