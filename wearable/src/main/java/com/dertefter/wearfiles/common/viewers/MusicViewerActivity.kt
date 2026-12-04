package com.dertefter.wearfiles.common.viewers

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.wear.compose.material3.AppScaffold
import com.dertefter.wearable.design.theme.WearFilesTheme
import com.dertefter.wearable.music.PlayerRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MusicViewerActivity : ComponentActivity() {

    private var incomingFileUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            val uri = intent.data!!
            incomingFileUri = uri
        }


        setContent {
            WearFilesTheme {
                AppScaffold {
                    PlayerRoute(
                        uriString = incomingFileUri?.toString()
                    )
                }
            }
        }
    }


}
