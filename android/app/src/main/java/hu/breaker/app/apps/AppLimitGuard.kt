package hu.breaker.app.apps

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import hu.breaker.app.core.AppLimitLogic
import hu.breaker.app.core.AppLimitMeter
import hu.breaker.app.core.BreakerStore
import hu.breaker.app.usage.UsageTracker

/**
 * Az app-időkorlát végrehajtója: két másodpercenként megnézi, mi van elöl, és ha
 * az az app épp ki van zárva, a kezdőképernyőre küldi a felhasználót, és egy
 * teljes képernyős lapon kiírja a saját mondatát.
 *
 * A saját szolgáltatásában él (AppLimitService), nem a szűrőében: egy másik VPN
 * mellett is fut. ŐSZINTE KORLÁT: ez nem rendszerzár. Ha a két engedély
 * valamelyike hiányzik, nem dob ki senkit — a felület ezt ki is mondja.
 */
class AppLimitGuard(
    private val context: Context,
    /** Betelt, de nincs engedély a kidobáshoz — szünetenként egyszer szól. */
    private val onCannotKick: (AppLimitLogic.AppLimit) -> Unit,
    /** Nincs több korlátozott app — a szolgáltatás leállhat. */
    private val onNothingToWatch: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var timer: java.util.Timer? = null
    private var toldUntil = 0L

    // A lap: csak a fő szálon nyúlunk hozzá.
    private var page: View? = null
    private var pageCountdown: TextView? = null
    private var pageHit: AppLimitMeter.Hit? = null

    fun start() {
        timer?.cancel()
        timer = java.util.Timer("breaker-applimit", true).also { t ->
            t.schedule(object : java.util.TimerTask() {
                override fun run() {
                    runCatching { step() }.onFailure { Log.w(TAG, "app limit step failed: $it") }
                }
            }, AppLimitMeter.TICK_MS, AppLimitMeter.TICK_MS)
        }
    }

    fun stop() {
        timer?.cancel()
        timer = null
        runCatching { AppLimitMeter.idle(System.currentTimeMillis()) }
        main.post { hide() }
    }

    private fun step() {
        val now = System.currentTimeMillis()
        if (BreakerStore.state.value.appLimits.isEmpty()) {
            AppLimitMeter.idle(now)
            main.post { hide() }
            onNothingToWatch()
            return
        }
        if (!UsageTracker.hasUsageAccess(context) ||
            !UsageTracker.userPresent(context)
        ) {
            AppLimitMeter.idle(now)
            main.post { hide() }
            return
        }
        val front = UsageTracker.foregroundPackage(context, now)
        val hit = AppLimitMeter.tick(front, now, clock(now))
        if (hit == null || hit.packageName in AppLimitAccess.neverLimit(context)) {
            main.post { refresh(front, now) }
            return
        }
        if (!AppLimitAccess.canShowOverlay(context)) {
            if (toldUntil != hit.until) {
                toldUntil = hit.until
                onCannotKick(hit.limit)
            }
            return
        }
        main.post {
            // Előbb a lap, aztán a kezdőképernyő: a váltás közben se villanjon vissza a játék.
            runCatching { show(hit, now) }.onFailure { Log.w(TAG, "limit page failed: $it") }
            goHome()
        }
    }

    private fun clock(now: Long) = AppLimitLogic.Clock(
        offsetMs = now - SystemClock.elapsedRealtime(),
        bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0),
    )

    private fun goHome() {
        runCatching { context.startActivity(AppLimitAccess.homeIntent()) }
            .onFailure { Log.w(TAG, "going home failed: $it") }
    }

    // ------------------------------------------------------------------ a lap

    /**
     * A lap marad, amíg a felhasználó le nem teszi, le nem telik a szünet, vagy
     * mást nem nyit meg — egy bejövő hívást vagy egy másik appot nem takarhat.
     */
    private fun refresh(front: String?, now: Long) {
        val hit = pageHit ?: return
        val elsewhere = front != null && front != hit.packageName && front !in AppLimitAccess.homePackages(context)
        if (now >= hit.until || elsewhere) hide() else pageCountdown?.text = remaining(hit, now)
    }

    private fun remaining(hit: AppLimitMeter.Hit, now: Long): String =
        "${hit.label}: még ${AppLimitLogic.countdown(hit.until - now)}" +
            // Ha egy MÁSIK app ideje telt le, mondjuk ki, különben hibának látszana.
            if (hit.byOther) "\n(${hit.limit.label} ideje telt le)" else ""

    private fun show(hit: AppLimitMeter.Hit, now: Long) {
        if (page != null && pageHit?.packageName == hit.packageName && pageHit?.limit == hit.limit) {
            pageHit = hit
            pageCountdown?.text = remaining(hit, now)
            return
        }
        hide()
        val pad = dp(32)
        val message = hit.limit.message.ifEmpty { "Letelt az időd. Most szünet van." }
        val countdown = text(remaining(hit, now), 18f, Color.rgb(0xB8, 0xC0, 0xCC))
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.rgb(0x10, 0x14, 0x1C))
            addView(text(message, 30f, Color.WHITE))
            addView(countdown, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) })
            addView(
                Button(context).apply {
                    text = "Rendben"
                    setOnClickListener { hide(); goHome() }
                },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(36) },
            )
        }
        val params = WindowManager.LayoutParams(
            MATCH_PARENT, MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Fókuszt nem kér: a rendszer vissza- és kezdőgombja végig működik.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        context.getSystemService(WindowManager::class.java).addView(root, params)
        page = root
        pageCountdown = countdown
        pageHit = hit
    }

    private fun hide() {
        page?.let { v -> runCatching { context.getSystemService(WindowManager::class.java).removeView(v) } }
        page = null
        pageCountdown = null
        pageHit = null
    }

    private fun text(value: String, sizeSp: Float, color: Int) = TextView(context).apply {
        text = value
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        gravity = Gravity.CENTER
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private companion object {
        const val TAG = "BreakerAppLimit"
    }
}
