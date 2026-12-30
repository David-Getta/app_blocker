import android.content.Context
import hu.breaker.app.core.AppLimitLogic
import hu.breaker.app.core.AppLimitMeter
import hu.breaker.app.core.AppState
import hu.breaker.app.core.BreakerStore
import hu.breaker.app.core.BurstLogic
import hu.breaker.app.core.ChallengeEngine.Step
import hu.breaker.app.core.LockdownLogic
import hu.breaker.app.core.Referee
import hu.breaker.app.core.SyncClient
import org.json.JSONObject
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** App-időkorlát: ennyi használat után kidob, ennyi ideig nem enged vissza. */
class AppLimitsTest {

    private val game = "com.newstargames.retrobowl"
    private val now = 1_700_000_000_000L
    private val boot = AppLimitLogic.Clock(offsetMs = now - 3_600_000L, bootCount = 7)
    private val minute = 60_000L

    @BeforeTest fun reset() {
        BreakerStore.init(Context())
        BreakerStore.mutate { AppState() }
        BreakerStore.saveLastTick(0)
        AppLimitMeter.idle(now)
    }

    private fun limitGame(use: Long = 8, lock: Long = 5, message: String = "Olvass könyvet inkább.", at: Long = now) =
        Referee.setAppLimit(game, "Retro Bowl", use * 60, lock * 60, message, at)

    private fun state() = BreakerStore.state.value

    /** Végigjátszik [ms] időt a megadott appal elöl; visszaadja az első kidobás idejét. */
    private fun play(from: Long, ms: Long, pkg: String? = game, clock: AppLimitLogic.Clock = boot): Long? {
        var t = from
        while (t <= from + ms) {
            if (AppLimitMeter.tick(pkg, t, clock) != null) return t
            t += AppLimitMeter.TICK_MS
        }
        return null
    }

    private fun roundTrip(st: AppState): AppState {
        val cls = BreakerStore::class.java
        val toJson = cls.getDeclaredMethod("toJson", AppState::class.java).apply { isAccessible = true }
        val fromJson = cls.getDeclaredMethod("fromJson", JSONObject::class.java).apply { isAccessible = true }
        return fromJson.invoke(BreakerStore, JSONObject(toJson.invoke(BreakerStore, st).toString())) as AppState
    }

    private fun solveSession() {
        var guard = 0
        while (state().session != null && guard++ < 200) {
            val s = state().session!!
            when (val step = s.steps[s.stepIndex]) {
                is Step.Delay -> Referee.claimDelay(s.id, (step.claimableAt ?: now) + 1)
                is Step.Transcribe -> Referee.submitAnswer(s.id, step.text, now)
                is Step.MathChain -> Referee.submitAnswer(s.id, step.problems[step.pos].a.toString(), now)
                is Step.Reverse -> Referee.submitAnswer(s.id, step.text.reversed(), now)
                is Step.Memory -> {
                    BreakerStore.mutate { st ->
                        val ses = st.session!!
                        val steps = ses.steps.toMutableList()
                        steps[ses.stepIndex] = step.copy(armedAt = now - step.showMs - step.waitMs - 1000)
                        st.copy(session = ses.copy(steps = steps))
                    }
                    Referee.submitAnswer(s.id, step.code, now)
                }
                is Step.Partner -> error("itt nincs megbízott")
            }
        }
        assertNull(state().session)
    }

    // ------------------------------------------------------------------ mérés

    @Test fun `nyolc perc utan kidob, ot percig nem enged vissza, utana igen`() {
        limitGame()
        val kicked = assertNotNull(play(now, 20 * minute))
        assertEquals(8 * minute, kicked - now, "a kidobás a nyolcadik percnél jön, nem a percenkénti kiírásnál")

        val hit = assertNotNull(AppLimitMeter.tick(game, kicked + 2_000, boot))
        assertEquals("Olvass könyvet inkább.", hit.limit.message)
        assertEquals(kicked + 5 * minute, hit.until)
        assertNull(AppLimitMeter.tick("com.whatsapp", kicked + 4_000, boot), "más appot nem érint")
        assertNotNull(AppLimitMeter.tick(game, kicked + 5 * minute - 1, boot))
        assertNull(AppLimitMeter.tick(game, kicked + 5 * minute, boot), "a szünet után újra használható")

        val again = assertNotNull(play(kicked + 5 * minute, 20 * minute))
        assertTrue(again - (kicked + 5 * minute) in (8 * minute - 4_000)..(8 * minute + 4_000), "tiszta lappal, megint nyolc perc")
    }

