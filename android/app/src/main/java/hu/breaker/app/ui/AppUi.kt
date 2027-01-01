package hu.breaker.app.ui

import android.Manifest
import android.app.Activity
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.breaker.app.core.AliasLogic
import hu.breaker.app.core.TextLogic
import hu.breaker.app.core.BurstLogic
import hu.breaker.app.core.BurstTrip
import hu.breaker.app.core.AppState
import hu.breaker.app.core.Focus
import hu.breaker.app.core.Blocklist
import hu.breaker.app.core.BreakerStore
import hu.breaker.app.core.ChallengeEngine
import hu.breaker.app.core.ChallengeEngine.Kind
import hu.breaker.app.core.ChallengeEngine.Step
import hu.breaker.app.core.DigestLogic
import hu.breaker.app.core.DohHosts
import hu.breaker.app.core.LimitLogic
import hu.breaker.app.core.FilterHitLogic
import hu.breaker.app.core.KeywordLogic
import hu.breaker.app.core.PartnerLogic
import hu.breaker.app.core.LockdownLogic
import hu.breaker.app.core.Referee
import hu.breaker.app.core.ScheduleLogic
import hu.breaker.app.core.SessionRec
import hu.breaker.app.core.Site
import hu.breaker.app.core.Pairing
import hu.breaker.app.core.SyncClient
import hu.breaker.app.core.UrlRules
import hu.breaker.app.core.UsageLogic
import hu.breaker.app.admin.UninstallGuard
import hu.breaker.app.auth.ListLock
import hu.breaker.app.BuildConfig
import hu.breaker.app.R
import hu.breaker.app.update.UpdateChecker
import hu.breaker.app.usage.UsageTracker
import hu.breaker.app.vpn.BreakerVpnService
import hu.breaker.app.vpn.NotificationAccess
import hu.breaker.app.vpn.PrivateDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun fmtRemain(ms: Long): String {
    val total = (ms.coerceAtLeast(0) + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "$h ó ${m.toString().padStart(2, '0')} p"
    else "$m:${s.toString().padStart(2, '0')}"
}

@Composable
fun BreakerApp() {
    val state by BreakerStore.state.collectAsState()
    val vpnRunning by BreakerVpnService.running.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var challengeOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            Referee.tick(now)
            delay(1000)
        }
    }

    var successMsg by remember { mutableStateOf<String?>(null) }
    val session = state.session
    if (challengeOpen && session != null) {
        ChallengeScreen(
            session = session,
            now = now,
            onClose = { challengeOpen = false },
            onSuccess = { msg ->
                successMsg = msg
                challengeOpen = false
            },
        )
    } else {
        HomeScreen(
            now = now,
            vpnRunning = vpnRunning,
            onOpenChallenge = { challengeOpen = true },
        )
        successMsg?.let {
            AlertDialog(
                onDismissRequest = { successMsg = null },
                title = { Text("Siker") },
                text = { Text(it) },
                confirmButton = { TextButton(onClick = { successMsg = null }) { Text("OK") } },
            )
        }
    }
}

