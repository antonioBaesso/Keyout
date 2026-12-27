package br.com.antoniobaesso.keyout

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import br.com.antoniobaesso.keyout.core.ui.KeyoutTheme
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianGate
import br.com.antoniobaesso.keyout.feature.guardian.ui.GuardianViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val guardian: GuardianViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Senha e código de recuperação ficam fora de capturas de tela.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            KeyoutTheme {
                // Fora do GuardianGate: ao voltar e informar a senha, a mesma aba continua aberta.
                var tab by rememberSaveable { mutableStateOf(KeyoutTab.Apps) }
                GuardianGate(guardian) {
                    KeyoutTabs(
                        tab = tab,
                        onTab = { tab = it },
                        startMonitoring = { MonitorService.start(this) },
                        beforeSettings = guardian::onSettingsOpened,
                        onChangePassword = guardian::openPasswordChange,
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

    override fun onResume() {
        super.onResume()
        guardian.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        // Girar a tela também passa por aqui, mas não é sair do app.
        if (!isChangingConfigurations) guardian.onAppHidden()
    }
}