    @Test fun `ket korlatozott app kulon szamol, es a sotet kijelzo nem szamit`() {
        limitGame()
        Referee.setAppLimit("com.masik", "Másik", 480, 300, "", now)
        assertNull(play(now, 5 * minute))
        assertNull(play(now + 5 * minute, 5 * minute, "com.masik"))
        AppLimitMeter.idle(now + 10 * minute)
        assertTrue(state().appCounters[game]!!.usedSeconds in 296.0..302.0)
        assertTrue(state().appCounters["com.masik"]!!.usedSeconds in 296.0..302.0)

        // Két percnyi sötét kijelző: nem használat.
        val before = state().appCounters[game]!!.usedSeconds
        AppLimitMeter.tick(game, now + 12 * minute, boot)
        AppLimitMeter.idle(now + 12 * minute)
        assertEquals(before, state().appCounters[game]!!.usedSeconds)
    }

    @Test fun `kimaradt kor nem ir jova perceket`() {
        limitGame()
        AppLimitMeter.tick(game, now, boot)
        AppLimitMeter.tick(game, now + 7 * minute, boot)
        AppLimitMeter.idle(now + 7 * minute)
        assertTrue(state().appCounters[game]!!.usedSeconds <= 6.0)
    }

    @Test fun `a statisztika kapcsoloja nem hatastalanitja`() {
        limitGame()
        Referee.setUsageEnabled(false)
        assertNotNull(play(now, 9 * minute))
    }

    // ------------------------------------------------------------------ az óra

    @Test fun `az ora eloreallitasa nem roviditi a szunetet, a visszaallitasa nem nyujtja`() {
        limitGame()
        val kicked = assertNotNull(play(now, 9 * minute))
        val hour = 3_600_000L

        val ahead = boot.copy(offsetMs = boot.offsetMs + hour)
        val a = assertNotNull(AppLimitMeter.tick(game, kicked + minute + hour, ahead))
        assertEquals(4 * minute, a.until - (kicked + minute + hour))

        val behind = boot.copy(offsetMs = boot.offsetMs - hour)
        val b = assertNotNull(AppLimitMeter.tick(game, kicked + 2 * minute - hour, behind))
        assertEquals(3 * minute, b.until - (kicked + 2 * minute - hour))
        assertNull(AppLimitMeter.tick(game, kicked + 5 * minute - hour, behind))
    }

    @Test fun `a zsebben alvo telefonon a szunet telik`() {
        limitGame()
        val kicked = assertNotNull(play(now, 9 * minute))
        AppLimitMeter.idle(kicked)
        // A bíró karbantartó köre az alvást ugrásnak látja — az app-szünetet nem tolhatja.
        Referee.tick(kicked)
        Referee.tick(kicked + 6 * minute)
        assertNull(AppLimitMeter.tick(game, kicked + 6 * minute, boot))
    }

    @Test fun `ujrainditas utan a szunet megmarad, de nem nohet a szabalya fole`() {
        limitGame()
        val kicked = assertNotNull(play(now, 9 * minute))
        val rebooted = AppLimitLogic.Clock(kicked + 30_000, bootCount = 8)
        val hit = assertNotNull(AppLimitMeter.tick(game, kicked + minute, rebooted))
        assertEquals(kicked + 5 * minute, hit.until)

        val back = AppLimitLogic.Clock(kicked - 48 * 3_600_000L, bootCount = 9)
        val at = kicked - 48 * 3_600_000L + 60_000
        assertEquals(at + 5 * minute, assertNotNull(AppLimitMeter.tick(game, at, back)).until)
    }

