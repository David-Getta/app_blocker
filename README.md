<p align="center"><img src="website/icon-512.png" alt="Breaker" width="96" /></p>

# 🔒 Breaker

Weboldal-blokkoló **önkontroll-app** négy platformra: **Android, Windows, macOS
és iPhone**. Megadsz egy weboldalt (pl. `www.youtube.com`), és a Breaker
letiltja — úgy, hogy **inkognitó és vendég módban se** legyen elérhető.

A feloldás szándékosan **nem egyetlen gomb**: valódi erőfeszítést igénylő,
**változatos próbatételeket** kell teljesíteni, amelyek **nem válnak könnyebbé**
attól, hogy sokszor csinálod. A sorozat legalább **három feladat plusz egy
kötelező várakozás**, és minél gyakrabban oldasz fel, annál hosszabb. Azt, hogy
**hány lépés van hátra, az app nem mondja meg** — a majdnem-kész érzés az, ami
átlendít a feloldáson, és pont azt vesszük el.

Ha ez sem elég, ott a **zárlat**: egy általad megadott ideig az app el sem
indít próbatételt lazításra. Nem drágább — **nincs**. Indítani és hosszabbítani
ingyen van, rövidíteni vagy visszavonni sehogy.

> Ez egy első, működő alap. A tulajdonságok később bővíthetők — a mag úgy készült,
> hogy erre nyitott legyen.

## Mit tud most

- **Oldal blokkolása** egy link beillesztésével. A cím normalizálása kényelmes
  (`https://www.youtube.com/watch?v=…` → `youtube.com`), és ismert
  szolgáltatásoknál a társoldalakat is blokkolja (pl. `youtu.be`,
  `m.youtube.com`).
- **DNS-szintű tiltás**, ezért **minden böngészőben és appban** hat, beleértve az
  **inkognitó/privát és vendég** munkameneteket.
- **macOS-en nincs „minden indításnál engedélyezés”**: a háttérszolgáltatás
  egyszeri jóváhagyással települ, és onnantól magától indul — a saját, csak a
  root által írható helyéről, nem az app mappájából, így az app módosítása
  sem ad rendszerjogot. A későbbi kiadásait aláírva, jelszó nélkül veszi át.
- **Súrlódásos, változatos feloldás** (lásd lentebb).
- **Végleges törlés 24 órás türelmi idővel** — a legnehezebb út, ami impulzusból
  nem végezhető el.
- **Időzített menetrend**: egy oldal tiltható csak bizonyos sávokban (pl. munkaidő),
  vagy fordítva, csak bizonyos sávokban engedélyezhető — sablonból vagy saját
  sávval (napok, kezdés, vég). A sor kimondja, mikor vált legközelebb
  („zár 1 ó 30 p múlva”). Szigorítani egy kattintás, **lazítani ugyanúgy
  próbatételekbe kerül**, mint egy feloldás.
- **Aktív idő mérése és statisztikák**: melyik oldalon és appban mennyit töltesz —
  **csak amikor tényleg ott vagy** (fókuszban lévő ablak, aktív fül, nem tétlen),
  nem attól, hogy nyitva van. Ahol a gép a böngésző címét nem látja (macOS-en
  egy frissítés után visszavont engedély), a böngésző-bővítmény mondja meg,
  melyik oldal van elöl — így az oldal kerete akkor is fogy. Napi/heti/havi bontás, top lista, 30 napos idősor,
  az elmúlt 7 nap naponta sávokban (a hét alakja — gépen és Androidon), a
  fókuszban töltött idő naponta (mindhárom platformon; iPhone-on ez az
  egyetlen diagram, mert ott csak a menetek adata igazi), hét-a-héthez
  összevetés. Fiók nélkül minden adat a gépeden marad; bejelentkezve
  a mérés a saját fiókkiszolgálódra is felkerül, végponttól végpontig titkosítva
  (ebből lesz a közös napi keret). Telemetria sehol nincs. Bármikor
  kikapcsolható és törölhető — egyetlen kivétellel: amíg van beállított napi
  keret, a mérés nem kapcsolható ki, és a törlés a MAI napot meghagyja, mert
  abból fogy a keret. Hétfő reggel az app egy **heti visszatekintést**
  is küld értesítésben — az elmúlt 7 nap: mért idő, a legtöbb oldal és app
  (és a trendjük), menetek, feloldások, vagy hogy egy sem volt — és a
  félbemaradt kísérletek: hányszor indult el a lazítás, és nem ért végig — és a
  **megakadások**: a gépen hányszor vitt a tiltó lapra a böngésző-bővítmény
  (a bővítmény számolja, a hídon adja át; a felugró lapján, a beállítás-lapján
  és magán a tiltó lapon is látszik — „Ma ez a 7. megakadás”), a telefonon
  hányszor állította meg a szűrő (hosztonként két percen belül egyszer; a
  statisztika okonként is bontja: melyik szabály dolgozik — és a hetet az
  előző héthez méri, ítélet nélkül). Egy hétről
  egyszer; a gépen
  az app mondja (a háttérben fut, bejelentkezéskor indul), Androidon a szűrő szolgáltatása mondja, az app nélkül
  is (iPhone-on hétfő reggel egy emlékeztető hív oda, a mondat az appban
  születik); a rejtett vagy fedőnevű címet az értesítés
  sem mondja ki. A mondatok **heti naplóban** megmaradnak a statisztikán,
  mindhárom platformon (fél év, a legfrissebb elöl), és fölöttük az áll, ami
  most szólna — bármelyik napon. A sort az írja, ami mindig fut: a gépen a
  segéd (az app nélkül is), Androidon a szűrő; iPhone-on az app, a
  megnyitásakor.

  A **mai napnak külön blokkja van** („Mire ment ma az idő”): oldal és app
  együtt, idő szerint — a heti listákban a hét eleje elnyomná a mát.

  A statisztikán a **nulla nem néma**: az app kiírja, mikor rögzített utoljára
  mért időt. Abból, hogy „ma 0 mp”, önmagában nem derülne ki, hogy tényleg nem
  használtad a gépet, vagy hogy a mérés hasalt el valahol — és a kettőnek más a
  teendője. Ugyanígy szól akkor is, ha a szonda nem kap adatot (macOS-en
  jellemzően engedély kell hozzá; frissítés után a rendszer vissza is veheti),
  és akkor is, ha a mért idő eljut a segédig, de ott nem sikerül eltárolni.
- **Csatorna-szűrő** (asztali böngésző): egy oldalon — például a YouTube-on —
  csak az általad felsorolt csatornák nyílnak meg; a többi csatorna tiltva,
  amíg a szűrő be van kapcsolva. Nem teljes tiltás: a kezdőlap és a keresés
  használható marad — de a nem engedélyezett csatornák videókártyáit a
  bővítmény elrejti, a lejátszó-oldal pedig akkor is tilt, ha a videót a lap
  saját adata szerint nem engedélyezett csatorna töltötte fel. Bekapcsolni
  egy kattintás, **kikapcsolni vagy új csatornát engedélyezni próbatétel** —
  mint a munkameneteknél. A böngésző-bővítményben él (a DNS címet nem lát),
  tehát abban a böngészőben véd, ahová a bővítményt betöltötted — inkognitóra
  nem terjed ki, és ezt nem is állítjuk. A szűrős oldalakon a bővítmény azt
  is méri, **melyik csatorna mennyi időt vitt** (ma + elmúlt 7 nap, a
  beállítási lapján); az adat a gépen marad.
