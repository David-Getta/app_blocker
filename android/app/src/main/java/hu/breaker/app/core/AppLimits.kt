package hu.breaker.app.core

/**
 * APP-IDŐKORLÁT: egy telefonos app ennyi HASZNÁLAT után kidob, és ennyi ideig
 * nem enged vissza — például Retro Bowl 8 perc után 5 perc szünet, a kijelzőn a
 * felhasználó saját mondatával („Olvass könyvet inkább.”).
 *
 * Az oldalak adag-szabályának testvére, ugyanazzal a számlálóval (BurstLogic).
 * Csak Androidon van: a másik telefonon a rendszer nem enged ilyet, a gépen más
 * a mechanizmus. A lista ESZKÖZ-HELYI, a szinkronba nem megy — minden telefonon
 * más appok vannak (SyncClient.keepLocal).
 *
 * Amit a felhasználó lát (a fedőlap, a kidobás), az az Android-oldal dolga
 * (`apps/AppLimitGuard`); itt csak a döntés van, hogy JVM-en tesztelhető legyen.
 */
object AppLimitLogic {

    const val MAX_LABEL = 60
    const val MAX_MESSAGE = 140
    const val MAX_LIMITS = 50

    /** Ennyi eltérés alatt nem óraállítás, csak pontatlanság. */
    private const val CLOCK_SLACK_MS = 1_000L

    /** Egy app szabálya; a [message] üres is lehet, akkor az alapszöveg áll a lapon. */
    data class AppLimit(
        val packageName: String,
        val label: String,
        val rule: BurstLogic.Rule,
        val message: String = "",
    )

    /**
     * A fali óra helyzete: mikor indult a rendszer a fali óra szerint, és
     * hányadik indulás ez. Amíg nem állítják az órát, az [offsetMs] állandó —
     * alvás közben is, mert a rendszer indulása óta eltelt idő az alvást is méri.
     */
    data class Clock(val offsetMs: Long, val bootCount: Int)

    /**
     * Amit SOSEM korlátozunk: a hívás, a rendszer beállításai és a felülete, meg
     * a Breaker maga. A telefon maradjon telefon, és az engedély legyen
     * visszavonható. A készülék saját indítóját és tárcsázóját az Android-oldal
     * teszi hozzá — azt innen nem látni.
     */
    val NEVER_LIMIT: Set<String> = setOf(
        "hu.breaker.app", "android", "com.android.systemui", "com.android.settings",
        "com.android.phone", "com.android.server.telecom", "com.android.incallui",
        "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
        "com.samsung.android.incallui", "com.android.emergency",
        "com.android.permissioncontroller", "com.google.android.permissioncontroller",
    )

    fun normalizeMessage(raw: String?): String =
        TextLogic.takeCodePoints(TextLogic.collapseSpaces(raw ?: ""), MAX_MESSAGE)

    /** Használható szabály, vagy null: csomagnév és mindkét szám kell hozzá. */
    fun normalize(
        packageName: String?, label: String?, useSeconds: Long?, lockSeconds: Long?, message: String?,
    ): AppLimit? {
        val pkg = TextLogic.trimSpaces(packageName ?: "")
        if (pkg.isEmpty() || pkg in NEVER_LIMIT) return null
        val rule = BurstLogic.normalize(useSeconds, lockSeconds) ?: return null
        val name = TextLogic.takeCodePoints(TextLogic.collapseSpaces(label ?: ""), MAX_LABEL)
        return AppLimit(pkg, name.ifEmpty { pkg }, rule, normalizeMessage(message))
    }

    /** Meddig zár ez a szabály — vagy null, ha most használható. */
    fun lockedUntil(limit: AppLimit, counters: Map<String, BurstLogic.State>, now: Long): Long? =
        counters[limit.packageName]?.takeIf { BurstLogic.isCoolingDown(it, now) }?.cooldownUntil

    /**
     * A számlálók igazítása, ha az óra elmozdult.
     *
     * Az oldalak hűtését a Referee.absorbClockJump tolja, és ott az alvó
     * készülék is „ugrás”: a szünet a zsebben nem telik. Egy ötperces
     * app-szünetnél ez rossz lenne — aki leteszi a telefont, annak pont telnie
     * kell. Itt ezért a rendszer indulása óta eltelt idő dönt: az alvás nem
     * mozdítja az [Clock.offsetMs]-t, az óra átállítása igen, pontosan annyival,
     * amennyivel állították. Mindkét irányban ugyanannyi marad hátra.
     *
     * ÚJRAINDÍTÁS után nincs mihez mérni, mennyi telt el; ott csak azt nézzük,
     * hogy egy szünet se legyen hosszabb a szabályánál.
     */
    fun alignClock(
        limits: List<AppLimit>, counters: Map<String, BurstLogic.State>, saved: Clock?, current: Clock, now: Long,
    ): Map<String, BurstLogic.State> {
        if (saved == null) return counters
        if (saved.bootCount == current.bootCount) {
            val moved = current.offsetMs - saved.offsetMs
            if (kotlin.math.abs(moved) < CLOCK_SLACK_MS) return counters
            return counters.mapValues { (_, c) ->
                c.copy(
                    lastAt = if (c.lastAt > 0) c.lastAt + moved else 0,
                    cooldownUntil = if (c.cooldownUntil > 0) c.cooldownUntil + moved else 0,
                )
            }
        }
        return counters.mapValues { (pkg, c) ->
            val cooldownMs = limits.find { it.packageName == pkg }?.rule?.cooldownSeconds?.times(1000)
                ?: return@mapValues c
            c.copy(
                lastAt = minOf(c.lastAt, now),
                cooldownUntil = minOf(c.cooldownUntil, now + cooldownMs),
            )
        }
    }