    // ------------------------------------------------------------------ a kapu

    @Test fun `felvenni, szigoritani es a szoveget atirni ingyen van`() {
        assertTrue(limitGame().applied)
        assertTrue(limitGame(use = 5, lock = 10).applied)
        assertTrue(limitGame(use = 5, lock = 10, message = "  Menj   ki\nfutni! ").applied)
        val l = state().appLimits.single()
        assertEquals(BurstLogic.Rule(300, 600), l.rule)
        assertEquals("Menj ki futni!", l.message)
        assertNull(state().session)
    }

    @Test fun `lazitani csak probatetellel lehet, a futo szunet kozben is all`() {
        limitGame()
        val kicked = assertNotNull(play(now, 9 * minute))
        val r = limitGame(use = 20)
        assertFalse(r.applied)
        assertEquals(480, state().appLimits.single().rule.burstSeconds, "a próbatétel végéig a régi él")
        assertFailsWith<Referee.RefereeException> { limitGame(use = 2) }
        assertTrue(Referee.setAppLimit("com.masik", "Másik", 60, 60, "", now).applied, "más app szigorítása közben is mehet")
        solveSession()
        assertEquals(1200, state().appLimits.first { it.packageName == game }.rule.burstSeconds)
        assertNotNull(AppLimitMeter.tick(game, kicked + 1000, boot), "az emelés nem engedi el a futó szünetet")
    }

    @Test fun `rovidebb szunet es a levetel is probatetel, a levetel a szamlalot is viszi`() {
        limitGame()
        play(now, 9 * minute)
        assertFalse(limitGame(lock = 1).applied)
        Referee.abandon(state().session!!.id)
        assertEquals("app:$game", state().abandons.single().siteId)
        assertFalse(Referee.removeAppLimit(game, now).applied)
        assertEquals(1, state().appLimits.size)
        solveSession()
        assertTrue(state().appLimits.isEmpty())
        assertTrue(state().appCounters.isEmpty())
    }

    @Test fun `zarlat alatt nincs lazitas, szigoritas van`() {
        limitGame()
        BreakerStore.mutate { it.copy(lockdown = LockdownLogic.Lockdown(now, now + 60 * minute)) }
        val e = assertFailsWith<Referee.RefereeException> { Referee.removeAppLimit(game, now + 1) }
        assertTrue(e.message!!.contains("Zárlat"))
        assertFailsWith<Referee.RefereeException> { limitGame(use = 30, at = now + 1) }
        assertTrue(limitGame(use = 2, at = now + 1).applied)
    }

    @Test fun `a hivas, a beallitasok es a hianyos szabaly nem mehet be`() {
        for (pkg in listOf("com.android.settings", "com.google.android.dialer", "hu.breaker.app")) {
            assertFailsWith<Referee.RefereeException> { Referee.setAppLimit(pkg, "x", 60, 60, "", now) }
        }
        assertFailsWith<Referee.RefereeException> { Referee.setAppLimit(game, "x", 480, null, "", now) }
        assertFailsWith<Referee.RefereeException> { Referee.setAppLimit(" ", "x", 480, 60, "", now) }
        assertTrue(state().appLimits.isEmpty())
    }

    // ------------------------------------------------------------------ vele záruló appok

    private val tiktok = AppLimitLogic.AppRef("com.tiktok", "TikTok")
    private val insta = AppLimitLogic.AppRef("com.instagram", "Instagram")

    private fun linked(vararg also: AppLimitLogic.AppRef, use: Long = 5, lock: Long = 5) =
        Referee.setAppLimit(game, "Retro Bowl", use * 60, lock * 60, "", now, also.toList())