- **Fedőnév a blokkolt oldalakhoz** (mindhárom platform): a lista maga is
  ingerforrás — aki megnyitja az appot, és ott áll előtte a `youtube.com`, az már
  fél lépéssel közelebb van. Minden oldalnak adható saját név, és onnantól a
  felületen az látszik: a soron, a párbeszédek címében, a próbatétel-ablakban és a
  statisztikában is. A valódi cím nem tűnik el: egy gombbal **hat másodpercre**
  előhívható — a készülék azonosítása után (ujjlenyomat, arc vagy kód), ahogy a
  rejtett lista is —, aztán magától visszabújik. A fedőnév levétele is az
  azonosítás mögött van (az felfed), az átnevezés nem. Ez inger-eltávolítás, nem titkosítás:
  a hosts fájlban ott a cím, és ezt a felület is kimondja.
- **Hosztnevek oldalanként** (asztali gép; a lista szinkronnal a telefonra is
  átmegy): egy oldal tiltása több nevet takar (`youtube.com`, `www.youtube.com`,
  `music.youtube.com`, `youtu.be`…), és ezek a nevek mennek a hosts fájlba. A
  lista szerkeszthető: **felvenni egy kattintás** (csak az oldal aldomainje vagy
  ismert társoldala lehet), **levenni próbatétel** — például a YouTube Music
  engedése a YouTube tiltása mellett. Az oldal saját címe nem vehető le, ahhoz
  az oldalt kell törölni. A lista **nevenként** szinkronizál: minden felvétel
  és levétel jelet kap (a változat számát), és a nagyobb jel dönt — a
  kifizetett levétel akkor sem jön vissza, ha a másik gép közben mást írt
  ugyanarra az oldalra; jel nélkül (régi kliens) a bővebb lista nyer, tehát
  versenyhelyzet sosem old fel.
- **A teljes lista elrejthető** (mindhárom platform): egy kapcsoló, és az app
  minden induláskor csukott listával nyílik — csak annyi látszik, hogy „3 oldal
  van blokkolva”. A rejtés az egész felületre szól: a statisztikában
  `1. rejtett oldal` áll a cím helyett (az idő és a „blokkolt” jelölés marad), és
  a felvevő kártya gyorsgombjai is eltűnnek, mert épp a tipikus címek állnak
  rajtuk. Megnyitni **nem egy kattintás**: a készülék azonosítását kéri —
  ujjlenyomat, arc vagy a képernyőzár kódja (Macen Touch ID) —, így a rejtés
  véd is, nem csak nem emlékeztet; és csak a bezárásig marad nyitva. Ahol nincs
  mivel azonosítani, kérésre megnyílik — és kimondja. Fiókkal a rejtés a fiók
  egészére szól: a telefonon bekapcsolva a gépen is rejtve indul a lista, a
  kifizetett kikapcsolás is átmegy — és a rejtett lista kártyája ezt ki is
  mondja; fiók nélkül csendben marad.
- **Fiók és eszközök közti szinkron** (mindhárom platform):
  belépsz ugyanabba a fiókba a másik gépeden, és nem kell újra felvenned a
  listát — a többi eszköz statisztikáját is látod, és legelöl az **összes eszköz
  együtt**: nem eszközönként külön, hanem hogy mennyi ment el összesen. iPhone-on
  ez az egyetlen statisztika, ami valaha látszani fog (az Apple nem enged appnak
  időt mérni más appokban), tehát ott pont ez adja a mérést. A blokkolt oldalak és a mért
  idők **titkosítva** mennek fel: a kiszolgáló csak átlátszatlan bájtokat lát,
  és mivel nem ért belőlük semmit, nem is kell megbízni benne. A kiszolgáló
  néhány száz sor, függőség nélkül, magadnak is futtathatod (`server/`).
  A kijelentkezés **egyetlen blokkot sem visz el** — a szinkron nem kibúvó.
  Két eszköz szerkesztése **mezőnként** fésülődik: a menetrendekből az unió, a
  keretekből a kisebb marad, és lazítás csak azzal megy át, amiért próbatételt
  fizettek — egy régóta nem szinkronizált eszköz ingyenes szerkesztései nem
  hozzák vissza a régi, lazább beállítást. A **végigment törlés sírkövet
  hagy**: egy régi eszköz nem támasztja fel az oldalt, és a törölt oldal nem
  jön vissza körönként a fiókból. Ha ugyanazt az oldalt két eszközön külön
  vetted fel, **egy sorba olvad**, az újabban felvett példány azonosítójával:
  egy régi, később átért törlés az újra felvett oldalt nem viszi magával.
  A kiszolgálót az **asztali app egy gombbal el is indítja**, tehát nem kell
  hozzá se terminál, se Node. Lépésről lépésre:
  [`docs/feature-accounts-sync.md`](docs/feature-accounts-sync.md).
- **Részleges tiltás** (böngésző-bővítmény): nem az egész oldal, csak egy
  darabja — például a YouTube-on egy-egy csatorna. Ezt a DNS-motor **nem tudja
  megcsinálni**, és ez nem hiányzó munka: a DNS csak a hosztnevet látja
  (`youtube.com`), az utat (`/@valaki`) nem, mert az a titkosított kérésen belül
  van. Ami a teljes címet látja, az a böngésző — innen a bővítmény. Cserébe
  **gyengébb réteg**: csak abban a böngészőben él, vendég módban egyáltalán nem
  fut, inkognitóban külön be kell kapcsolni. A teljes oldal tiltása marad
  DNS-szintű és megkerülhetetlen; ez az **ingert** veszi el. A szabálylista a
  fiókon át a többi gépre is átmegy (a telefon hordozza), és szabályonként
  fésülődik, saját jellel: a kifizetett levétel akkor sem jön vissza, ha a
  másik gép közben mást írt az oldalra, és két eszközön felvett két szabályból
  egyik sem tűnik el — akkor sem, ha az egyik eszköz többet szerkesztett.
  [`extension/`](extension/README.md) ·
  [`docs/feature-partial-block.md`](docs/feature-partial-block.md).
- **Napi időkeret oldalanként** (asztali gép + Android): „napi 20 perc YouTube”.
  Ha a mai aktív idő eléri a keretet, az oldal a nap hátralévő részére magától
  visszazár, éjfélkor a keret újraindul. Keretet bevezetni vagy csökkenteni egy
  kattintás, **emelni vagy megszüntetni ugyanúgy próbatételekbe kerül**, mint egy
  feloldás. Amíg van keret, a mérés nem kapcsolható ki — abból fogy.
  iPhone-on ez nem építhető meg (nincs ilyen mérési API), lásd a korlátokat.
  **Közeleg a keret:** ha egy oldal mai keretéből tíz percnél kevesebb van
  hátra, a kezdőlap kártyája és a böngésző lapjai előre szólnak a
  legsürgősebbről — „Ma még 8 perc a kereted: youtube.com.” —, hogy a betelés
  ne érjen váratlanul. Tény, nem tiltás; rejtett listánál a cím nem látszik.

