package br.com.antoniobaesso.keyout.feature.devicecontrol

import android.app.admin.DevicePolicyManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.antoniobaesso.keyout.feature.devicecontrol.data.BasicProtection
import br.com.antoniobaesso.keyout.feature.devicecontrol.data.DevicePolicyController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Rodar só em emulador, com o Device Owner ativo. Ver rag/docs/device-owner.md. */
@RunWith(AndroidJUnit4::class)
class DevicePolicyControllerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val controller = DevicePolicyController(context, BasicProtection(context))

    @Test
    fun oSistemaConfirmaOBloqueioDaDesinstalacao() = runBlocking {
        val policyManager = context.getSystemService(DevicePolicyManager::class.java)
        assertTrue(
            "Ative antes: dpm set-device-owner ${context.packageName}/.AdminReceiver",
            policyManager.isDeviceOwnerApp(context.packageName),
        )
        val initial = controller.isUninstallBlocked()
        try {
            controller.setUninstallBlocked(true)
            assertTrue(controller.isUninstallBlocked())

            controller.setUninstallBlocked(false)
            assertFalse(controller.isUninstallBlocked())
        } finally {
            controller.setUninstallBlocked(initial)
        }
    }

    @Test
    fun ativaEDesfazAsPoliticasDoMonitoramento() = runBlocking {
        val initial = controller.hasMonitoringPolicies()
        try {
            controller.setMonitoringPolicies(true)
            assertTrue(controller.hasMonitoringPolicies())

            controller.setMonitoringPolicies(false)
            assertFalse(controller.hasMonitoringPolicies())
        } finally {
            controller.setMonitoringPolicies(initial)
        }
    }
}