    @Test fun `ha az egyik ideje letelik, a vele zarulok sem nyilnak meg`() {
        linked(tiktok, insta)
        assertNull(AppLimitMeter.tick(tiktok.packageName, now, boot), "a letelés előtt szabad")
        val kicked = assertNotNull(play(now, 6 * minute))
        for (ref in listOf(tiktok, insta)) {
            val hit = assertNotNull(AppLimitMeter.tick(ref.packageName, kicked + minute, boot))
            assertEquals(ref.label, hit.label)
            assertTrue(hit.byOther)
            assertEquals("Retro Bowl", hit.limit.label)
            assertEquals(kicked + 5 * minute, hit.until)
        }
        assertFalse(assertNotNull(AppLimitMeter.tick(game, kicked + minute, boot)).byOther)
        assertNull(AppLimitMeter.tick("com.whatsapp", kicked + minute, boot))
        assertNull(AppLimitMeter.tick(tiktok.packageName, kicked + 5 * minute, boot), "a szünet végén ez is nyílik")
    }

    @Test fun `a vele zarulo app hasznalata nem fogyasztja a masik idejet, es nem zar vissza`() {
        linked(tiktok)
        assertNull(play(now, 20 * minute, tiktok.packageName))
        assertNull(AppLimitMeter.tick(game, now + 20 * minute, boot))
    }

    @Test fun `ket szabaly kozul a kesobb lejaro tartja`() {
        linked(tiktok, lock = 30)
        Referee.setAppLimit(tiktok.packageName, "TikTok", 60, 60, "", now)
        val own = assertNotNull(play(now, 2 * minute, tiktok.packageName))
        assertEquals(own + minute, AppLimitMeter.tick(tiktok.packageName, own + 1, boot)?.until)
        val g = assertNotNull(play(own + 1, 6 * minute))
        assertEquals(g + 30 * minute, AppLimitMeter.tick(tiktok.packageName, g + 1, boot)?.until)
    }

    @Test fun `hozzatenni ingyen, kivenni probatetel`() {
        assertTrue(linked().applied)
        assertTrue(linked(tiktok, insta).applied)
        assertFalse(linked(tiktok).applied)
        assertEquals(2, state().appLimits.single().alsoLocks.size, "a próbatétel végéig marad")
        solveSession()
        assertEquals(listOf(tiktok), state().appLimits.single().alsoLocks)
        assertTrue(linked(insta, tiktok, use = 4).applied, "a sorrend nem számít")
    }

    @Test fun `sajat maga, a tarcsazo es a ketszer felvett app kiesik a vele zarulok kozul`() {
        linked(tiktok, tiktok, AppLimitLogic.AppRef(game, "x"), AppLimitLogic.AppRef("com.android.settings", "Beállítások"))
        assertEquals(listOf(tiktok), state().appLimits.single().alsoLocks)
        assertEquals(state().appLimits, roundTrip(state()).appLimits)
    }

    // ------------------------------------------------------------------ tárolás

    @Test fun `a kizaras es a futo kerelem tuleli az app kiloveset`() {
        limitGame()
        play(now, 9 * minute)
        limitGame(use = 20)
        val before = state()
        val back = roundTrip(before)
        assertEquals(before.appLimits, back.appLimits)
        assertEquals(before.appCounters, back.appCounters)
        assertEquals(before.appClock, back.appClock)
        assertEquals(game, back.session?.pendingAppPackage)
        assertEquals(before.session?.pendingAppLimit, back.session?.pendingAppLimit)
    }

    @Test fun `a szinkron-kor regi masolata nem irja felul`() {
        val snapshot = state()
        limitGame()
        play(now, 9 * minute)
        val applied = SyncClient.keepLocal(snapshot, state())
        assertEquals(state().appLimits, applied.appLimits)
        assertEquals(state().appCounters, applied.appCounters)
        assertEquals(state().appClock, applied.appClock)
    }

    @Test fun `visszaszamlalas`() {
        assertEquals("4:07", AppLimitLogic.countdown(4 * minute + 6_001))
        assertEquals("0:00", AppLimitLogic.countdown(-5))
        assertEquals("1:04:07", AppLimitLogic.countdown(64 * minute + 7_000))
    }
}
