package com.dertefter.wearfiles

import android.app.Application
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class WearFiles : Application() {
    override fun onCreate() {
        super.onCreate()
        Wearable.getCapabilityClient(this).removeLocalCapability("wear_files_app")
        Wearable.getCapabilityClient(this).addLocalCapability("wear_files_app")
    }
}
