package br.com.antoniobaesso.keyout

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import br.com.antoniobaesso.keyout.feature.devicecontrol.data.controlMode
import br.com.antoniobaesso.keyout.feature.devicecontrol.domain.ControlMode
import br.com.antoniobaesso.keyout.feature.limits.domain.LimitEnforcer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Confere os limites enquanto a tela está ligada e abre a tela de senha quando um app é bloqueado. */
@AndroidEntryPoint
class MonitorService : Service() {
    @Inject
    lateinit var enforcer: LimitEnforcer

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var registered = false
    private var lastExpandMs = 0L
    private val screenOn = MutableStateFlow(true)
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenOn.value = intent.action == Intent.ACTION_SCREEN_ON
        }
    }

    override fun onCreate() {
        super.onCreate()
        // O sistema pode recriar o serviço depois de a proteção ser desligada.
        val mode = controlMode(this)
        if (mode == ControlMode.Off) {
            stopSelf()
            return
        }
        startAsForeground(mode)
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
        screenOn.value = getSystemService(PowerManager::class.java).isInteractive
        scope.launch {
            // Com a tela apagada ninguém usa apps: grava o que falta e espera ela acender.
            screenOn.collectLatest { on -> if (on) while (true) checkAndWait() else guarded { enforcer.check(saveNow = true) } }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        if (registered) unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    private suspend fun checkAndWait() {
        val done = guarded {
            val check = enforcer.check()
            check.problem?.let { Log.w(TAG, "Bloqueio em dia, mas houve uma falha", it) }
            if (!check.status.active) {
                stopSelf() // a proteção foi desligada
            } else {
                // Já aberta, a tela não pode recomeçar no meio da digitação da senha.
                val toCover = check.toCover?.takeUnless { BlockActivity.isShown }
                val packageName = check.interrupted ?: toCover
                if (packageName != null || check.blockedAppTapped) startActivity(BlockActivity.intent(this, packageName))
                check.floating?.let(::expand)
            }
            enforcer.awaitNext(check.nextInMs)
        }
        if (!done) delay(RETRY_MS)
    }

    /**
     * Uma janela flutuante fica por cima da tela de senha, e só o próprio app a fecha. Abri-lo em tela cheia
     * desfaz a janela, e a conferência seguinte o cobre.
     */
    private fun expand(packageName: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastExpandMs < EXPAND_EVERY_MS) return
        lastExpandMs = now
        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
    }

    /** Uma falha não pode encerrar o monitoramento. */
    private suspend fun guarded(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        Log.w(TAG, "Falha ao conferir os limites", e)
        false
    }

    private fun startAsForeground(mode: ControlMode) {
        val channel = NotificationChannel(CHANNEL, getString(R.string.monitor_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_monitor)
            .setContentTitle(getString(R.string.monitor_title))
            .setContentText(getString(R.string.monitor_text))
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(this, 0, BlockActivity.intent(this, null), PendingIntent.FLAG_IMMUTABLE),
            )
            .build()
        // O primeiro tipo é reservado, entre outros, para o Device Owner.
        val type = if (mode == ControlMode.DeviceOwner) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        ServiceCompat.startForeground(this, NOTIFICATION, notification, type)
    }

    companion object {
        private const val TAG = "MonitorService"
        private const val CHANNEL = "monitor"
        private const val NOTIFICATION = 1
        private const val RETRY_MS = 5_000L
        private const val EXPAND_EVERY_MS = 10_000L

        /** Não faz nada se a proteção estiver desligada ou se o serviço já estiver rodando. */
        fun start(context: Context) {
            if (controlMode(context) == ControlMode.Off) return
            ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
        }
    }
}
