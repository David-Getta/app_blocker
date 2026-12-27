package hu.breaker.app.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.telecom.TelecomManager
import hu.breaker.app.core.AppLimitLogic
import java.text.Collator

/**
 * Az app-időkorlát rendszer-oldali kérdései: megvan-e a két engedély, mit lehet
 * korlátozni, és hol van a kezdőképernyő. A döntés a magé (core/AppLimits.kt).
 */
object AppLimitAccess {

    data class AppChoice(val packageName: String, val label: String)

    /** „Megjelenítés más alkalmazások felett” — e nélkül nincs fedőlap, és a rendszer a kidobást sem engedi. */
    fun canShowOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun overlaySettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun homeIntent(): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** A kezdőképernyő-appok — a választott indító cseréje után is. */
    fun homePackages(context: Context): Set<String> =
        context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet()

    /** Amit ezen a készüléken sosem dobunk ki: a mag listája, az indító és a tárcsázó. */
    fun neverLimit(context: Context): Set<String> {
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        return AppLimitLogic.NEVER_LIMIT + homePackages(context) + setOfNotNull(dialer, context.packageName)
    }

    /** Az indítóikonnal rendelkező appok névsorban. Lassú lehet — háttérszálról hívandó. */
    fun launchableApps(context: Context): List<AppChoice> {
        val pm = context.packageManager
        val never = neverLimit(context)
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName !in never }
            .map { AppChoice(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName }
            .sortedWith(compareBy(Collator.getInstance()) { it.label })
    }
}