- **Adag-szabály oldalanként** (asztali gép + Android): „2 perc Gemini után
  10 perc szünet, aztán magától kinyílik”. A napi keret testvére: a keret a
  napi összesenről szól, ez arról, hogy egyszerre mennyi fér. Ha egy
  szünetnyi ideig nem használod az oldalt, a számláló tiszta lappal indul.
  Bevezetni vagy szigorítani egy kattintás, **nagyobb adag, rövidebb szünet
  vagy a levétel próbatételbe kerül**. A tiltás nem néma: a böngészőben a
  bővítmény tiltó lapja megmondja az okot és visszaszámol (a szünet
  leteltekor visszautat ad), a telefonon a tartós értesítés beszél. Az óra
  előretekerése nem rövidíti a szünetet: amennyi hátra volt, annyi van hátra.
  Részletek: `docs/feature-burst-limit.md`.

- **App-időkorlát** (Android): „a Retro Bowl 8 perc után dobjon ki, és 5 percig
  ne engedjen vissza”. Más appokat is zárhat magával, és ha akarod, a saját
  üzenetedet írja ki. Szigorítani ingyen van,
  lazítani vagy levenni próbatétel. Két rendszer-engedély kell hozzá, és nem
  rendszerzár: az impulzus ellen véd. Részletek: `docs/feature-app-limits.md`.

- **Zárlat: amikor a lazítás nem drága, hanem nincs** (mindhárom platform).
  Minden más súrlódás DRÁGÍT — a próbatétel ára idő és munka —, de ára van,
  tehát útja is. A zárlat lezárja: egy általad megadott ideig (1 órától 7
  napig) az app **el sem indít** próbatételt lazításra. Nincs feloldás, nincs
  keret-emelés, nincs szabály-levétel, nincs menet-leállítás — nincs mit
  teljesíteni. Blokkolni, szigorítani, menetet indítani közben is lehet, és a
  **zárlat hosszabbítása is ingyen van**; rövidíteni vagy visszavonni sehogy.
  Az indítás visszaveszi azt is, ami félig kint volt: a futó próbatétel
  elszáll, a feloldott oldalak visszazárnak, a folyamatban lévő törlések
  visszavonódnak. A zárlat a fiókon át a **többi eszközödre is átér** (a
  későbbi vég nyer, tehát a szinkron sosem tudja visszavonni), és az óra
  átállítása sem rövidíti meg. Őszinte korlát: ez **nem gépzár** —
  rendszergazdaként a háttérszolgáltatás leállítható, a telefonon az app
  letörölhető (a **törlés-védelemmel** nehezebben); az impulzus ellen véd, nem
  a megfontolt kerülőút ellen.
  [`docs/feature-lockdown.md`](docs/feature-lockdown.md).

- **Törlés-védelem: hogy a törlés ne legyen egy koppintás** (Android). A
  telefonon a védelem egyetlen mozdulattal eltüntethető — hosszan nyomod az
  ikont, „Eltávolítás”, és vele minden blokk. A törlés-védelem elveszi ezt az
  egy gombot: amíg be van kapcsolva (a szokásos, dokumentált eszközadmin), az
  Android előbb a kikapcsolást kéri, és csak utána enged törölni. Bekapcsolni
  egy koppintás; nem lát bele a telefonba, jogot nem kér, és a rendszer
  Beállításaiban bármikor kikapcsolható — nem gépzár, csak súrlódás. iPhone-on
  ezt appból nem lehet, de az app kimondja a rendszer útját (Képernyőidő →
  App-törlések: „Nem engedélyezett”), a döntés helyén.
  [`docs/feature-uninstall-guard.md`](docs/feature-uninstall-guard.md).

- **Indok: miért tiltottad — egy mondat a kísértés pillanatára** (mindhárom
  platform). Az oldalhoz írt saját mondat ott áll, ahol a döntés születik: a
  soron, a feloldás és a próbatétel lapján, és a böngésző tiltó lapján. Nem
  tiltás és nem feloldás: próbatétel nélkül írható és vehető le; a szinkronon
  az oldallal utazik. Lásd `docs/feature-reason.md`.
- **Javaslat a mérésből** (gépen és Androidon). A felvevő kártya egy sorban
  mutatja a hét legnagyobb, nem tiltott idővivőit (legalább fél óra, legfeljebb
  három), egy kattintással tiltva — tükör, nem ítélet; rejtett listánál a sor
  is elmarad. iPhone-on nincs, mert ott nincs oldalankénti mérés.
- **Kategória-csomagok: egy kattintással több oldal** (mindhárom platform).
  *Közösségi*, *Videó és stream*, *Hírek*, *Vásárlás*, *Szerencsejáték*,
  *Felnőtt tartalom* — egy-egy gomb a felvevő kártyán, ami a csomag minden
  oldalát felveszi. Felvenni ingyen (szigorítás),
  levenni oldalanként, a szokásos próbatétellel; ami már fent van, nem számít
  bele. Lásd `docs/feature-category-packs.md`.
- **Zárlat-ablak: heti sáv, amiben a zárlat magától él** (mindhárom
  platform). Aki a munkanapjait akarja védeni, annak a zárlatot minden reggel
  újra el kellene indítania — és pont reggel a legkönnyebb nem elindítani. Az
  ablak (például hétköznap 9-től 17-ig) ezt leveszi róla: a kör az ablak
  végéig szóló zárlatot ír, pontosan azt, amit kézzel is lehet — ugyanaz a
  kapu, ugyanaz a sáv, ugyanaz a tiltó lap. Felvenni ingyen, **levenni
  próbatétel, és csak az ablakon kívül** — bent zárlat van. Az egész hét nem
  zárható le: legalább egy szabad óra marad, különben az ablak csapda lenne.
  Az ablak zárlatát az alvás nem tolja el (az ablak vége az ablak vége), a
  fiókon át a többi eszközre is átér, és a levétel a jelével jön — egy másik
  eszköz csomag-szerkesztése nem támasztja fel. A telefonon is felvehető
  (előre gyártott sávokból vagy saját sávból), módosítható (bővíteni ingyen,
  szűkíteni próbatétel) és levehető (próbatétel); Androidon a szűrő értesítése
  szól, amikor az ablak beér, iPhone-on az app heti emlékeztetőt ütemez rá.
  A gépen a böngésző tiltó lapja az app nélkül is tudja: az app egy hétre
  előre leküldi az ablakokat, és zárva lévő app mellett sem ígér feloldást
  az ablak alatt. Lásd `docs/feature-lockdown-windows.md`.
- **Párban zárolás: a lazítás végén a megbízott jelmondata** (mindhárom
  platform). A próbatétel a saját impulzusod ellen véd — van, akinek az kell,
  hogy a lazítás **más ember döntése is** legyen. Kiválasztasz egy megbízottat
  (társ, barát, szülő), az app sorsol neki egy négyszavas jelmondatot, ami
  egyszer látszik — átadod, és az app csak a lenyomatát tartja meg. Innentől
  **minden lazító próbatétel utolsó lépése** az, hogy ő beírja: a munka a tiéd,
  az utolsó szó az övé. Felvenni ingyen; **levenni próbatétel, a végén az ő
  jelmondatával**. Ötször rossz jelmondat után a kísérlet elölről kezdődik. A
  megbízott a fiókon át a többi eszközre is átér (a jelével: a levétel átmegy,
  egy másik eszköz csomag-szerkesztése nem viszi el), és a lenyomat
  nyelvfüggetlen — a gépen felvett megbízott a telefonon is stimmel. A
  böngésző tiltó lapja és a gyorsbillentyűs réteg a kísértés pillanatában
  kimondja, hogy a feloldás útja az ő jelmondatával ér véget. Őszinte
  határ: nem gépzár, és ha a jelmondat elvész, a megbízottat nem lehet levenni.
  Lásd `docs/feature-partner-lock.md`.
