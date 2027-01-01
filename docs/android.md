# Android — build és futtatás

## Előfeltételek
- Android SDK (API 36), JDK 17
- `local.properties` a `sdk.dir` beállítással, vagy `ANDROID_HOME` env

## Build

```bash
cd android
./gradlew assembleDirectDebug      # APK: app/build/outputs/apk/direct/debug/
# vagy telepítés csatlakoztatott eszközre:
./gradlew installDirectDebug
```

**Két íz, egy kód.** A `direct` íz a közvetlen letöltésű APK: maga frissíti
magát a GitHub-kiadásokból (`UpdateChecker`), ehhez kéri a
`REQUEST_INSTALL_PACKAGES` engedélyt. A `play` íz a Play Store-ba menő AAB: a
Play-ből telepített app csak a Play-en át frissülhet, ezért a manifestjéből
(`src/play/AndroidManifest.xml`) kikerül az engedély és az önfrissítő
`FileProvider`-e, a `BuildConfig.SELF_UPDATE` pedig hamis — az ellenőrzés el
sem indul. A kiadás `assembleDirectRelease bundlePlayRelease`-szel épít, és a
CI is pontosan ezt építi minden pushnál.

## Hogyan működik
- A blokkolást egy helyi `VpnService` (DNS sinkhole) végzi. Első bekapcsoláskor
  a rendszer egy **VPN-engedélyt** kér (`VpnService.prepare`), és értesítési
  engedélyt (Android 13+). Ezután a szűrő a `BootReceiver`-rel bootkor is
  elindul.
- A forgalom **nem hagyja el a készüléket**: csak a virtuális DNS-címek mennek a
  tunnelbe, a blokkolt nevek NXDOMAIN-t kapnak, a többit a rendszer 1.1.1.1 /
  8.8.8.8 upstreamhez továbbítja.
- A tiltás minden böngészőben és appban él, **inkognitóban és vendég módban is**,
  mert a DNS-feloldás mindegyik alatt közös.
- A szűrő **tartós értesítése** az állapotot mondja — futó menet, zárlat (kézi
  vagy a heti ablaké, és hogy meddig), adag-szünet, különben az alapállapot —,
  mert a telefonon nincs tiltó lap: ez az egyetlen hely, ahol látszik, mi
  történik. A zárlat-ablak eseményei (beérés, és tíz perccel előtte) külön,
  látható csatornán jönnek, lehúzható értesítésként; a heti ablakos menet
  előtti tíz perces szó a sajátján („Heti munkamenet”), hogy külön is
  elnémítható legyen.
- **App-időkorlát**: egy külön, a VPN-től független szolgáltatás két másodpercenként megnézi, mi van elöl, és
  a letelt idejű appból a kezdőképernyőre dob, a felhasználó mondatával a
  kijelzőn ([`feature-app-limits.md`](feature-app-limits.md)).
- **Hétfő reggel héttől a szolgáltatás egy heti visszatekintést** ad: az
  elmúlt 7 nap mért ideje, a legtöbb (és a trend), menetek, feloldások, és a
  legnagyobb nem tiltott idővivő — ugyanaz a mondat, mint a gépen
  (`core/Digest.kt`, a gépi mag tükre, ugyanazokkal a tesztekkel). Az app
  nélkül is jön, mert a szolgáltatás fut; egy hétről egyszer (`digestWeekKey`
  az állapotban), saját csatornán, amit külön ki lehet kapcsolni. Engedély
  híján csendben marad, és a hetet sem könyveli el. A rejtett listát a
  beállítás szerint fedi, mert az értesítés a zárolt képernyőn is ott van.
  A mondatok a statisztika **heti naplójában** megmaradnak (`digestLog` az
  állapotban, fél év), és fölöttük az áll, ami most szólna.
- A felvevő kártya **javaslata** (a hét legnagyobb, nem tiltott idővivői, egy
  koppintással tiltva) itt is megvan — `UsageLogic.suggestBlocks`, a gépi
  tükre; rejtett listánál a sor elmarad.
- A **rejtett lista zárja**: a lista megnyitása a rendszer azonosító
  párbeszédét kéri (`auth/ListLock.kt`, BiometricPrompt — ujjlenyomat, arc vagy a
  képernyőzár kódja, minden API-szinten). Az app csak igen/nem választ kap. Ahol
  nincs képernyőzár, a lista kérésre megnyílik, és a kártya kimondja. Ehhez a
  `MainActivity` `FragmentActivity` lett — a Compose-kód változatlan.
