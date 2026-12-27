package br.com.antoniobaesso.keyout

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import br.com.antoniobaesso.keyout.core.ui.KeyoutTheme
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockRoute
import br.com.antoniobaesso.keyout.feature.limits.ui.BlockViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * Pede a senha para dar mais tempo a um app bloqueado. Não dá acesso ao resto do Keyout. O bloqueio não
 * depende desta tela: fechá-la não libera nada.
 */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    private val viewModel: BlockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        if (savedInstanceState == null) viewModel.open(intent.getStringExtra(EXTRA_PACKAGE))
        setContent {
            KeyoutTheme { BlockRoute(viewModel, onReleased = ::openApp, onLeave = ::goHome) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.open(intent.getStringExtra(EXTRA_PACKAGE))
    }

    override fun onStop() {
        super.onStop()
        // Cada abertura começa do zero, sem senha digitada nem resultado anterior.
        if (!isChangingConfigurations) finish()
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

        fun intent(context: Context, packageName: String?): Intent =
            Intent(context, BlockActivity::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