- **Kulcsszó-szabályok: bármely oldalon, ha a cím tartalmazza** (gép +
  böngésző; a telefonon a hosztnévben tilt). A blokklista egész oldalakat lát, a
  részleges szabály egy oldal egy útvonalát — ez a harmadik: egy szó
  (`shorts`, `reels`, egy játék neve), és a böngésző minden címet a tiltó
  lapra visz, amiben szerepel, a hosztnévben is — és a lap **címsorában** is
  (egy videó címe a webcímben nincs benne, a címsorban igen). Felvenni ingyen
  (a leggyakoribb csapdák egy koppintással: shorts, reels, live, stream), **levenni
  próbatétel**; a szó addig marad, amíg a próbák meg nincsenek, és újat
  felvenni közben is ingyen lehet. A tiltó lap kimondja, melyik szó fogott. A
  lista a fiókon át a többi eszközre is átér (a jelével; azonos jelnél a
  bővebb nyer), és a telefonon is szerkeszthető — ugyanazzal a szabállyal.
  Őszinte határ: a gépen csak a böngészőben tilt, ahova a bővítmény telepítve
  van; a telefonon a hosztnévben tilt (a rendszer-infrastruktúra és a saját
  fiókkiszolgáló sosem), az útvonalat és a címsort ott nem látja senki. Lásd
  `docs/feature-keywords.md`.
- **Munkamenetek: „most csak ez mehet”** (gép, Android, iPhone). A blokklista arról szól,
  mi NE menjen; a munkamenet fordítva: csinálsz egy csomagot (pl.
  „Nyelvtanulás”), felsorolod, mi mehet alatta, és megadod, meddig tartson.
  Amíg tart, **minden más tiltva**. Egy **gyorsbillentyűs réteg** (alapból ⌘⌥B, illetve
  Ctrl+Alt+B — a kombináció átállítható) bárhonnan előhozza, és számbillentyűvel indít — mert aki leül
  dolgozni, nem fog előbb ablakot keresni. Indítani és hosszabbítani ingyen van,
  **leállítani próbatétel**; a futó csomag közben nem szerkeszthető. A
  fehérlistát a gépen a böngésző-bővítmény érvényesíti (csak ott látszik a
  teljes cím) — a menet indulásakor **a már nyitott lapot is lezárja**, nem
  csak a következő navigálást —, az appoknál a réteg **szól, de nem tilt**. A
  böngésző nem „tiltott app”: benne a nyitott oldal dönt; ha egy nem engedett
  oldal mégis látszik, a réteg kimondja, hogy abban a böngészőben a
  fehérlistát most senki nem tartja be.

  **A telefonon ez erősebb**: ott a DNS-szűrő minden névfeloldást lát, tehát
  bővítmény nélkül betartatja a fehérlistát — szűk, tételesen indokolt
  kivétellel (értesítés, kapcsolat-ellenőrzés, óra, a saját fiókkiszolgálód),
  mert egy telefon, aminek minden névfeloldása elhasal, nem korlátozott, hanem
  használhatatlan. Indítani és leállítani mindkét telefonon lehet — a
  leállítás ott is próbatétel. Új csomagot felvenni is lehet a telefonon
  (név, engedett oldalak, hossz); szerkeszteni, törölni és heti ablakot adni
  a gép dolga — a telefon csak hozzáad.

  **Statisztika a menetekről, minden eszközről:** hányszor ültél le dolgozni és
  hányat vittél végig, mai és heti bontásban. Minden eszköz vezeti a saját
  naplóját, és a napló utazik a fiókon — ha ugyanazt a menetet két eszköz is
  lezárja, az EGY menet marad. A „korán leállítva” sor szándékosan nem
  szégyenpad: ha sokszor fordul elő, nem a csomaggal van baj, hanem a hosszal.
  A menet-nap és a menet-óra is: melyik napon és melyik órában ülsz le a
  legtöbbször (négy hétből, a hét napjainak és az órák sávjával, a heti
  mondatban is) — és a menet-óra alatt a csúcs-óra gombjának párja: heti ablak
  a menet-órára, hogy a menet magától induljon, amikor úgyis leülnél. Ha a
  csúcs-óra a menet-óra, vagy a csúcs-nap a menet-nap, a statisztika és a
  heti mondat kimondja: a kéz akkor jár, amikor le szoktál ülni. A
  menet-sorozat is: hány napja ülsz le minden nap — a statisztikán a napló
  rekordjával, a heti mondatban, a böngésző lapjain és a döntés helyein (a
  kártya, a réteg, az Android sáv), a menet gombja mellett, nem helyette.
  Kettőtől; egy nap nem sorozat, a megszakadt sorozat nem bűn, csak nulla.

  **Heti ablak: a menet magától indul** (gép + telefon). A csomag kaphat egy
  ablakot („hétköznap 9:00–12:00”): abban a menet magától indul, és az ablak
  végéig tart — a telefonon is, mert az ablak a csomaggal szinkronizál. Felvenni
  és bővíteni egy kattintás, **szűkíteni vagy levenni próbatétel**; a
  leállított menet ugyanabban az ablakban nem indul újra (a napló az őr). Az
  ablak vége az ablak vége: a laptop alvása nem tolja el. Egy másik csomag
  futó menetét az ablak nem állítja le, hanem **rárétegződik**: amíg tart,
  csak az mehet, amit mindkét csomag enged (az indító lap előre szól), és a
  saját menete ott indul, ahol a másik véget ért. Így se egy ingyen felvett
  ablak nem vet véget egy hosszú menetnek, se egy 8:59-kor indított laza
  menet nem váltja ki az ablakot; a saját csomag egyperces kézi menete pedig
  nem költi el az ablakot.
  **Tíz perccel előtte értesítés jön** mindhárom platformon, mint a
  zárlat-ablak előtt — a menet is lezár mindent, ami nincs a csomagban (az
  iPhone-on a rendszer ütemezi, mert ott az app nem fut a háttérben).
  Őszinte korlát: egy
  eszköz, ami a leállításkor nem volt hálózaton, a szinkronig újraindíthatja a
  hátralévő részre — a hiba iránya a szigorúbb, és a leállítás ott is próbatétel.

  A gépen a fehérlistát KIZÁRÓLAG a bővítmény tudja betartatni, ezért az app és
  a gyorsbillentyűs réteg is **szól, ha az nincs összekötve**, vagy ha
  inkognitóban nem fut — enélkül az indítás csendben nem tiltana semmit a
  böngészőben. Az óra átállítása sem
  rövidíti meg a menetet: amennyi hátra volt, annyi van hátra. Lásd
  [`docs/feature-focus-sessions.md`](docs/feature-focus-sessions.md).

## Képernyőképek

| Főképernyő (asztali) | Feloldási próbatétel |
|---|---|
| ![Főképernyő](docs/images/desktop-home.png) | ![Próbatétel](docs/images/desktop-challenge.png) |

| Időzített menetrend | Elrejtett lista |
|---|---|
| ![Menetrend](docs/images/desktop-schedule.png) | ![Elrejtett lista](docs/images/desktop-list-hidden.png) |

![Statisztika](docs/images/desktop-stats.png)

![Letöltőoldal](docs/images/website.png)

## Letöltés és frissítés — mint egy áruházból

A telepítés egy kattintás, és az appok **maguktól frissülnek**:

- **Letöltőoldal:** `https://david-getta.github.io/app_blocker/` — felismeri a
  platformodat, és a legfrissebb telepítőt kínálja. (A GitHub Pages
  bekapcsolása után él; lásd [`docs/releasing.md`](docs/releasing.md).)
