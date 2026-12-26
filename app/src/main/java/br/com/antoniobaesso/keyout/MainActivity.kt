package br.com.antoniobaesso.keyout

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import br.com.antoniobaesso.keyout.core.ui.KeyoutTheme
import br.com.antoniobaesso.keyout.feature.devicecontrol.ui.DeviceControlRoute
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianGate
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianViewModel
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitControls
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsHeader
import br.com.antoniobaesso.keyout.feature.limits.ui.LimitsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val guardian: GuardianViewModel by viewModels()
    private val limits: LimitsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Senha e código de recuperação ficam fora de capturas de tela.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            KeyoutTheme {
                GuardianGate(guardian) {
                    DeviceControlRoute(
                        header = { onChanged -> LimitsHeader(limits, onChanged) },
                        appControls = { app, manualBlock -> LimitControls(app.packageName, limits, manualBlock) },
                        onRefresh = {
                            limits.refresh()
                            MonitorService.start(this)
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        guardian.onAppShown()
        MonitorService.start(this)
    }

    override fun onStop() {
        super.onStop()
        // Girar a tela também passa por aqui, mas não é sair do app.
        if (!isChangingConfigurations) guardian.onAppHidden()
    }
}