    /** Kell-e az új óraállást elmenteni — a másodperc alatti eltérésért nem írunk. */
    fun clockMoved(saved: Clock?, current: Clock): Boolean =
        saved == null || saved.bootCount != current.bootCount ||
            kotlin.math.abs(saved.offsetMs - current.offsetMs) >= CLOCK_SLACK_MS

    /** Visszaszámlálás a fedőlapra: „4:07”, óra fölött „1:04:07”. */
    fun countdown(remainingMs: Long): String {
        val s = (maxOf(0L, remainingMs) + 999) / 1000
        val two = { n: Long -> n.toString().padStart(2, '0') }
        val h = s / 3600
        return if (h > 0) "$h:${two(s % 3600 / 60)}:${two(s % 60)}" else "${s / 60}:${two(s % 60)}"
    }
}

/**
 * Az app-időkorlát MÉRŐJE: megkapja, mi van elöl, és megmondja, ki kell-e dobni.
 *
 * Nem az UsageTracker percenkénti kiírására vár (egy nyolcperces adag percet
 * késne), és nem függ a statisztika kapcsolójától: a kikapcsolása különben
 * próbatétel nélkül hatástalanítaná a korlátot.
 */
object AppLimitMeter {

    /** Ilyen sűrűn kérdezzük, mi van elöl — ennyit késhet a kidobás. */
    const val TICK_MS = 2_000L

    /** Egy kimaradt kör se írhasson jóvá többet ennél. */
    private const val MAX_SLICE_MS = 3 * TICK_MS

    /**
     * Ennyi mért időnként írunk lemezre — a mentés az egész állapotot kiírja.
     * Beteléskor és app-váltáskor azonnal; egy leállított folyamat legfeljebb
     * ennyi időt felejt el.
     */
    private const val FLUSH_SECONDS = 15.0

    /** Elöl van, és zárva: ezt az appot most ki kell dobni. */
    data class Hit(val limit: AppLimitLogic.AppLimit, val until: Long)

    private var lastElapsed = 0L
    private var pendingPackage: String? = null
    private var pendingSeconds = 0.0

    /** Egy kör. A [foreground] az elöl lévő app csomagneve, vagy null, ha nem tudjuk. */
    @Synchronized
    fun tick(foreground: String?, now: Long, clock: AppLimitLogic.Clock): Hit? {
        align(now, clock)
        val elapsed = now - clock.offsetMs
        val slice = if (lastElapsed == 0L) 0L else (elapsed - lastElapsed).coerceIn(0L, MAX_SLICE_MS)
        lastElapsed = elapsed
        if (pendingPackage != foreground) flush(now)

        val state = BreakerStore.state.value
        val limit = state.appLimits.find { it.packageName == foreground } ?: return null
        hit(limit, now)?.let { return it }

        if (slice > 0) {
            pendingPackage = limit.packageName
            pendingSeconds += slice / 1000.0
        }
        val used = state.appCounters[limit.packageName]?.usedSeconds ?: 0.0
        if (used + pendingSeconds >= limit.rule.burstSeconds || pendingSeconds >= FLUSH_SECONDS) flush(now)
        return hit(limit, now)
    }

    /** Senki nincs a telefonnál (sötét kijelző, zárolás, leállás): a kimaradt idő nem számít. */
    @Synchronized
    fun idle(now: Long) {
        flush(now)
        lastElapsed = 0L
    }

    private fun hit(limit: AppLimitLogic.AppLimit, now: Long): Hit? =
        AppLimitLogic.lockedUntil(limit, BreakerStore.state.value.appCounters, now)?.let { Hit(limit, it) }

    private fun align(now: Long, clock: AppLimitLogic.Clock) {
        if (!AppLimitLogic.clockMoved(BreakerStore.state.value.appClock, clock)) return
        BreakerStore.mutate { s ->
            s.copy(
                appCounters = AppLimitLogic.alignClock(s.appLimits, s.appCounters, s.appClock, clock, now),
                appClock = clock,
            )
        }
    }

    private fun flush(now: Long) {
        val pkg = pendingPackage
        val seconds = pendingSeconds
        pendingPackage = null
        pendingSeconds = 0.0
        if (pkg == null || seconds <= 0) return
        BreakerStore.mutate { s ->
            val limit = s.appLimits.find { it.packageName == pkg } ?: return@mutate s
            s.copy(appCounters = s.appCounters + (pkg to BurstLogic.noteUsage(limit.rule, s.appCounters[pkg], seconds, now)))
        }
    }
}
