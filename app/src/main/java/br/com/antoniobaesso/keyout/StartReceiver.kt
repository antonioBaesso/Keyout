package br.com.antoniobaesso.keyout

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Retoma o monitoramento depois de ligar o aparelho ou de atualizar o Keyout. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            MonitorService.start(context)
        }
    }
}
