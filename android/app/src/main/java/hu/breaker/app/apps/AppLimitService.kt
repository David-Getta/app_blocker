package hu.breaker.app.apps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import hu.breaker.app.MainActivity
import hu.breaker.app.R
import hu.breaker.app.core.AppLimitLogic
import hu.breaker.app.core.BreakerStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Az app-időkorlát saját szolgáltatása — a szűrőtől FÜGGETLENÜL.
 *
 * Az Androidon egyszerre egy VPN futhat: aki másikat kapcsol be, annál a Breaker
 * szűrője leáll. Az időkorláthoz viszont nem kell VPN, ezért nem is a szűrő
 * szolgáltatásában él, hanem itt, és egy másik VPN mellett is kidob.
 *
 * Addig fut, amíg van korlátozott app; az utolsó levétele után magától leáll.
 */
class AppLimitService : Service() {

    companion object {
        private const val TAG = "BreakerAppLimit"
        private const val CHANNEL_ID = "breaker_app_limit_running"
        private const val NOTIF_ID = 13
        /** Betelt, de nincs engedély a kidobáshoz — külön, hallható csatornán. */
        private const val BLIND_CHANNEL_ID = "breaker_app_limit"
        private const val NOTIF_BLIND_ID = 12

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> get() = _running

        /**
         * Elindítja, ha van mit figyelni. Bármikor hívható, futó szolgáltatásnál is:
         * az új indítás egy épp leálló szolgáltatást is életben tart. A háttérből a
         * rendszer megtagadhatja — ilyenkor az app megnyitása pótolja.
         */
        fun ensure(context: Context) {
            if (BreakerStore.state.value.appLimits.isEmpty()) return
            runCatching { context.startForegroundService(Intent(context, AppLimitService::class.java)) }
                .onFailure { Log.w(TAG, "app limit service start refused: $it") }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var lastStartId = 0
    private var guard: AppLimitGuard? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        BreakerStore.init(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        showRunning()
        if (guard == null) {
            guard = AppLimitGuard(this, onCannotKick = ::tellBlind, onNothingToWatch = { main.post { stopIfIdle() } })
                .also { it.start() }
        }
        _running.value = true
        return START_STICKY
    }

    /**
     * A fő szálon, az ÁLLAPOTOT újra megnézve: ha közben új korlát került fel,
     * marad. A `lastStartId` miatt egy már úton lévő indítás sem vész el.
     */
    private fun stopIfIdle() {
        if (BreakerStore.state.value.appLimits.isEmpty()) stopSelf(lastStartId)
    }

    override fun onDestroy() {
        guard?.stop()
        guard = null
        _running.value = false
        super.onDestroy()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    /** A futó szolgáltatáshoz a rendszer kér értesítést — halk, és külön elnémítható. */
    private fun showRunning() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "App-időkorlát fut", NotificationManager.IMPORTANCE_MIN),
        )
        val notif = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.app_limit_running_title))
            .setContentText(getString(R.string.app_limit_running_text))
            .setContentIntent(openApp())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun tellBlind(limit: AppLimitLogic.AppLimit) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(BLIND_CHANNEL_ID, "App-időkorlát", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val text = getString(R.string.app_limit_blind_text)
        nm.notify(
            NOTIF_BLIND_ID,
            Notification.Builder(this, BLIND_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle(getString(R.string.app_limit_blind_title, limit.label))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(openApp())
                .setAutoCancel(true)
                .build(),
        )
    }
}
