package hu.breaker.app.core

import android.content.Context
import android.content.SharedPreferences
import hu.breaker.app.core.ChallengeEngine.Kind
import hu.breaker.app.core.ChallengeEngine.Step
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Site(
    val id: String,
    val domain: String,
    val hostnames: List<String>,
    val addedAt: Long,
    val pauseUntil: Long?,
    val pendingDeleteAt: Long?,
    /** optional weekly schedule; null = always blocked */
    val schedule: ScheduleLogic.Schedule? = null,
    /** napi aktív-idő keret másodpercben; null = nincs keret */
    val dailyLimitSeconds: Long? = null,
    /** adag-szabály: ennyi használat után… (mp; csak a szünettel együtt értelmes) */
    val burstSeconds: Long? = null,
    /** …ennyi szünet (mp). A számláló nem itt él — az eszköz-helyi (AppState.bursts). */
    val cooldownSeconds: Long? = null,
    /** fedőnév: ha van, a felület ezt írja ki a cím helyett (AliasLogic) */
    val alias: String? = null,
    /** indok: miért tiltottad — a soron és a próbatétel-lapon emlékeztet */
    val reason: String? = null,
    /**
     * Részleges szabályok: az oldal egy-egy darabja (pl. `/@valaki`).
     *
     * ANDROIDON EZEKET SEMMI NEM ÉRVÉNYESÍTI — a Chrome-nak telefonon nincs
     * bővítmény-rendszere, a DNS-motor pedig a hosztnévnél tovább nem lát.
     * Tárolni és szinkronizálni MÉGIS kell őket, mert enélkül a telefon minden
     * szinkron-körben LETÖRÖLNÉ a gépen felvett szabályokat: ami átmegy egy
     * kliensen, ami nem ismeri a mezőt, abból eltűnik. Lásd
     * docs/feature-partial-block.md.
     */
    val rules: List<UrlRules.UrlRule>? = null,

    // --- szinkron (lásd SyncMerge) ---
    /** hányszor változott érdemben ez a rekord; ez dönt az összefésülésnél */
    val rev: Int = 0,
    /** mikor változott utoljára (ms) */
    val updatedAt: Long = 0,
    /** melyik eszközön — a döntetlen eltörésére */
    val updatedBy: String = "",
    /** a szinkron-mezők lenyomata a legutóbbi léptetéskor */
    val revFp: String? = null,
    /**
     * A hosztnevek jelei (név → az a rev, amelyik felvette vagy levette) — a
     * telefon nem ír ilyet, de HORDOZZA: enélkül egy telefonos szerkesztés
     * letörölné a gépen kifizetett levétel nyomát. Lásd SyncMerge.
     */
    val hostnameMarks: Map<String, Int>? = null,
    /** A szabálylista jele — a telefon nem ír ilyet, hordozza. Lásd SyncMerge. */
    val rulesRev: Int? = null,
    /**
     * A szabályok jelei (szabály-kulcs → az a rev, amelyik felvette vagy
     * levette; a levett szabály jele sírkő). A bíró írja a felvételnél és a
     * kifizetett levételnél (Referee), a többit hordozza. Lásd SyncMerge.
     */
    val ruleMarks: Map<String, Int>? = null,
    /**
     * A KIFIZETETT LAZÍTÁSOK száma mezőnként: a törlés kérése, a menetrend, a
     * napi keret és az adag-szabály lazítása. A bíró írja, a próbatétel
     * teljesítésekor (Referee) — máshol semmi. A fésülés mezőnként ebből dönt
     * (SyncMerge.mergeSite).
     */
    val deleteLoosens: Int? = null,
    val scheduleLoosens: Int? = null,
    val limitLoosens: Int? = null,
    val burstLoosens: Int? = null,
    /**
     * A végigment törlés jele: annak a kérésnek a számlálója, amelyik
     * végigment (SyncMerge.isGone). A sírkövön áll (AppState.goneSites); élő
     * rekordon csak akkor, ha a fésülés hozta, és itt még nem esedékes.
     */
    val goneLoosens: Int? = null,
)

data class SessionRec(
    val id: String,
    val kind: Kind,
    val siteId: String,
    val minutes: Int?,
    val steps: List<Step>,
    val stepIndex: Int,
    val createdAt: Long,
    /** when set, finishing applies this schedule instead of pausing (gated loosening) */
    val pendingSchedule: ScheduleLogic.Schedule? = null,
    /** when set, finishing applies this daily budget instead of pausing;
     *  a -1 érték azt jelenti: „vedd le a keretet” (mindkettő kapuzott lazítás) */
    val pendingLimit: Long? = null,
    /** -1 az adagon = „vedd le a szabályt”; egyébként a beállítandó pár (mp) */
    val pendingBurst: Long? = null,
    val pendingCooldown: Long? = null,
    /** ha van, a teljesítés EZT a részleges szabályt veszi le (kapuzott lazítás) */
    val pendingRuleRemoval: UrlRules.UrlRule? = null,
    /**
     * Ha van, a teljesítés a MUNKAMENET végét tolja el — vagy leállítja.
     *
     * A -1 azt jelenti: „állítsd le most”. A nulla nem lenne jó jelölés, mert az
     * érvényes időpont. A munkamenet nem egy OLDALHOZ tartozik, hanem az egész
     * készülékhez, ezért a teljesítés ezt az ágat az oldal-keresés ELŐTT nézi.
     */
    val pendingFocusEnd: Long? = null,
    /**
     * Ha van, a teljesítés a zárlat-ablakok listáját cseréli erre (lazítás:
     * levétel vagy szűkítés). Nem oldalhoz tartozik, hanem az egész készülékhez.
     */
    val pendingLockdownWindows: List<LockdownLogic.LockdownWindow>? = null,
    /**
     * Ha van, a teljesítés a kulcsszó-listát cseréli erre (lazítás: levétel).
     * Nem oldalhoz tartozik, hanem a fiók minden gépéhez — a gépi böngésző
     * tilt vele; a közben felvett szó ide is bekerül (a felvétel ingyen).
     */
    val pendingKeywords: List<String>? = null,
    /** ha igaz, a teljesítés a MEGBÍZOTTAT veszi le — a terv végén az ő jelmondatával */
    val pendingPartnerRemoval: Boolean = false,
    /**
     * Ha van, a teljesítés ennek az APPNAK a korlátját írja át — a
     * [pendingAppLimit]-re, vagy ha az null, leveszi. Két mező, mert a levétel
     * és a „nincs ilyen kérés” nem ugyanaz.
     */
    val pendingAppPackage: String? = null,
    val pendingAppLimit: AppLimitLogic.AppLimit? = null,
    /** hányszor volt rossz a jelmondat ebben a kísérletben — a plafonnál a kísérlet elszáll */
    val partnerTries: Int = 0,
)

/**
 * What an abandoned attempt leaves behind, so restarting cannot re-roll it.
 *
 * Kept PER SITE: with a single shared slot, starting and cancelling an attempt
 * on any other site (or the delete flow on the same one) would evict the debt
 * and hand back a fresh draw — the re-roll again, one step removed.
 */
data class AbandonRec(
    val siteId: String,
    val kind: Kind,
    val comboKey: String,
    val at: Long,
)

/** Egy nap betelés-darabszáma (helyi naptári nap). */
data class BurstTrip(val day: String, val count: Int)