// =============================================================== HOME SCREEN

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeScreen(now: Long, vpnRunning: Boolean, onOpenChallenge: () -> Unit) {
    val context = LocalContext.current
    val state by BreakerStore.state.collectAsState()
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateChecker.Update?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateNote by remember { mutableStateOf<String?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }

    // Csak a közvetlen letöltésű ízben: a Play-ből telepített appot a Play
    // frissíti, a GitHub-os APK-t ott telepíteni sem lehetne (build.gradle.kts).
    LaunchedEffect(Unit) { if (BuildConfig.SELF_UPDATE) update = UpdateChecker.check() }

    // Szinkron az app megnyitásakor.
    //
    // A telefonon nincs értelme percenként ébresztgetni a hálózatot: az app
    // akkor számít, amikor épp nézed. Viszont AKKOR számítson: aki a gépén
    // felvett egy oldalt, azt a telefonján a megnyitáskor lássa, ne csak akkor,
    // ha eszébe jut megnyomni egy gombot.
    LaunchedEffect(Unit) {
        if (BreakerStore.state.value.sync == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val r = SyncClient.syncNow(BreakerStore.state.value, System.currentTimeMillis())
                BreakerStore.mutate { SyncClient.keepLocal(r.state, it, r.folded) }
            } catch (e: Exception) {
                // Csendben: offline telefonnál a megnyitás nem hibaüzenettel
                // kezdődik. A fiókkártyán ott lesz, mikor volt utoljára szinkron.
                BreakerStore.mutate { st ->
                    st.sync?.let { st.copy(sync = it.copy(lastError = e.message)) } ?: st
                }
            }
        }
    }

    val vpnConsent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) BreakerVpnService.start(context)
    }
    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    // TÖRLÉS-VÉDELEM bekapcsolása: a rendszer eszközadmin-párbeszéde. Az
    // eredményt nem itt olvassuk — az állapotot a kártya a rendszertől kérdezi,
    // másodpercenként, így a jóváhagyás után magától frissül.
    val adminEnable = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }

    fun startProtection() {
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val consent = VpnService.prepare(context)
        if (consent != null) vpnConsent.launch(consent) else BreakerVpnService.start(context)
    }

    var addInput by rememberSaveable { mutableStateOf("") }
    var usePreset by rememberSaveable { mutableStateOf(true) }
    var addError by remember { mutableStateOf<String?>(null) }
    var pauseSite by remember { mutableStateOf<Site?>(null) }
    var deleteSite by remember { mutableStateOf<Site?>(null) }
    var scheduleSite by remember { mutableStateOf<Site?>(null) }
    var limitSite by remember { mutableStateOf<Site?>(null) }
    var burstSite by remember { mutableStateOf<Site?>(null) }
    var aliasSite by remember { mutableStateOf<Site?>(null) }
    var reasonSite by remember { mutableStateOf<Site?>(null) }
    var rulesSite by remember { mutableStateOf<Site?>(null) }
    var flowError by remember { mutableStateOf<String?>(null) }
    var confirmUsageClear by remember { mutableStateOf(false) }
    var lockdownDialog by remember { mutableStateOf(false) }
    var lockdownWindowDialog by remember { mutableStateOf(false) }
    // Párban zárolás: a megbízott neve a felvételhez, és a jelmondat egyszeri lapja.
    var partnerName by rememberSaveable { mutableStateOf("") }
    var partnerPhrase by remember { mutableStateOf<Referee.PartnerSetup?>(null) }
    var lockdownWindowEdit by remember { mutableStateOf<LockdownLogic.LockdownWindow?>(null) }

    // Ideiglenes felfedés oldalanként: meddig látszik a valódi cím. Szándékosan
    // nem mentjük — az app újranyitása után megint a fedőnév áll ott.
    val revealedUntil = remember { mutableStateMapOf<String, Long>() }

    // A lista MOST nyitva van-e, ha egyébként rejtettre van állítva. Ez sem
    // mentett: a beállítás azt mondja, hogy rejtve INDULJON, a megnyitás pedig
    // csak erre a munkamenetre szól.
    var listOpenThisSession by remember { mutableStateOf(false) }
    // A LISTA ZÁRJÁNAK üzenete: elutasított azonosítás, vagy „nincs mivel” — csak a felületen.
    var listLockNote by remember { mutableStateOf<String?>(null) }
    val listHidden = state.hideSiteList && !listOpenThisSession

    /**
     * Amit a statisztikában ki szabad írni egy célpontról.
     *
     * Ez az EGY tölcsér: a sávok, a heti összevetés és a napi diagram címe is
     * ezen megy át. Ha bármelyik kimaradna, a fedőnév és a rejtés annyit érne,
     * mint egy lyukas zsák — elég egyetlen hely, ahol ott a valódi cím.
     */
    val siteLabel: (String) -> String = { raw ->
        val idx = state.sites.indexOfFirst { it.domain == raw }
        when {
            idx < 0 -> raw
            listHidden -> AliasLogic.maskedLabel(state.sites[idx], idx)
            else -> AliasLogic.displayName(state.sites[idx])
        }
    }

    fun addSite(raw: String) {
        addError = null
        val domain = Blocklist.normalizeDomain(raw)
        if (domain == null) {
            addError = "Ez nem tűnik érvényes címnek."
            return
        }
        if (BreakerStore.state.value.sites.any { it.domain == domain }) {
            addError = "Ez az oldal már a listán van."
            return
        }
        BreakerStore.mutate { s ->
            s.copy(sites = s.sites + Site(
                id = BreakerStore.newId("site"),
                domain = domain,
                hostnames = Blocklist.expandHostnames(domain, usePreset),
                addedAt = System.currentTimeMillis(),
                pauseUntil = null,
                pendingDeleteAt = null,
            ))
        }
        addInput = ""
        if (!vpnRunning) startProtection()
    }

    /** Egy egész csomag: a még nem listázott oldalak egyszerre; a védelem egyszer indul. */
    fun addPack(pack: Blocklist.CategoryPack) {
        addError = null
        val have = BreakerStore.state.value.sites.map { it.domain }.toSet()
        val now = System.currentTimeMillis()
        val fresh = pack.domains.filter { it !in have }.map { domain ->
            Site(
                id = BreakerStore.newId("site"),
                domain = domain,
                hostnames = Blocklist.expandHostnames(domain, usePreset),
                addedAt = now,
                pauseUntil = null,
                pendingDeleteAt = null,
            )
        }
        if (fresh.isEmpty()) return
        BreakerStore.mutate { s -> s.copy(sites = s.sites + fresh) }
        if (!vpnRunning) startProtection()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // A háttér a rendszersávok alá is elér, a tartalom nem: se az
                // állapotsor, se a navigációs sáv, se a kivágás, se a billentyűzet
                // nem takarhat el egy gombot (edge-to-edge, API 35+).
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // PRIVÁT DNS. A rendszer szigorú Privát DNS-e a VPN mellett, TLS-en
            // viszi a névfeloldást — a szűrő nem látja, a tiltás nem érvényesül,
            // és az app közben zöldet mutatna. Kényszeríteni nem tudjuk,
            // kimondani igen. Néhány másodpercenként újraolvassuk (a `now`
            // kulcs), hogy a beállítás átállítása után a kártya magától tűnjön el.
            val strictDns = remember(now / 5000) { PrivateDns.strictHostname(context) }

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BreakerMark()
                    Text("Breaker", style = MaterialTheme.typography.titleLarge)
                }
                StatusDot(
                    text = when {
                        !vpnRunning -> "Védelem kikapcsolva"
                        strictDns != null -> "A tiltás nem érvényesül"
                        else -> "Védelem aktív"
                    },
                    color = if (vpnRunning && strictDns == null) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.error,
                )
            }

            if (vpnRunning && strictDns != null) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "A Privát DNS megkerüli a szűrőt",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            "A rendszer Privát DNS beállítása szigorú módban áll („$strictDns”): a " +
                                "névfeloldás titkosítva, közvetlenül annak a kiszolgálónak megy — a " +
                                "Breaker szűrője mellett. Amíg így van, a tiltás NEM érvényesül. Állítsd " +
                                "Automatikusra vagy kapcsold ki: Beállítások → Hálózat és internet → Privát DNS.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = { context.startActivity(PrivateDns.settingsIntent()) }) {
                            Text("Hálózati beállítások")
                        }
                    }
                }
            }

            // A TITKOSÍTOTT DNS NYOMA. Ha valami egy ismert DoH/DoT-kiszolgáló
            // nevét kérdezte, a szűrő MELLETT oldhat fel — a kártya kimondja,
            // tiltás nélkül, és az „Értem” csak ezt a nevet némítja (egy másik
            // visszahozza). Szigorú Privát DNS mellett hallgat: azt a fenti,
            // erősebb kártya már mondja — és a szűrő akkor nem is jegyez, mert
            // a nevet a rendszer maga kérdezi (BreakerVpnService.handleQuery).
            // A kártya ezt a nevet mutatja — az „Értem” is ezt némítja, nem azt,
            // amit a szűrő közben, a koppintás előtt feljegyzett.
            val dohShown = state.dohSeenHost
            val dohText = if (vpnRunning && strictDns == null) {
                DohHosts.cardText(dohShown, state.dohSeenAt, state.dohDismissedHosts, now, android = true)
            } else {
                null
            }
            if (dohText != null) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Titkosított DNS a szűrő mellett?", fontWeight = FontWeight.Bold)
                        Text(dohText, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            BreakerStore.mutate { it.copy(dohDismissedHosts = DohHosts.dismiss(it.dohDismissedHosts, dohShown)) }
                        }) {
                            Text("Értem")
                        }
                    }
                }
            }

            // FUTÓ MUNKAMENET. Ez a telefonon fehérlista: amíg megy, csak a
            // csomagban felsoroltak jönnek be, minden más NXDOMAIN. Ha ez nem
            // látszana, a felhasználó egy hálózati hibát keresne — nem értené,
            // miért nem jön be egy oldal, és az appot hinné rossznak.
            // A `now` a másodpercenként frissülő óra: enélkül a hátralévő idő
            // csak akkor mozdulna, ha az ÁLLAPOT változik — vagyis állna.
            // HA A MUNKAMENET SZINKRONJA ELHASALT, azt ki kell írni. A leggyakoribb
            // ok egy régi fiókkiszolgáló, ami nem ismeri a `focus` gyűjteményt: a
            // gépen elindított menet ilyenkor SOSEM ér ide, és a felhasználó
            // semmiből nem tudná meg, miért. Azt hinné, a funkció rossz.
            state.focusSyncError?.let { msg ->
                Card {
                    Text(
                        msg,
                        Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            FocusRunningCard(state, now, onError = { flowError = it })
            // A JAVASLAT kártyája: a sokadik megakadás mondata és/vagy az előjelzés
            // tíz perccel a csúcs-óra előtt — amit az értesítés mond, a lap is
            // mondja. Nem tilt, nem ítél; a döntés az emberé.
            val nudge = FilterHitLogic.nudgeStep(FilterHitLogic.hitsToday(state.filterHits, now))
            val peak = FilterHitLogic.peakHour(state.filterHitHours, now)
            val peakSoon = peak?.takeIf { FilterHitLogic.peakWarnKey(it, now) != null }
            // A CSÚCS-ÓRÁBAN a kártya a tükröt mondja: most jár a kéz magától — a
            // gombbal, mint az előjelzésnél. A csúcs-órán kívül nem szól róla.
            val peakNow = peak?.takeIf { FilterHitLogic.isPeakNow(it, now) }
            // A CSÚCS-NAPON a kártya azt is mondja: ma van — négy hétből, csak elég mintából.
            val peakDay = FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(state.filterHits, now))?.takeIf { FilterHitLogic.isPeakDayNow(it, now) }
            // A MENET-NAPON is: ma szoktál leülni — a tükör másik fele, a gombbal.
            val focusDay = FilterHitLogic.peakWeekday(Focus.byWeekday(state.focusLog, now))?.takeIf { FilterHitLogic.isPeakDayNow(it, now) }
            // A MENET-ÓRÁBAN is: most szoktál elkezdeni — a csúcs-óra mondatának tükre, a gombbal.
            val focusHourNow = Focus.peakHour(Focus.byHour(state.focusLog, now))?.takeIf { Focus.isHourNow(it, now) }
            // A MÉRT IDŐ NAPJÁN is: ma megy el a legtöbb idő — a tükör harmadik fele, ítélet nélkül.
            val usageDay = FilterHitLogic.peakWeekday(UsageLogic.byWeekday(state.usage, now))?.takeIf { UsageLogic.isDayNow(it, now) }
            // A MENET-SOROZAT is: hány napja ülsz le minden nap — a gomb mellett; tény, nem felszólítás.
            // A rekord csak a mostani sorozat mellett, zárójelben: a puszta rekord a statisztikáé.
            val streakNow = Focus.dayStreak(state.focusLog, now)
            val streakLine = Focus.streakText(streakNow, if (streakNow >= Focus.STREAK_MIN_DAYS) Focus.longestStreak(state.focusLog, now) else 0).takeIf { it.isNotEmpty() }
            // KÖZELEG A NAPI KERET: ha egy oldal mai keretéből kevés van hátra, a
            // kártya szól a legsürgősebbről, mielőtt betelne — tény, nem tiltás.
            // Rejtett listánál nincs (a cím ne szivárogjon ki); a fedőnevet a
            // siteLabel adja. A „mindenhol” elhasznált idő számít, mint a tiltásnál.
            val limitSoon = if (listHidden) null else LimitLogic.limitSoonLine(
                state.sites.map { Triple(siteLabel(it.domain), it.dailyLimitSeconds, LimitLogic.usedTodayEverywhere(state.usage, state.sharedToday, it.domain, now)) },
            ).takeIf { it.isNotEmpty() }
            if (nudge > 0 || peakSoon != null || peakNow != null || peakDay != null || focusDay != null || focusHourNow != null || usageDay != null || streakLine != null || limitSoon != null) {
                Card {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (nudge > 0) Text(FilterHitLogic.nudgeText(nudge), style = MaterialTheme.typography.bodySmall)
                        peakSoon?.let { Text(FilterHitLogic.peakWarnText(it), style = MaterialTheme.typography.bodySmall) }
                        peakNow?.let { Text(FilterHitLogic.peakNowText(it), style = MaterialTheme.typography.bodySmall) }
                        peakDay?.let { Text(FilterHitLogic.peakDayNowText(it), style = MaterialTheme.typography.bodySmall) }
                        focusDay?.let { Text(Focus.dayNowText(it), style = MaterialTheme.typography.bodySmall) }
                        focusHourNow?.let { Text(Focus.hourNowText(it), style = MaterialTheme.typography.bodySmall) }
                        usageDay?.let { Text(UsageLogic.dayNowText(it), style = MaterialTheme.typography.bodySmall) }
                        streakLine?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        limitSoon?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        // EGY KOPPINTÁS a mondattól a menetig: a legutóbb használt
                        // csomag a szokásos hosszával — szigorítás, ingyen. Futó menet
                        // mellett nincs gomb (egyszerre egy menet fut).
                        val pick = Focus.lastUsedPack(state.focusPacks, state.focusLog)
                        if (pick != null && !Focus.isRunning(state.focusRun, now)) {
                            Button(onClick = {
                                runCatching { Referee.startFocus(pick.id, pick.defaultMinutes, System.currentTimeMillis()) }
                                    .onFailure { flowError = it.message ?: "Nem sikerült elindítani." }
                            }) { Text("Munkamenet: ${pick.name}, ${pick.defaultMinutes} perc") }
                        }
                        // ABLAK A CSÚCS-ÓRÁRA innen is: a mondattól az ablakig egy
                        // koppintás — a statisztika gombjának tükre, ugyanazokkal a
                        // kapukkal; a jelöltet a mag dönti el, a bíró felveszi (ingyen).
                        Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, peak?.first, now)?.let { (p, band) ->
                            Button(onClick = {
                                runCatching { Referee.addFocusWindow(p.id, band, System.currentTimeMillis()) }
                                    .onFailure { flowError = it.message ?: "Nem sikerült felvenni az ablakot." }
                            }) { Text("Heti ablak a csúcs-órára: ${p.name}, ${recurrenceLabel(band)}") }
                        }
                        // ABLAK A MENET-ÓRÁRA innen is: a statisztika menet-óra gombjának
                        // tükre — ugyanazok a kapuk; ha a menet-óra a csúcs-óra, a
                        // csúcs-óra gombja már kínálja, kétszer ugyanazt nem.
                        Focus.peakHour(Focus.byHour(state.focusLog, now))?.first
                            ?.takeIf { it != peak?.first }
                            ?.let { Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, it, now) }
                            ?.let { (p, band) ->
                                Button(onClick = {
                                    runCatching { Referee.addFocusWindow(p.id, band, System.currentTimeMillis()) }
                                        .onFailure { flowError = it.message ?: "Nem sikerült felvenni az ablakot." }
                                }) { Text("Heti ablak a menet-órára: ${p.name}, ${recurrenceLabel(band)}") }
                            }
                    }
                }
            }
            FocusPacksCard(state, vpnRunning, onError = { flowError = it })
            // CSOMAG FELVÉTELE a telefonon is: csak felvétel — a szerkesztés a gépé.
            NewFocusPackCard(state, onError = { flowError = it })

            // Update banner (direct-download track)
            update?.let { upd ->
                Card {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Új verzió elérhető: ${upd.version}", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium)
                        Button(
                            enabled = !updateBusy,
                            onClick = {
                                if (needsInstallPermission) {
                                    // A második koppintás már a beállításba visz:
                                    // ott adható meg az engedély, enélkül a
                                    // rendszertelepítő el sem indul.
                                    context.startActivity(UpdateChecker.installPermissionIntent(context))
                                    needsInstallPermission = false
                                    updateNote = null
                                    return@Button
                                }
                                updateBusy = true
                                updateNote = null
                                scope.launch {
                                    when (val r = UpdateChecker.downloadAndInstall(context, upd)) {
                                        is UpdateChecker.InstallResult.Started -> updateNote = null
                                        is UpdateChecker.InstallResult.NeedsPermission -> {
                                            needsInstallPermission = true
                                            updateNote = "A telepítéshez engedély kell " +
                                                "(ismeretlen forrásból származó appok, a Breakernél). " +
                                                "Koppints újra, és odaviszlek."
                                        }
                                        is UpdateChecker.InstallResult.Failed ->
                                            updateNote = "A frissítés nem sikerült: ${r.message}"
                                    }
                                    updateBusy = false
                                }
                            },
                        ) {
                            Text(
                                when {
                                    updateBusy -> "Letöltés…"
                                    needsInstallPermission -> "Beállítás megnyitása"
                                    else -> "Frissítés"
                                },
                            )
                        }
                    }
                    // A gomb magától nem mond semmit, ha nem sikerül: eddig a
                    // felhasználó annyit látott, hogy visszaugrik „Frissítés”-re.
                    updateNote?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                        )
                    }
                }
            }

            // Protection card
            if (!vpnRunning) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("A DNS-szűrő nem fut", fontWeight = FontWeight.Bold)
                        Text(
                            "A blokkolás egy helyi VPN-en keresztül működik: minden névfeloldás " +
                                "átmegy rajta, így a tiltás minden böngészőben él, inkognitóban is. " +
                                "A forgalmad nem hagyja el a készüléket.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { startProtection() }) { Text("Védelem bekapcsolása") }
                    }
                }
            } else if (state.sites.isEmpty()) {
                OutlinedButton(onClick = { BreakerVpnService.stop(context) }) {
                    Text("Védelem kikapcsolása")
                }
            } else {
                Text(
                    "A védelem az appból nem kapcsolható ki, amíg van blokkolt oldal. " +
                        "(A rendszer VPN-beállítása erősebb nálunk — ha ott kapcsolod ki, szólni fogunk.)",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // ZÁRLAT-SÁV. Legfelül, mert amíg tart, minden lazító gomb elhasal,
            // és annak az OKÁT kell először látni. Gomb nincs rajta: visszaútja
            // nincs, tehát nincs mit kattintani.
            val lockdown = state.lockdown
            if (LockdownLogic.isLocked(lockdown, now)) {
                Card(colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                )) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Az ablak zárlata ugyanaz a zárlat — de a sáv mondja ki,
                        // hogy az ablak tartja: aki reggel a telefonhoz nyúl, tudja
                        // meg, miért van minden zárva.
                        val byWindow = LockdownLogic.isWindowLockdown(
                            lockdown!!, state.lockdownWindows.map { it.band },
                        )
                        Text(
                            (if (byWindow) "Zárlat a heti ablak szerint: " else "Zárlat: ") +
                                "${LockdownLogic.formatRemaining(lockdown.until - now)} van hátra",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            "Amíg tart, semmilyen feloldás, keret-emelés vagy szabály-levétel nem " +
                                "indítható — próbatétellel sem. Szigorítani viszont bármikor lehet.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // Add site
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Oldal blokkolása")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = addInput,
                            onValueChange = { addInput = it },
                            placeholder = {
                                Text(
                                    if (listHidden) "a cím, amit blokkolni akarsz"
                                    else "pl. www.youtube.com",
                                )
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { addSite(addInput) }) { Text("Blokk") }
                    }
                    // A FELIRAT IS a jelölőnégyzet része: a sor az, ami kapcsol (a
                    // felolvasó a felirattal együtt mondja, és a szövegre koppintva
                    // is működik) — nem csak a kis négyzet.
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = usePreset, role = Role.Checkbox, onValueChange = { usePreset = it },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = usePreset, onCheckedChange = null)
                        Text(
                            if (listHidden) "Társoldalak blokkolása is (a mobilos és a rövidített címek)"
                            else "Társoldalak blokkolása is (pl. youtu.be, m.youtube.com)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    // Rejtett listánál a gyorsgombok is elmaradnak: PONT azok a
                    // címek állnak rajtuk, amiket az ember tipikusan blokkol.
                    // Hiába rejtenénk a listát, ha eggyel feljebb ott sorakozik
                    // ugyanaz hat gombon.
                    if (!listHidden) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (preset in listOf("youtube.com", "facebook.com", "instagram.com", "tiktok.com", "x.com", "reddit.com")) {
                                OutlinedButton(onClick = { addSite(preset) }) { Text(preset) }
                            }
                        }
                    }
                    // Kategória-csomagok: egy kattintással több oldal. Ami már fent
                    // van, nem számít bele; a teljes csomag gombja nem aktív.
                    if (!listHidden) {
                        val have = state.sites.map { it.domain }.toSet()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (pack in Blocklist.CATEGORY_PACKS) {
                                val missing = pack.domains.count { it !in have }
                                OutlinedButton(onClick = { addPack(pack) }, enabled = missing > 0) {
                                    Text(if (missing > 0) "${pack.label} ($missing oldal)" else "${pack.label} — mind fent")
                                }
                            }
                        }
                    }
                    // JAVASLAT: a hét legnagyobb, nem tiltott idővivői — tükör,
                    // nem ítélet. A mérésből jön, tehát csak ott, ahol mérünk;
                    // rejtett listánál ez a sor is elmarad, mint a gépen.
                    if (!listHidden) {
                        val picks = remember(state.usage, state.sites, now / 60_000) {
                            UsageLogic.suggestBlocks(UsageLogic.summarize(state.usage, now).topWeekSites, state.sites)
                        }
                        if (picks.isNotEmpty()) {
                            Text(
                                "A héten sok időd ment el ide, és nincs tiltva:",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (t in picks) {
                                    val domain = UsageLogic.idOf(t.key)
                                    OutlinedButton(onClick = { addSite(domain) }) {
                                        Text("$domain · ${UsageLogic.formatDuration(t.seconds)}")
                                    }
                                }
                            }
                        }
                    }
                    addError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text(
                        "Oldalt felvenni mindig egy kattintás. Levenni — az szándékosan nem az.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // Resume banner
            state.session?.let { ses ->
                val site = state.sites.find { it.id == ses.siteId }
                Card {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A munkamenet leállítása NEM oldalhoz tartozik: a
                        // `siteId` ott `focus:<csomag>`, tehát a fenti keresés
                        // üresen tér vissza. Enélkül a sáv azt írná ki, hogy
                        // „Folyamatban: feloldás — ”, név nélkül.
                        val focusPack = ses.pendingFocusEnd?.let {
                            state.focusPacks.find { p -> "focus:" + p.id == ses.siteId }
                        }
                        Text(
                            if (ses.pendingKeywords != null) {
                                "Folyamatban: kulcsszó levétele"
                            } else if (ses.pendingAppPackage != null) {
                                "Folyamatban: app-időkorlát ${if (ses.pendingAppLimit == null) "levétele" else "lazítása"} — " +
                                    (state.appLimits.find { it.packageName == ses.pendingAppPackage }?.label ?: "")
                            } else if (ses.pendingLockdownWindows != null) {
                                "Folyamatban: zárlat-ablak lazítása"
                            } else if (ses.pendingFocusEnd != null) {
                                "Folyamatban: munkamenet leállítása — " +
                                    (focusPack?.name ?: "munkamenet")
                            } else {
                                "Folyamatban: ${if (ses.kind == Kind.DELETE) "törlés" else "feloldás"} — " +
                                    (site?.let { AliasLogic.displayName(it) } ?: "")
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = onOpenChallenge) { Text("Folytatás") }
                    }
                }
            }

            // Site list
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Blokkolt oldalak")
                // A gomb a BEÁLLÍTÁST kapcsolja, nem a pillanatnyi láthatóságot:
                // ha rejtettre van állítva, de most nyitva van, akkor a rejtést
                // kapcsolja KI. Enélkül nem lenne mód visszavonni.
                if (!listHidden && (state.sites.isNotEmpty() || state.hideSiteList)) {
                    TextButton(onClick = {
                        val turningOn = !state.hideSiteList
                        listOpenThisSession = !turningOn
                        listLockNote = null
                        BreakerStore.mutate { it.copy(hideSiteList = turningOn) }
                    }) {
                        Text(if (state.hideSiteList) "Ne rejtse ezután" else "Lista elrejtése")
                    }
                }
            }
            if (listHidden) {
                // A darabszám marad: a kérés az volt, hogy MIK vannak blokkolva
                // ne látszódjon, nem az, hogy hány.
                Card {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Ugyanaz a szám, mint a sorokban: ami MOST zár, az blokkolt; a
                        // szünetelő vagy menetrend szerint nyitott oldal „most szabad”.
                        val open = state.sites.count {
                            !LimitLogic.isBlockedNowWithLimit(it, state.usage, now, state.sharedToday, state.bursts[it.id])
                        }
                        val count = if (open == 0) "${state.sites.size} oldal van blokkolva."
                            else "${state.sites.size} oldal van a listán, ebből $open most szabad."
                        // FIÓKKAL a rejtés a fiók egészére szól — kimondjuk; fiók nélkül nincs
                        // kinek szólnia, csendben marad. Ugyanez a mondat a gépen és iPhone-on.
                        val account = if (state.sync != null)
                            " A rejtés a fiók egészére szól: a többi eszközödön is rejtve indul a lista." else ""
                        Text(
                            if (state.sites.isEmpty())
                                "A lista el van rejtve. Még nincs benne egyetlen oldal sem.$account"
                            else "$count A lista el van rejtve, " +
                                "hogy a puszta megnyitás se emlékeztessen rájuk. Megnyitva csak " +
                                "eddig a bezárásig marad.$account",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = {
                            // A LISTA ZÁRJA: a felfedés a készülék azonosítását kéri (ujjlenyomat,
                            // arc vagy a képernyőzár kódja). A rejtés egy koppintás — szigorítás —,
                            // a felfedés nem az: így a rejtés VÉD is, nem csak nem emlékeztet.
                            // Ahol nincs képernyőzár, nincs mit kérni: kimondjuk, nem tettetjük.
                            val host = context as? FragmentActivity
                            if (host == null || !ListLock.canAuthenticate(context)) {
                                listLockNote = context.getString(R.string.list_lock_unavailable)
                                listOpenThisSession = true
                            } else ListLock.prompt(host,
                                onSuccess = { listLockNote = null; listOpenThisSession = true },
                                onFail = { why ->
                                    val base = context.getString(R.string.list_lock_denied)
                                    listLockNote = if (why.isEmpty()) base else "$base ($why)"
                                },
                            )
                        }) { Text("Megnyitás") }
                    }
                }
            } else if (state.sites.isEmpty()) {
                Text("Még nincs blokkolt oldal.", style = MaterialTheme.typography.bodySmall)
            } else {
                Card {
                    Column {
                        state.sites.forEachIndexed { index, site ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            SiteCard(
                                site = site, now = now, hasSession = state.session != null,
                                usage = state.usage, shared = state.sharedToday,
                                burst = state.bursts[site.id],
                                trip = state.burstTrips[site.id],
                                weekTrips = BurstLogic.tripsInDays(state.burstTripLog, site.id, UsageLogic.dayKeysBack(now, 7)),
                                revealedUntil = revealedUntil[site.id],
                                onReveal = {
                                    // A FEDŐNÉV ZÁRJA: a valódi cím előhívása is a készülék
                                    // azonosítását kéri — ugyanaz a rés (egy koppintás, és látszik,
                                    // mi bújik a név mögött), ugyanaz a kapu, mint a rejtett listánál.
                                    val reveal = {
                                        revealedUntil[site.id] =
                                            System.currentTimeMillis() + AliasLogic.REVEAL_MS
                                    }
                                    val host = context as? FragmentActivity
                                    if (host == null || !ListLock.canAuthenticate(context)) {
                                        listLockNote = context.getString(R.string.alias_lock_unavailable)
                                        reveal()
                                    } else ListLock.prompt(host,
                                        onSuccess = { listLockNote = null; reveal() },
                                        onFail = { why ->
                                            val base = context.getString(R.string.alias_lock_denied)
                                            listLockNote = if (why.isEmpty()) base else "$base ($why)"
                                        },
                                    )
                                },
                                onPause = { pauseSite = site },
                                onDelete = { deleteSite = site },
                                onSchedule = { scheduleSite = site },
                                onLimit = { limitSite = site },
                                onBurst = { burstSite = site },
                                onAlias = { aliasSite = site },
                                onReason = { reasonSite = site },
                                onRules = { rulesSite = site },
                            )
                        }
                    }
                }
            }

            // A ZÁR ÜZENETE — a rejtett lista és a fedőnév kapujáé egyaránt:
            // elutasított azonosítás, vagy „nincs mivel”. A lista alatt, akár
            // rejtve, akár nyitva.
            listLockNote?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }

            // Usage statistics. The summary is derived from state.usage, so it is
            // only recomputed when the stored history actually changes.
            Spacer(Modifier.height(4.dp))
            val usageSummary = remember(state.usage, now / 60_000) {
                UsageLogic.summarize(state.usage, now)
            }
            val focusTarget = usageSummary.topWeekSites.firstOrNull()
                ?: usageSummary.topWeekApps.firstOrNull()
            StatsSection(
                summary = usageSummary,
                // A NAP KEZDETE helyi idő szerint — ugyanaz a számítás, mint a
                // gépen. Nem a `now - 24 óra`, mert az reggel nyolckor a tegnap
                // esti menetet is mainak mondaná.
                focusToday = Focus.summarizeFocus(state.focusLog, UsageLogic.startOfDay(now), now),
                focusWeek = Focus.summarizeFocus(
                    state.focusLog, UsageLogic.startOfDay(now) - 6 * 86_400_000L, now,
                ),
                focusPrevWeek = Focus.summarizeFocusPrevWeek(state.focusLog, now),
                focusSeries = focusTarget?.let { UsageLogic.series(state.usage, it.key, now, 30) }
                    ?: emptyList(),
                focusLabel = focusTarget?.label ?: "",
                // A hét napjai — a csempével azonos összeg, napokra bontva.
                weekSeries = UsageLogic.totalSeries(state.usage, now, 7),
                usageWeekdays = UsageLogic.byWeekday(state.usage, now),
                focusDays = Focus.daySeries(state.focusLog, now, 7),
                focusWeekdays = Focus.byWeekday(state.focusLog, now),
                focusHours = Focus.byHour(state.focusLog, now),
                focusStreak = Focus.dayStreak(state.focusLog, now),
                focusLongestStreak = Focus.longestStreak(state.focusLog, now),
                filterHitDays = FilterHitLogic.daySeries(state.filterHits, now, 7),
                filterHitMonth = FilterHitLogic.daySeries(state.filterHits, now, 30),
                filterHitsPeak = FilterHitLogic.peakHour(state.filterHitHours, now),
                filterHitHours = FilterHitLogic.byHour(state.filterHitHours, now),
                filterHitsWeekday = FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(state.filterHits, now)),
                filterHitWeekdays = FilterHitLogic.byWeekday(state.filterHits, now),
                filterHitsPeakPack = FilterHitLogic.peakHour(state.filterHitHours, now)
                    ?.let { Focus.packCoveringHour(state.focusPacks, it.first) }
                    ?.let { p -> p.recurrence?.let { b -> "${p.name} (${recurrenceLabel(b)})" } },
                // ABLAK A CSÚCS-ÓRÁRA: a jelöltet a mag dönti el (peakWindowPick) — a
                // gomb csak mond és hív; a bíró felveszi (ingyen).
                peakWindowLabel = Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, FilterHitLogic.peakHour(state.filterHitHours, now)?.first, now)
                    ?.let { (p, band) -> "Heti ablak a csúcs-órára: ${p.name}, ${recurrenceLabel(band)}" },
                onPeakWindow = {
                    val nowMs = System.currentTimeMillis()
                    Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, FilterHitLogic.peakHour(state.filterHitHours, nowMs)?.first, nowMs)
                        ?.let { (p, band) ->
                            runCatching { Referee.addFocusWindow(p.id, band, nowMs) }
                                .onFailure { flowError = it.message ?: "Nem sikerült felvenni az ablakot." }
                        }
                },
                // ABLAK A MENET-ÓRÁRA: a csúcs-óra gombjának párja — ugyanazok a kapuk;
                // ha a menet-óra a csúcs-óra, ott a másik gomb, kétszer ugyanazt nem.
                focusHourWindowLabel = Focus.peakHour(Focus.byHour(state.focusLog, now))?.first
                    ?.takeIf { it != FilterHitLogic.peakHour(state.filterHitHours, now)?.first }
                    ?.let { Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, it, now) }
                    ?.let { (p, band) -> "Heti ablak a menet-órára: ${p.name}, ${recurrenceLabel(band)}" },
                // LE VAN-E FEDVE a menet-óra: a csomag, amelynek ablaka fedi — a sor mondja;
                // ha a menet-óra a csúcs-óra, a csúcs sora mondja, kétszer ugyanazt nem.
                focusHourPack = Focus.peakHour(Focus.byHour(state.focusLog, now))?.first
                    ?.takeIf { it != FilterHitLogic.peakHour(state.filterHitHours, now)?.first }
                    ?.let { Focus.packCoveringHour(state.focusPacks, it) }
                    ?.let { p -> p.recurrence?.let { b -> "${p.name} (${recurrenceLabel(b)})" } },
                onFocusHourWindow = {
                    val nowMs = System.currentTimeMillis()
                    Focus.peakHour(Focus.byHour(state.focusLog, nowMs))?.first
                        ?.let { Focus.peakWindowPick(state.focusPacks, state.focusLog, state.focusRun, it, nowMs) }
                        ?.let { (p, band) ->
                            runCatching { Referee.addFocusWindow(p.id, band, nowMs) }
                                .onFailure { flowError = it.message ?: "Nem sikerült felvenni az ablakot." }
                        }
                },
                filterHitsTop = FilterHitLogic.topSite(state.filterHitHosts, now),
                filterHitsReasons = FilterHitLogic.byReason(state.filterHitReasons, now),
                filterHitsKeywords = FilterHitLogic.keywordsWeek(state.filterHitKeywords, now),
                filterHitsIdleKeywords = FilterHitLogic.idleKeywords(state.keywords, FilterHitLogic.keywordsWeek(state.filterHitKeywords, now)),
                filterHits7d = FilterHitLogic.hits7d(state.filterHits, now),
                filterHitsPrev7d = FilterHitLogic.hitsPrev7d(state.filterHits, now),
                quietSuggestions = state.quietSuggestions,
                onToggleQuiet = { BreakerStore.mutate { it.copy(quietSuggestions = !it.quietSuggestions) } },
                onClearHits = {
                    BreakerStore.mutate {
                        it.copy(filterHits = emptyMap(), filterHitHours = emptyMap(), filterHitHosts = emptyMap(), filterHitReasons = emptyMap(), filterHitKeywords = emptyMap())
                    }
                },
                blockedDomains = state.sites.map { it.domain }.toSet(),
                labelOf = siteLabel,
                // A mai betelések oldalanként — a tegnapi bejegyzés nem számít,
                // akkor sem, ha a flush még nem takarította ki.
                burstTripsToday = run {
                    val today = UsageLogic.dayKey(now)
                    state.sites.mapNotNull { site ->
                        state.burstTrips[site.id]
                            ?.takeIf { it.day == today && it.count > 0 }
                            ?.let { site.domain to it.count }
                    }.sortedByDescending { it.second }
                },
                // A hét betelései a könyvből — a szabály dolgozik-e a héten.
                burstTripsWeek = run {
                    val days = UsageLogic.dayKeysBack(now, 7)
                    state.sites.mapNotNull { site ->
                        BurstLogic.tripsInDays(state.burstTripLog, site.id, days).takeIf { it > 0 }?.let { site.domain to it }
                    }.sortedByDescending { it.second }
                },
                // A keret betelt napjai — ezen a készüléken mérve: dolgozik-e a keret.
                limitFullDays = LimitLogic.limitFullDays(state.usage, state.sites.map { it.domain to it.dailyLimitSeconds }, now),
                hasUsageAccess = UsageTracker.hasUsageAccess(context),
                lastSampleAt = state.usageLastSampleAt,
                // A heti napló és az élő mondat — ugyanaz a mag, mint a hétfő
                // reggeli értesítésé, a felület címkézésével.
                // A régi sorok is a MOSTANI címkézéssel: a fedőnév és a rejtés
                // visszamenőleg is fed.
                digestLog = state.digestLog.map { it.copy(text = DigestLogic.relabel(it.text, state.sites, siteLabel)) },
                digestNow = DigestLogic.text(DigestLogic.inputFor(state, usageSummary, now), siteLabel),
                onGrantAccess = { context.startActivity(UsageTracker.usageAccessIntent()) },
                onToggleEnabled = {
                    // Napi keret vagy adag-szabály mellett a mérés nem kapcsolható ki: abból fogy
                    // a keret, kikapcsolva sosem fogyna el. A referee mondja ki.
                    try {
                        Referee.setUsageEnabled(!state.usage.enabled)
                    } catch (e: Referee.RefereeException) {
                        flowError = e.message
                    }
                },
                // A törlés visszavonhatatlan: kérdezünk előtte, ahogy a gépen is.
                onClear = { confirmUsageClear = true },
            )

            AppLimitCard(
                state = state, now = now,
                onOpenChallenge = onOpenChallenge, onError = { flowError = it },
                // Aki csak appot korlátoz, annak a védelem bekapcsolása sosem kéri el az
                // értesítési engedélyt — pedig ha nem tud kidobni, arról értesítés szól.
                onSaved = {
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            )

            // ÉRTESÍTÉSEK. A szünet vége, a betelő keret, a közelgő heti ablak és a
            // hétfői visszatekintés értesítésben jön, és a védelem tartós értesítése
            // is ott beszél. Ha az app értesítései ki vannak kapcsolva, mindez
            // nyomtalanul elmarad — a rendszer viszont megmondja (NotificationAccess).
            // Csak amíg a védelem fut: az engedélyt az indítása kéri, előtte a
            // „még nem kérdezett” is kikapcsoltnak látszana. Csendben, a többi
            // beállítás között; a `now / 2000` kulcs miatt a bekapcsolás után
            // magától eltűnik.
            val notificationsOn = remember(now / 2000) { NotificationAccess.enabled(context) }
            if (vpnRunning && !notificationsOn) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("Értesítések")
                        Text(
                            "A Breaker értesítései ki vannak kapcsolva. Így nem szól előre a szünet " +
                                "végéről, a betelő keretről és a közelgő heti ablakról, és a védelem " +
                                "tartós értesítése sem látszik. Ha szándékosan kapcsoltad ki, a védelem " +
                                "ettől ugyanúgy működik.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = { context.startActivity(NotificationAccess.settingsIntent(context)) }) {
                            Text("Értesítési beállítások")
                        }
                    }
                }
            }

            // TÖRLÉS-VÉDELEM. „Letörölni 1 gomb” — ez veszi el azt az egy gombot:
            // amíg aktív eszközadmin, a rendszer nem engedi az egykoppintásos
            // eltávolítást. Az állapotot a rendszertől kérdezzük (a `now / 2000`
            // kulcs miatt pár másodpercenként újra), hogy a be- és kikapcsolás
            // magától látszódjon, app-újraindítás nélkül.
            val uninstallGuardOn = remember(now / 2000) { UninstallGuard.isActive(context) }
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Törlés-védelem")
                    if (uninstallGuardOn) {
                        Text(
                            "Bekapcsolva: a Breaker nem törölhető egyetlen koppintással. Az " +
                                "eltávolításhoz előbb ki kell kapcsolni a törlés-védelmet a rendszer " +
                                "beállításaiban — szándékos, több lépéses döntés, nem egy reflex.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // Nincs csendes, egykoppintásos kikapcsoló: az visszahozná a
                        // reflexből törlést, ami ellen az egész véd. A gomb csak elvisz a
                        // rendszer beállításáig, ahol tudatosan lehet kikapcsolni.
                        OutlinedButton(onClick = { context.startActivity(UninstallGuard.securitySettingsIntent()) }) {
                            Text("Biztonsági beállítások")
                        }
                        Text(
                            "Őszinte korlát: ez nem gépzár. A rendszer Beállításaiban (Biztonság → " +
                                "Eszközadmin-alkalmazások) próbatétel nélkül is kikapcsolható — de már " +
                                "nem egy koppintás, és épp ez a pár másodperc gondolkodás a lényeg.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "Letörölni ma egyetlen koppintás — és vele a védelem is eltűnik. A " +
                                "törlés-védelem elveszi ezt az egy gombot: amíg be van kapcsolva, az " +
                                "Android előbb a kikapcsolást kéri, és csak utána enged törölni. " +
                                "Bekapcsolni egy koppintás; nem lát bele a telefonodba, és bármikor " +
                                "kikapcsolható a Beállításokban.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { adminEnable.launch(UninstallGuard.enableIntent(context)) }) {
                            Text("Törlés-védelem bekapcsolása")
                        }
                    }
                }
            }

            // ZÁRLAT-KÁRTYA. A többitől az különbözteti meg, hogy ennek nincs
            // ellentéte: nincs feloldó gomb, és nem is lesz — pont attól ér
            // valamit.
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Zárlat")
                    Text(
                        if (LockdownLogic.isLocked(state.lockdown, now)) {
                            "A futó zárlat nem rövidíthető és nem vonható vissza. Hosszabbítani " +
                                "viszont bármikor lehet — a szigorítás mindig ingyen van."
                        } else {
                            "Egy időszak, ami alatt a lazítás nem drágább, hanem NEM LÉTEZIK: sem " +
                                "feloldás, sem keret-emelés, sem szabály-levétel nem indítható, " +
                                "próbatétellel sem. Blokkolni és szigorítani közben is lehet. " +
                                "Nincs visszaút: ha elindítod, ki kell várni. Ez nem készülékzár — " +
                                "az app letörölhető (a törlés-védelemmel nehezebben, de nem " +
                                "lehetetlenül), és ezt nem is titkoljuk; az impulzus ellen véd."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { lockdownDialog = true }) {
                        Text(
                            if (LockdownLogic.isLocked(state.lockdown, now)) "Zárlat hosszabbítása"
                            else "Zárlat indítása"
                        )
                    }
                    // A HETI ABLAKOK: ebben a sávban a zárlat magától él. Felvenni
                    // ingyen; levenni próbatétel, és csak az ablakon kívül — a bíró
                    // dönt, a lista itt áll, a zárlat alatt, mert ugyanaz a zárlat.
                    for (w in state.lockdownWindows) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Heti ablak: ${recurrenceLabel(w.band)}${windowNextLabel(w.band, now)}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            // Bővíteni ingyen, szűkíteni próbatétel — a bíró dönti el,
                            // melyik; a felület csak a teljes listát adja át.
                            TextButton(onClick = { lockdownWindowEdit = w }) { Text("Módosítás…") }
                            TextButton(onClick = {
                                try {
                                    val r = Referee.setLockdownWindows(
                                        state.lockdownWindows.filter { it.id != w.id }, System.currentTimeMillis(),
                                    )
                                    if (!r.applied) onOpenChallenge()
                                } catch (e: Referee.RefereeException) {
                                    flowError = e.message
                                }
                            }) { Text("Levétel…") }
                        }
                    }
                    Text(
                        if (state.lockdownWindows.isEmpty()) {
                            "Heti ablak: egy sáv (például hétköznap 9-től 17-ig), amiben a zárlat magától " +
                                "él — minden héten, a gépen is. Felvenni egy koppintás; levenni próbatétel, " +
                                "és csak az ablakon kívül."
                        } else {
                            "Ezekben a sávokban a zárlat magától él. Levenni próbatétel, és csak az " +
                                "ablakon kívül — bent zárlat van."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (state.lockdownWindows.size < LockdownLogic.MAX_LOCKDOWN_WINDOWS) {
                        OutlinedButton(onClick = { lockdownWindowDialog = true }) { Text("Heti ablak felvétele") }
                    }
                    // KULCSSZÓ-SZABÁLYOK: a gépi böngésző érvényesíti; a telefon
                    // szerkeszti és hordozza — felvenni ingyen, levenni próbatétel —,
                    // és kimondja, hogy itt nem érvényesül.
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Kulcsszavak", fontWeight = FontWeight.Bold)
                    Text(
                        "Bármely oldal, aminek a webcímében ez a szó szerepel — shorts, reels, egy játék " +
                            "neve —, a gépi böngészőben tiltva. Itt szerkeszthető, és a fiókon át a gépekre " +
                            "átér; a telefonon a hosztnévben tilt — a szűrő a webcím útvonalát és a címsort " +
                            "nem látja. Felvenni ingyen, " +
                            "levenni próbatétel.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    // MI LENNE EZZEL? Egy hosztnév, és a szűrő ítélete szóban — ugyanaz a
                    // döntés, mint a szűrőé. Tükör a szabályokra: a kulcsszó a hosztnévben
                    // meglephet, itt derül ki előre, nem a hálózati hibánál.
                    var probeInput by rememberSaveable { mutableStateOf("") }
                    OutlinedTextField(
                        value = probeInput,
                        onValueChange = { probeInput = it },
                        label = { Text("Mi lenne ezzel? pl. www.tiktok.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (probeInput.isNotBlank()) {
                        Text(
                            Focus.explain(
                                probeInput, BreakerStore.runningFocus(now), BreakerStore.runningFocusPack(now), now,
                                BreakerStore.blockedHostnamesNow(now), BreakerStore.syncHost(), state.keywords,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    state.keywords.forEach { w ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(w, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                try {
                                    val r = Referee.setKeywords(state.keywords.filter { it != w }, System.currentTimeMillis())
                                    if (!r.applied) onOpenChallenge()
                                } catch (e: Referee.RefereeException) {
                                    flowError = e.message
                                }
                            }) { Text("Levétel…") }
                        }
                    }
                    if (state.keywords.size < KeywordLogic.MAX_KEYWORDS) {
                        var keywordInput by rememberSaveable { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = keywordInput,
                                onValueChange = { keywordInput = it },
                                label = { Text("új kulcsszó, pl. shorts") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = {
                                // A mag szabálya már a beküldés előtt — a bíró ugyanezt mondaná.
                                val word = KeywordLogic.normalizeKeyword(keywordInput)
                                if (word == null) {
                                    flowError = "A kulcsszó ${KeywordLogic.MIN_KEYWORD_LENGTH}–" +
                                        "${KeywordLogic.MAX_KEYWORD_LENGTH} karakter, szóköz nélkül."
                                } else if (word in state.keywords) {
                                    flowError = "A „$word” már fent van."
                                } else {
                                    try {
                                        Referee.setKeywords(state.keywords + word, System.currentTimeMillis())
                                        keywordInput = ""
                                    } catch (e: Referee.RefereeException) {
                                        flowError = e.message
                                    }
                                }
                            }) { Text("Felvétel") }
                        }
                        // JAVASLATOK egy koppintásra — csak ami még nincs fent; ingyen.
                        val open = KeywordLogic.SUGGESTIONS.filter { it !in state.keywords }
                        if (open.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Javaslat:", style = MaterialTheme.typography.bodySmall)
                                open.forEach { sug ->
                                    SuggestionChip(
                                        onClick = {
                                            try {
                                                Referee.setKeywords(state.keywords + sug, System.currentTimeMillis())
                                            } catch (e: Referee.RefereeException) {
                                                flowError = e.message
                                            }
                                        },
                                        label = { Text("+ $sug") },
                                    )
                                }
                            }
                        }
                    }
                    // PÁRBAN ZÁROLÁS: a lazítás végén a megbízott jelmondata is kell —
                    // nem drágább, hanem más ember döntése is. Felvenni ingyen;
                    // levenni próbatétel, a végén az ő jelmondatával.
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Párban zárolás", fontWeight = FontWeight.Bold)
                    val partner = state.partner
                    if (partner == null) {
                        Text(
                            "Egy megbízott — társ, barát, szülő —, aki egy jelmondatot kap: minden lazítás " +
                                "végén ő írja be. Nem helyetted csinálja végig, csak az utolsó szót ő mondja ki. " +
                                "Felvenni ingyen; levenni próbatétel, a végén az ő jelmondatával. Nem gépzár: az " +
                                "impulzus ellen véd, nem a szándék ellen.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = partnerName,
                                // A mag plafonjánál áll meg, kódpontban — különben a
                                // mentés csendben levágná, amit a mező még mutatott.
                                onValueChange = { partnerName = TextLogic.takeCodePoints(it, PartnerLogic.MAX_PARTNER_NAME) },
                                placeholder = { Text("a megbízott neve, pl. Anna") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                try {
                                    val r = Referee.setPartner(partnerName, System.currentTimeMillis())
                                    partnerName = ""
                                    partnerPhrase = r
                                } catch (e: Referee.RefereeException) {
                                    flowError = e.message
                                }
                            }) { Text("Felvétel") }
                        }
                    } else {
                        Text(
                            "Megbízott: ${partner.name}. Minden lazító próbatétel utolsó lépése az ő " +
                                "jelmondata — a levételé is. A jelmondat nincs meg a telefonon, csak a " +
                                "lenyomata; a többi eszközödre is átér.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        // TÁRS-megbízott: két eszközön egymástól függetlenül felvéve.
                        // A szinkron egyiket sem dobja el a másik kedvéért — kimondjuk,
                        // hogy mindegyikük jelmondata kell.
                        if (state.partnerCo.isNotEmpty()) {
                            Text(
                                "Mellette: ${state.partnerCo.joinToString(", ") { it.name }}. Két eszközön egymástól " +
                                    "függetlenül vettél fel megbízottat — a szinkron egyiket sem dobja el a másik " +
                                    "kedvéért, ezért a lazítás végén mindegyikük jelmondata kell, a levételnél is.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = {
                            try {
                                val r = Referee.startPartnerRemoval(System.currentTimeMillis())
                                if (!r.applied) onOpenChallenge()
                            } catch (e: Referee.RefereeException) {
                                flowError = e.message
                            }
                        }) { Text("Levétel…") }
                    }
                }
            }

            SyncCard(state, scope, siteLabel)

            val tier = ChallengeEngine.computeTier(state.unlockLog, now)
            val names = listOf("alap", "emelt", "magas", "maximális")
            // Az utolsó feloldás napokban — a „feloldás nélkül” ugyanúgy
            // kimondható tény, mint a nehézségi szint.
            val streak = when (val d = ChallengeEngine.daysSinceUnlock(state.unlockLog, now)) {
                null -> "feloldás még nem volt"
                0 -> "utolsó feloldás: ma"
                1 -> "utolsó feloldás: tegnap"
                else -> "utolsó feloldás: $d napja"
            }
            // …és a szűrő megakadásai: hányszor állította meg a telefont a héten.
            val filterHits = FilterHitLogic.hits7d(state.filterHits, now)
            val hitsPart = if (filterHits > 0) " · $filterHits megakadás a szűrőben" else ""
            Text(
                "Próbatétel-nehézség: ${names[tier]} (${tier + 1}/4) · $streak$hitsPart — minél többször oldasz fel, annál nehezebb.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }

    // A mérési előzmény törlése — kérdéssel, mert nem vonható vissza. A MAI
    // nap keret mellett megmarad; ezt kimondjuk, különben a megmaradó mai sor
    // hibának látszana.
    if (confirmUsageClear) {
        AlertDialog(
            onDismissRequest = { confirmUsageClear = false },
            title = { Text("Törlöd a mérési előzményt?") },
            text = {
                Text(
                    "Ez nem vonható vissza. Ha van beállított napi időkeret, "
                        + "a MAI nap adata megmarad — abból fogy a keret."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmUsageClear = false
                    Referee.clearUsage(System.currentTimeMillis())
                }) { Text("Törlés") }
            },
            dismissButton = { TextButton(onClick = { confirmUsageClear = false }) { Text("Mégse") } },
        )
    }

    if (lockdownWindowDialog || lockdownWindowEdit != null) {
        val closeWindowDialog = { lockdownWindowDialog = false; lockdownWindowEdit = null }
        LockdownWindowDialog(
            current = state.lockdownWindows,
            existing = lockdownWindowEdit,
            onDismiss = closeWindowDialog,
            onApplied = closeWindowDialog,
            onChallenge = { closeWindowDialog(); onOpenChallenge() },
            onError = { flowError = it },
        )
    }

    // A jelmondat EGYSZER látszik: itt. Át kell adni — a felhasználónál ne maradjon.
    partnerPhrase?.let { p ->
        AlertDialog(
            onDismissRequest = { partnerPhrase = null },
            confirmButton = { TextButton(onClick = { partnerPhrase = null }) { Text("Átadtam, bezárás") } },
            title = { Text("${p.name} jelmondata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ez a jelmondat CSAK MOST látszik: a telefon a lenyomatát tartja meg, a szöveget " +
                            "nem. Add át a megbízottadnak, és ne tartsd meg magadnak — pont az a lényeg, hogy " +
                            "nálad ne legyen. Minden lazító próbatétel végén ezt kéri majd az app; ötször rossz " +
                            "jelmondat után a kísérlet elölről kezdődik.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    // Kijelölhető, hogy át lehessen küldeni a megbízottnak — a lapon
                    // kívül sehol nincs meg, tehát innen kell elvinni.
                    SelectionContainer { Text(p.phrase, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                }
            },
        )
    }
    if (lockdownDialog) {
        LockdownDialog(
            current = state.lockdown,
            now = now,
            onDismiss = { lockdownDialog = false },
            onStart = { minutes ->
                lockdownDialog = false
                try {
                    Referee.startLockdown(minutes * 60_000L, System.currentTimeMillis())
                } catch (e: Referee.RefereeException) {
                    flowError = e.message
                }
            },
        )
    }

    // Pause length dialog
    pauseSite?.let { site ->
        AlertDialog(
            onDismissRequest = { pauseSite = null },
            title = { Text("Mennyi időre oldanád fel?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A feloldás előtt próbatételeket kell teljesíteni — hogy hányat, azt nem mondjuk meg előre. A megadott idő után a blokkolás magától visszakapcsol.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in ChallengeEngine.PAUSE_CHOICES_MIN) {
                            OutlinedButton(onClick = {
                                pauseSite = null
                                try {
                                    Referee.startSession(Kind.PAUSE, site.id, m, System.currentTimeMillis())
                                    onOpenChallenge()
                                } catch (e: Referee.RefereeException) {
                                    flowError = e.message
                                }
                            }) { Text("$m p") }
                        }
                    }
                }
            },
            confirmButton = { },
            dismissButton = { TextButton(onClick = { pauseSite = null }) { Text("Mégse") } },
        )
    }

    // Delete confirm dialog
    deleteSite?.let { site ->
        AlertDialog(
            onDismissRequest = { deleteSite = null },
            title = { Text("Végleges törlés?") },
            text = {
                Text(
                    "A(z) ${AliasLogic.displayName(site)} törléséhez a legnehezebb próbatételek tartoznak, és a törlés " +
                        "csak 24 órával a teljesítésük UTÁN válik véglegessé. Addig bármikor visszavonhatod.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteSite = null
                    try {
                        Referee.startSession(Kind.DELETE, site.id, null, System.currentTimeMillis())
                        onOpenChallenge()
                    } catch (e: Referee.RefereeException) {
                        flowError = e.message
                    }
                }) { Text("Indítom a próbákat") }
            },
            dismissButton = { TextButton(onClick = { deleteSite = null }) { Text("Mégse") } },
        )
    }

    // Schedule editor dialog
    scheduleSite?.let { site ->
        ScheduleDialog(
            site = site,
            onDismiss = { scheduleSite = null },
            onApplied = { scheduleSite = null },
            onChallenge = { scheduleSite = null; onOpenChallenge() },
            onError = { scheduleSite = null; flowError = it },
        )
    }

    // Daily budget dialog
    burstSite?.let { site ->
        BurstDialog(
            site = site,
            onDismiss = { burstSite = null },
            onApplied = { burstSite = null },
            onChallenge = { burstSite = null; onOpenChallenge() },
            onError = { burstSite = null; flowError = it },
        )
    }

    limitSite?.let { site ->
        LimitDialog(
            site = site,
            onDismiss = { limitSite = null },
            onApplied = { limitSite = null },
            onChallenge = { limitSite = null; onOpenChallenge() },
            onError = { limitSite = null; flowError = it },
        )
    }

    // Fedőnév dialógus
    rulesSite?.let { site ->
        RulesDialog(
            site = site,
            onDismiss = { rulesSite = null },
            onChanged = { rulesSite = BreakerStore.state.value.sites.find { s -> s.id == site.id } },
            onChallenge = { rulesSite = null; onOpenChallenge() },
            onError = { rulesSite = null; flowError = it },
        )
    }

    aliasSite?.let { site ->
        AliasDialog(
            site = site,
            onDismiss = { aliasSite = null },
            onSave = { text ->
                val next = AliasLogic.normalize(text)
                val apply = {
                    BreakerStore.mutate { st ->
                        st.copy(sites = st.sites.map {
                            if (it.id == site.id) it.copy(alias = next) else it
                        })
                    }
                    // Új fedőnév után a felfedés nem élhet tovább: különben a
                    // beállítás pillanatában is a valódi cím maradna ott.
                    revealedUntil.remove(site.id)
                    aliasSite = null
                }
                // A FEDŐNÉV LEVÉTELE felfed: a valódi cím onnantól ott áll a listán.
                // Ezért ugyanaz a kapu, mint a Mutasd-é. Az átnevezés nem fed fel,
                // az marad egy koppintás. Elutasításnál a név marad, és a sor kimondja.
                val removing = AliasLogic.isRemoval(site.alias, text)
                val host = context as? FragmentActivity
                if (!removing) apply()
                else if (host == null || !ListLock.canAuthenticate(context)) {
                    listLockNote = context.getString(R.string.alias_remove_unavailable)
                    apply()
                } else ListLock.prompt(host,
                    onSuccess = { listLockNote = null; apply() },
                    onFail = { why ->
                        val base = context.getString(R.string.alias_remove_denied)
                        listLockNote = if (why.isEmpty()) base else "$base ($why)"
                        aliasSite = null
                    },
                )
            },
        )
    }

    reasonSite?.let { site ->
        ReasonDialog(
            site = site,
            onDismiss = { reasonSite = null },
            onSave = { text ->
                // Se nem lazítás, se nem szigorítás: az oldal ugyanúgy blokkolva
                // marad, ezért nincs próbatétel, és levenni is egy koppintás.
                BreakerStore.mutate { st ->
                    st.copy(sites = st.sites.map {
                        if (it.id == site.id) it.copy(reason = AliasLogic.normalizeReason(text)) else it
                    })
                }
                reasonSite = null
            },
        )
    }

    flowError?.let {
        AlertDialog(
            onDismissRequest = { flowError = null },
            title = { Text("Hoppá") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { flowError = null }) { Text("OK") } },
        )
    }
}