- **Asztali (Windows/macOS):** az app a háttérben ellenőrzi és letölti az új
  verziót, majd egy gombbal újraindulva telepíti — mint az áruházi frissítés.
  **Kivétel:** a v0.4.241-nél régebbi Mac-appok a v0.4.257 óta kiadott
  verziókat nem látják (a Mac frissítő-csomagjának neve megváltozott, és
  ezt csak a v0.4.241 óta értik) — ha ilyen fut, egyszer töltsd le kézzel az
  új DMG-t; utána megint magától frissül.
- **Android:** a Play Áruházon kívül telepítve is figyeli az új kiadást, és egy
  gombbal frissít; Play Store-ból az áruház frissíti.
- **iPhone:** App Store / TestFlight (az Apple szabályai miatt ez az út).

Új verzió kiadása a fejlesztőnek **egyetlen parancs** (`git tag v0.2.0 && git
push origin v0.2.0`) — a GitHub Actions megépíti mindhárom platformra és közzé
teszi. Részletek: [`docs/releasing.md`](docs/releasing.md). A verziók listája
egy helyen, a jegyzetek címével: [`docs/changelog.md`](docs/changelog.md)
(a git-történetből írja a `scripts/changelog.js`).

### Jó, ha tudod — telepítés után

Ugyanaz a lista, ami a letöltőoldalon áll; itt azért, hogy a README-ből se
hiányozzon.

