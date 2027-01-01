# App-időkorlát: ennyi használat után kidob

Csak Androidon. Egy telefonos app — például a Retro Bowl — **8 perc használat
után kidob, és 5 percig nem enged vissza**. A kijelzőn közben a saját mondatod
áll: „Olvass könyvet inkább.”

Az oldalak adag-szabályának testvére ([`feature-burst-limit.md`](feature-burst-limit.md)),
ugyanazzal a számlálóval, csak nem weboldalra, hanem telepített appra.

## Hogyan használod

1. A főképernyőn, az **App-időkorlát** kártyán: *App hozzáadása*.
2. Kiválasztod az appot és a két számot (használat, szünet). Nem kötelező, de
   adhatsz hozzá:
   - **vele záruló appokat**: ha ennek az ideje letelik, a szünet végéig azok sem
     nyílnak meg;
   - egy **saját üzenetet**, apponként külön. Üzenet nélkül egy rövid alapszöveg áll
     a lapon.
3. Két rendszer-engedély kell hozzá, a kártya mindkettőhöz odavisz:
   - **Használati hozzáférés** — ebből látszik, melyik app van elöl;
   - **Megjelenítés más alkalmazások felett** — e nélkül nincs mondat a játék
     fölött, és a rendszer a kidobást sem engedi.

Ha a GitHubról telepített appnál a kapcsoló szürke: *Beállítások → Alkalmazások
→ Breaker → három pont → Korlátozott beállítások engedélyezése*.

Amíg valami hiányzik, a kártya kiírja, hogy most nem dob ki. Ha így telik le az
idő, értesítés szól róla.

## Vele záruló appok

„Ha 5 percig játszottam a Retro Bowllal, a TikTokot se engedje.” A két app
össze van kötve: a Retro Bowl idejének letelte mindkettőt zárja, ugyanaddig. A
lap ki is mondja, melyik app miatt van zárva a másik.

- A vele záruló appnak **nem kell saját korlát**, de lehet. Ha kettő is tartja,
  a később lejáró számít.
- **Egyirányú**: a TikTok használata a Retro Bowl idejét nem fogyasztja, és nem is
  zárja. Ha oda-vissza kell, a TikToknak is adj korlátot, és kösd hozzá a másikat.
- Hozzátenni ingyen van, kivenni próbatétel.

## Másik VPN mellett

Androidon egyszerre egy VPN futhat, és a Breaker oldal-szűrője VPN-ként fut. Aki
másikat kapcsol be, annál az oldalak tiltása leáll. Az **app-időkorlát nem**: saját
szolgáltatása van, nem kell hozzá VPN, és a védelem bekapcsolása sem. Ezért egy
második, halk értesítés is látszik („App-időkorlát fut”), amíg van korlátozott app.

## A szabályok

- **Szigorítani ingyen van**: felvenni, kevesebb használatra vagy hosszabb
  szünetre állítani, és a mondatot átírni azonnal megy.
- **Lazítani próbatétel**: több használat, rövidebb szünet, egy vele záruló app
  kivétele vagy a levétel.
  Zárlat alatt egyik sem indítható.
- A futó szünetet az emelés nem engedi el: azt ki kell várni.
- Ha egy szünetnyi ideig nem nyitod meg az appot, a számláló elölről indul.
- Sötét kijelzőn vagy zárolt telefonon nem telik a használat, a szünet igen.
- A szünet túléli az app kilövését és az újraindítást. Az óra átállítása nem
  rövidíti.
- A mérés nem függ a statisztika kapcsolójától, és a szűrőtől sem.

A tárcsázó, a hívásfelület, a rendszer beállításai, a kezdőképernyő és a Breaker
maga **nem korlátozható**: a telefon maradjon telefon, és az engedély legyen
visszavonható.

## Őszinte korlátok

- **Nem rendszerzár.** A két engedély a rendszerbeállításokban próbatétel nélkül
  visszavonható, a Breaker leállítható és letörölhető. Az impulzus ellen véd.
- **Pár másodperc késés.** Két másodpercenként nézi, mi van elöl.
- Osztott képernyőn és kis lebegő ablakban futó appot nem biztos, hogy észrevesz.
- Újraindítás **és** óraállítás együtt rövidítheti a futó szünetet: újraindulás
  után nincs mihez mérni, mennyi idő telt el.
- **Eszközönként külön él**, a szinkron nem viszi át: minden telefonon más appok
  vannak. iPhone-on ugyanerre a rendszer saját Képernyőideje való.

## Hol van a kódban

- `core/AppLimits.kt` — a szabály, a számláló, az óra igazítása. JVM-en tesztelt
  (`AppLimitsTest.kt`).
- `core/Referee.kt` — `setAppLimit`, `removeAppLimit`: a lazítás kapuja.
- `apps/AppLimitService.kt` — a saját szolgáltatás: addig fut, amíg van korlátozott app.
- `apps/AppLimitGuard.kt` — a kidobás és a lap.
- `apps/AppLimitAccess.kt` — engedélyek, app-lista, kivételek.
- `ui/AppLimitCard.kt` — a kártya és a párbeszédek.