- **Párban zárolás** a zárlat kártyáján: a megbízott neve, a sorsolt
  jelmondat egyszeri lapja, és a *Levétel…* (próbatétel). A lépés a
  próbatétel-képernyő végén jelszómezőként jön (`PartnerStepUi`); a mag a
  `core/Partner.kt` (a gépi tükre, a `fixtures/partner-hash.json` ellen
  tesztelve), a megbízott a munkamenet blobján szinkronizál. Lásd
  `docs/feature-partner-lock.md`.
- A **szűrő megakadásai**: a szolgáltatás a lista és a kulcsszó tiltásánál könyvel
  (hosztonként két percen belül egyszer — a munkamenet fehérlistáján kívül
  rekedt háttér-forgalom nem megakadás; `core/FilterHits.kt`,
  `filterHits` az állapotban, harminc nap), a statisztika nehézség-sora és a
  heti mondat mondja („12 megakadás a szűrőben”), és a szűrő értesítésének
  sora a mait („· Ma 3 megakadás”); az ötödik, tizedik és huszadik mainál a
  szolgáltatás egyszer egy lépést javasol (saját csatornán), a kezdőlap egy
  kártyán, amelynek gombja a legutóbb használt csomagot indítja; tíz perccel a hét csúcs-órája előtt a szolgáltatás egyszer előre
  szól — mindkettő kikapcsolható a statisztika kapcsolójával, és mindkét
  értesítésen gomb indítja a legutóbbi csomagot (`vpn/FocusStartReceiver.kt`). Tükör, nem
  ítélet; a fiókba nem megy. A hét csúcs-oldalát is mondja (a lista tételével
  könyvelve), és okonként bontja (lista, kulcsszó — melyik szabály dolgozik).
  Lásd `docs/feature-usage-stats.md`.
- A **kulcsszavak** (bármely oldalon, ha a cím tartalmazza) a zárlat
  kártyája alján **szerkeszthetők**: felvenni ingyen, levenni próbatétel
  (`Referee.setKeywords`, a függő lista a teljesítéskor ül be). A DNS-szűrő
  a hosztnévben tilt vele (`Focus.verdict`, `BLOCKED_BY_KEYWORD`; az
  infrastruktúra és a fiókkiszolgáló sosem), az útvonalat és a címsort nem
  látja — a sor kimondja; a lista a fiókon át a gépekre átér, és a gépi
  böngésző a teljes címben tilt vele (`core/Keywords.kt`,
  a gépi tükre; a blobon `keywords` + `keywordsRev`). Lásd
  `docs/feature-keywords.md`.

## Törlés-védelem (eszközadmin)
A telefonon a védelmet egyetlen mozdulattal el lehet tüntetni: az ikon hosszú
nyomása → „Eltávolítás”. A **törlés-védelem** ezt az egy gombot veszi el: amíg
be van kapcsolva, a Breaker aktív **eszközadmin** (`admin/UninstallGuard.kt`,
`admin/BreakerDeviceAdminReceiver.kt`), és az Android nem engedi a sima
eltávolítást — előbb ki kell kapcsolni.

A házirend (`res/xml/device_admin.xml`) **üres**: jogot nem kérünk, adatot nem
látunk, semmit nem szabályozunk. Az egyetlen használt hatás a törlés súrlódása.
Bekapcsolni egy koppintás (a felület kártyája a rendszer eszközadmin-
párbeszédét nyitja); kikapcsolni szándékos lépés a rendszer biztonsági
beállításain át (csendes, egykoppintásos kikapcsolót nem adunk). Nem gépzár: a
Beállítások → Biztonság → Eszközadmin-alkalmazások alatt bármikor kikapcsolható.
Részletek: [`feature-uninstall-guard.md`](feature-uninstall-guard.md).

## Korlátok
- Ha a felhasználó a rendszerbeállításokban leállítja a VPN-t, az app feltűnő
  értesítést ad (`onRevoke`). Egyetlen appnál nem tudunk „always-on VPN”-t
  kikényszeríteni MDM/eszközadminisztrátor nélkül — ez tudatos döntés. (A
  törlés-védelem eszközadminja ehhez kevés: az always-on VPN kikényszerítéséhez
  eszköz-tulajdonos / profil-tulajdonos DPC kellene, ami sokkal több.)