/**
 * Fedőnév beállítása.
 *
 * Nincs próbatétel: a fedőnév a blokkolást egy hajszálnyit sem gyengíti — az
 * oldal ugyanúgy tiltva marad, a szűrő ugyanazt a hosztnevet dobja el. A
 * súrlódás ott van, ahol a védelem gyengülne.
 */
@Composable
private fun AliasDialog(site: Site, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember(site.id) { mutableStateOf(site.alias ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fedőnév") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Ha adsz nevet, a felület ezt írja ki a cím helyett — a listán, a " +
                        "párbeszédek címében és a statisztikában is. A valódi cím egy gombbal, " +
                        "hat másodpercre előhívható — a készülék azonosítása után, ahogy a rejtett lista is.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = text,
                    // Kódpontban vág: a `take` egy emodzsit félbe hagyott volna a mezőben.
                    onValueChange = { text = TextLogic.takeCodePoints(it, AliasLogic.MAX_ALIAS_LENGTH) },
                    placeholder = { Text("pl. A videós") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Ez nem titkosítás: a blokk maga a készüléken ott van, a fedőnév csak " +
                        "annyit tesz, hogy ne emlékeztessen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Mentés") } },
        dismissButton = {
            Row {
                if (site.alias != null) {
                    TextButton(onClick = { onSave("") }) { Text("Fedőnév levétele") }
                }
                TextButton(onClick = onDismiss) { Text("Mégse") }
            }
        },
    )
}

