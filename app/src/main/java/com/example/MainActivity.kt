package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.pipe.PipeRecipeCodec
import com.devforge.app.ui.navigation.DevForgeNavHost
import com.devforge.app.ui.theme.DevForgeTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val incomingRecipeUri = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        setContent {
            val pendingRecipeUri by incomingRecipeUri.collectAsStateWithLifecycle()
            DevForgeTheme {
                DevForgeNavHost(
                    pendingRecipeUri = pendingRecipeUri,
                    onConsumeRecipeUri = { incomingRecipeUri.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme.equals(PipeRecipeCodec.SCHEME, ignoreCase = true) &&
            data.host.equals(PipeRecipeCodec.HOST, ignoreCase = true)
        ) {
            incomingRecipeUri.value = data.toString()
        }
    }
}