- **Rendszerkövetelmény:** macOS 13 (Ventura) vagy újabb, Windows 10 vagy
  újabb. A v0.4.257 óta az asztali app az Electron 44-en fut, ami a macOS
  12-t már nem támogatja. macOS 12-n (és régebbin) az app azon a verzión
  marad, ami fut rajta, és a v0.4.241 óta kiadott verziók a verziószámuk
  alatt ki is mondják, miért nem frissülnek tovább. Az utolsó verzió, ami
  macOS 12-n még elindul, a v0.4.256: ha régebbi fut, a DMG-je kézzel
  letölthető a [v0.4.256 kiadásról](https://github.com/David-Getta/app_blocker/releases/tag/v0.4.256)
  (a letöltőoldal mindig a legújabbat kínálja, az macOS 13-at kér). macOS-en az app első
  megnyitásakor a rendszer megkérdezi, küldhet-e értesítést: engedd meg,
  különben a szünet vége és a betelő keret jelzése elmarad. Az
  **„Értesítés kipróbálása”** gomb megmutatja, hogy működik.
- **Windows / macOS:** a telepítő egyszer kér rendszergazdai jóváhagyást a
  védelemhez (a segéd ettől tud a hosts fájlba írni). macOS-en nem kér újra
  minden indításnál. macOS-en a telepítés egyszer kb. 28 MB-ot tölt le (a
  hivatalos Node.js-t, amin a háttérszolgáltatás fut), és macOS 13.5-öt kér.
  A v0.4.260 előtt telepített védelmet az app egy sávval áthelyezi a védett
  helyre (egy jelszó).
- **Windows, a v0.4.227 előtti telepítés:** az app addig nem érte el a
  segédet (a csatorna csak olvasható volt a nem emelt appnak), ezért a
  „Védelem telepítése” gomb ott maradt. Frissítés után egyszer még kérd a
  telepítést: az app kulcsot kap, és onnantól a segéd csak vele beszél.
- **macOS első indítás:** amíg nincs Apple fejlesztői aláírás, a macOS 15
  (Sequoia) és újabb kukába teszi az appot („Rosszindulatú szoftver
  blokkolva”) — ez nem kártevőt jelent, csak azt, hogy nincs aláírva. A
  **DMG**-t töltsd le (a `.zip` a frissítéshez van), húzd az
  *Alkalmazások* mappába, majd egyszer Terminálban:
  `xattr -dr com.apple.quarantine /Applications/Breaker.app` — ez a letöltési
  karantén jelzőt veszi le, semmi mást nem kapcsol ki. Ha a rendszer már
  kukába tette, előbb húzd vissza.
- **Az idő mérése külön engedély:** a rendszer csak engedéllyel árulja el,
  melyik ablak van előtérben — macOS-en az *Automatizálás* alatt, Androidon a
  *Használati hozzáférés* alatt adható meg. Aláírás nélkül a macOS minden új
  verziót külön appnak lát, tehát frissítés után újra kérheti; az app
  kiírja, és megmondja, hol. Amíg nincs adat, a napi időkeret sem fogy.
- **Android:** a Play Áruházon kívülről telepítve a rendszer egyszer rákérdez
  az „ismeretlen forrás” engedélyre; a VPN-alagút engedélyét az első
  bekapcsolás kéri.
- **Ha egy tiltott oldal mégis megnyílik:** az önteszt ötpercenként nézi, a
  rendszer feloldója tényleg a tiltó címre küldi-e a tiltott neveket, és
  szól, ha nem (tipikusan egy VPN-kliens saját feloldója, vagy más program
  is írja a hosts fájlt) — a *Tiltás ellenőrzése* gombbal azonnal is. Amit
  nem lát: a böngésző saját DoH-ját (lásd lent, az őszinte korlátoknál).
- **Böngésző-bővítmény:** az app kimásolja egy állandó mappába (az oldal
  *Részek* párbeszédében: *Mappa megnyitása*); ezt kell **egyszer** betölteni
  a böngésző fejlesztői módjában, frissítés után a böngészőben elég a
  Frissítés gomb. Gyengébb réteg, mint a DNS-szintű tiltás: csak abban a
  böngészőben él, vendég módban nem fut, inkognitóban külön engedély kell.

## A feloldás filozófiája

A blokkolás bekapcsolása **egy kattintás**. Kikapcsolni **nem az** — ez a lényeg.

- Minden feloldás egy több lépéses **próbatétel-sorozat** (átgépelés,
  fejszámolási lánc, memória-kód, visszafelé gépelés, kötelező várakozás).
- A tartalom **minden alkalommal frissen, véletlenül** generálódik — nincs mit
  „betanulni”.
- A típusok **kombinációja változik**, és nem ismétlődik kétszer egymás után.
- Aki **gyakran old fel, annak nehezebb lesz** (automatikus nehézség-emelés az
  elmúlt 7 nap alapján).
- A **DELAY** lépés valós idejű várakozás (akár 10–120 perc), aminek a végén csak
  egy szűk **10 perces ablakban** vehető át a feloldás — különben az egész
  kísérlet elölről indul.
- A megváltott szünet **vége nem meglepetés**: két perccel a visszazárás előtt
  egy értesítés szól („youtube.com 2 perc múlva újra zárva”) — a gépen és
  Androidon az app nélkül is, iPhone-on előre ütemezve.

Részletek: [`docs/challenge-spec.md`](docs/challenge-spec.md).

## Felépítés

| Platform | Technológia | Blokkolás módja |
|----------|-------------|-----------------|
| Windows + macOS | Electron + Node helper | rendszer `hosts` fájl, tamper-védelemmel |
| Android | Kotlin + Jetpack Compose | helyi `VpnService` DNS sinkhole |
| iOS + macOS | SwiftUI + Network Extension | `NEPacketTunnelProvider` DNS-szűrő |

A blokk-logika, a próbatétel-motor és a bíró **közös algoritmus** minden
platformon. Referencia: TypeScript (`node --test` fedi); Kotlin és Swift ennek
pontos tükre. Részletek: [`docs/architecture.md`](docs/architecture.md).

```
desktop/   Electron app + privilegizált helper (Win/Mac)   → docs/desktop.md
server/    szinkron-kiszolgáló (Node, függőség nélkül)     → server/README.md
android/   Gradle projekt (Kotlin, Compose)                → docs/android.md
ios/       XcodeGen projekt (iOS + macOS, közös Swift mag) → docs/ios-macos.md
website/   letöltő landing oldal (GitHub Pages)
.github/   CI/CD: teszt, build és kiadás minden platformra → docs/releasing.md
docs/      architektúra, próbatétel-spec, funkciótervek, kiadási útmutató
```

Dokumentáció:
[architektúra](docs/architecture.md) ·
[próbatételek](docs/challenge-spec.md) ·
[menetrend](docs/feature-schedules.md) ·
[idő-mérés és statisztika](docs/feature-usage-stats.md) ·
[fiók és szinkron](docs/feature-accounts-sync.md) ·
[kiadás](docs/releasing.md)

## Gyors indítás

```bash
# Desktop (a mag + hosts-motor tesztjei itt is lefutnak)
cd desktop && npm install && npm test && npm start

# Android (a közvetlen letöltésű íz; a Play-be menő a `play`)
cd android && ./gradlew assembleDirectDebug

# iOS / macOS (macOS + Xcode kell)
cd ios && xcodegen generate && open Breaker.xcodeproj
```

## Állapot és tesztelés

- **Szinkron-kiszolgáló:** 11 teszt a valódi HTTP-n keresztül (`server/`), és
  a kliensek is a VALÓDI kiszolgálóval futnak végig — asztalon és Androidon is,
  gyerekfolyamatként indított kiszolgálóval. ✅ Zöld.
- **Desktop:** teljes `node:test` lefedettség a blokklistára, a próbatétel-motorra,
  a bíróra (session + hosts fájl end-to-end), a menetrendre, a napi keretre és az
  idő-mérésre — a segéd IPC-jét támadó integrációs teszttel együtt. Mellette egy
  Playwright-füstteszt hajtja végig a valódi felületet (feloldási folyamat,
  beillesztés-tiltás, keret-mérő, a „régi a háttérszolgáltatás” és a „nem kap
  adatot a mérés” figyelmeztetés, a fedőnév és a lista elrejtése — utóbbi arra is,
  hogy újraindítás után is rejtve marad, és hogy közben az ablakban sehol nem
  marad ott egy blokkolt cím). Mindez sötét és világos témában is. ✅ Zöld.
- **Akadálymentesség:** a felület füstpróbái (a gépen a nézetek és a
  párbeszéd-ablakok mindkét témában, a böngésző-bővítmény lapjai, a
  letöltőoldal) minden pusholásnál lefuttatják az axe-core ellenőrzését — minden
  szabálysértés bukás —, és a billentyűzetet is próbálják: az ablakba ugró
  fókuszt, a Tab-kört, az Esc-et, a visszatérő fókuszt, és hogy a kétmásodperces
  frissítés nem viszi el a fókuszt. ✅ Zöld. A telefonokon a felolvasó-jelölés
  (TalkBack, VoiceOver) kézzel készült, automatikus próba nincs rá; és hogy a
  felolvasó ténylegesen mit mond, azt egyik platformon sem hallgatta végig senki.
- **Android:** a platformfüggetlen mag és a bitszintű `DnsEngine` JVM-en
  unit-tesztelt, Android SDK nélkül futtatva (`android/jvm-tests`, négyszáznál
  több teszt). ✅ Zöld. A teljes APK-hoz SDK kell — a CI buildeli.
- **iOS/macOS:** a CI macOS-futója minden pusholásnál lefordítja az
  XcodeGen-projektet (aláírás nélkül), és `swift test`-tel lefuttatja a Swift
  mag tesztjeit (`ios/SharedTests`, kétszáznál több teszt). ✅ Zöld. A valódi
  alagút (Network Extension) viselkedése csak eszközön derül ki — a CI a
  logikát és a fordítást fedi, VPN-t nem futtat.
- **A három mag ugyanazt mondja — közös fixtúrák** (`fixtures/`): a gép
  tesztje kiszámolt bemeneteket és eredményeket ír, a Kotlin és a Swift a saját
  magjával visszajátssza, és bájtra egyeznie kell. Ma kilenc fájl: az
  összefésülés, a döntés, a menetrend, a zárlat-ablakok, a statisztika és a
  menet-napló (`merge-cases.json`); a szöveg-tisztítás, a részleges szabály,
  az engedélyezett app és a csomag neve (`text-cases.json`); a párosító kód;
  a heti mondat; a titkosítás (a gép burkol, a telefon nyit); a próbatétel
  válasza; a napi keret és a dróton jövő mai összegzése; a munkamenet magja;
  és a dróton jött rekordok olvasása — egy rossz elem nem viszi a többit
  (`wire-cases.json`). A böngésző-
  bővítmény a szöveg-fixtúra szabály- és kulcsszó-részét a kiszállított
  fájljain játssza vissza. A fixtúrák többsége már az első futásán valódi
  eltérést fogott — egy fél emodzsit a fedőnév végén, a görög szó végi
  szigmát, a helyreállító kód grafémás szűrését, az út hosszának más
  mértékegységét a bővítményben. ✅ Zöld.

Amit érdemes futtatni fejlesztés közben:

| Parancs | Mit ellenőriz |
|---|---|
| `cd desktop && npm test` | a teljes desktop tesztkészlet (build + fordítás + futtatás) |
| `cd desktop && npm run ui:check` | a renderer tényleg betöltődik és végigkattintható (fejetlen Chromium); ha az `axe-core` telepítve van, az akadálymentességi próbával együtt |
| `cd desktop && npm run ui:shots` | ugyanaz, plusz frissíti a `docs/images` képeket |
| `cd android/jvm-tests && gradle test` | az Android mag SDK nélkül |
| `cd ios && swift test -c release -Xswiftc -enable-testing` (macOS) | a Swift mag tesztjei és a közös fixtúrák visszajátszása, ahogy a CI futtatja (optimalizálva: a tiszta Swift scrypt hibakereső módban lassú) |
| `UPDATE_MERGE_FIXTURE=1 npm test` (és a többi `UPDATE_…_FIXTURE`) | egy közös fixtúra újraírása a gép szabályából — utána a Kotlin és a Swift teszt mutatja, hol csúszott el a tükör |
| `node scripts/check-all.js` | mind az alábbi őrök egyben (a mappában lévő összes `check-*.js`), és hogy a CI mindet futtatja-e |
| `node scripts/check-text.js` | magyar idézőjel-párok (Kotlinban lezáratlan sztring = fordítási hiba) |
| `node scripts/check-kotlin-imports.js` | hiányzó import a saját mag-típusainkra a Compose-fájlokban |
| `node scripts/check-core-sync.js` | a TS/Kotlin/Swift mag számai (nehézségi szintek, határidők, plafonok) és a hosztnév-kiegészítés listája egyeznek-e, és nincs-e nyelv- vagy naptárfüggő hívás a magban |
| `node scripts/check-ui-wiring.js` | van-e olyan gomb a felületen, amihez nem tartozik kezelő |
| `node scripts/check-enforcement.js` | a döntést tényleg MEGKÉRDEZI-e valaki (a hosts fájltól a frissítés-keresésig) |
| `node scripts/check-infra-allow.js` | a munkamenet kivétellistája szűk maradt-e |
| `node scripts/check-wire-names.js` | a dróton menő mezőnevek egyeznek-e mind a három nyelvben, és nem keletkezik-e őrizetlen kulcs |

A CI mindet futtatja minden pusholásnál.

**Miért van ennyi ellenőrző.** A projekt visszatérő hibafajtája nem a rossz
logika, hanem a NÉMA hiba: a mag megvan, teszt is van rá, csak épp senki nem
hívja — vagy a szöveg mond valamit, amit az app már nem tart be. Ilyenkor semmi
nem hasal el: a fordítás jó, a tesztek zöldek, az app hibátlannak látszik, és a
tiltás nem történik meg. A felhasználó pedig azt hiszi, védve van.

Két valódi példa ebből a repóból: az „Új csomag” gomb egy kiadáson át ott volt
kezelő nélkül, és a statisztika-képernyő hónapokig azt írta, hogy a mérés nem
hagyja el a gépet — miközben a közös napi keret miatt már feltöltődött. Ezért
minden ellenőrző úgy készült, hogy SZÁNDÉKOSAN elrontottuk a védett dolgot, és
megnéztük, tényleg elhasal-e.

## Őszinte korlátok

A Breaker **önkontroll-eszköz** olyasvalakinek, aki *segíteni akar magának* — nem
kártevő-elleni és nem szülői felügyeleti szoftver. Elszánt, technikailag hozzáértő
felhasználó meg tudja kerülni (admin jogok, egyedi DNS/DoH-proxy stb.). A cél a
**súrlódás** akkora növelése, hogy a pillanatnyi késztetés ne legyen elég a
feloldáshoz. A megkerülési utakat nyíltan dokumentáljuk az
[`docs/architecture.md`](docs/architecture.md) végén.

Néhány konkrét dolog, amit érdemes előre tudni:

- **iPhone-on nincs idő-mérés, tehát napi időkeret sincs.** Az Apple nem ad
  appnak hozzáférést ahhoz, hogy más appokban vagy weboldalakon mennyi idő
  telik; az egyetlen ilyen API külön, egyenként engedélyezett entitlementhez
  kötött. A blokkolás és a heti menetrend iPhone-on is ugyanúgy működik.
- **macOS-en a böngésző-DoH kikapcsolása profil nélkül nem kötelező.**
  A Chrome, az Edge, a Chromium és a Brave a gépszintű beállítást csak
  ajánlásnak veszi, tehát a böngésző beállításaiban visszakapcsolható. A
  Firefox zárolja (a beállítása szürke), de a felhasználó saját beállítása —
  egy parancs a Terminálban, rendszergazda nélkül — felülírja. Windowson ez
  házirend-kulcs, ott zár. Aki Macen is zárat akar, az app beállításaiból
  (Kinézet panel) elmenthet egy konfigurációs profilt, és maga telepíti: a
  profilból jövő érték mind az öt böngészőben kötelező, és a panel
  böngészőnként kimondja, mi érvényes. Bármikor eltávolítható — súrlódás, nem
  lakat; hogy a böngésző tényleg kötelezőnek vette-e, a chrome://policy
  (Firefoxban az about:policies) oldalon látszik.
- **A gép csak öt böngésző saját DoH-ját kapcsolja ki:** a Chrome, az Edge, a
  Chromium, a Brave és a Firefox házirendjét ismeri. Más böngésző (például az
  Opera, a Vivaldi vagy az Arc) saját titkosított DNS-e, ha be van kapcsolva,
  a hosts-tiltás mellett oldhat fel — ezeknél a böngésző beállításaiban kell
  kikapcsolni. Ha a bővítmény be van töltve és össze van kötve az appal, ott a
  listán lévő oldalakat a DNS-től függetlenül is a tiltó lapra viszi.
- **Androidon a rendszer szigorú Privát DNS-e megkerüli a szűrőt** (megadott
  kiszolgálónévvel a névfeloldás TLS-en, a VPN mellett megy). Kényszeríteni
  nem tudjuk; az app észleli, a korong és a tartós értesítés kimondja, és a
  hálózati beállításokhoz visz. Az „Automatikus” mód rendben van.
- **Androidon a böngésző saját biztonságos DNS-e is megkerülheti a szűrőt**, ha
  a böngészőben külön szolgáltató van megadva (Chrome: Beállítások › Adatvédelem
  és biztonság › Biztonságos DNS). Az alapállás — a jelenlegi szolgáltatóval —
  rendben van: ilyenkor a böngésző is a szűrőt kérdezi. A Firefox ALAPBÓL
  bekapcsolt titkosított DNS-ét a szűrő a szabványos jelzéssel (a
  `use-application-dns.net` „kanárival”) kikapcsoltatja — a KÉZZEL bekapcsoltat
  nem. A gépen ezt házirend kapcsolja ki; a telefonon ilyen házirend
  eszközkezelés nélkül nincs. Amit a két telefon megtehet: a kézzel megadott
  szolgáltató nevét a böngésző induláskor a szűrőn át keresi meg — ha ez egy
  ismert titkosított-DNS-kiszolgáló neve, a főképernyő kártyája kimondja,
  melyik és mikor (tiltás nélkül: egy elrontott DNS-beállítás az egész
  internetet vinné el). Csak a listán lévő neveket ismeri fel, és azt nem
  látja, melyik app kérdezett — a csend tehát nem bizonyíték.
- **A törlés-védelem nem gépzár.** Az eszközadmin elveszi az egykoppintásos
  törlést, de a rendszer Beállításaiban (Biztonság → Eszközadmin-alkalmazások)
  próbatétel nélkül is kikapcsolható — nem tudjuk megakadályozni, és nem is
  tettetjük. A cél a pár másodperc gondolkodás, nem a lehetetlenné tétel.
  Always-on VPN-t sem kényszerít: ahhoz eszköz-tulajdonos DPC kellene, ami
  sokkal több — mi nem vagyunk az.
- **A gépen az app törlése nem lazít — de az őrnek is vannak határai
  (v0.4.258):** a futó háttérszolgáltatás a törölt appból is tovább tilt a
  beállított szabályokkal. Ha nem fut, és az app binárisa nincs meg (macOS-en
  legkésőbb a gép újraindítása után), vagy az app a helyén van, de a
  szolgáltatás percek óta nem indul el, egy kis őr a lista teljes, szigorú
  blokkját tartja a hosts fájlban (a szünetelő oldalt is), és a kézzel
  kivettet visszateszi. Windowson csak tartós eltűnés után (kb. 5–10 perc),
  hogy egy frissítés közben ne zárjon le mindent. Az áthelyezés is
  eltűnésnek számít (macOS-en csak a régi elrendezésben — a védett helyről
  futó háttérszolgáltatást az app törlése vagy áthelyezése nem érinti);
  lemezképről futó appra a segéd nem települ; a meglévő telepítéseken az őr a
  háttérszolgáltatás frissítésével (egy jelszó, vagy macOS-en a következő
  újraindítás) kerül fel.
- **A Mac védett futtatókörnyezetének is vannak határai (v0.4.260):** az
  első telepítést a rendszergazda hagyja jóvá — azt, amit a gépen lévő app
  felkínál, ezért az Alkalmazások mappából, rendszergazda telepítse; a csendes
  frissítés a projekt kiadási kulcsában bízik; amíg a kiadások aláíratlanok,
  a háttérszolgáltatás csak protokollváltáskor, egy jelszóval frissül; macOS
  13.0–13.4-en nem települ (ott a régi elrendezés marad, amíg a rendszer nem
  frissül); egy v0.4.260 előtti app frissítő gombja a régi elrendezést tenné
  vissza. [`docs/architecture.md`](docs/architecture.md#a-segéd-a-saját-védett-futtatókörnyezetéből-fut-macos-151)
  [`docs/desktop.md`](docs/desktop.md#az-őr-ha-az-app-eltűnik-v04258)
- **A gépen az önteszt tényt mond, nem garanciát:** ötpercenként a rendszer
  feloldóját kérdezi a tiltott nevekről, és szól, ha nem a tiltó címre
  oldódnak — a böngésző saját DoH-ját viszont nem látja.
- **A menet-sorozat a naplóból számol:** fiók nélkül minden eszköz a
  sajátjából, fiókkal a közösből — a telefonon leült nap a gépen is számít,
  ha a napló odaért. A menet a végének helyi napjára számít, a futó menet
  csak a végén; a nap a helyi óra szerint fordul.
- **A gépen a mérés és a gépi értesítések csak amíg az app fut** (a mért
  idő, amiből a napi keret és az adag fogy; az adag-betelés, a heti ablak
  menetének indulása, a hétfői visszatekintés, a sokadik megakadás, a
  csúcs-óra és a menet-óra előjelzése): a háttérben ülő védelem nem lát bele
  a felhasználó munkamenetébe, és értesíteni sem tud. Ezért az app a
  háttérben fut tovább — az ablak bezárása csak elrejti —, és
  bejelentkezéskor magától indul, ablak nélkül (macOS-en egy felhasználói
  indító-ügynök, Windowson az indítási lista és egy tálca-ikon). Ami marad:
  a szándékos kilépés (a menüből, a tálcáról) és a rendszer saját
  kapcsolója az indítási listán megállítja a mérést, amíg az app újra nem
  indul — a tiltás ettől él, a keret viszont nem fogy. Ezt a felület a
  kilépés gomb alatt kimondja; a rendszer kapcsolóját az app nem írja felül.
  Aki ezt a rést is be akarja zárni, bekapcsolja a **mérés-őrt** (a
  Statisztika kártyán): ha az app nem jelentkezik, a keretes és adagos
  oldalak zárva, amíg vissza nem jön — bekapcsolni ingyen, kikapcsolni
  próbatétel.
  A telefonon a szűrő szolgáltatása (Android) és a rendszer (iPhone) az app
  nélkül is szól. A heti ablak menetét a segéd az app nélkül is
  elindítja, a telefon szűrője betartatja, és a böngésző is: az app egy hétre
  előre leküldi a bővítménynek az ablakokat, és ha az app nem válaszol, a
  bővítmény a most tartót tartja be. Két rés marad, mindkettő a szigorúbb
  irányba: amit az app utolsó szava óta máshol (a szinkronon át) vettél le,
  azt a böngésző az app következő indulásáig még betartja; és egy hétnél
  tovább zárva tartott app után a böngésző nem tud a további ablakokról —
  azokat a gépen akkor csak a segéd indítja el, a böngésző nem tartja be.
- **Hogy egy gépi értesítés tényleg látszott-e, azt az app nem tudja** —
  csak azt, ha a rendszer visszautasította; ezt a beállítások lapja csendben
  kimondja, a bekapcsolás helyével. (A v0.4.257 óta tényleg: előtte az app ezt
  a jelzést nem kapta meg, és a sor sosem jelent meg.) macOS-en a megtagadott engedély (és ha a
  rendszer az aláíratlan app értesítését nem fogadja el) ilyen
  visszautasítás; Windowson a kikapcsolt értesítést a rendszer nem
  feltétlenül jelzi vissza, és egy fókusz-mód elnémítását egyik rendszer sem.
  Erre van az **„Értesítés kipróbálása”** gomb: egy
  kattintás, és a saját szemeddel látod. A telefonon a rendszer előre
  megmondja, ha a Breaker értesítései ki vannak kapcsolva: ilyenkor a
  beállítások között egy kártya kimondja, mi marad el, és a kapcsolóhoz visz.

## Következő lépések (ötletek a bővítéshez)

Amit a lista korábban tartalmazott és azóta elkészült: **időzített szabályok**
(heti menetrend, a lazítás próbatételhez kötve), a **statisztikák** (aktív idő
oldalanként és appokként), a **napi időkeret** (a mérés és a blokkolás
összekötve, [`docs/feature-daily-limit.md`](docs/feature-daily-limit.md)) és az
**iOS-mag fordítása és tesztjei a CI-ban** (macOS runneren, aláírás nélkül —
a Swift-tükör minden pusholásnál fordul, és a mag tesztjei is lefutnak), és a
**párban zárolás** (a lazítás végén a megbízott jelmondata,
[`docs/feature-partner-lock.md`](docs/feature-partner-lock.md)), és a
**kulcsszó-szabályok** (bármely oldalon, ha a cím tartalmazza — a böngészőben,
[`docs/feature-keywords.md`](docs/feature-keywords.md)), és a **megakadások**
(hányszor állított meg a tiltás — ma, a héten, okonként, óránként, oldalanként;
a sokadiknál egy lépést javasol, tíz perccel a csúcs-óra előtt előre szól, és
ha nem kéred, csendben marad; a hét az előző héthez mérve, kulcsszavanként is;
az órák sávja, és a csúcs-óra ott is, ahol a kísértés van — a tiltó lap, a
felugró lap, a réteg, a telefon kártyája; a csúcs-nap és a menet-nap (melyik
napon csúszik a kéz, és melyiken ülsz le — négy hétből, a hét napjainak
sávjával, a heti mondatban is; a csúcs-napon a tiltó lap, a felugró lap, a
réteg és a telefon kártyája kimondja, hogy ma van); a menet-óra (mikor ülsz
le a legtöbbször — a heti mondatban is, a döntés helyein kimondva, tíz
perccel előtte előre szólva, a fedése kimondva, és egy kattintás a heti
ablakig a statisztikáról, a kártyáról és a böngésző lapjairól); a mért idő
napja a döntés helyén is (a gépi kártya és a réteg, az Android kártya
kimondja, ha ma van); és ha a csúcs-óra a menet-óra, a statisztika és a
heti mondat kimondja — és ha a csúcs-nap a menet-nap, ugyanúgy; a
menet-sorozat (hány napja ülsz le minden nap — a
statisztikán a napló rekordjával, a heti mondatban, a böngésző lapjain és a
döntés helyein, a menet gombja mellett); az értesítésről, a felugró lapról és
a tiltó lapról egy kattintás a menetig, a csúcs-órára egy kattintás a heti
ablakig — a telefonon és a böngésző lapjairól is —, és ha egy csomag ablaka
már fedi, a statisztika kimondja —
[`docs/feature-usage-stats.md`](docs/feature-usage-stats.md)).

Ami még hátravan:

- **Tartalom-alapú blokkolás** (a kulcsszó a webcímet és a lap címsorát
  nézi, nem az oldal szövegét; a DNS-szint egész domaineket lát).
- **IP-szintű szabályok** az egyedi DNS/DoH-proxy megkerülés ellen.
- **iOS app-cél tesztjei**: a Swift-mag tesztjei futnak a CI-ban (`swift
  test`), az app-cél (a SwiftUI-képernyők, a tunnel) viszont csak fordul — a
  képernyők viselkedését kézi egyeztetés fedi.
