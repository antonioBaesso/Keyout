package br.com.antoniobaesso.keyout

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import br.com.antoniobaesso.keyout.core.ui.KeyoutTheme
import br.com.antoniobaesso.keyout.feature.devicecontrol.data.controlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockRoute
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * Pede a senha para dar mais tempo a um app bloqueado. Não dá acesso ao resto do Keyout. Com Device Owner, o
 * bloqueio não depende desta tela. Na proteção básica ela é o bloqueio: sair dela leva à tela inicial, e abrir o
 * app de novo a traz de volta.
 */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    private val viewModel: BlockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        if (savedInstanceState == null) viewModel.open(intent.getStringExtra(EXTRA_PACKAGE))
        pauseMedia()
        setContent {
            KeyoutTheme { BlockRoute(viewModel, onReleased = ::openApp, onLeave = ::goHome) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.open(intent.getStringExtra(EXTRA_PACKAGE))
        pauseMedia()
    }

    override fun onStart() {
        super.onStart()
        isShown = true
        leaveSplitScreen()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        leaveSplitScreen()
    }

    /** Na proteção básica, dividir a tela com o app bloqueado deixaria usá-lo ao lado desta. */
    private fun leaveSplitScreen() {
        if (isInMultiWindowMode && controlMode(this) == ControlMode.Basic) goHome()
    }

    override fun onStop() {
        super.onStop()
        isShown = false
        // Cada abertura começa do zero, sem senha digitada nem resultado anterior.
        if (!isChangingConfigurations) finish()
    }

    /**
     * Na proteção básica o app coberto continua vivo e poderia seguir tocando em segundo plano. Tomar o foco de áudio
     * faz os players pausarem. Aberta pela notificação, sem app definido, a tela não interrompe nada.
     */
    private fun pauseMedia() {
        if (intent.getStringExtra(EXTRA_PACKAGE) == null || controlMode(this) != ControlMode.Basic) return
        getSystemService(AudioManager::class.java)
            .requestAudioFocus(AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setOnAudioFocusChangeListener { }.build())
    }

    private fun openApp(packageName: String) {
        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
        finish()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        private const val EXTRA_PACKAGE = "package"

        /** Só é lido e alterado na thread principal. */
        var isShown = false
            private set

        fun intent(context: Context, packageName: String?): Intent =
            Intent(context, BlockActivity::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                // Sem NO_USER_ACTION, o app coberto entende que a pessoa saiu dele e vira janela flutuante.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