data class AppState(
    val protectionOn: Boolean = false,
    val sites: List<Site> = emptyList(),
    /**
     * A végigment, kifizetett törlések SÍRKÖVEI (legfeljebb
     * SyncMerge.MAX_GONE_SITES). Nem tiltanak semmit; a szinkron viszi őket,
     * hogy egy régi eszköz rekordja ne támassza fel az oldalt, és a fiókban
     * maradt rekord ne jöjjön vissza minden körben. A bíró írja, a törlés
     * végrehajtásakor (Referee.tick).
     */
    val goneSites: List<Site> = emptyList(),
    val unlockLog: List<Long> = emptyList(),
    val lastCombo: String? = null,
    val session: SessionRec? = null,
    /** attempts given up on, per site; see ChallengeEngine.REROLL_COOLDOWN_MS */
    val abandons: List<AbandonRec> = emptyList(),
    /**
     * A FÉLBEMARADT kísérletek ideje (epoch ms), harminc napig — feladva,
     * lejárva, lecsúszva, elszállva, újraindítva. A visszatekintés ebből
     * mondja, hányszor indult el a lazítás, és maradt félbe; a feloldások
     * párja (`unlockLog`).
     */
    val droppedAttempts: List<Long> = emptyList(),
    /**
     * A szűrő megakadásai naponként (ÉÉÉÉ-HH-NN → szám): hányszor állította
     * meg a DNS-szűrő a telefont. A szolgáltatás könyveli, a statisztika és a
     * heti mondat mondja; a fiókba nem megy. Lásd core/FilterHits.kt.
     */
    val filterHits: Map<String, Int> = emptyMap(),
    /** a szűrő megakadásai óránként: nap → 24 rekesz — mikor jár a kéz magától; lásd core/FilterHits.kt */
    val filterHitHours: Map<String, List<Int>> = emptyMap(),
    /** a szűrő megakadásai oldalanként: nap → (a lista tétele → szám) — melyik oldal akaszt meg a legtöbbször */
    val filterHitHosts: Map<String, Map<String, Int>> = emptyMap(),
    /** a szűrő megakadásai okonként: nap → (lista | kulcsszó → szám) — melyik szabály dolgozik */
    val filterHitReasons: Map<String, Map<String, Int>> = emptyMap(),
    /** a szűrő megakadásai kulcsszavanként: nap → (a fogó szó → szám) — melyik kulcsszó dolgozik */
    val filterHitKeywords: Map<String, Map<String, Int>> = emptyMap(),
    /** active-time tracking history (never leaves the device) */
    val usage: UsageLogic.UsageState = UsageLogic.UsageState(),
    /**
     * Mikor rögzítettünk UTOLJÁRA mért időt.
     *
     * A statisztikán a nulla önmagában NÉMA: nem lehet megmondani belőle, hogy
     * tényleg nem használtad a telefont, vagy hogy a mérés hasalt el. Ez a
     * mező teszi különbséggé a kettőt. Helyi diagnosztika, nem adat — a
     * szinkronizált mérés-blobban szándékosan nincs benne, mert a MÁSIK
     * eszközödnek semmit nem mondana arról, hogy itt mikor mértünk.
     */
    val usageLastSampleAt: Long? = null,
    /**
     * Melyik hétről szólt már a hétfő reggeli visszatekintés (a hétfő dátuma).
     *
     * Helyi könyvelés, mint a gépen a felület tára: egy hétről egyszer,
     * eszközönként — a szinkronra szándékosan nem megy, mert a másik eszköz
     * hetéről semmit nem mondana. Lásd core/Digest.kt.
     */
    val digestWeekKey: String? = null,
    /**
     * A heti napló: a visszatekintés mondatai hetenként, a legfrissebb elöl,
     * fél évig. Helyi, mint a hét kulcsa. Lásd core/Digest.kt.
     */
    val digestLog: List<DigestLogic.Entry> = emptyList(),
    /**
     * Rejtve induljon-e a blokkolt oldalak listája.
     *
     * Beállítás, nem pillanatnyi állapot: a felület minden indításkor rejtve
     * kezdi, és csak a munkamenetre nyitható meg. Így az app megnyitása
     * önmagában nem szembesít azzal, mi van blokkolva.
     */
    val hideSiteList: Boolean = false,
    /** Ha nem kéred, csendben marad: az értesítés a sokadik megakadásnál és a csúcs-óra előtt kikapcsolva. Helyi. */
    val quietSuggestions: Boolean = false,
    /**
     * A titkosított DNS NYOMA: a legutóbb kérdezett ismert DoH/DoT-kiszolgáló
     * neve és ideje (a szűrő írja), és a nevek, amelyekre a felhasználó már
     * azt mondta: értem (DohHosts.MAX_DISMISSED). Helyi — a másik eszköznek
     * semmit nem mondana. Lásd core/DohHosts.kt.
     */
    val dohSeenHost: String? = null,
    val dohSeenAt: Long? = null,
    val dohDismissedHosts: List<String> = emptyList(),
    /** fiók a szinkronhoz; null = nincs bejelentkezve */
    val sync: SyncAccount? = null,
    /**
     * A többi eszköz mai összegzése — ebből lesz a KÖZÖS napi keret.
     *
     * Azért van elmentve, és nem csak a memóriában: ha az appot kilövik, vagy a
     * szinkron épp nem érhető el, a délelőtt a gépen elhasznált keret ne
     * induljon újra nulláról. Elavulni nem tud, mert minden sor a saját napját
     * hozza — éjfélkor magától kiürül.
     */
    val sharedToday: LimitLogic.SharedToday? = null,
    /**
     * Adag-számlálók oldalanként (kulcs: site id) — EZEN a készüléken.
     *
     * Szándékosan nem a Site rekordon és nem a dróton: a szinkron tízperces
     * körökben jár, egy kétperces adaghoz az túl lassú. Lásd core/Burst.kt.
     */
    val bursts: Map<String, BurstLogic.State> = emptyMap(),
    /**
     * Hányszor telt be MA az adag, oldalanként — a felületnek szól: azt
     * mutatja meg, hogy a szabály tényleg dolgozik. Napfordulón tiszta lap.
     */
    val burstTrips: Map<String, BurstTrip> = emptyMap(),
    /** A BETELÉSEK KÖNYVE: oldal → nap → darab, hét napig — a hét összegét a felület mondja. */
    val burstTripLog: Map<String, Map<String, Int>> = emptyMap(),
    /** App-időkorlátok — csak EZEN a készüléken, a szinkronba nem mennek (core/AppLimits.kt). */
    val appLimits: List<AppLimitLogic.AppLimit> = emptyList(),
    /** Az app-korlátok számlálói (kulcs: csomagnév). */
    val appCounters: Map<String, BurstLogic.State> = emptyMap(),
    /** Melyik óraállás szerint íródtak a számlálók — ebből látszik az átállítás. */
    val appClock: AppLimitLogic.Clock? = null,
    /**
     * Munkamenet-csomagok: „most csak EZ mehet”.
     *
     * A blokklista feketelista, ez FEHÉRLISTA. A telefonon ez erősebb, mint a
     * gépen: a szűrő minden névfeloldást lát. Lásd core/Focus.kt.
     */
    val focusPacks: List<Focus.FocusPack> = emptyList(),
    /** a FUTÓ munkamenet, ha van — a fiók egészére szól, nem eszközönként */
    val focusRun: Focus.FocusRun? = null,
    /**
     * A LEZÁRULT menetek naplója — ebből lesz a statisztika.
     *
     * A telefonon ugyanúgy kell, mint a gépen: a menetet MÁR itt is lehet
     * indítani és leállítani, tehát ha csak a gép naplózna, a telefonon
     * lefutott menetek nem léteznének.
     */
    val focusLog: List<Focus.FocusLogEntry> = emptyList(),
    /** a munkamenet szinkron-számlálója; lásd shared/sync/focus-merge.ts */
    val focusRev: Long = 0,
    val focusUpdatedAt: Long = 0,
    val focusUpdatedBy: String? = null,
    /** a lenyomat, amiből kiderül, hogy változott-e (lásd SyncRevisions) */
    val focusRevFp: String? = null,
    /**
     * A csomagok jelei (azonosító → az a blob-rev, amelyik felvette,
     * szerkesztette vagy törölte) — a gép írja, a telefon HORDOZZA, hogy a
     * gépen felvett ablak ne tűnjön el egy versenyben; és a saját
     * csomag-szerkesztésénél (ablak a csúcs-órára) a telefon is írja, a
     * léptetésben. Lásd FocusSync és SyncRevisions.
     */
    val focusPackMarks: Map<String, Int>? = null,
    /**
     * A csomagok KIFIZETETT ABLAK-LAZÍTÁSAI (azonosító → hányszor szűkítették
     * vagy vették le az ablakát próbatétellel). A gép bírója írja; a telefon
     * HORDOZZA és fésüli — a fésülés csomagonként ebből dönt (FocusSync).
     */
    val focusPackLoosens: Map<String, Int>? = null,
    /**
     * A csomagok SAJÁT JELE (a győztes osztály saját jele), csak ahol kisebb a
     * közös jelnél. A fésülés írja; a saját csomag-szerkesztés törli
     * (SyncRevisions) — annál a saját jel maga a közös. Lásd FocusSync.
     */
    val focusPackOwnMarks: Map<String, Int>? = null,
    /**
     * A csomagok lenyomata az utolsó léptetéskor (azonosító → kivonat) — ebből
     * derül ki csomagonként, kell-e új jel. Helyi, nem utazik. Lásd SyncRevisions.
     */
    val focusRevPacks: Map<String, String>? = null,
    /**
     * Miért nem sikerült a munkamenet szinkronja — vagy null, ha sikerült.
     *
     * NEM MENTJÜK a lemezre: átmeneti állapot, a következő kör újraszámolja.
     * Egy régi mentésből visszatöltött hibaüzenet olyasmiről szólna, ami már
     * nincs. (A mentés itt kézzel felsorolt mezőkből épül, ezért elég nem
     * felvenni; iPhone-on az `AppState` `Codable`-ja mindent elment, ott ez
     * nem megy — lásd az ottani megjegyzést.)
     */
    val focusSyncError: String? = null,
    /**
     * ZÁRLAT: eddig az időpontig SEMMILYEN lazítás nem indítható.
     *
     * Nem oldalanként, hanem az egész készülékre — a zárlat nem egy oldal
     * ügye, hanem egy döntés arról, hogy most nem tárgyalunk. Null = nincs
     * zárlat. A munkamenet blobján szinkronizál (későbbi vég nyer), tehát a
     * gépen indított zárlat ide is megérkezik. Lásd core/Lockdown.kt.
     */
    val lockdown: LockdownLogic.Lockdown? = null,
    /**
     * ZÁRLAT-ABLAKOK: heti sávok, amikben a zárlat MAGÁTÓL él — a kör az ablak
     * végéig szóló zárlatot ír a [lockdown] mezőbe. A telefon hordozza, fésüli
     * és érvényesíti; szerkeszteni a gépen lehet. A munkamenet blobján
     * szinkronizál, a jelével együtt. Lásd core/Lockdown.kt.
     */
    val lockdownWindows: List<LockdownLogic.LockdownWindow> = emptyList(),
    /** Az ablak-lista egészének JELE (SyncRevisions) — csak a régi kliensek miatt utazik. */
    val lockdownWindowsRev: Int? = null,
    /** Az ablak-lista kulcsa az utolsó léptetéskor — ebből derül ki, kell-e új jel, és mi került be vagy ki. */
    val focusRevWindows: String? = null,
    /** Az ablak-jelek: tartalmi kulcs → a blob rev-je, amelyik az ilyen ablakot utoljára felvette vagy levette. */
    val lockdownWindowMarks: Map<String, Int>? = null,
    /**
     * KULCSSZÓ-SZABÁLYOK: bármely oldalon, ha a cím tartalmazza. A gépi
     * böngésző-bővítmény érvényesíti; a telefon hordozza és fésüli, hogy a
     * lista minden gépen ugyanaz legyen. A munkamenet blobján utazik, a
     * jelével. Lásd core/Keywords.kt.
     */
    val keywords: List<String> = emptyList(),
    /** A kulcsszó-lista JELE: a blob rev-je, amelyik utoljára változtatta (SyncRevisions) — csak a régi klienseknek. */
    val keywordsRev: Int? = null,
    /** A kulcsszó-lista kulcsa az utolsó léptetéskor — ebből derül ki, kell-e új jel. */
    val focusRevKeywords: String? = null,
    /**
     * KULCSSZAVANKÉNT a jelek: kulcsszó → a blob rev-je, amelyik utoljára
     * felvette vagy levette (SyncRevisions). A fésülés ezekből dönt.
     */
    val keywordMarks: Map<String, Int>? = null,
    /** A kulcsszó-lista az utolsó léptetéskor — ebből látszik, mi került be és mi ki. */
    val focusRevKeywordList: List<String>? = null,
    /**
     * PÁRBAN ZÁROLÁS: a megbízott lenyomata, ha van. Amíg van, minden lazító
     * próbatétel utolsó lépése az ő jelmondata. A munkamenet blobján utazik, a
     * jelével. Lásd core/Partner.kt.
     */
    val partner: PartnerLogic.PartnerLock? = null,
    /** a jele: a blob rev-je, amelyik utoljára változtatta — csak a régi kliensek miatt utazik */
    val partnerRev: Int? = null,
    /** A fő mellett élő TÁRS-megbízottak — a lazítás végén mindegyik jelmondata kell. */
    val partnerCo: List<PartnerLogic.PartnerLock> = emptyList(),
    /** A levett megbízottak nyoma — csak a jelmondatos levétel írja. */
    val partnersGone: List<PartnerLogic.PartnerGone> = emptyList(),
    /** a megbízott kulcsa az utolsó léptetéskor — ebből derül ki, kell-e új jel */
    val focusRevPartner: String? = null,
    /** A rejtés jele (a focus-blob rev-je, amelyik utoljára be- vagy kikapcsolta) és a lenyomat-kulcsa. */
    val hideSiteListRev: Int? = null,
    val focusRevHide: String? = null,
)

