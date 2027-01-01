package hu.breaker.app.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import hu.breaker.app.apps.AppLimitService
import hu.breaker.app.core.BreakerStore

/** Restarts the DNS filter after reboot — no user interaction needed as long
 *  as the VPN consent is still granted. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // A saját frissítésünk is leállít mindent: utána is vissza kell indulni.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        BreakerStore.init(context)
        // Az app-időkorlátnak nem kell VPN: a szűrő engedélyétől függetlenül indul.
        AppLimitService.ensure(context)
        val wasOn = BreakerStore.state.value.protectionOn
        val hasSites = BreakerStore.state.value.sites.isNotEmpty()
        val consentOk = VpnService.prepare(context) == null
        if ((wasOn || hasSites) && consentOk) {
            BreakerVpnService.start(context)
        }
    }
}
