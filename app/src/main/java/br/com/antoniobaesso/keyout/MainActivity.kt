package br.com.antoniobaesso.keyout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.antoniobaesso.keyout.core.ui.KeyoutTheme
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KeyoutTheme { DeviceControlRoute() }
        }
    }
}