- **A saját titkosított DNS-t (DoH) használó app vagy böngésző megkerülheti
  a szűrőt**; a rendszerszintű DNS-t szűrjük. A Firefox ALAPBÓL bekapcsolt
  DoH-ját a szűrő a szabványos „kanárival” kikapcsoltatja (`DohCanary`). A
  kézzel beállítottat (Chrome: Biztonságos DNS, egyéni szolgáltató) nem
  tiltjuk, de a nyomát jelezzük: a szolgáltató nevét a böngésző induláskor a
  szűrőn át keresi meg, és ha ez egy ismert DoH/DoT-kiszolgáló neve
  (`DohHosts`), a szolgáltatás feljegyzi, a főképernyő kártyája egy napig
  mondja, melyiket és mikor, és azt is, hol állítható vissza a Chrome. Az
  „Értem” csak azt a nevet némítja (a némított nevek megmaradnak, és egy
  némított név újabb kérdése nem tünteti el egy másik, még nem látott nevét).
  Szigorú Privát DNS mellett hallgat (azt a lenti, erősebb kártya mondja), és
  akkor nem is jegyez: ami ilyenkor a szűrőhöz ér, az a rendszer saját kérdése
  a beállított kiszolgálóra — a beállítás kikapcsolása után a kártya nem
  gyanúsít vele egy böngészőt. Csak a listán lévő neveket ismeri fel, és nem
  látja, melyik app kérdezett — a csend nem bizonyíték.
- **A rendszer szigorú Privát DNS-e megkerüli a szűrőt** (Beállítások →
  Hálózat és internet → Privát DNS, megadott kiszolgálónévvel): a
  névfeloldás TLS-en, közvetlenül a megadott kiszolgálónak megy, a VPN
  mellett — a tiltás ilyenkor nem érvényesül. Kényszeríteni nem tudjuk
  (rendszerbeállítás), kimondani igen: az app észleli (`vpn/PrivateDns.kt`),
  a főképernyő korongja és a tartós értesítés is ezt mondja, a kártya a
  hálózati beállításokhoz visz. Az „Automatikus” mód nem gond: ott a rendszer
  a VPN DNS-ét próbálja TLS-en, nem kap választ, és sima kérdéssel folytatja,
  amit a szűrő lát.
- **A már élő kapcsolat egy darabig még mehet.** A szűrő a névfeloldásokat
  látja: egy tiltás (a menet indulása, a betelt keret, a menetrend) az ÚJ
  kapcsolatokat fogja meg. Egy app, aminek már van nyitott kapcsolata — egy
  szóló videó, egy élő közvetítés —, azt egy ideig még használhatja, amíg újra
  névfeloldást nem kér. Kilőni nem tudjuk: a VPN csak a DNS-t látja, a forgalom
  többi része mellette megy (egy teljes forgalom-átvevő VPN sokkal nagyobb
  beavatkozás lenne). Az app bezárása és újranyitása érvényesíti a tiltást.
  A döntés pillanatában ezt a sáv is kimondja: a menet első két percében a
  tartós értesítés egy fél mondattal szól (`Focus.isFreshRun`), utána
  csendben marad. A sáv kibontható, így a hosszabb sora is végig olvasható.

## A közös mag tesztelése JVM-en
A `core/ChallengeEngine.kt`, `core/Blocklist.kt` és a `vpn/DnsEngine.kt` tiszta
Kotlin (Android API nélkül). Ezek JVM-en is fordíthatók és unit-tesztelhetők —
a próbatétel-motor és a bitszintű DNS-csomagkezelés így ellenőrzött.

## A mag nem függ a telefon nyelvétől és naptárától

A napkulcs és a hét kulcsa a szinkron közös nyelve: gregorián év, latin
számjegy. A mag ezért kimondott `GregorianCalendar()`-t és `Locale.ROOT`-os
formázást használ — Androidon a `Calendar.getInstance()` amúgy is gregorián
(a platform így szűkíti), de a mag a JVM-en is fut, ahol thai nyelven
buddhista naptárt adna; a hét kulcsa viszont a telefon nyelvével formázódott,
és arab vagy perzsa nyelven nem latin számjegyet írt (a visszatekintések
naplója az ilyen hetet eldobta volna). A `LocaleIndependenceTest` arab,
perzsa, thai, japán és magyar alapértelmezéssel is ugyanazt a kulcsot várja;
a `scripts/check-core-sync.js` tiltja a `Calendar.getInstance(`-t és a
`Locale.ROOT` nélküli `format`-ot a magban.