/**
 * Fiók a szinkronhoz.
 *
 * Az `dataKey` az app SAJÁT, privát tárában marad (SharedPreferences, csak
 * ennek az appnak olvasható). A végpontok közti titkosítás a KISZOLGÁLÓ ellen
 * véd, nem a saját készüléked ellen.
 */
data class SyncAccount(
    val serverUrl: String,
    val accountId: String,
    val deviceId: String,
    val authKey: String,
    /** az adatkulcs base64-ben */
    val dataKey: String,
    val deviceName: String,
    val lastSyncAt: Long? = null,
    val lastError: String? = null,
)

/**
 * Single source of truth, persisted to app-private SharedPreferences as JSON.
 * The VPN service and the UI both observe [state].
 */
object BreakerStore {

    private const val PREFS = "breaker_state"
    private const val KEY = "state_json"
    private const val LAST_TICK_KEY = "last_tick_at"

    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> get() = _state

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY, null)?.let { raw ->
            runCatching { _state.value = fromJson(JSONObject(raw)) }
        }
    }

    @Synchronized
    fun mutate(fn: (AppState) -> AppState) {
        // EGYETLEN fogópont a szinkron verziószámaihoz. Kézzel vezetni
        // reménytelen lenne: tucatnyi helyen módosul egy rekord (szünet,
        // menetrend, keret, fedőnév, törlés indítása és visszavonása), és elég
        // egyetlen kihagyott hely ahhoz, hogy egy változás SOSE menjen át a
        // másik eszközre — vagy fordítva, hogy egy régi állapot felülírja az
        // újat.
        val next = SyncRevisions.bump(fn(_state.value), System.currentTimeMillis())
        _state.value = next
        prefs.edit().putString(KEY, toJson(next).toString()).apply()
    }

    /**
     * Az utolsó karbantartó kör ideje — LEMEZEN, az állapoton KÍVÜL.
     *
     * Miért nem memóriában (eddig ott volt): az app kilövése után az első kör
     * csak ÚJ alapvonalat vett fel, tehát a folyamat leállítása + az óra
     * előreállítása INGYEN rövidítette a várakozást és a törlés türelmi idejét.
     * A gépen ez a szám mindig a mentett állapotban volt; itt most már szintén
     * túléli az újraindítást.
     *
     * Miért nem az AppState-ben: minden mentés a szinkron verziószámain megy
     * át, ez a szám viszont helyi és másodpercenként változik — a fiókra
     * semmi köze, és minden körben feltöltést indítana.
     */
    fun loadLastTick(): Long {
        if (!::prefs.isInitialized) return 0L
        return prefs.getString(LAST_TICK_KEY, null)?.toLongOrNull() ?: 0L
    }

    fun saveLastTick(now: Long) {
        if (!::prefs.isInitialized) return
        prefs.edit().putString(LAST_TICK_KEY, now.toString()).apply()
    }

    fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(12)}"

    /** hostnames that must be blocked right now (pause + schedule + napi keret) */
    fun blockedHostnamesNow(now: Long): Set<String> {
        val state = _state.value
        val out = mutableSetOf<String>()
        for (site in state.sites) {
            if (LimitLogic.isBlockedNowWithLimit(site, state.usage, now, state.sharedToday,
                    state.bursts[site.id])) out.addAll(site.hostnames)
        }
        return out
    }

    /**
     * A FUTÓ munkamenet HATÁSOS csomagja, ha van — a DNS-szűrő ebből dolgozik:
     * a menet csomagja, metszve a közben tartó MÁS heti ablakokkal
     * (`Focus.effectivePack`). Az ablak nem állítja le a menetet, de amíg
     * tart, ő is szól.
     *
     * Ha a futás csomagja nincs meg, nem tippelünk: a fehérlista TARTALMA nem
     * az a dolog, amit kitalálni szabad. Ilyenkor `null` jön vissza, tehát a
     * szűrő úgy dönt, mintha nem futna semmi — a blokklista marad. Ez a
     * biztonságos irány: kevesebb kárt okoz, mint mindent eltiltani egy
     * hiányzó rekord miatt.
     */
    fun runningFocusPack(now: Long): Focus.FocusPack? {
        val state = _state.value
        return Focus.effectivePack(state.focusPacks, state.focusRun, state.focusLog, now)
    }

    /** A futó menet maga, ha tényleg fut. */
    fun runningFocus(now: Long): Focus.FocusRun? {
        val run = _state.value.focusRun ?: return null
        return if (Focus.isRunning(run, now)) run else null
    }

    /**
     * A MOST hűtés alatt álló oldalak, a hűtésük végével — a leghamarabb
     * nyíló elöl.
     *
     * A telefonon a betelt adagnak nincs tiltó lapja: a DNS-válasz elmarad, a
     * böngésző hálózati hibát mutat. Az egyetlen hely, ahol a felhasználó
     * megnézheti, mi történt, a tartós értesítés — az ebből a listából beszél.
     */
    fun coolingSites(now: Long): List<Pair<Site, Long>> {
        val state = _state.value
        return state.sites
            .mapNotNull { site ->
                val b = state.bursts[site.id] ?: return@mapNotNull null
                if (BurstLogic.isCoolingDown(b, now)) site to b.cooldownUntil else null
            }
            .sortedBy { it.second }
    }

    /**
     * A fiókkiszolgáló hosztneve, ha van fiók.
     *
     * A szűrőnek azért kell, mert a munkamenet alatt sem tilthatjuk el: enélkül
     * a telefon nem látná, ha egy MÁSIK eszközön leállítod a menetet.
     */
    fun syncHost(): String? {
        val url = _state.value.sync?.serverUrl ?: return null
        return try {
            java.net.URI(url).host
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------- JSON i/o

    private fun usageToJson(u: UsageLogic.UsageState): JSONObject = JSONObject().apply {
        put("enabled", u.enabled)
        put("days", JSONArray(u.days.map { d ->
            JSONObject().apply {
                put("day", d.day)
                put("seconds", JSONObject().apply { for ((k, v) in d.seconds) put(k, v) })
            }
        }))
        put("labels", JSONObject().apply { for ((k, v) in u.labels) put(k, v) })
    }

    private fun usageFromJson(o: JSONObject): UsageLogic.UsageState {
        // Per-record tolerance, like the rest of fromJson: statistics are the
        // least important thing in this file, and a single malformed day must
        // not be able to take the blocklist down with it.
        val days = mutableListOf<UsageLogic.UsageDay>()
        o.optJSONArray("days")?.let { arr ->
            for (i in 0 until arr.length()) {
                runCatching {
                    val d = arr.getJSONObject(i)
                    val secs = mutableMapOf<String, Double>()
                    val so = d.getJSONObject("seconds")
                    for (k in so.keys()) secs[k] = so.getDouble(k)
                    days.add(UsageLogic.UsageDay(d.getString("day"), secs))
                }
            }
        }
        val labels = mutableMapOf<String, String>()
        o.optJSONObject("labels")?.let { lo ->
            for (k in lo.keys()) runCatching { labels[k] = lo.getString(k) }
        }
        return UsageLogic.UsageState(days, labels, o.optBoolean("enabled", true))
    }

    private fun scheduleToJson(sch: ScheduleLogic.Schedule): JSONObject = JSONObject().apply {
        put("mode", sch.mode.name)
        put("bands", JSONArray(sch.bands.map { b ->
            JSONObject().apply {
                put("days", JSONArray(b.days.toList()))
                put("startMin", b.startMin); put("endMin", b.endMin)
            }
        }))
    }

    /**
     * Részleges szabályok visszaolvasása.
     *
     * A HIÁNYZÓ kulcs `null`-t ad, nem üres listát: a kettő mást jelent (lásd
     * SyncMerge.mergeRules). Minden szabály ugyanazon a magon megy át, mint a
     * kézzel beírt — így egy kézzel szerkesztett állapotfájlból sem kerülhet be
     * olyan alak, amit egyébként sosem fogadnánk el.
     */
    private fun rulesFromJson(s: JSONObject): List<UrlRules.UrlRule>? {
        if (s.isNull("rules")) return null
        val arr = s.optJSONArray("rules") ?: return null
        val out = ArrayList<UrlRules.UrlRule>()
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            val norm = UrlRules.normalizeRule(r.optString("host") + r.optString("path")) ?: continue
            if (out.any { UrlRules.sameRule(it, norm) }) continue
            if (out.size >= UrlRules.MAX_RULES_PER_SITE) break
            out.add(norm)
        }
        return out
    }

    private fun scheduleFromJson(o: JSONObject): ScheduleLogic.Schedule {
        // Unknown mode -> ALWAYS, never an exception. valueOf() throws on a mode
        // this build does not know (state written by a newer version, then a
        // downgrade), and the whole load is wrapped in runCatching: one unknown
        // string would silently reset the app to "nothing is blocked". Falling
        // back to always-blocked keeps the failure on the safe side.
        val mode = runCatching { ScheduleLogic.Mode.valueOf(o.getString("mode")) }
            .getOrDefault(ScheduleLogic.Mode.ALWAYS)
        val bandsArr = o.optJSONArray("bands")
        val bands = if (bandsArr == null) emptyList() else (0 until bandsArr.length()).map { i ->
            val bo = bandsArr.getJSONObject(i)
            val daysArr = bo.getJSONArray("days")
            ScheduleLogic.Band(
                days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet(),
                startMin = bo.getInt("startMin"), endMin = bo.getInt("endMin"),
            )
        }
        return ScheduleLogic.Schedule(mode, bands)
    }

    /** Egy oldal-rekord a tárolt állapotban — a tiltólista és a sírkövek ugyanígy. */
    private fun siteToJson(site: Site): JSONObject = JSONObject().apply {

        put("id", site.id); put("domain", site.domain)
        put("hostnames", JSONArray(site.hostnames))
        put("addedAt", site.addedAt)
        put("pauseUntil", site.pauseUntil ?: JSONObject.NULL)
        put("pendingDeleteAt", site.pendingDeleteAt ?: JSONObject.NULL)
        put("schedule", site.schedule?.let { scheduleToJson(it) } ?: JSONObject.NULL)
        put("dailyLimitSeconds", site.dailyLimitSeconds ?: JSONObject.NULL)
        put("burstSeconds", site.burstSeconds ?: JSONObject.NULL)
        put("cooldownSeconds", site.cooldownSeconds ?: JSONObject.NULL)
        put("alias", site.alias ?: JSONObject.NULL)
        put("reason", site.reason ?: JSONObject.NULL)
        // A hiányzó kulcs és az üres tömb KÉT KÜLÖNBÖZŐ dolog: az első
        // azt jelenti, hogy nincs tudomásunk szabályokról, a második
        // azt, hogy voltak és levették. Lásd SyncMerge.mergeRules.
        put("rules", site.rules?.let { rs ->
            JSONArray(rs.map { r ->
                JSONObject().apply { put("host", r.host); put("path", r.path) }
            })
        } ?: JSONObject.NULL)
        put("rev", site.rev)
        put("updatedAt", site.updatedAt)
        put("updatedBy", site.updatedBy)
        put("revFp", site.revFp ?: JSONObject.NULL)
        put("hostnameMarks", site.hostnameMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("rulesRev", site.rulesRev ?: JSONObject.NULL)
        put("ruleMarks", site.ruleMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("deleteLoosens", site.deleteLoosens ?: JSONObject.NULL)
        put("scheduleLoosens", site.scheduleLoosens ?: JSONObject.NULL)
        put("limitLoosens", site.limitLoosens ?: JSONObject.NULL)
        put("burstLoosens", site.burstLoosens ?: JSONObject.NULL)
        put("goneLoosens", site.goneLoosens ?: JSONObject.NULL)
    }

    private fun toJson(s: AppState): JSONObject = JSONObject().apply {
        put("protectionOn", s.protectionOn)
        put("hideSiteList", s.hideSiteList)
        put("quietSuggestions", s.quietSuggestions)
        put("dohSeenHost", s.dohSeenHost ?: JSONObject.NULL)
        put("dohSeenAt", s.dohSeenAt ?: JSONObject.NULL)
        put("dohDismissedHosts", JSONArray(s.dohDismissedHosts))
        // A zárlat a lemezre is megy: egy újraindítás nem oldhatja fel azt,
        // aminek szándékosan nincs visszaútja.
        put("lockdown", s.lockdown?.let { l ->
            JSONObject().apply { put("startedAt", l.startedAt); put("until", l.until) }
        } ?: JSONObject.NULL)
        // Az ablakok is a lemezre mennek — blokkolási döntés függ tőlük: az app
        // kilövése nem vehet le egy ablakot, ami próbatételbe került volna.
        put("lockdownWindows", SyncClient.windowsToJson(s.lockdownWindows))
        put("lockdownWindowsRev", s.lockdownWindowsRev ?: JSONObject.NULL)
        put("lockdownWindowMarks", s.lockdownWindowMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("focusRevWindows", s.focusRevWindows ?: JSONObject.NULL)
        // A kulcsszavak is a lemezre mennek: a szinkron jele függ tőlük.
        put("keywords", JSONArray(s.keywords))
        put("keywordsRev", s.keywordsRev ?: JSONObject.NULL)
        put("focusRevKeywords", s.focusRevKeywords ?: JSONObject.NULL)
        put("keywordMarks", s.keywordMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("focusRevKeywordList", s.focusRevKeywordList?.let { JSONArray(it) } ?: JSONObject.NULL)
        // A megbízott is a lemezre megy: a lazítás kapuja függ tőle.
        put("partner", s.partner?.let { SyncClient.partnerToJson(it) } ?: JSONObject.NULL)
        put("partnerRev", s.partnerRev ?: JSONObject.NULL)
        put("partnerCo", JSONArray(s.partnerCo.map { SyncClient.partnerToJson(it) }))
        put("partnersGone", JSONArray(s.partnersGone.map { SyncClient.goneToJson(it) }))
        put("focusRevPartner", s.focusRevPartner ?: JSONObject.NULL)
        put("hideSiteListRev", s.hideSiteListRev ?: JSONObject.NULL)
        put("focusRevHide", s.focusRevHide ?: JSONObject.NULL)
        put("sync", s.sync?.let { a ->
            JSONObject().apply {
                put("serverUrl", a.serverUrl); put("accountId", a.accountId)
                put("deviceId", a.deviceId); put("authKey", a.authKey)
                put("dataKey", a.dataKey); put("deviceName", a.deviceName)
                put("lastSyncAt", a.lastSyncAt ?: JSONObject.NULL)
                put("lastError", a.lastError ?: JSONObject.NULL)
            }
        } ?: JSONObject.NULL)
        put("sites", JSONArray(s.sites.map { siteToJson(it) }))
        // A sírkövek ugyanazon az úton (Referee.tick írja őket).
        put("goneSites", JSONArray(s.goneSites.map { siteToJson(it) }))
        put("unlockLog", JSONArray(s.unlockLog))
        put("droppedAttempts", JSONArray(s.droppedAttempts))
        put("filterHits", JSONObject(s.filterHits))
        put("filterHitHours", JSONObject(s.filterHitHours.mapValues { JSONArray(it.value) }))
        put("filterHitHosts", JSONObject(s.filterHitHosts.mapValues { JSONObject(it.value) }))
        put("filterHitReasons", JSONObject(s.filterHitReasons.mapValues { JSONObject(it.value) }))
        put("filterHitKeywords", JSONObject(s.filterHitKeywords.mapValues { JSONObject(it.value) }))
        put("usage", usageToJson(s.usage))
        put("usageLastSampleAt", s.usageLastSampleAt ?: JSONObject.NULL)
        put("digestWeekKey", s.digestWeekKey ?: JSONObject.NULL)
        put("digestLog", JSONArray(s.digestLog.map { e ->
            JSONObject().apply { put("week", e.week); put("text", e.text) }
        }))
        // A közös napi keret adatai. Kis blob, de blokkolási döntés függ tőle,
        // ezért újraindulás után is meg kell maradnia.
        put("sharedToday", s.sharedToday?.let { sh ->
            JSONObject().apply {
                put("selfDeviceId", sh.selfDeviceId)
                put("devices", JSONArray(sh.devices.map { d ->
                    JSONObject().apply {
                        put("deviceId", d.deviceId); put("day", d.day)
                        put("seconds", JSONObject(d.seconds.mapValues { it.value }))
                    }
                }))
            }
        } ?: JSONObject.NULL)
        // Az adag-számlálók. Blokkolási döntés függ tőlük: az app kilövése
        // nem törölheti a futó hűtést — az feloldás lenne, próbatétel nélkül.
        put("bursts", countersToJson(s.bursts))
        // Az app-korlátok és a számlálóik: ugyanezért, az app kilövése nem
        // enged vissza a kizárt játékba.
        put("appLimits", JSONArray(s.appLimits.map { appLimitToJson(it) }))
        put("appCounters", countersToJson(s.appCounters))
        put("appClock", s.appClock?.let {
            JSONObject().apply { put("offsetMs", it.offsetMs); put("bootCount", it.bootCount) }
        } ?: JSONObject.NULL)
        // A mai betelés-darabszám: csak kijelzés, de az app újraindítása ne
        // nullázza — a „ma 3× betelt” a napról szól, nem a folyamat életéről.
        put("burstTrips", JSONObject(s.burstTrips.mapValues { (_, t) ->
            JSONObject().apply {
                put("day", t.day)
                put("count", t.count)
            }
        }))
        // A betelések könyve: a hét összege innen jön — az újraindítás ne nullázza.
        put("burstTripLog", JSONObject(s.burstTripLog.mapValues { (_, days) -> JSONObject(days) }))
        // A munkamenet. Blokkolási döntés függ tőle (fehérlista!), ezért
        // újraindulás után is meg kell maradnia — enélkül az app kilövése
        // feloldás lenne, próbatétel nélkül.
        put("focusPacks", JSONArray(s.focusPacks.map { p ->
            JSONObject().apply {
                put("id", p.id); put("name", p.name)
                put("allowSites", JSONArray(p.allowSites))
                put("allowApps", JSONArray(p.allowApps))
                put("defaultMinutes", p.defaultMinutes)
                put("recurrence", p.recurrence?.let { b ->
                    JSONObject().apply {
                        put("days", JSONArray(b.days.toList()))
                        put("startMin", b.startMin); put("endMin", b.endMin)
                    }
                } ?: JSONObject.NULL)
            }
        }))
        put("focusRun", s.focusRun?.let { r ->
            JSONObject().apply {
                put("packId", r.packId); put("startedAt", r.startedAt); put("endsAt", r.endsAt)
                // A szinkron két jele: a rövidítés száma és az eltolás előtti kezdés.
                if (r.cuts > 0) put("cuts", r.cuts)
                r.origin?.let { put("origin", it) }
            }
        } ?: JSONObject.NULL)
        put("focusLog", JSONArray(s.focusLog.map { e ->
            JSONObject().apply {
                put("packId", e.packId); put("packName", e.packName)
                put("startedAt", e.startedAt); put("endedAt", e.endedAt)
                put("plannedEndsAt", e.plannedEndsAt); put("stopped", e.stopped)
                if (e.window) put("window", true)
                if (e.cuts > 0) put("cuts", e.cuts)
                e.origin?.let { put("origin", it) }
            }
        }))
        put("focusRev", s.focusRev)
        put("focusUpdatedAt", s.focusUpdatedAt)
        put("focusUpdatedBy", s.focusUpdatedBy ?: JSONObject.NULL)
        put("focusRevFp", s.focusRevFp ?: JSONObject.NULL)
        put("focusPackMarks", s.focusPackMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("focusPackLoosens", s.focusPackLoosens?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("focusPackOwnMarks", s.focusPackOwnMarks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("focusRevPacks", s.focusRevPacks?.let { JSONObject(it) } ?: JSONObject.NULL)
        put("lastCombo", s.lastCombo ?: JSONObject.NULL)
        put("abandons", JSONArray(s.abandons.map { a ->
            JSONObject().apply {
                put("siteId", a.siteId); put("kind", a.kind.name)
                put("comboKey", a.comboKey); put("at", a.at)
            }
        }))
        put("session", s.session?.let { ses ->
            JSONObject().apply {
                put("id", ses.id); put("kind", ses.kind.name); put("siteId", ses.siteId)
                put("minutes", ses.minutes ?: JSONObject.NULL)
                put("stepIndex", ses.stepIndex); put("createdAt", ses.createdAt)
                put("steps", JSONArray(ses.steps.map { stepToJson(it) }))
                put("pendingSchedule", ses.pendingSchedule?.let { scheduleToJson(it) } ?: JSONObject.NULL)
                put("pendingLimit", ses.pendingLimit ?: JSONObject.NULL)
                put("pendingBurst", ses.pendingBurst ?: JSONObject.NULL)
                put("pendingCooldown", ses.pendingCooldown ?: JSONObject.NULL)
                put("pendingRuleRemoval", ses.pendingRuleRemoval?.let { r ->
                    JSONObject().apply { put("host", r.host); put("path", r.path) }
                } ?: JSONObject.NULL)
                // Enélkül egy app-újraindítás a folyamatban lévő LEÁLLÍTÁST
                // közönséges feloldássá változtatná: a próbatétel végén a bíró
                // nem tudná, mit kért a felhasználó.
                put("pendingFocusEnd", ses.pendingFocusEnd ?: JSONObject.NULL)
                // Ugyanezért: a folyamatban lévő ablak-levétel újraindítás
                // után is az maradjon, ami volt.
                put("pendingLockdownWindows", ses.pendingLockdownWindows?.let { SyncClient.windowsToJson(it) }
                    ?: JSONObject.NULL)
                put("pendingKeywords", ses.pendingKeywords?.let { JSONArray(it) } ?: JSONObject.NULL)
                put("pendingPartnerRemoval", ses.pendingPartnerRemoval)
                put("partnerTries", ses.partnerTries)
                put("pendingAppPackage", ses.pendingAppPackage ?: JSONObject.NULL)
                put("pendingAppLimit", ses.pendingAppLimit?.let { appLimitToJson(it) } ?: JSONObject.NULL)
            }
        } ?: JSONObject.NULL)
    }

    private fun countersToJson(counters: Map<String, BurstLogic.State>): JSONObject =
        JSONObject(counters.mapValues { (_, b) ->
            JSONObject().apply {
                put("usedSeconds", b.usedSeconds)
                put("lastAt", b.lastAt)
                put("cooldownUntil", b.cooldownUntil)
            }
        })

    private fun countersFromJson(o: JSONObject?): Map<String, BurstLogic.State> =
        o?.keys()?.asSequence()?.mapNotNull { k ->
            runCatching {
                val b = o.getJSONObject(k)
                k to BurstLogic.State(
                    usedSeconds = b.optDouble("usedSeconds", 0.0),
                    lastAt = b.optLong("lastAt", 0),
                    cooldownUntil = b.optLong("cooldownUntil", 0),
                )
            }.getOrNull()
        }?.toMap() ?: emptyMap()

    private fun appLimitToJson(l: AppLimitLogic.AppLimit): JSONObject = JSONObject().apply {
        put("packageName", l.packageName); put("label", l.label)
        put("useSeconds", l.rule.burstSeconds); put("lockSeconds", l.rule.cooldownSeconds)
        put("message", l.message)
        put("alsoLocks", JSONArray(l.alsoLocks.map {
            JSONObject().apply { put("packageName", it.packageName); put("label", it.label) }
        }))
    }

    private fun appLimitFromJson(o: JSONObject): AppLimitLogic.AppLimit? = AppLimitLogic.normalize(
        o.optString("packageName"), o.optString("label"),
        o.optLong("useSeconds", 0), o.optLong("lockSeconds", 0), o.optString("message"),
        o.optJSONArray("alsoLocks")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { AppLimitLogic.AppRef(it.optString("packageName"), it.optString("label")) }
            }
        } ?: emptyList(),
    )

    private fun stepToJson(step: Step): JSONObject = JSONObject().apply {
        put("id", step.id)
        when (step) {
            is Step.Transcribe -> { put("type", "TRANSCRIBE"); put("text", step.text) }
            is Step.MathChain -> {
                put("type", "MATH_CHAIN"); put("pos", step.pos)
                put("problems", JSONArray(step.problems.map {
                    JSONObject().put("q", it.q).put("a", it.a)
                }))
            }
            is Step.Memory -> {
                put("type", "MEMORY"); put("code", step.code)
                put("showMs", step.showMs); put("waitMs", step.waitMs)
                put("armedAt", step.armedAt ?: JSONObject.NULL)
            }
            is Step.Reverse -> { put("type", "REVERSE"); put("text", step.text) }
            is Step.Partner -> {
                put("type", "PARTNER"); put("name", step.name)
                if (step.partnerId != null) put("partnerId", step.partnerId)
            }
            is Step.Delay -> {
                put("type", "DELAY"); put("minutes", step.minutes)
                put("claimableAt", step.claimableAt ?: JSONObject.NULL)
                put("claimWindowMs", step.claimWindowMs)
            }
        }
    }

    private fun stepFromJson(o: JSONObject): Step {
        val id = o.getString("id")
        return when (o.getString("type")) {
            "TRANSCRIBE" -> Step.Transcribe(id, o.getString("text"))
            "MATH_CHAIN" -> Step.MathChain(
                id,
                o.getJSONArray("problems").let { arr ->
                    (0 until arr.length()).map { i ->
                        val p = arr.getJSONObject(i)
                        ChallengeEngine.Problem(p.getString("q"), p.getLong("a"))
                    }
                },
                o.getInt("pos"),
            )
            "MEMORY" -> Step.Memory(
                id, o.getString("code"), o.getLong("showMs"), o.getLong("waitMs"),
                if (o.isNull("armedAt")) null else o.getLong("armedAt"),
            )
            "REVERSE" -> Step.Reverse(id, o.getString("text"))
            "PARTNER" -> Step.Partner(id, o.getString("name"), o.opt("partnerId") as? String)
            "DELAY" -> Step.Delay(
                id, o.getInt("minutes"),
                if (o.isNull("claimableAt")) null else o.getLong("claimableAt"),
                o.getLong("claimWindowMs"),
            )
            else -> throw IllegalArgumentException("bad step json")
        }
    }

    /** Egy kifizetett-lazítás számláló: pozitív egész, legfeljebb a rekord rev-je. */
    private fun loosensFrom(s: JSONObject, key: String): Int? =
        SyncClient.intOf(s, key)?.takeIf { it > 0 && it <= s.optInt("rev", 0) }

    /**
     * Egy oldal-rekord a tárolt állapotból — a tiltólista és a sírkövek
     * ugyanígy. Kivételt dob, ha a rekord olvashatatlan: a hívó rekordonként
     * tűr.
     */
    private fun siteFromJson(s: JSONObject): Site = Site(
        id = s.getString("id"),
        domain = s.getString("domain"),
        hostnames = s.getJSONArray("hostnames").let { hs ->
            (0 until hs.length()).map { j -> hs.getString(j) }
        },
        addedAt = s.getLong("addedAt"),
        pauseUntil = if (s.isNull("pauseUntil")) null else s.getLong("pauseUntil"),
        pendingDeleteAt = if (s.isNull("pendingDeleteAt")) null else s.getLong("pendingDeleteAt"),
        schedule = if (s.isNull("schedule")) null else scheduleFromJson(s.getJSONObject("schedule")),
        dailyLimitSeconds = if (s.isNull("dailyLimitSeconds")) null else s.getLong("dailyLimitSeconds"),
        burstSeconds = if (s.isNull("burstSeconds")) null else s.getLong("burstSeconds"),
        cooldownSeconds = if (s.isNull("cooldownSeconds")) null else s.getLong("cooldownSeconds"),
        // Betöltéskor is normalizálunk: egy régebbi (vagy kézzel
        // szerkesztett) állapotból is csak tiszta név jöhet be.
        alias = AliasLogic.normalize(if (s.isNull("alias")) null else s.optString("alias")),
        reason = AliasLogic.normalizeReason(if (s.isNull("reason")) null else s.optString("reason")),
        rules = rulesFromJson(s),
        rev = s.optInt("rev", 0),
        updatedAt = s.optLong("updatedAt", 0),
        updatedBy = s.optString("updatedBy", ""),
        revFp = if (s.isNull("revFp")) null else s.optString("revFp"),
        hostnameMarks = SyncClient.marksFromJson(s),
        rulesRev = if (s.isNull("rulesRev")) null else s.optInt("rulesRev", 0).takeIf { it > 0 },
        // A szabályok jelei a mag szűrőjén át — mint a dróton.
        ruleMarks = SyncClient.ruleMarksFromJson(s, rulesFromJson(s), s.optInt("rev", 0)),
        // A kifizetett lazítások számlálói a mag szűrőjén át — mint
        // a dróton: pozitív egész, legfeljebb a rekord rev-je.
        deleteLoosens = loosensFrom(s, "deleteLoosens"),
        scheduleLoosens = loosensFrom(s, "scheduleLoosens"),
        limitLoosens = loosensFrom(s, "limitLoosens"),
        burstLoosens = loosensFrom(s, "burstLoosens"),
        // A végigment törlés jele legfeljebb a (tisztított) törlés-számláló.
        goneLoosens = SyncClient.intOf(s, "goneLoosens")?.takeIf { g ->
            g > 0 && g <= (loosensFrom(s, "deleteLoosens") ?: 0)
        },
    )

    /**
     * Reads persisted state. Damage is contained per record on purpose: the
     * caller can only fall back to an EMPTY state, which means every block
     * silently disappears — the one outcome this app must never produce by
     * accident. So one unreadable site costs that site, not the list, and an
     * unreadable session costs the unlock attempt in progress (starting over
     * is more friction, never less).
     */
    private fun fromJson(o: JSONObject): AppState {
        val sites = o.optJSONArray("sites")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> runCatching { siteFromJson(arr.getJSONObject(i)) }.getOrNull() }
        } ?: emptyList()
        // A sírkövek: rekordonként tűrve, és csak HALOTT — ami nem az, az nem
        // sírkő; a plafon a fésülésé.
        val goneSites = o.optJSONArray("goneSites")?.let { arr ->
            val dead = (0 until arr.length())
                .mapNotNull { i -> runCatching { siteFromJson(arr.getJSONObject(i)) }.getOrNull() }
                .filter { g ->
                    val gl = g.goneLoosens ?: 0
                    gl > 0 && g.deleteLoosens == gl && g.pendingDeleteAt != null
                }
            SyncMerge.capGone(dead, { it.id }, { it.pendingDeleteAt })
        } ?: emptyList()
        val unlockLog = o.optJSONArray("unlockLog")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> runCatching { arr.getLong(i) }.getOrNull() }
        } ?: emptyList()
        val droppedAttempts = o.optJSONArray("droppedAttempts")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> runCatching { arr.getLong(i) }.getOrNull() }
        } ?: emptyList()
        // A szűrő könyve a mag szűrőjén át: ami nem nap, az nem nap.
        val filterHits = o.optJSONObject("filterHits")?.let { obj ->
            val m = HashMap<String, Int>()
            for (k in obj.keys()) m[k] = obj.optInt(k, 0)
            FilterHitLogic.clean(m)
        } ?: emptyMap()
        val filterHitHosts = o.optJSONObject("filterHitHosts")?.let { obj ->
            val m = HashMap<String, Map<String, Int>>()
            for (k in obj.keys()) {
                val row = obj.optJSONObject(k) ?: continue
                val r = HashMap<String, Int>()
                for (site in row.keys()) r[site] = row.optInt(site, 0)
                m[k] = r
            }
            FilterHitLogic.cleanSites(m)
        } ?: emptyMap()
        val filterHitReasons = o.optJSONObject("filterHitReasons")?.let { obj ->
            val m = HashMap<String, Map<String, Int>>()
            for (k in obj.keys()) {
                val row = obj.optJSONObject(k) ?: continue
                val r = HashMap<String, Int>()
                for (reason in row.keys()) r[reason] = row.optInt(reason, 0)
                m[k] = r
            }
            FilterHitLogic.cleanSites(m)
        } ?: emptyMap()
        val filterHitKeywords = o.optJSONObject("filterHitKeywords")?.let { obj ->
            val m = HashMap<String, Map<String, Int>>()
            for (k in obj.keys()) {
                val row = obj.optJSONObject(k) ?: continue
                val r = HashMap<String, Int>()
                for (word in row.keys()) r[word] = row.optInt(word, 0)
                m[k] = r
            }
            FilterHitLogic.cleanSites(m)
        } ?: emptyMap()
        val filterHitHours = o.optJSONObject("filterHitHours")?.let { obj ->
            val m = HashMap<String, List<Int>>()
            for (k in obj.keys()) {
                val arr = obj.optJSONArray(k) ?: continue
                m[k] = (0 until arr.length()).map { i -> arr.optInt(i, 0) }
            }
            FilterHitLogic.cleanHours(m)
        } ?: emptyMap()
        // Egyszer olvassuk ki: a futás érvényessége a csomagoktól függ, és két
        // külön elemzés két külön listát adna, ha a blob közben nem is változik.
        val focusPacks = focusPacksFromJson(o)
        val session = if (o.isNull("session")) null else runCatching {
            o.getJSONObject("session").let { ses ->
                SessionRec(
                    id = ses.getString("id"),
                    kind = Kind.valueOf(ses.getString("kind")),
                    siteId = ses.getString("siteId"),
                    minutes = if (ses.isNull("minutes")) null else ses.getInt("minutes"),
                    steps = ses.getJSONArray("steps").let { arr ->
                        (0 until arr.length()).map { i -> stepFromJson(arr.getJSONObject(i)) }
                    },
                    stepIndex = ses.getInt("stepIndex"),
                    createdAt = ses.getLong("createdAt"),
                    pendingSchedule = if (ses.isNull("pendingSchedule")) null
                        else scheduleFromJson(ses.getJSONObject("pendingSchedule")),
                    pendingLimit = if (ses.isNull("pendingLimit")) null else ses.getLong("pendingLimit"),
                    pendingBurst = if (ses.isNull("pendingBurst")) null else ses.getLong("pendingBurst"),
                    pendingCooldown = if (ses.isNull("pendingCooldown")) null else ses.getLong("pendingCooldown"),
                    pendingRuleRemoval = if (ses.isNull("pendingRuleRemoval")) null else {
                        val r = ses.getJSONObject("pendingRuleRemoval")
                        UrlRules.normalizeRule(r.optString("host") + r.optString("path"))
                    },
                    pendingFocusEnd = if (ses.isNull("pendingFocusEnd")) null
                        else ses.getLong("pendingFocusEnd"),
                    pendingLockdownWindows = if (ses.isNull("pendingLockdownWindows")) null
                        else SyncClient.windowsFromJson(ses.optJSONArray("pendingLockdownWindows")),
                    pendingKeywords = if (ses.isNull("pendingKeywords")) null
                        else SyncClient.stringsFromJson(ses.optJSONArray("pendingKeywords")),
                    pendingPartnerRemoval = ses.optBoolean("pendingPartnerRemoval", false),
                    partnerTries = ses.optInt("partnerTries", 0),
                    pendingAppPackage = if (ses.isNull("pendingAppPackage")) null else ses.getString("pendingAppPackage"),
                    // Sérült új szabálynál a kísérlet essen el (a runCatching miatt),
                    // ne váljon csendben levétellé.
                    pendingAppLimit = if (ses.isNull("pendingAppLimit")) null
                        else requireNotNull(appLimitFromJson(ses.getJSONObject("pendingAppLimit"))),
                )
            }
        }.getOrNull()?.takeIf { it.steps.isNotEmpty() && it.stepIndex in it.steps.indices }
        val abandons = o.optJSONArray("abandons")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                runCatching {
                    val a = arr.getJSONObject(i)
                    AbandonRec(
                        siteId = a.getString("siteId"),
                        kind = Kind.valueOf(a.getString("kind")),
                        comboKey = a.getString("comboKey"),
                        at = a.getLong("at"),
                    )
                }.getOrNull()
            }
        } ?: emptyList()
        // A megbízottak a lemezről: ugyanaz a tisztítás és rendezés, mint a dróton.
        val storedPartners = SyncClient.partnersFromJson(o)
        return AppState(
            protectionOn = o.optBoolean("protectionOn", false),
            usage = if (o.isNull("usage")) UsageLogic.UsageState()
                    else usageFromJson(o.getJSONObject("usage")),
            usageLastSampleAt =
                if (o.isNull("usageLastSampleAt")) null else o.optLong("usageLastSampleAt"),
            digestWeekKey = if (o.isNull("digestWeekKey")) null else o.optString("digestWeekKey"),
            // Soronként tűrünk, és a mag tisztít: egy sérült sor ne vigye el a naplót.
            digestLog = DigestLogic.clean(
                o.optJSONArray("digestLog")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        runCatching {
                            val e = arr.getJSONObject(i)
                            DigestLogic.Entry(e.getString("week"), e.getString("text"))
                        }.getOrNull()
                    }
                } ?: emptyList(),
            ),
            sites = sites,
            goneSites = goneSites,
            unlockLog = unlockLog,
            droppedAttempts = droppedAttempts,
            filterHits = filterHits,
            filterHitHours = filterHitHours,
            filterHitHosts = filterHitHosts,
            filterHitReasons = filterHitReasons,
            filterHitKeywords = filterHitKeywords,
            lastCombo = if (o.isNull("lastCombo")) null else o.optString("lastCombo"),
            session = session,
            abandons = abandons,
            hideSiteList = o.optBoolean("hideSiteList", false),
            quietSuggestions = o.optBoolean("quietSuggestions", false),
            dohSeenHost = if (o.isNull("dohSeenHost")) null else o.optString("dohSeenHost"),
            dohSeenAt = if (o.isNull("dohSeenAt")) null else o.optLong("dohSeenAt"),
            // A v0.4.256 előtti állapot egyetlen nevet tartott (dohDismissedHost).
            dohDismissedHosts = (SyncClient.stringsFromJson(o.optJSONArray("dohDismissedHosts")) +
                listOfNotNull((o.opt("dohDismissedHost") as? String)))
                .distinct().takeLast(DohHosts.MAX_DISMISSED),
            lockdown = if (o.isNull("lockdown")) null else runCatching {
                val l = o.getJSONObject("lockdown")
                LockdownLogic.parse(
                    l.optDouble("until", 0.0),
                    if (l.isNull("startedAt")) null else l.optDouble("startedAt", 0.0),
                )
            }.getOrNull(),
            lockdownWindows = SyncClient.windowsFromJson(o.optJSONArray("lockdownWindows")),
            lockdownWindowsRev = if (o.isNull("lockdownWindowsRev")) null
                else o.optInt("lockdownWindowsRev", 0).takeIf { it > 0 },
            // Az ablak-jelek is a mag szűrőjén át — mint a dróton.
            lockdownWindowMarks = LockdownLogic.cleanWindowMarks(
                SyncClient.marksFromJson(o, "lockdownWindowMarks"),
                SyncClient.windowsFromJson(o.optJSONArray("lockdownWindows")),
                o.optLong("focusRev", 0).coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
            ),
            focusRevWindows = if (o.isNull("focusRevWindows")) null else o.optString("focusRevWindows"),
            // A kulcsszavak a mag szűrőjén át: ami nem kulcsszó, az nem az.
            keywords = KeywordLogic.cleanKeywords(SyncClient.stringsFromJson(o.optJSONArray("keywords"))),
            keywordsRev = if (o.isNull("keywordsRev")) null else o.optInt("keywordsRev", 0).takeIf { it > 0 },
            focusRevKeywords = if (o.isNull("focusRevKeywords")) null else o.optString("focusRevKeywords"),
            // A kulcsszó-jelek is a mag szűrőjén át — mint a dróton.
            keywordMarks = KeywordLogic.cleanKeywordMarks(
                SyncClient.marksFromJson(o, "keywordMarks"),
                KeywordLogic.cleanKeywords(SyncClient.stringsFromJson(o.optJSONArray("keywords"))),
                o.optLong("focusRev", 0).coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
            ),
            focusRevKeywordList = if (o.isNull("focusRevKeywordList") || o.optJSONArray("focusRevKeywordList") == null) null
                else KeywordLogic.cleanKeywords(SyncClient.stringsFromJson(o.optJSONArray("focusRevKeywordList"))),
            // Csak a jó alakú marad: egy sérült lenyomat csapda lenne, nem döntés.
            // A társak és a nyomok a fésülés szabálya szerint (a nyommal levett nem él).
            partner = storedPartners.partner,
            partnerRev = if (o.isNull("partnerRev")) null else o.optInt("partnerRev", 0).takeIf { it > 0 },
            partnerCo = storedPartners.partnerCo,
            partnersGone = storedPartners.partnersGone,
            focusRevPartner = if (o.isNull("focusRevPartner")) null else o.optString("focusRevPartner"),
            hideSiteListRev = if (o.isNull("hideSiteListRev")) null else o.optInt("hideSiteListRev", 0).takeIf { it > 0 },
            focusRevHide = if (o.isNull("focusRevHide")) null else o.optString("focusRevHide"),
            // Egy sérült fiókbejegyzés a szinkront viszi el, a blokklistát nem:
            // a kettő közül a lista a fontos.
            sync = if (o.isNull("sync")) null else runCatching {
                val a = o.getJSONObject("sync")
                SyncAccount(
                    serverUrl = a.getString("serverUrl"),
                    accountId = a.getString("accountId"),
                    deviceId = a.getString("deviceId"),
                    authKey = a.getString("authKey"),
                    dataKey = a.getString("dataKey"),
                    deviceName = a.optString("deviceName", "Telefon"),
                    lastSyncAt = if (a.isNull("lastSyncAt")) null else a.getLong("lastSyncAt"),
                    lastError = if (a.isNull("lastError")) null else a.optString("lastError"),
                )
            }.getOrNull(),
            // Kívülről jött adat: ha nem a várt alakú, inkább ne legyen. Egy
            // hibás sor itt a blokkolási döntést befolyásolná.
            sharedToday = if (o.isNull("sharedToday")) null else runCatching {
                val sh = o.getJSONObject("sharedToday")
                val arr = sh.optJSONArray("devices") ?: JSONArray()
                val devices = (0 until arr.length()).mapNotNull { i ->
                    val d = arr.getJSONObject(i)
                    LimitLogic.normalizeTodayDigest(
                        d.opt("day") as? String, LimitLogic.secondsOf(d.optJSONObject("seconds")),
                        d.optString("deviceId", ""),
                    )
                }
                LimitLogic.SharedToday(sh.getString("selfDeviceId"), devices)
            }.getOrNull(),
            bursts = countersFromJson(o.optJSONObject("bursts")),
            appLimits = o.optJSONArray("appLimits")?.let { arr ->
                (0 until arr.length())
                    .mapNotNull { i -> runCatching { appLimitFromJson(arr.getJSONObject(i)) }.getOrNull() }
                    .distinctBy { it.packageName }
            } ?: emptyList(),
            appCounters = countersFromJson(o.optJSONObject("appCounters")),
            appClock = o.optJSONObject("appClock")?.let { c ->
                runCatching { AppLimitLogic.Clock(c.getLong("offsetMs"), c.getInt("bootCount")) }.getOrNull()
            },
            burstTrips = o.optJSONObject("burstTrips")?.let { to ->
                to.keys().asSequence().mapNotNull { k ->
                    runCatching {
                        val t = to.getJSONObject(k)
                        k to BurstTrip(t.getString("day"), t.getInt("count"))
                    }.getOrNull()
                }.toMap()
            } ?: emptyMap(),
            burstTripLog = o.optJSONObject("burstTripLog")?.let { lo ->
                lo.keys().asSequence().mapNotNull { k ->
                    runCatching {
                        val d = lo.getJSONObject(k)
                        k to d.keys().asSequence().map { day -> day to d.getInt(day) }.toMap()
                    }.getOrNull()
                }.toMap()
            } ?: emptyMap(),
            focusPacks = focusPacks,
            // A futás csak akkor él, ha a csomagja megvan: nem tippelünk, mert a
            // fehérlista TARTALMA nem az a dolog, amit kitalálni szabad.
            focusRun = FocusSync.cleanRun(focusRunFromJson(o), focusPacks),
            // A NAPLÓ nem függ a csomagoktól: egy lezárult menet sora akkor is
            // igaz marad, ha a csomagot azóta törölték.
            focusLog = focusLogFromJson(o),
            focusRev = o.optLong("focusRev", 0),
            focusUpdatedAt = o.optLong("focusUpdatedAt", 0),
            focusUpdatedBy = if (o.isNull("focusUpdatedBy")) null else o.optString("focusUpdatedBy"),
            focusRevFp = if (o.isNull("focusRevFp")) null else o.optString("focusRevFp"),
            focusPackMarks = SyncClient.marksFromJson(o, "focusPackMarks"),
            focusPackLoosens = SyncClient.marksFromJson(o, "focusPackLoosens"),
            // A saját jel nemnegatív, kisebb a közös jelnél — mint a dróton.
            focusPackOwnMarks = FocusSync.cleanOwnMarks(
                SyncClient.marksFromJson(o, "focusPackOwnMarks", Int.MAX_VALUE, 0),
                SyncClient.marksFromJson(o, "focusPackMarks"),
            ),
            focusRevPacks = stringMapFromJson(o, "focusRevPacks"),
        )
    }

    /** Csomagonként tűrünk: egy sérült sor ne vigye el a többit. */
    private fun focusPacksFromJson(o: JSONObject): List<Focus.FocusPack> {
        val arr = o.optJSONArray("focusPacks") ?: return emptyList()
        val out = mutableListOf<Focus.FocusPack>()
        for (i in 0 until arr.length()) {
            runCatching {
                val p = arr.getJSONObject(i)
                val id = p.optString("id")
                val name = (p.opt("name") as? String)?.let { Focus.normalizePackName(it) }
                if (id.isEmpty() || name == null) return@runCatching
                if (out.any { it.id == id }) return@runCatching
                out.add(Focus.FocusPack(
                    id = id,
                    name = name,
                    allowSites = jsonStrings(p, "allowSites") { Focus.normalizeAllowSite(it) },
                    allowApps = jsonStrings(p, "allowApps") { Focus.normalizeAllowApp(it) },
                    defaultMinutes = Focus.normalizeMinutes(p.optDouble("defaultMinutes")) ?: 25,
                    // A heti ablak HELYBEN is megmarad: ha a mentés eldobná, a
                    // következő feltöltés (utolsó író nyer) a gépről is letörölné.
                    recurrence = Focus.cleanRecurrence(p.optJSONObject("recurrence")?.let { b ->
                        runCatching {
                            val d = b.getJSONArray("days")
                            ScheduleLogic.Band(
                                days = (0 until d.length()).map { d.getInt(it) }.toSet(),
                                startMin = b.getInt("startMin"), endMin = b.getInt("endMin"),
                            )
                        }.getOrNull()
                    }),
                ))
            }
        }
        return out
    }

    /**
     * A napló betöltése. Egy sérült sor nem viheti el a többit — és főleg nem
     * viheti el az egész mentett állapotot.
     */
    private fun focusLogFromJson(o: JSONObject): List<Focus.FocusLogEntry> {
        val arr = o.optJSONArray("focusLog") ?: return emptyList()
        val out = mutableListOf<Focus.FocusLogEntry>()
        for (i in 0 until arr.length()) {
            runCatching {
                val e = arr.getJSONObject(i)
                val packId = e.optString("packId")
                val endedAt = e.optLong("endedAt", 0)
                if (packId.isEmpty() || endedAt <= 0) return@runCatching
                val startedAt = e.optLong("startedAt", 0)
                out.add(Focus.FocusLogEntry(
                    packId = packId,
                    packName = e.optString("packName").ifEmpty { "Ismeretlen csomag" },
                    startedAt = startedAt,
                    endedAt = endedAt,
                    plannedEndsAt = e.optLong("plannedEndsAt", endedAt),
                    stopped = e.optBoolean("stopped", false),
                    window = e.optBoolean("window", false),
                    // A két jel a szinkron sírkövének tudása: a rossz jel lekerül, nem a sor.
                    cuts = Focus.cleanCuts((e.opt("cuts") as? Number)?.toDouble()),
                    origin = Focus.cleanOrigin((e.opt("origin") as? Number)?.toDouble(), startedAt),
                ))
            }
        }
        return FocusSync.capLog(out)
    }

    private fun focusRunFromJson(o: JSONObject): Focus.FocusRun? {
        if (o.isNull("focusRun")) return null
        val r = o.optJSONObject("focusRun") ?: return null
        val startedAt = r.optLong("startedAt", 0)
        return Focus.FocusRun(
            packId = r.optString("packId"),
            startedAt = startedAt,
            endsAt = r.optLong("endsAt", 0),
            cuts = Focus.cleanCuts((r.opt("cuts") as? Number)?.toDouble()),
            origin = Focus.cleanOrigin((r.opt("origin") as? Number)?.toDouble(), startedAt),
        )
    }

    private fun jsonStrings(
        o: JSONObject, key: String, normalize: (String) -> String?,
    ): List<String> {
        val arr = o.optJSONArray(key) ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val n = normalize(arr.optString(i)) ?: continue
            if (out.contains(n) || out.size >= Focus.MAX_ALLOW_ENTRIES) continue
            out.add(n)
        }
        return out
    }
}

/** Szöveg → szöveg térkép a mentésből (a csomagok lenyomata); null, ha nincs vagy üres. */
private fun stringMapFromJson(o: JSONObject, key: String): Map<String, String>? {
    val m = o.optJSONObject(key) ?: return null
    val out = LinkedHashMap<String, String>()
    val keys = m.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        if (k.isEmpty()) continue
        out[k] = m.optString(k)
        if (out.size >= 1024) break
    }
    return if (out.isEmpty()) null else out
}