/**
 * Az indok párbeszéde: miért tiltottad. A soron, a próbatétel-lapon és a gépen
 * a böngésző tiltó lapján ez a mondat emlékeztet a kísértés pillanatában.
 * Nem tiltás és nem feloldás: bármikor átírható vagy levehető, próbatétel nélkül.
 */
@Composable
private fun ReasonDialog(site: Site, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember(site.id) { mutableStateOf(site.reason ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Indok") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Egy mondat arról, miért tiltottad le. A soron és a feloldás lapján ez áll " +
                        "majd — a gépen a böngésző tiltó lapján is —, pont akkor, amikor a legjobban " +
                        "kellene. Nem tiltás és nem feloldás: bármikor átírható vagy levehető.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = TextLogic.takeCodePoints(it, AliasLogic.MAX_REASON_LENGTH) },
                    placeholder = { Text("pl. Mert este nem alszom tőle") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Mentés") } },
        dismissButton = {
            Row {
                if (site.reason != null) {
                    TextButton(onClick = { onSave("") }) { Text("Indok levétele") }
                }
                TextButton(onClick = onDismiss) { Text("Mégse") }
            }
        },
    )
}

/** Preset bands offered in the schedule editor (0=Sunday..6=Saturday). */
private val SCHEDULE_PRESETS = listOf(
    Triple("Munkaidő (H–P 9–17)", "workHours", ScheduleLogic.Band(setOf(1, 2, 3, 4, 5), 9 * 60, 17 * 60)),
    Triple("Esti lekapcsolás (22–06)", "evening", ScheduleLogic.Band(setOf(0, 1, 2, 3, 4, 5, 6), 22 * 60, 6 * 60)),
    Triple("Hétvége (Szo–V egész nap)", "weekend", ScheduleLogic.Band(setOf(0, 6), 0, 1440)),
)

/** A menetrend-szerkesztő egy sora: a sáv és a felirata (sablonnév, vagy a sáv maga). */
private data class ScheduleRow(val label: String, val band: ScheduleLogic.Band)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDialog(
    site: Site,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
    onChallenge: () -> Unit,
    onError: (String) -> Unit,
) {
    var mode by remember { mutableStateOf(site.schedule?.mode ?: ScheduleLogic.Mode.ALWAYS) }
    // A SÁVOK EGY LISTÁBAN, mint a gépen: elöl a mostaniak — a saját sávok is,
    // nem csak a sablonok —, utánuk a még fel nem vett sablonok, mindegyik egy
    // pipával. Eddig a szerkesztő csak a sablonokat ismerte: egy nem sablon
    // sávot (a gépről, a szinkronon át) az „Alkalmaz” csendben eldobott.
    val rows = remember {
        val out = mutableListOf<ScheduleRow>()
        val seen = mutableSetOf<String>()
        val current = site.schedule?.takeIf { it.mode != ScheduleLogic.Mode.ALWAYS }?.bands ?: emptyList()
        for (b in current) {
            val key = LockdownLogic.windowKey(b)
            if (!seen.add(key)) continue
            val preset = SCHEDULE_PRESETS.firstOrNull { LockdownLogic.windowKey(it.third) == key }
            out.add(ScheduleRow(preset?.first ?: recurrenceLabel(b), b))
        }
        val nowOn = out.size
        for ((label, _, band) in SCHEDULE_PRESETS) {
            if (seen.add(LockdownLogic.windowKey(band))) out.add(ScheduleRow(label, band))
        }
        out.toList() to nowOn
    }
    val checked = remember { mutableStateListOf<Boolean>().apply { repeat(rows.first.size) { add(it < rows.second) } } }
    // SAJÁT SÁV: napok és két időpont — ugyanaz, mint a heti ablaknál. Nap
    // nélkül nem számít, így a mezők alapértéke nem kerül be magától.
    val customDays = remember { mutableStateListOf<Int>() }
    var customStart by remember { mutableStateOf("09:00") }
    var customEnd by remember { mutableStateOf("17:00") }
    val dayNames = listOf("V", "H", "K", "Sze", "Cs", "P", "Szo")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Menetrend: ${AliasLogic.displayName(site)}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Szigorítani (több tiltott idő) azonnal megy. Lazítani ugyanúgy próbatételekbe kerül, mint egy feloldás.",
                    style = MaterialTheme.typography.bodySmall,
                )
                val modes = listOf(
                    ScheduleLogic.Mode.ALWAYS to "Mindig tiltva",
                    ScheduleLogic.Mode.SCHEDULED_BLOCK to "Csak a kijelölt sávokban tiltva",
                    ScheduleLogic.Mode.SCHEDULED_ALLOW to "A kijelölt sávokban szabad, egyébként tiltva",
                )
                // A választás a SOR: a felolvasó a felirattal együtt mondja
                // („Mindig tiltva”, választógomb, kijelölve), nem egy név
                // nélküli kört — és a szövegre koppintva is választ.
                Column(Modifier.selectableGroup()) {
                    for ((m, label) in modes) {
                        Row(
                            Modifier.fillMaxWidth().selectable(
                                selected = mode == m, role = Role.RadioButton, onClick = { mode = m },
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mode == m, onClick = null)
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (mode != ScheduleLogic.Mode.ALWAYS) {
                    Text("Sávok:", style = MaterialTheme.typography.bodySmall)
                    rows.first.forEachIndexed { i, row ->
                        Row(
                            Modifier.fillMaxWidth().toggleable(
                                value = checked[i], role = Role.Checkbox, onValueChange = { on -> checked[i] = on },
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked[i], onCheckedChange = null)
                            Text(row.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text(
                        "Saját sáv — napok, kezdés, vég (nap nélkül nem számít):",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (d in listOf(1, 2, 3, 4, 5, 6, 0)) {
                            FilterChip(
                                selected = d in customDays,
                                onClick = { if (d in customDays) customDays.remove(d) else customDays.add(d) },
                                label = { Text(dayNames[d]) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customStart, onValueChange = { customStart = it.take(5) },
                            label = { Text("Kezdés") }, singleLine = true, modifier = Modifier.weight(1f),
                            // Számbillentyűzet tizedesjellel: a kettőspont ott nincs, de a „8.30”,
                            // a „8,30” és a „830” is megy (ScheduleLogic.parseClock).
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            value = customEnd, onValueChange = { customEnd = it.take(5) },
                            label = { Text("Vég") }, singleLine = true, modifier = Modifier.weight(1f),
                            // Számbillentyűzet tizedesjellel: a kettőspont ott nincs, de a „8.30”,
                            // a „8,30” és a „830” is megy (ScheduleLogic.parseClock).
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bands = mutableListOf<ScheduleLogic.Band>()
                if (mode != ScheduleLogic.Mode.ALWAYS) {
                    rows.first.forEachIndexed { i, row -> if (checked[i]) bands.add(row.band) }
                    if (customDays.isNotEmpty()) {
                        val band = customBandOf(customDays.toSet(), customStart, customEnd)
                        if (band == null) {
                            onError("A saját sáv kezdése és vége óra:perc legyen — például 8:30, 8.30 vagy 830."); return@TextButton
                        }
                        if (bands.none { LockdownLogic.windowKey(it) == LockdownLogic.windowKey(band) }) bands.add(band)
                    }
                    if (bands.isEmpty()) {
                        onError("Válassz legalább egy sávot, adj meg sajátot, vagy a „Mindig tiltva” módot.")
                        return@TextButton
                    }
                }
                try {
                    val r = Referee.startScheduleChange(
                        site.id, ScheduleLogic.Schedule(mode, bands), System.currentTimeMillis())
                    if (r.applied) onApplied() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    onError(e.message ?: "Ismeretlen hiba")
                }
            }) { Text("Alkalmaz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SiteCard(
    site: Site, usage: UsageLogic.UsageState, shared: LimitLogic.SharedToday?,
    now: Long, hasSession: Boolean,
    revealedUntil: Long?, onReveal: () -> Unit,
    onPause: () -> Unit, onDelete: () -> Unit, onSchedule: () -> Unit, onLimit: () -> Unit,
    onBurst: () -> Unit, onAlias: () -> Unit, onReason: () -> Unit, onRules: () -> Unit,
    burst: BurstLogic.State? = null,
    trip: BurstTrip? = null,
    /** adag-betelések az elmúlt 7 napon (a könyvből) — a sor a mai mellett a hetet is mondja, ha több */
    weekTrips: Int = 0,
) {
    val paused = site.pauseUntil != null && site.pauseUntil > now
    val deleting = site.pendingDeleteAt != null
    val scheduled = site.schedule != null && site.schedule.mode != ScheduleLogic.Mode.ALWAYS
    val blockedNow = LimitLogic.isBlockedNowWithLimit(site, usage, now, shared, burst)

    // Nincs saját kártyája: a sorokat a LISTA kártyája fogja össze, egymástól
    // pedig hajszálvonal választja el őket. Külön kártyákban tíz oldal
    // kártyafalnak látszott, és semmi nem volt fontosabb a másiknál.
    Column {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Fejléc: a NÉV és az ÁLLAPOT egy sorban — ez a kettő kell ránézésre.
            // Minden más ez alá kerül, halkabban.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    val aliased = AliasLogic.isAliased(site)
                    val revealing = revealedUntil != null && now < revealedUntil
                    Text(
                        AliasLogic.displayNameNow(site, now, revealedUntil),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    // Az indok: amiért te magad tiltottad le — a név alatt, hogy a
                    // feloldás gombja mellett a szándék is ott legyen.
                    site.reason?.let {
                        Text(
                            "„$it”",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (aliased && !revealing) "fedőnév alatt"
                            else "${site.hostnames.size} hosztnév",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // A valódi cím nem tűnik el, csak nem ül ott: néha
                        // tényleg tudni kell, melyik sor melyik.
                        if (aliased && !revealing) {
                            TextButton(onClick = onReveal, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                Text("Mutasd", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                when {
                    paused -> StatusChip(
                        "Szünetel még ${fmtRemain(site.pauseUntil!! - now)}",
                        MaterialTheme.colorScheme.tertiary,
                    )
                    deleting -> StatusChip(
                        "Törlés ${fmtRemain(site.pendingDeleteAt!! - now)} múlva",
                        MaterialTheme.colorScheme.error,
                    )
                    // A zárás oka csak akkor a menetrend, ha a menetrend tilt: a
                    // betelt keret vagy az adag-szünet a saját sorában szól.
                    scheduled -> StatusChip(
                        when {
                            !blockedNow -> "Most szabad (menetrend)"
                            ScheduleLogic.isBlockedBySchedule(site.schedule!!, now) -> "Most blokkolva (menetrend)"
                            else -> "Most blokkolva"
                        },
                        if (blockedNow) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    )
                    else -> StatusChip("Blokkolva", MaterialTheme.colorScheme.secondary)
                }
            }
            when {
                paused -> {
                    // A keret a szünet alatt IS fogy — az idő akkor is elmegy az
                    // oldalra. Ha ezt elrejtenénk, a szünet végén jönne a
                    // meglepetés, hogy az oldal azonnal zár.
                    LimitMeter(site, usage, shared, now, duringPause = true)
                    OutlinedButton(onClick = {
                        BreakerStore.mutate { s ->
                            s.copy(sites = s.sites.map {
                                if (it.id == site.id) it.copy(pauseUntil = null) else it
                            })
                        }
                    }) { Text("Blokkolás visszakapcsolása most") }
                }
                deleting -> {
                    OutlinedButton(onClick = {
                        BreakerStore.mutate { s ->
                            s.copy(sites = s.sites.map {
                                if (it.id == site.id) it.copy(pendingDeleteAt = null) else it
                            })
                        }
                    }) { Text("Törlés visszavonása") }
                }
                else -> {
                    ScheduleLine(site, now)
                    LimitMeter(site, usage, shared, now, duringPause = false)
                    BurstLine(site, burst, now, trip, weekTrips)
                    if (!hasSession) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        // A műveletek nem főszereplők: keret nélküli szöveggombok,
                        // nem négy egyforma körvonalas gomb. A törlés utolsó, és
                        // egyedül visel hibaszínt — így nem téveszthető össze a
                        // rutinműveletekkel. (Súlyozott térköz itt szándékosan
                        // nincs: telefonszélességen a sor úgyis tördelődik, és a
                        // rugalmas hézag ilyenkor széttolná a tördelt sorokat.)
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            TextButton(onClick = onPause) { Text("Feloldás időre…") }
                            TextButton(onClick = onSchedule) { Text("Menetrend…") }
                            TextButton(onClick = onLimit) { Text("Napi keret…") }
                            TextButton(onClick = onBurst) { Text("Adag…") }
                            TextButton(onClick = onAlias) { Text("Fedőnév…") }
                            TextButton(onClick = onReason) { Text("Indok…") }
                            TextButton(onClick = onRules) {
                                val n = site.rules?.size ?: 0
                                Text(if (n > 0) "Részek · $n" else "Részek…")
                            }
                            TextButton(onClick = onDelete) {
                                Text("Törlés…", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Állapotjelző a kártya fejlécében.
 *
 * A színt MINDIG kíséri felirat: aki a zöldet és a sárgát nem különbözteti meg,
 * annak is meg kell tudnia, hogy az oldal most tiltva van-e.
 */
@Composable
private fun StatusChip(text: String, tone: Color) {
    Surface(
        color = tone.copy(alpha = 0.14f),
        contentColor = tone,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, tone.copy(alpha = 0.3f)),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * A MENETREND KÖVETKEZŐ VÁLTÁSA egy sorban:
 * „A menetrend szerint zár 2 ó 15 p múlva.” / „… nyit 45 perc múlva.”
 * Tény, nem figyelmeztetés — a szabad sáv vége ne meglepetés legyen, a zárt
 * sávé ne találgatás. Percenként egyszer számol: a kártya másodpercenként
 * rajzol, a keresés egy hét percein lépkedhet.
 */
@Composable
private fun ScheduleLine(site: Site, now: Long) {
    val schedule = site.schedule ?: return
    if (schedule.mode == ScheduleLogic.Mode.ALWAYS) return
    val flip = remember(schedule, now / 60_000L) {
        if (ScheduleLogic.isBlockedBySchedule(schedule, now)) "nyit" to ScheduleLogic.nextOpenAt(schedule, now)
        else "zár" to ScheduleLogic.nextCloseAt(schedule, now)
    }
    val (verb, at) = flip
    if (at <= now) return
    Text(
        "A menetrend szerint $verb ${LockdownLogic.formatRemaining(at - now)} múlva.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Mai keret egy sávon. Kettős kódolás: a szín MELLETT a felirat is kimondja,
 * hogy elfogyott-e — így annak is olvasható, aki a két színt nem különbözteti meg.
 */
@Composable
private fun LimitMeter(
    site: Site, usage: UsageLogic.UsageState, shared: LimitLogic.SharedToday?,
    now: Long, duringPause: Boolean,
) {
    val limit = LimitLogic.normalizeLimit(site.dailyLimitSeconds) ?: return
    // A keret KÖZÖS: a mérő a többi eszköz mai idejét is tartalmazza, különben
    // a felület mást mutatna, mint ami alapján blokkolunk.
    val used = LimitLogic.usedTodayEverywhere(usage, shared, site.domain, now)
    val elsewhere = LimitLogic.sharedTodaySeconds(shared, site.domain, now)
    val exhausted = used >= limit
    val fraction = (used / limit).coerceIn(0.0, 1.0).toFloat()
    val whole = UsageLogic.formatDuration(limit.toDouble())
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            when {
                // A szünet erősebb a keretnél, tehát az oldal MOST még megy —
                // de a szünet végén már nem fog. Mondjuk ki előre.
                exhausted && duringPause -> "Napi keret elfogyott ($whole) — a szünet végén visszazár"
                exhausted -> "Napi keret elfogyott ($whole) — holnap újraindul"
                duringPause ->
                    "Napi keret: ${UsageLogic.formatDuration(used)} / $whole — a szünet alatt is fogy"
                else -> "Napi keret: ${UsageLogic.formatDuration(used)} / $whole"
            },
            style = MaterialTheme.typography.bodySmall,
        )
        // A KERET BETELT NAPJAI a héten — ezen a készüléken mérve: dolgozik-e a keret. Tükör.
        val full7 = LimitLogic.limitFullDays(usage, listOf(site.domain to site.dailyLimitSeconds), now).days
        if (full7 > 0) {
            Text("A héten $full7 napon betelt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Enélkül úgy nézne ki, mintha az app rosszul számolna: a telefonon öt
        // perc telt el, a mérő mégis húszat mutat.
        if (elsewhere > 0) {
            Text(
                "Ebből ${UsageLogic.formatDuration(elsewhere)} másik eszközön",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
            color = if (exhausted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
}

private val LIMIT_CHOICES_MIN = listOf(10, 20, 30, 45, 60, 90, 120)
/** Az adag jellemzően rövid, a szünet hosszabb — a gyors gombok ezt tükrözik. */
/**
 * Perc-mező a gombsorok mellé: ami nincs a gombokon, azt is be lehessen írni.
 *
 * A gépen ez mindig ott volt, a telefonon nem — vagyis ugyanaz a szabály két
 * eszközön két különböző dolgot engedett. Egy önuralom-appban ez a rosszabbik
 * fajta eltérés: a felhasználó a gyengébb eszközhöz igazítja a szabályt.
 *
 * Üres mező = nincs érték (a „nincs adag-szabály” állapot), a felső korlát a
 * magé. A nullát és a szemetet nem vesszük fel: abból fél-kitöltött szabály
 * lenne, és olyan nincs.
 */
@Composable
internal fun MinuteField(value: Int?, max: Int, label: String, onValue: (Int?) -> Unit) {
    var text by remember(value) { mutableStateOf(value?.toString() ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(4)
            text = digits
            val n = digits.toIntOrNull()
            onValue(if (n == null || n <= 0) null else minOf(n, max))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

private val BURST_CHOICES_MIN = listOf(2, 5, 10, 15, 30)
// Az ÖT PERC azért van benne, mert a rövid ütem a leggyakoribb kérés: öt perc
// használat, aztán öt perc szünet. A gépen az egyéni mező eddig is elvitte, a
// telefonon viszont GOMB SEM volt rá — vagyis a telefon gyengébb volt.
private val COOLDOWN_CHOICES_MIN = listOf(5, 10, 15, 30, 60, 120)

/**
 * Részleges szabályok: nem az egész oldal, csak egy darabja.
 *
 * MIÉRT VAN EZ A TELEFONON, HA ITT NEM ÉRVÉNYESÜL. A linket a telefonról
 * másolja ki az ember — onnan oszt meg, ott látja a csatornát. Ha a szabályt
 * csak a gépen lehetne felvenni, a leggyakoribb út lenne a legnehezebb.
 * Amit felveszünk, az a fiókon át a gépre kerül, és ott a böngésző-bővítmény
 * érvényesíti. A felület ezt KI IS MONDJA: nem hazudunk védelmet oda, ahol
 * nincs.
 */
@Composable
private fun RulesDialog(
    site: Site,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    onChallenge: () -> Unit,
    onError: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val rules = site.rules ?: emptyList()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Csak egy rész: ${AliasLogic.displayName(site)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Nem az egész oldal, csak egy darabja — például egy csatorna. " +
                        "Illeszd be a címét úgy, ahogy megosztod.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    contentColor = MaterialTheme.colorScheme.error,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        "EZEN A TELEFONON EZ NEM TILT. A telefonos böngészőkben nincs " +
                            "bővítmény-rendszer, a DNS pedig csak a hosztnevet látja — az " +
                            "utat nem. Amit itt felveszel, az a gépeden érvényesül, a " +
                            "böngésző-bővítményen keresztül. Az egész oldal tiltása " +
                            "viszont itt is megkerülhetetlen.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                if (rules.isEmpty()) {
                    Text(
                        "Még nincs egyetlen részleges szabály sem ezen az oldalon.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                for (rule in rules) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            UrlRules.ruleLabel(rule),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            try {
                                val r = Referee.startRuleChange(
                                    site.id, rule, remove = true, now = System.currentTimeMillis(),
                                )
                                if (r.applied) onChanged() else onChallenge()
                            } catch (e: Referee.RefereeException) {
                                onError(e.message ?: "Ismeretlen hiba")
                            }
                        }) { Text("Levétel…") }
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = null },
                    singleLine = true,
                    label = { Text("pl. ${site.domain}/@valaki") },
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Felvenni egy koppintás. Levenni próbatétel — ugyanúgy, mint a feloldást.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val rule = UrlRules.normalizeRule(input)
                if (rule == null) {
                    // Megmondjuk, mit várunk. Csendben eldobva a felhasználó azt
                    // hinné, hogy felvette a szabályt.
                    error = "Ehhez út is kell, például ${site.domain}/@valaki."
                    return@TextButton
                }
                try {
                    val r = Referee.startRuleChange(
                        site.id, rule, remove = false, now = System.currentTimeMillis(),
                    )
                    input = ""
                    if (r.applied) onChanged() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    error = e.message ?: "Ismeretlen hiba"
                }
            }) { Text("Hozzáadás") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bezárás") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitDialog(
    site: Site,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
    onChallenge: () -> Unit,
    onError: (String) -> Unit,
) {
    var chosen by remember { mutableStateOf(site.dailyLimitSeconds) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Napi keret: ${AliasLogic.displayName(site)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Ha a mai aktív idő eléri a keretet, az oldal a nap hátralévő " +
                        "részére magától visszazár, éjfélkor pedig a keret újraindul. " +
                        "Keretet bevezetni vagy csökkenteni azonnal megy; emelni vagy " +
                        "megszüntetni ugyanúgy próbatételekbe kerül, mint egy feloldás.",
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (min in LIMIT_CHOICES_MIN) {
                        val seconds = min * 60L
                        if (chosen == seconds) {
                            Button(onClick = { chosen = seconds }) { Text("$min perc") }
                        } else {
                            OutlinedButton(onClick = { chosen = seconds }) { Text("$min perc") }
                        }
                    }
                    if (chosen == null) {
                        Button(onClick = { chosen = null }) { Text("Nincs keret") }
                    } else {
                        OutlinedButton(onClick = { chosen = null }) { Text("Nincs keret") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val r = Referee.startLimitChange(site.id, chosen, System.currentTimeMillis())
                    if (r.applied) onApplied() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    onError(e.message ?: "Ismeretlen hiba")
                }
            }) { Text("Alkalmaz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

/**
 * Az adag-szabály sora a kártyán: mennyi fér még a mostani adagba, vagy
 * meddig hűt. A szín mellett a szöveg is kimondja — a hűtés visszaszámlálás,
 * nem büntetés.
 */
@Composable
private fun BurstLine(site: Site, burst: BurstLogic.State?, now: Long, trip: BurstTrip? = null, weekTrips: Int = 0) {
    val rule = BurstLogic.normalize(site.burstSeconds, site.cooldownSeconds) ?: return
    val cooling = burst != null && burst.cooldownUntil > now
    var text = if (cooling) {
        "Adag betelt — szünet még ${fmtRemain(burst!!.cooldownUntil - now)}, utána újraindul"
    } else {
        val used = (burst?.usedSeconds ?: 0.0).coerceAtMost(rule.burstSeconds.toDouble())
        "Adag: ${UsageLogic.formatDuration(used)} / ${UsageLogic.formatDuration(rule.burstSeconds.toDouble())}" +
            " — utána ${UsageLogic.formatDuration(rule.cooldownSeconds.toDouble())} szünet"
    }
    // A mai betelések azt mutatják, hogy a szabály tényleg dolgozik. Nem
    // szégyenpad: aki sokszor betelik, annak az adag rövid.
    if (trip != null && trip.day == UsageLogic.dayKey(now) && trip.count > 0) {
        text += " · ma ${trip.count}× betelt"
    }
    // …és a hét: a könyvből. Csak ha több a mainál — különben a mai szám elég.
    val todayTrips = if (trip != null && trip.day == UsageLogic.dayKey(now)) trip.count else 0
    if (weekTrips > todayTrips) text += " · a héten ${weekTrips}×"
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (cooling) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Heti zárlat-ablak felvétele — a menetrend előre gyártott sávjaiból, mint a
 * telefonos menetrend-szerkesztő. A már meglévő sávok nem választhatók újra.
 * A teljes listát a bíró kapja: a felvétel szigorítás, azonnal megy; ha egy
 * kijelölés mégis lazítana (nem lehet), a bíró mondja meg.
 *
 * Meglévő ablakkal (`existing`) ugyanez a lap MÓDOSÍT: csak a saját sáv
 * látszik, az ablak mezőivel kitöltve, és a mentés az ablak helyére írja az
 * újat — ugyanazzal az azonosítóval. Bővíteni ingyen van, szűkíteni
 * próbatétel; ezt is a bíró dönti el, a lap csak a listát adja át.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockdownWindowDialog(
    current: List<LockdownLogic.LockdownWindow>,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
    onChallenge: () -> Unit,
    onError: (String) -> Unit,
    existing: LockdownLogic.LockdownWindow? = null,
) {
    val have = current.map { LockdownLogic.windowKey(it.band) }.toSet()
    val selected = remember { mutableStateListOf<String>() }
    // SAJÁT SÁV: napok és két időpont — mint a gépen. Az előre gyártott sávok
    // a gyakori esetek; aki 8:30-tól 16-ig akar, itt írja be.
    val customDays = remember { mutableStateListOf<Int>().apply { existing?.let { addAll(it.days) } } }
    var customStart by remember { mutableStateOf(existing?.let { clockLabel(it.startMin) } ?: "09:00") }
    var customEnd by remember { mutableStateOf(existing?.let { clockLabel(it.endMin) } ?: "17:00") }
    val dayNames = listOf("V", "H", "K", "Sze", "Cs", "P", "Szo")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Heti ablak felvétele" else "Heti ablak módosítása") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (existing == null) {
                        "Az ablakban a zárlat magától él, az ablak végéig — a gépen is. Felvenni " +
                            "ingyen van; levenni próbatétel, és csak az ablakon kívül. Az egész hét nem " +
                            "zárható le: legalább egy szabad óra marad."
                    } else {
                        "Bővíteni (több nap, hosszabb sáv) ingyen van, azonnal él. Szűkíteni " +
                            "próbatétel, és csak az ablakon kívül — bent zárlat van."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                for ((label, key, band) in SCHEDULE_PRESETS) {
                    if (existing != null) break
                    val already = LockdownLogic.windowKey(band) in have
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = already || selected.contains(key),
                            enabled = !already,
                            role = Role.Checkbox,
                            onValueChange = { on -> if (on) selected.add(key) else selected.remove(key) },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = already || selected.contains(key),
                            enabled = !already,
                            onCheckedChange = null,
                        )
                        Text(
                            if (already) "$label — már felvéve" else label,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    if (existing == null) "Vagy saját sáv — napok, kezdés, vég:" else "Napok, kezdés, vég:",
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (d in listOf(1, 2, 3, 4, 5, 6, 0)) {
                        FilterChip(
                            selected = d in customDays,
                            onClick = { if (d in customDays) customDays.remove(d) else customDays.add(d) },
                            label = { Text(dayNames[d]) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customStart, onValueChange = { customStart = it.take(5) },
                        label = { Text("Kezdés") }, singleLine = true, modifier = Modifier.weight(1f),
                        // Számbillentyűzet tizedesjellel: a kettőspont ott nincs, de a „8.30”,
                        // a „8,30” és a „830” is megy (ScheduleLogic.parseClock).
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    OutlinedTextField(
                        value = customEnd, onValueChange = { customEnd = it.take(5) },
                        label = { Text("Vég") }, singleLine = true, modifier = Modifier.weight(1f),
                        // Számbillentyűzet tizedesjellel: a kettőspont ott nincs, de a „8.30”,
                        // a „8,30” és a „830” is megy (ScheduleLogic.parseClock).
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val added = SCHEDULE_PRESETS.filter { existing == null && selected.contains(it.second) }
                    .map { (_, _, band) -> LockdownLogic.LockdownWindow("", band.days, band.startMin, band.endMin) }
                    .toMutableList()
                if (customDays.isNotEmpty()) {
                    val band = customBandOf(customDays.toSet(), customStart, customEnd)
                    if (band == null) {
                        onError("A saját sáv kezdése és vége óra:perc legyen — például 8:30, 8.30 vagy 830."); return@TextButton
                    }
                    added.add(LockdownLogic.LockdownWindow(existing?.id ?: "", band.days, band.startMin, band.endMin))
                }
                if (added.isEmpty()) {
                    onError(
                        if (existing == null) "Válassz legalább egy sávot, vagy adj meg sajátot."
                        else "Jelölj ki legalább egy napot — levenni a Levétel… gombbal lehet.",
                    )
                    return@TextButton
                }
                // Módosításnál az ablak a HELYÉRE kerül, ugyanazzal az azonosítóval:
                // a bíró a tartalmat hasonlítja, és ő mondja meg, lazítás-e.
                val next = if (existing == null) current + added
                    else current.map { if (it.id == existing.id) added[0] else it }
                try {
                    val r = Referee.setLockdownWindows(next, System.currentTimeMillis())
                    if (r.applied) onApplied() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    onError(e.message ?: "Ismeretlen hiba")
                }
            }) { Text(if (existing == null) "Felvétel" else "Mentés") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}


/** 540 → „09:00”; az 1440 (éjfél mint vég) „00:00” — a szerkesztő ezt vissza is olvassa 1440-nek. */
private fun clockLabel(min: Int): String = "%02d:%02d".format((min % 1440) / 60, min % 60)

/** A szerkesztők saját sávja — a szabály a magé (`ScheduleLogic.customBand`, tesztekkel). */
private fun customBandOf(days: Set<Int>, start: String, end: String): ScheduleLogic.Band? =
    ScheduleLogic.customBand(days, start, end)


/**
 * Zárlat indítása vagy hosszabbítása.
 *
 * A KIÍRANDÓ SZÓ nem biztonsági elem — aki idáig eljutott, az kiírja —, hanem a
 * félrekattintás ellen: ennek a gombnak nincs visszavonása.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockdownDialog(
    current: LockdownLogic.Lockdown?,
    now: Long,
    onDismiss: () -> Unit,
    onStart: (Int) -> Unit,
) {
    val live = LockdownLogic.isLocked(current, now)
    var picked by remember { mutableStateOf(LockdownLogic.LOCKDOWN_CHOICES_MIN.first()) }
    var typed by remember { mutableStateOf("") }
    // Ékezet nélkül és kisbetűvel is jó: a szándékot kérdezzük, nem a
    // billentyűzetkiosztást.
    val confirmed = typed.trim().lowercase().replace("á", "a") == "zarlat"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (live) "Zárlat hosszabbítása" else "Zárlat indítása") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (live) {
                        "Most ${LockdownLogic.formatRemaining(current!!.until - now)} van hátra. " +
                            "A megadott idő MOSTTÓL számít; ha rövidebb a hátralévőnél, nem " +
                            "történik semmi — rövidíteni nem lehet."
                    } else {
                        "Amíg tart, egyetlen oldal sem oldható fel, a napi keret nem emelhető, " +
                            "az adag-szabály és a menetrend nem lazítható, és a futó munkamenet " +
                            "nem állítható le. Próbatétel sincs: nincs mit teljesíteni. A " +
                            "folyamatban lévő feloldások és törlések visszavonódnak."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (min in LockdownLogic.LOCKDOWN_CHOICES_MIN) {
                        val label = LockdownLogic.formatRemaining(min * 60_000L)
                        if (picked == min) {
                            Button(onClick = { picked = min }) { Text(label) }
                        } else {
                            OutlinedButton(onClick = { picked = min }) { Text(label) }
                        }
                    }
                }
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("A megerősítéshez írd be: ZÁRLAT") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = confirmed, onClick = { onStart(picked) }) {
                Text(if (live) "Hosszabbítás" else "Zárlat indítása")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

/** Adag-szabály szerkesztése: ennyi használat után ennyi szünet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BurstDialog(
    site: Site,
    onDismiss: () -> Unit,
    onApplied: () -> Unit,
    onChallenge: () -> Unit,
    onError: (String) -> Unit,
) {
    val current = BurstLogic.normalize(site.burstSeconds, site.cooldownSeconds)
    var burstMin by remember { mutableStateOf(current?.burstSeconds?.let { (it / 60).toInt() }) }
    var coolMin by remember { mutableStateOf(current?.cooldownSeconds?.let { (it / 60).toInt() }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adag: ${AliasLogic.displayName(site)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Ha az aktív használat eléri az adagot, az oldal ennyi szünetre " +
                        "magától visszazár, majd újra kinyílik — például 2 perc után " +
                        "10 perc szünet. Ha egy szünetnyi ideig nem használod, a " +
                        "számláló tiszta lappal indul. Bevezetni vagy szigorítani " +
                        "azonnal megy; nagyobb adag, rövidebb szünet vagy a levétel " +
                        "próbatételbe kerül, mint egy feloldás.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Ennyi használat után…", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (min in BURST_CHOICES_MIN) {
                        if (burstMin == min) {
                            Button(onClick = { burstMin = min }) { Text("$min perc") }
                        } else {
                            OutlinedButton(onClick = { burstMin = min }) { Text("$min perc") }
                        }
                    }
                }
                MinuteField(
                    value = burstMin,
                    max = BurstLogic.MAX_BURST_MINUTES,
                    label = "vagy saját érték (perc)",
                    onValue = { burstMin = it },
                )
                Text("…ennyi szünet:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (min in COOLDOWN_CHOICES_MIN) {
                        if (coolMin == min) {
                            Button(onClick = { coolMin = min }) { Text("$min perc") }
                        } else {
                            OutlinedButton(onClick = { coolMin = min }) { Text("$min perc") }
                        }
                    }
                }
                MinuteField(
                    value = coolMin,
                    max = BurstLogic.MAX_COOLDOWN_MINUTES,
                    label = "vagy saját érték (perc)",
                    onValue = { coolMin = it },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (burstMin == null && coolMin == null) {
                        Button(onClick = { burstMin = null; coolMin = null }) { Text("Nincs adag-szabály") }
                    } else {
                        OutlinedButton(onClick = { burstMin = null; coolMin = null }) { Text("Nincs adag-szabály") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if ((burstMin == null) != (coolMin == null)) {
                    onError("Az adaghoz mindkét szám kell: használat is, szünet is.")
                    return@TextButton
                }
                try {
                    val r = Referee.startBurstChange(
                        site.id, burstMin?.let { it * 60L }, coolMin?.let { it * 60L },
                        System.currentTimeMillis(),
                    )
                    if (r.applied) onApplied() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    onError(e.message ?: "Ismeretlen hiba")
                }
            }) { Text("Alkalmaz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

// ========================================================= CHALLENGE SCREEN

@Composable
private fun ChallengeScreen(
    session: SessionRec,
    now: Long,
    onClose: () -> Unit,
    onSuccess: (String) -> Unit,
) {
    val state by BreakerStore.state.collectAsState()
    val site = state.sites.find { it.id == session.siteId }
    var message by remember { mutableStateOf<String?>(null) }

    val doneText = if (session.kind == Kind.DELETE) {
        "Kész. A törlés 24 óra múlva válik véglegessé — addig visszavonhatod."
    } else if (session.pendingPartnerRemoval) {
        "Kész. A megbízott lekerült."
    } else if (session.pendingAppPackage != null) {
        if (session.pendingAppLimit == null) "Kész. Az app-időkorlát lekerült."
        else "Kész. A lazább időkorlát életbe lépett. A futó szünetet az app még kivárja."
    } else if (session.pendingKeywords != null) {
        "Kész. A kulcsszó lekerült — a gépi böngésző már nem tilt vele."
    } else if (session.pendingLockdownWindows != null) {
        "Kész. A zárlat-ablak lazítása életbe lépett."
    } else if (session.pendingFocusEnd != null) {
        "Kész. A munkamenet a kért módon zárult."
    } else {
        "Sikerült! Az oldal ${session.minutes} percre elérhető, utána magától visszazár."
    }

    fun submit(answer: String) {
        try {
            val r = Referee.submitAnswer(session.id, answer, System.currentTimeMillis())
            message = r.message
            if (r.sessionDone) onSuccess(doneText)
        } catch (e: Referee.RefereeException) {
            message = e.message
        }
    }

    fun claim() {
        try {
            val r = Referee.claimDelay(session.id, System.currentTimeMillis())
            message = r.message
            if (r.sessionDone) onSuccess(doneText)
        } catch (e: Referee.RefereeException) {
            message = e.message
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (session.pendingPartnerRemoval) "A megbízott levétele"
                else if (session.pendingAppPackage != null) {
                    val label = state.appLimits.find { it.packageName == session.pendingAppPackage }?.label ?: ""
                    if (session.pendingAppLimit == null) "App-időkorlát levétele: $label" else "App-időkorlát lazítása: $label"
                }
                else if (session.pendingKeywords != null) "Kulcsszó levétele"
                else if (session.pendingLockdownWindows != null) "Zárlat-ablak lazítása"
                else if (session.pendingFocusEnd != null) "Munkamenet leállítása"
                else if (session.kind == Kind.DELETE)
                    "Végleges törlés: ${site?.let { AliasLogic.displayName(it) } ?: ""}"
                else "Feloldás ${session.minutes} percre: ${site?.let { AliasLogic.displayName(it) } ?: ""}",
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
            )
            // Az indok — pont most kell elolvasni, mielőtt a próbákba belefog az ember.
            site?.reason?.let {
                Text("Ezért tiltottad le: „$it”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            }
            // A PONTOS SZÁM NEM MEGY KI. A „2/4. próba” azt üzente: mindjárt
            // kész — és pont ez a lendület viszi át az embert a feloldáson. Ami
            // marad, az mindig igaz, de nem árulja el, hol a vége.
            Text(
                when (ChallengeEngine.remainingHint(session.stepIndex, session.steps.size)) {
                    ChallengeEngine.RemainingHint.MANY -> "Legalább 3 feladat van még hátra"
                    ChallengeEngine.RemainingHint.FEW -> "Van még hátra feladat"
                },
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )

            when (val step = session.steps.getOrNull(session.stepIndex)) {
                is Step.Transcribe -> TranscribeStepUi(step, ::submit)
                is Step.MathChain -> MathStepUi(step, ::submit)
                is Step.Memory -> MemoryStepUi(step, now, ::submit)
                is Step.Reverse -> ReverseStepUi(step, ::submit)
                is Step.Delay -> DelayStepUi(step, now, onClaim = ::claim)
                is Step.Partner -> PartnerStepUi(step, ::submit)
                null -> onClose()
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Text(
                "A feladás nem sorsol könnyebb feladatot: egy órán belül ugyanezeket a " +
                    "próbatípusokat kapod vissza, csak friss tartalommal.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    Referee.abandon(session.id)
                    onClose()
                }) { Text("Feladom — maradjon blokkolva") }
                TextButton(onClick = onClose) { Text("Vissza (a kísérlet megmarad)") }
            }
        }
    }

}

/** paste/autofill guard: large sudden growth clears the field */
private fun guarded(prev: String, next: String, onViolation: () -> Unit): String {
    return if (next.length - prev.length > 12) {
        onViolation()
        prev
    } else next
}

@Composable
private fun TranscribeStepUi(step: Step.Transcribe, onSubmit: (String) -> Unit) {
    var input by rememberSaveable(step.id) { mutableStateOf("") }
    var warn by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Gépeld át pontosan az alábbi szöveget", fontWeight = FontWeight.Bold)
        Text(
            "Karakterre pontosan: kis-/nagybetű, írásjelek, számok. Beilleszteni nem lehet.",
            style = MaterialTheme.typography.bodySmall,
        )
        Card { Text(step.text, Modifier.padding(12.dp)) }
        OutlinedTextField(
            value = input,
            onValueChange = { input = guarded(input, it) { warn = true } },
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
        )
        val prefixOk = step.text.startsWith(input)
        Text(
            when {
                input.isEmpty() -> " "
                prefixOk -> "Eddig hibátlan (${input.length}/${step.text.length})"
                else -> {
                    var i = 0
                    while (i < input.length && i < step.text.length && input[i] == step.text[i]) i++
                    "Eltérés a(z) ${i + 1}. karakternél."
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (input.isNotEmpty() && !prefixOk) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.secondary,
        )
        if (warn) Text("A beillesztés nem játszik — kézzel kell begépelni.", color = MaterialTheme.colorScheme.error)
        Button(onClick = { onSubmit(input) }) { Text("Kész, ellenőrzés") }
    }
}

@Composable
private fun MathStepUi(step: Step.MathChain, onSubmit: (String) -> Unit) {
    var input by rememberSaveable(step.id, step.pos) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A lánc hossza sem megy ki — ugyanaz a lendület, mint a hátralévő lépések száma.
        Text("Fejszámolás-lánc", fontWeight = FontWeight.Bold)
        Text(
            "Hibás válasznál a teljes lánc elölről indul, új feladatokkal. Papírt szabad, számológépet nem érdemes — magadat csapod be.",
            style = MaterialTheme.typography.bodySmall,
        )
        Card {
            Text(
                "${step.problems[step.pos].q} = ?",
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
            )
        }
        OutlinedTextField(
            value = input,
            onValueChange = { v -> input = v.filter { it.isDigit() || it == '-' } },
            placeholder = { Text("Eredmény") },
            singleLine = true,
        )
        Button(onClick = { onSubmit(input); input = "" }) { Text("Ellenőrzés") }
    }
}

@Composable
private fun MemoryStepUi(step: Step.Memory, now: Long, onSubmit: (String) -> Unit) {
    var input by rememberSaveable(step.id) { mutableStateOf("") }
    // Az időzítés szerveroldali (armedAt): az app bezárása/újranyitása nem
    // indítja újra a mutatási fázist, és a bíró a kivárás előtt nem fogad választ.
    // Ha még nincs bélyeg, az elsőt rögzítjük, különben a visszaszámláló
    // másodpercenként újraindulna.
    val armedAt = remember(step.id) { step.armedAt ?: now }
    val showEnd = armedAt + step.showMs
    val waitEnd = showEnd + step.waitMs

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Memória-próba", fontWeight = FontWeight.Bold)
        when {
            now < showEnd -> {
                Text("Jegyezd meg a kódot! Hamarosan végleg eltűnik.", style = MaterialTheme.typography.bodySmall)
                Card {
                    Text(
                        step.code,
                        Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        letterSpacing = 6.sp,
                    )
                }
                Text("Eltűnik: ${fmtRemain(showEnd - now)}", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            now < waitEnd -> {
                Text("Most várni kell — közben ne írd le sehova!", style = MaterialTheme.typography.bodySmall)
                Text("Beírható: ${fmtRemain(waitEnd - now)}", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                Text("Írd be a kódot emlékezetből:", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = guarded(input, it) { } },
                    singleLine = true,
                )
                Button(onClick = { onSubmit(input) }) { Text("Ellenőrzés") }
            }
        }
    }
}

@Composable
private fun ReverseStepUi(step: Step.Reverse, onSubmit: (String) -> Unit) {
    var input by rememberSaveable(step.id) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Gépeld be visszafelé", fontWeight = FontWeight.Bold)
        Text(
            "A teljes mondatot karakterről karakterre fordítva, írásjelekkel és szóközökkel. Példa: „Kis fa.” → „.af siK”",
            style = MaterialTheme.typography.bodySmall,
        )
        Card { Text(step.text, Modifier.padding(12.dp)) }
        OutlinedTextField(
            value = input,
            onValueChange = { input = guarded(input, it) { } },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onSubmit(input) }) { Text("Ellenőrzés") }
    }
}

/**
 * A megbízott lépése: a jelmondatot Ő írja be. Nincs beillesztés-őr, mint a
 * gépelős próbáknál — a jelmondat nem gyakorlat, hanem másvalaki döntése.
 */
@Composable
private fun PartnerStepUi(step: Step.Partner, onSubmit: (String) -> Unit) {
    var input by rememberSaveable(step.id) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Utolsó lépés: ${step.name} jelmondata", fontWeight = FontWeight.Bold)
        Text(
            "Kérd meg a megbízottadat (${step.name}), hogy ő írja be a jelmondatát — ez az ő döntése is. " +
                "Ha a jelmondat nálad van, a párban zárolás csak egy jelszó. Ötször rossz jelmondat után a " +
                "kísérlet elölről kezdődik, minden lépéssel.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("a jelmondat (négy szó)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Button(onClick = { onSubmit(input) }) { Text("Ellenőrzés") }
    }
}

@Composable
private fun DelayStepUi(step: Step.Delay, now: Long, onClaim: () -> Unit) {
    val claimableAt = step.claimableAt ?: return
    val inWindow = now >= claimableAt && now <= claimableAt + step.claimWindowMs
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kötelező várakozás: ${step.minutes} perc", fontWeight = FontWeight.Bold)
        Text(
            "A visszaszámlálás akkor is megy, ha kilépsz az appból. Amikor lejár, 10 perced van átvenni a feloldást — ha lecsúszol róla, az egész kísérlet elölről kezdődik.",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            when {
                now < claimableAt -> "Átvehető: ${fmtRemain(claimableAt - now)} múlva"
                inWindow -> "Átvehető még: ${fmtRemain(claimableAt + step.claimWindowMs - now)}"
                else -> "Az átvételi ablak lejárt."
            },
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(enabled = inWindow, onClick = onClaim) { Text("Feloldás átvétele") }
    }
}

// -------------------------------------------------------------------- fiók

/**
 * Fiók és eszközök közti szinkron.
 *
 * Amit a kártya KIMOND, mert enélkül félreérthető lenne: a blokkolt oldalak és
 * a mért idők titkosítva mennek fel, és a kijelentkezés egyetlen blokkot sem
 * visz el. Az első nélkül a felhasználó abban a hitben lépne be, hogy a
 * listája valahol olvashatóan fekszik; a második nélkül abban a hitben nem
 * merne kilépni.
 */
@Composable
private fun SyncCard(
    state: AppState,
    scope: kotlinx.coroutines.CoroutineScope,
    /**
     * UGYANAZ a címke-tölcsér, mint a saját statisztikáé. Ha a lista rejtve
     * van, a MÁSIK eszköz adata sem nevezheti meg a blokkolt oldalt — enélkül
     * a rejtés pont ott lyukadna ki, ahol senki nem keresi.
     */
    siteLabel: (String) -> String,
) {
    var server by rememberSaveable { mutableStateOf("") }
    var account by rememberSaveable { mutableStateOf("") }
    // A jelszó SZÁNDÉKOSAN nem rememberSaveable: az a mentett példányállapotba
    // kerülne, amit a rendszer lemezre is írhat. Egy elforgatás után újra be kell
    // gépelni — ez a helyes ár.
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var recovery by remember { mutableStateOf<String?>(null) }
    var devices by remember { mutableStateOf<SyncClient.DevicesResult?>(null) }

    /**
     * Minden hálózati művelet háttérszálon; a felület közben letiltva.
     *
     * Nem `run` a neve: az a Kotlin stdlib függvénye, és egy helyi azonos nevű
     * függvény árnyékolná — pont az a fajta csendes zavar, amit egy átnéző nem
     * vesz észre.
     */
    fun background(work: () -> Unit) {
        if (busy) return
        busy = true
        localError = null
        scope.launch(Dispatchers.IO) {
            try {
                work()
            } catch (e: Exception) {
                localError = e.message ?: "Ismeretlen hiba."
            } finally {
                busy = false
            }
        }
    }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Fiók és eszközök")
            val acc = state.sync
            if (acc == null) {
                Text(
                    "Ha ugyanabba a fiókba lépsz be a többi eszközödön is, nem kell mindenhol " +
                        "újra felvenned a listát — és látod a többi eszköz statisztikáját. A " +
                        "blokkolt oldalak és a mért idők titkosítva mennek fel: a kiszolgáló " +
                        "nem látja őket.",
                    style = MaterialTheme.typography.bodySmall,
                )
                // A mező PÁROSÍTÓ KÓDOT is elfogad, nem csak címet. A gépen
                // kiírt öt karaktert begépelni még megteszi az ember; egy
                // IP-címet a legtöbben nem — és pont ott halt meg eddig a
                // szinkron.
                OutlinedTextField(
                    value = server, onValueChange = { server = it },
                    placeholder = { Text("párosító kód a gépről (vagy teljes cím)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = account, onValueChange = { account = it },
                    placeholder = { Text("fiókazonosító") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    placeholder = { Text("jelszó (legalább 10 karakter)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy, onClick = {
                        background {
                            val url = Pairing.resolveServerInput(server)
                                ?: throw SyncClient.SyncException(
                                    "Ez nem tűnik érvényes párosító kódnak vagy címnek. " +
                                        "A kód a gépen, a fiókkártyán áll.",
                                    "BAD_SERVER",
                                )
                            val next = SyncClient.signIn(
                                BreakerStore.state.value, url, account.trim(), password, deviceName(),
                            )
                            BreakerStore.mutate { SyncClient.keepLocal(next, it) }
                            password = ""
                            val r = SyncClient.syncNow(BreakerStore.state.value, System.currentTimeMillis())
                            BreakerStore.mutate { SyncClient.keepLocal(r.state, it, r.folded) }
                        }
                    }) { Text(if (busy) "Belépés…" else "Belépés") }
                    OutlinedButton(enabled = !busy, onClick = {
                        background {
                            val url = Pairing.resolveServerInput(server)
                                ?: throw SyncClient.SyncException(
                                    "Ez nem tűnik érvényes párosító kódnak vagy címnek. " +
                                        "A kód a gépen, a fiókkártyán áll.",
                                    "BAD_SERVER",
                                )
                            val (next, code) = SyncClient.signUp(
                                BreakerStore.state.value, url, account.trim(), password, deviceName(),
                            )
                            BreakerStore.mutate { SyncClient.keepLocal(next, it) }
                            password = ""
                            val r = SyncClient.syncNow(BreakerStore.state.value, System.currentTimeMillis())
                            BreakerStore.mutate { SyncClient.keepLocal(r.state, it, r.folded) }
                            recovery = code
                        }
                    }) { Text("Új fiók") }
                }
                Text(
                    "Kijelentkezni bármikor lehet, és egyetlen blokkot sem visz el — a szinkron nem kibúvó.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("${acc.accountId} — ez az eszköz: ${acc.deviceName}",
                    style = MaterialTheme.typography.bodySmall)
                Text(
                    acc.lastSyncAt?.let { "Legutóbbi szinkron: ${fmtClock(it)}" } ?: "Még nem volt szinkron.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                devices?.let { res ->
                    // Elöl az ÖSSZESÍTETT szám: nem az, hogy mennyi ment el a
                    // gépen és külön mennyi itt, hanem hogy mennyi összesen.
                    // Egy eszköznél nincs mit összesíteni, ott csak zaj lenne.
                    if (res.combined.deviceCount > 1) {
                        DeviceBlock(
                            title = "Mind a(z) ${res.combined.deviceCount} eszköz együtt",
                            todaySeconds = res.combined.todaySeconds,
                            last7Seconds = res.combined.last7Seconds,
                            top = res.combined.top,
                            siteLabel = siteLabel,
                            emphasis = true,
                        )
                    }
                    for (d in res.devices) {
                        DeviceBlock(
                            title = if (d.self) "${d.name} (ez az eszköz)" else d.name,
                            todaySeconds = d.todaySeconds,
                            last7Seconds = d.last7Seconds,
                            top = d.top,
                            siteLabel = siteLabel,
                            emphasis = false,
                        )
                    }
                }
                FlowRowActions(busy = busy,
                    onSync = {
                        background {
                            val r = SyncClient.syncNow(BreakerStore.state.value, System.currentTimeMillis())
                            BreakerStore.mutate { SyncClient.keepLocal(r.state, it, r.folded) }
                        }
                    },
                    onDevices = {
                        background {
                            devices = SyncClient.pullDevices(BreakerStore.state.value, System.currentTimeMillis())
                        }
                    },
                    onSignOut = {
                        // Nincs megerősítés: a kijelentkezés nem visz el semmit.
                        // Egy „biztos?” azt sugallná, hogy veszélyes.
                        BreakerStore.mutate { SyncClient.signOut(it) }
                        devices = null
                    })
            }
            localError?.let { Text(it, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall) }
        }
    }

    // A helyreállító kódot EGYSZER látja, és meg is állítjuk vele: ha a jelszót
    // és ezt is elveszti, a kiszolgáló nem tud segíteni — nem lát bele.
    recovery?.let { code ->
        AlertDialog(
            onDismissRequest = { recovery = null },
            title = { Text("Helyreállító kód") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Írd fel, és tedd el biztos helyre:", style = MaterialTheme.typography.bodySmall)
                    Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(
                        "Ha elfelejted a jelszót, EZ az egyetlen út vissza. A kiszolgáló nem tud " +
                            "segíteni, mert nem látja az adataidat.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { recovery = null }) { Text("Felírtam") } },
        )
    }
}

/**
 * Egy eszköz (vagy az összes együtt) egy blokkban: mai idő, heti idő, és a hét
 * három legtöbb időt vivő célpontja.
 *
 * A címkék a `siteLabel` tölcséren mennek át — a segéd és a kliens NYERS
 * címkét ad, mert nem tudhatják, hogy a felületen épp rejtve van-e a lista.
 */
@Composable
private fun DeviceBlock(
    title: String,
    todaySeconds: Long,
    last7Seconds: Long,
    top: List<SyncClient.TopTarget>,
    siteLabel: (String) -> String,
    emphasis: Boolean,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (emphasis) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "ma ${UsageLogic.formatDuration(todaySeconds.toDouble())} · " +
                    "7 nap ${UsageLogic.formatDuration(last7Seconds.toDouble())}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for (t in top) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    siteLabel(t.label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    UsageLogic.formatDuration(t.seconds.toDouble()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A védjegy: MEGSZAKÍTOTT gyűrű — a kör, ami nem zárul be.
 *
 * Rajzolva, nem emojival. Az emoji minden készüléken és minden Android-verzión
 * máshogy néz ki, és egy márkajel nem függhet a rendszer betűkészletétől —
 * ugyanez a döntés az asztali felületen és az ikonon is.
 */
@Composable
private fun BreakerMark(size: Dp = 22.dp) {
    val color = MaterialTheme.colorScheme.onBackground
    Canvas(Modifier.size(size)) {
        val stroke = this.size.minDimension * 0.135f
        val inset = stroke / 2f
        // A rés FELÜL, 72 fokos. Keskenyebbnél apró méretben összezáródna, és a
        // jel sima karikának látszana.
        drawArc(
            color = color,
            startAngle = -90f + 36f,
            sweepAngle = 288f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(this.size.width - stroke, this.size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * Állapot: halk szöveg + színes pötty.
 *
 * A teljesen színes felirat ugyanakkora hangsúlyt kapott, mint az elsődleges
 * gomb — pedig csak közöl, nem hív cselekvésre. A kettős kódolás megmarad: a
 * jelentést a FELIRAT mondja ki, a szín csak megerősíti.
 */
@Composable
private fun StatusDot(text: String, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(7.dp)) { drawCircle(color) }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Szakaszcím: apró, ritkított, NAGYBETŰS, halk.
 *
 * Eddig ugyanakkora és ugyanolyan sötét volt, mint a tartalom, tehát versenyzett
 * vele. Egy cím dolga az, hogy megnevezze a szakaszt — nem az, hogy elvigye a
 * tekintetet a tartalomról.
 */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowActions(busy: Boolean, onSync: () -> Unit, onDevices: () -> Unit, onSignOut: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = !busy, onClick = onSync) { Text(if (busy) "Szinkron…" else "Szinkronizálás most") }
        OutlinedButton(enabled = !busy, onClick = onDevices) { Text("Eszközök") }
        TextButton(enabled = !busy, onClick = onSignOut) { Text("Kijelentkezés") }
    }
}

/**
 * A futó munkamenet kártyája.
 *
 * A telefonon a munkamenet FEHÉRLISTA, és a DNS-szűrő tényleg érvényesíti: ami
 * nincs a csomagon, arra NXDOMAIN a válasz. Ez erősebb, mint amit a gép tud —
 * és pont ezért kell kimondani, mi történik. Enélkül a felhasználó azt látná,
 * hogy „nem jön be semmi”, és hálózati hibát keresne.
 */
@Composable
private fun FocusRunningCard(state: AppState, now: Long, onError: (String) -> Unit) {
    val run = state.focusRun
    if (run == null || !Focus.isRunning(run, now)) return
    val pack = state.focusPacks.firstOrNull { it.id == run.packId } ?: return
    var extra by remember { mutableStateOf("") }

    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Munkamenet fut")
            Text(pack.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "Még ${Focus.formatRemaining(run.endsAt - now)} — eddig: ${fmtClock(run.endsAt)}" +
                    // Az ablak szerint indult menetnél ezt kimondjuk: aki nem maga
                    // indította, tudja meg, miért fut — és hogy a vége az ablak vége.
                    if (Focus.isWindowRun(run, state.focusPacks)) " · a heti ablak szerint indult" else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            // A HATÁSOS lista: ha közben egy másik csomag heti ablaka is tart, a
            // kettő metszete (`Focus.effectivePack`) — a DNS-szűrő is ezt nézi.
            val eff = Focus.effectivePack(state.focusPacks, run, state.focusLog, now) ?: pack
            val overlays = Focus.dueRecurrences(state.focusPacks, run, state.focusLog, now)
            Text(
                if (eff.allowSites.isNotEmpty()) {
                    "Most csak ez mehet: ${eff.allowSites.joinToString(", ")}. Minden más tiltva."
                } else if (overlays.isNotEmpty()) {
                    "Most semmi nem mehet: a csomagoknak nincs közös oldala — minden tiltva."
                } else {
                    "Ebben a csomagban nincs engedélyezett oldal — minden más tiltva."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            // Egy MÁSIK csomag heti ablaka rárétegződik: nem állítja le a
            // menetet, de amíg tart, ő is szól. Kimondjuk, különben a csomag
            // engedné, a szűrő mégis zárna.
            if (overlays.isNotEmpty()) {
                val one = overlays.size == 1
                Text(
                    "Közben ${if (one) "egy heti ablak is tart" else "heti ablakok is tartanak"}: " +
                        overlays.joinToString(", ") { "${it.pack.name} (${fmtClock(it.endsAt)}-ig)" } +
                        ". Amíg ${if (one) "tart" else "tartanak"}, csak az mehet, amit " +
                        "${if (one) "mindkét" else "mindegyik"} csomag enged.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            // A kivétellista LÉTEZÉSÉT kimondjuk. Egy titkos kivétel rosszabb
            // lenne, mint egy nyílt: a felhasználó előbb-utóbb észreveszi, hogy
            // valami mégis átment, és onnantól semmiben nem hisz.
            Text(
                "Az értesítések, a kapcsolat-ellenőrzés és az óra átmennek — enélkül a " +
                    "telefon nem korlátozott lenne, hanem elromlott. Böngészni egyiken sem lehet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // HOSSZABBÍTANI ingyen van — ez a szigorítás iránya.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (min in listOf(15, 30, 60)) {
                    OutlinedButton(onClick = {
                        runCatching {
                            Referee.changeFocus(run.endsAt + min * 60_000L, System.currentTimeMillis())
                        }.onFailure { onError(it.message ?: "Nem sikerült.") }
                    }) { Text("+$min p") }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = extra,
                    onValueChange = { extra = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("perc") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = {
                    val mins = extra.toIntOrNull()
                    if (mins == null || mins < 1) {
                        onError("Írd be percben, mennyivel hosszabbítanád.")
                    } else {
                        runCatching {
                            Referee.changeFocus(
                                run.endsAt + minOf(mins, Focus.MAX_SESSION_MINUTES) * 60_000L,
                                System.currentTimeMillis(),
                            )
                        }.onFailure { onError(it.message ?: "Nem sikerült.") }
                        extra = ""
                    }
                }) { Text("Hozzáad") }
            }
            // LEÁLLÍTANI próbatétel — ugyanaz, mint egy feloldásnál. A gomb
            // csak elindítja; a munkamenet addig ÉRVÉNYES marad, különben a
            // puszta kérés feloldás lenne.
            TextButton(onClick = {
                runCatching { Referee.changeFocus(null, System.currentTimeMillis()) }
                    .onFailure { onError(it.message ?: "Nem sikerült.") }
            }) { Text("Leállítás…") }
            Text(
                "A leállítás próbatétel — ahogy egy feloldás is. A munkamenet a saját " +
                    "idejéig magától lejár.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A csomagok listája — innen indul egy munkamenet.
 *
 * INDÍTANI ingyen van (ez a szigorítás iránya), LEÁLLÍTANI próbatétel. A
 * hosszat percre pontosan lehet megadni: a gyorsgombok a gyakori eseteket
 * fedik, a mező azt, amikor tudod, hogy negyvenhárom perced van ebédig.
 *
 * A csomagokat a GÉPEN lehet összeállítani — ott látszik a teljes lista, és ott
 * kényelmes gépelni. A telefon indítja és betartatja őket.
 */
@Composable
private fun FocusPacksCard(state: AppState, vpnRunning: Boolean, onError: (String) -> Unit) {
    val now = System.currentTimeMillis()
    if (state.focusPacks.isEmpty()) return
    if (Focus.isRunning(state.focusRun, now)) return

    var minutes by remember { mutableStateOf("") }
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Munkamenet indítása")
            Text(
                "Amíg tart, csak a csomagban felsoroltak jönnek be. Minden más tiltva.",
                style = MaterialTheme.typography.bodySmall,
            )
            // A menetet a DNS-szűrő tartatja be. Ha az nem fut, az indítás
            // CSENDBEN nem csinálna semmit: a felhasználó azt hinné, hogy
            // fókuszban van, közben minden nyitva. Ezt ki kell mondani.
            if (!vpnRunning) {
                Text(
                    "A védelem most nincs bekapcsolva — a munkamenetet a DNS-szűrő tartatja " +
                        "be, tehát addig nem tiltana semmit. Kapcsold be fent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedTextField(
                value = minutes,
                onValueChange = { minutes = it.filter { c -> c.isDigit() }.take(4) },
                label = { Text("Hossz percben (üresen a csomag szokásos hossza)") },
                singleLine = true,
            )
            // Egy csomag heti ablaka rárétegződik a MÁSIK csomag menetére
            // (`Focus.effectivePack`): nem állítja le, de amíg tart, csak a közös
            // mehet — mondjuk ki előre, ne a kilences óra legyen a meglepetés.
            // A következő nyolc órán belüli legkorábbi ablak.
            run {
                val now = System.currentTimeMillis()
                val next = state.focusPacks
                    .mapNotNull { p -> p.recurrence?.let { b -> Focus.nextOccurrence(b, now) }?.let { p to it } }
                    .filter { (_, occ) -> occ.startsAt > now && occ.startsAt - now <= Focus.MAX_SESSION_MINUTES * 60_000L }
                    .minByOrNull { (_, occ) -> occ.startsAt }
                if (next != null) {
                    val (p, occ) = next
                    val clock = java.text.SimpleDateFormat("HH:mm", java.util.Locale("hu")).format(java.util.Date(occ.startsAt))
                    Text(
                        "A(z) ${p.name} heti ablaka $clock-kor indul: egy másik csomag menete ott nem ér véget, " +
                            "de amíg az ablak tart, csak az mehet, amit mindkét csomag enged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for (pack in state.focusPacks) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(pack.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (pack.allowSites.isEmpty()) "nincs engedélyezett oldal"
                            else pack.allowSites.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // A heti ablak a telefonon is látszik: egy csomag, ami
                        // reggel magától indul, ne legyen meglepetés.
                        pack.recurrence?.let { band ->
                            // AZ ABLAK NYOMA: a héten ennyiszer indult magától — dolgozik-e az ablak.
                            val nowMs = System.currentTimeMillis()
                            val winRuns = Focus.windowRunsByPack(state.focusLog, UsageLogic.startOfDay(nowMs) - 6 * 86_400_000L, nowMs)[pack.id] ?: 0
                            Text(
                                "magától indul: ${recurrenceLabel(band)}" + (if (winRuns > 0) " · a héten ${winRuns}× indult magától" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(onClick = {
                        // Üres mező = a csomag szokásos hossza. Így az indítás
                        // egy koppintás marad annak, aki nem akar számolni.
                        val mins = minutes.toIntOrNull() ?: pack.defaultMinutes
                        runCatching { Referee.startFocus(pack.id, mins, System.currentTimeMillis()) }
                            .onFailure { onError(it.message ?: "Nem sikerült elindítani.") }
                        minutes = ""
                    }) { Text("Indítás") }
                }
            }
        }
    }
}

private fun deviceName(): String {
    val model = android.os.Build.MODEL ?: "Telefon"
    return model.take(30)
}

private fun fmtClock(ms: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))

/**
 * „ · az ablak most él (17:00-ig)” vagy „ · legközelebb holnap 09:00” — mint a
 * gépen. Egy ablak, amiről nem tudni, mikor jön, nem megnyugtató, hanem meglepetés.
 */
private fun windowNextLabel(b: ScheduleLogic.Band, now: Long): String {
    val occ = Focus.nextOccurrence(b, now) ?: return ""
    if (occ.startsAt <= now) return " · az ablak most él (${fmtClock(occ.endsAt)}-ig)"
    fun midnight(t: Long): Long = java.util.Calendar.getInstance().apply {
        timeInMillis = t
        set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dayDiff = Math.round((midnight(occ.startsAt) - midnight(now)) / 86_400_000.0).toInt()
    val names = listOf("vasárnap", "hétfő", "kedd", "szerda", "csütörtök", "péntek", "szombat")
    val dow = java.util.Calendar.getInstance().apply { timeInMillis = occ.startsAt }
        .get(java.util.Calendar.DAY_OF_WEEK) - 1
    val day = when (dayDiff) { 0 -> "ma"; 1 -> "holnap"; else -> names[dow] }
    return " · legközelebb $day ${fmtClock(occ.startsAt)}"
}

/** „H–P 09:00–12:00”, „minden nap 22:00–06:00”, „H, Sze, P 18:00–20:00” — mint a gépen. */
private fun recurrenceLabel(b: ScheduleLogic.Band): String {
    val names = listOf("V", "H", "K", "Sze", "Cs", "P", "Szo")
    val days = when {
        b.days.size == 7 -> "minden nap"
        b.days == setOf(1, 2, 3, 4, 5) -> "H–P"
        b.days == setOf(0, 6) -> "Szo–V"
        else -> listOf(1, 2, 3, 4, 5, 6, 0).filter { it in b.days }.joinToString(", ") { names[it] }
    }
    fun hm(min: Int) = "%02d:%02d".format((min % 1440) / 60, min % 60)
    return "$days ${hm(b.startMin)}–${hm(b.endMin)}"
}

/**
 * CSOMAG FELVÉTELE a telefonon: név, engedett oldalak, szokásos hossz — csak
 * felvétel, az nem lazít semmit. Szerkeszteni, törölni, az ablakát cserélni a
 * gépen lehet. Futó menet alatt nincs: a lista akkor befagy. Egy telefon, ahol
 * eddig nem volt csomag, itt kapja az elsőt — csomag nélkül nincs menet.
 */
@Composable
private fun NewFocusPackCard(state: AppState, onError: (String) -> Unit) {
    if (Focus.isRunning(state.focusRun, System.currentTimeMillis())) return
    var name by remember { mutableStateOf("") }
    var sites by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(if (state.focusPacks.isEmpty()) "Első csomag" else "Új csomag")
            Text(
                "Egy csomag megmondja, mi mehet a menet alatt — minden más tiltva. Felvenni itt is lehet; " +
                    "szerkeszteni, törölni és az ablakát cserélni a gépen.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                // A mag plafonjánál áll meg, kódpontban, mint a gépi mező —
                // különben a felvétel csendben levágná, amit a mező még mutatott.
                value = name, onValueChange = { name = TextLogic.takeCodePoints(it, Focus.MAX_PACK_NAME) },
                label = { Text("Név (pl. Nyelvtanulás)") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sites, onValueChange = { sites = it },
                label = { Text("Engedett oldalak, vesszővel (üresen minden tiltva)") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = minutes, onValueChange = { minutes = it.filter { c -> c.isDigit() } },
                label = { Text("Szokásos hossz percben (üresen 25)") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                runCatching { Referee.addFocusPack(name, sites.split(',', ' ', '\n'), minutes.toIntOrNull() ?: 25) }
                    .onSuccess { name = ""; sites = ""; minutes = "" }
                    .onFailure { onError(it.message ?: "Nem sikerült felvenni a csomagot.") }
            }) { Text("Csomag felvétele") }
        }
    }
}
