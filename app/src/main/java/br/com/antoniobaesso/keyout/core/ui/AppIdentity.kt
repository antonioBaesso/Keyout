package br.com.antoniobaesso.keyout.core.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ICON_PX = 144

/** Ícone do app. O espaço fica reservado enquanto carrega ou se o app não existir mais. */
@Composable
fun AppIcon(packageName: String, size: Dp = 48.dp) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            find(context) { getApplicationIcon(packageName).toBitmap(ICON_PX, ICON_PX).asImageBitmap() }
        }
    }
    Box(Modifier.size(size)) {
        // O nome ao lado já identifica o app para leitores de tela.
        icon?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) }
    }
}

/** Nome do app como aparece no launcher, ou vazio enquanto carrega. */
@Composable
fun appName(packageName: String): String {
    val context = LocalContext.current
    val name by produceState("", packageName) {
        value = withContext(Dispatchers.IO) {
            find(context) { getApplicationLabel(getApplicationInfo(packageName, 0)).toString() } ?: packageName
        }
    }
    return name
}

private fun <T> find(context: Context, block: PackageManager.() -> T): T? = try {
    context.packageManager.block()
} catch (_: PackageManager.NameNotFoundException) {
    null
}
