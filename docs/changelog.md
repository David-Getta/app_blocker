# Változásnapló

Verziónként a kiadási jegyzet címe — a git-történetből (`scripts/changelog.js`
írja, a „Kiadási jegyzet” commitokból), a legújabb elöl. Ami nem kapott saját
kiadást, annak a tartalma a következő verzió jegyzetében van. A teljes jegyzet
a GitHub kiadásain: minden verzió oldalán ott áll, mi újság, és mi jött a
kettővel korábbiban.

| Verzió | Nap | Mi újság |
|---|---|---|
| v0.4.263 | 2027-01-01 | az app-időkorlát másik VPN mellett is működik |
| v0.4.262 | 2026-12-31 | más appok is zárulhatnak az időkorláttal |
| v0.4.261 | 2026-12-28 | app-időkorlát Androidon |
| v0.4.260 | 2026-10-25 | macOS-en a háttérszolgáltatás a saját, védett helyéről fut |
| v0.4.259 | 2026-10-23 | Windowson a védelem csak a Program Files alól települ |
| v0.4.258 | 2026-10-23 | a gépen az app törlése többé nem lazít |
| v0.4.257 | 2026-10-22 | Electron 44, macOS 13, értesítések |
| v0.4.256 | 2026-10-15 | a DoH-kiadások átvizsgálásának javításai |
| v0.4.255 | 2026-10-09 | Macen a DoH-zár megmondja, hatott-e |
| v0.4.254 | 2026-10-09 | Macen a böngészők titkosított DNS-e zárolható (önkéntes profil) |
| v0.4.253 | 2026-10-08 | Macen a Firefox DoH-ja tényleg ki van kapcsolva, az eltávolító python nélkül is végigfut |
| v0.4.252 | 2026-10-08 | Windowson a Brave és a Chromium sem kerüli meg a tiltást, az eltávolító nem hagy nyomot |
| v0.4.251 | 2026-10-08 | a telefon szól, ha valami saját titkosított DNS-t keres |
| v0.4.250 | 2026-10-08 | a Firefox titkosított DNS-e nem kerüli meg a telefonos szűrőt |
| v0.4.249 | 2026-10-08 | a hiba a felolvasónak is elhangzik |
| v0.4.248 | 2026-10-08 | a sávok a felolvasónak is mondanak valamit |
| v0.4.247 | 2026-10-08 | billentyűzettel is; a frissítés nem viszi el a fókuszt; telefonok és letöltőoldal |
| v0.4.246 | 2026-10-08 | olvashatóbb felület; a felolvasó is eligazodik az ablakokban |
| v0.4.245 | 2026-10-08 | új kategória-csomag: Felnőtt tartalom; a böngésző saját DNS-e Androidon, kimondva |
| v0.4.244 | 2026-10-08 | a Play-be szánt Android-csomag nem frissíti magát |
| v0.4.243 | 2026-10-08 | kikapcsolt értesítés a telefonon, Windows-értesítés azonosítója, helyi hálózat iPhone-on |
| v0.4.242 | 2026-10-08 | Android API 36, a visszautasított értesítés, értesítés-próba |
| v0.4.241 | 2026-10-08 | régebbi Macre nem kerül el nem induló frissítés; a híd-kiadás |
| v0.4.240 | 2026-10-08 | új kategória-csomag: Szerencsejáték; biztonsági javítás a frissítőben |
| v0.4.239 | 2026-10-08 | a végigcsinált próbatétel akkor is hat, ha közben a sor összevonódott |
| v0.4.238 | 2026-10-08 | az újra felvett oldalt a régi törlés akkor sem viszi el, ha közben összevonódtak |
| v0.4.237 | 2026-10-08 | a próbatétellel levett heti ablak levéve marad |
| v0.4.236 | 2026-10-08 | a törölt oldal törölve marad |
| v0.4.235 | 2026-10-08 | a részleges szabályok egyenként fésülődnek |
| v0.4.234 | 2026-10-08 | a felhúzott rev nem hozza vissza egy oldal régi, lazább beállítását |
| v0.4.233 | 2026-10-08 | a csatorna-szűrőt csak a kifizetett levétele viszi el |
| v0.4.232 | 2026-10-08 | a zárlat-ablakot csak a saját levétele viszi el |
| v0.4.231 | 2026-10-08 | a kulcsszavakat csak a saját levételük viszi el |
| v0.4.230 | 2026-10-08 | a megbízottat csak a levétele viszi el |
| v0.4.229 | 2026-10-08 | a heti ablak rárétegződik, nem állítja le a futó menetet |
| v0.4.228 | 2026-10-08 | a futó menetet csak a nyoma állítja le |
| v0.4.227 | 2026-10-08 | Windows-csatorna, négy kiskapu zárva |
| v0.4.226 | 2026-10-07 | adag-sáv, óraátállítás, Android időmező |
| v0.4.225 | 2026-10-07 | pontosabb előjelzések, négy javítás |
| v0.4.224 | 2026-10-07 | a heti ablakos menet előtt tíz perccel értesítés |
| v0.4.223 | 2026-10-07 | a lap a munkamenet indulása előtt is szól |
| v0.4.222 | 2026-10-07 | a böngésző lapja is előre szól a zárás előtt |
| v0.4.221 | 2026-10-07 | a napi keret vége is előre szól |
| v0.4.220 | 2026-10-07 | az iPhone-app egy hibás szinkron-érték miatt sem áll le |
| v0.4.219 | 2026-10-07 | a menetrend megmondja, mikor vált |
| v0.4.218 | 2026-10-07 | saját sáv a menetrendben |
| v0.4.217 | 2026-10-07 | a hűtés nem rövidül az órával, a vak böngésző oka |
| v0.4.216 | 2026-10-07 | a friss menet mondata iPhone-on is |
| v0.4.215 | 2026-10-07 | gépelés közben nem zárjuk le a lapot |
| v0.4.214 | 2026-10-07 | a munkamenet nem nyaggat a böngészőért |
| v0.4.213 | 2026-10-07 | a már nyitott lap is lezárul |
| v0.4.212 | 2026-10-07 | a kártya nem csak futó menet mellett szól |
| v0.4.211 | 2026-10-07 | a bezárás nem kapcsolja ki a keretet |
| v0.4.210 | 2026-10-01 | az app szabályának tiltó lapja is |
| v0.4.209 | 2026-10-01 | a heti ablak a böngészőben app nélkül is |
| v0.4.208 | 2026-10-01 | nem marad fél emodzsi a böngésző lapjain és a mérés címkéjén |
| v0.4.207 | 2026-10-01 | a zárlat, az ablakok, a kulcsszavak és a mérés is egy szabállyal jönnek át |
| v0.4.206 | 2026-10-01 | a menetrend és a részleges szabály a szinkronon sem dönt le semmit |
| v0.4.205 | 2026-10-01 | egy hibás rekord nem viszi el a többit |
| v0.4.204 | 2026-10-01 | a csomag neve minden eszközön ugyanaz |
| v0.4.203 | 2026-10-01 | a leírás azt mondja, ami igaz |
| v0.4.202 | 2026-10-01 | a dátum nem függ a telefon nyelvétől és naptárától |
| v0.4.201 | 2026-10-01 | a böngésző-bővítmény is a közös szabály szerint olvas |
| v0.4.200 | 2026-10-01 | a munkamenet magja ugyanaz mindhárom platformon |
| v0.4.199 | 2026-10-01 | a közös napi keret egy szabállyal olvasódik mindhárom platformon |
| v0.4.198 | 2026-10-01 | a próbatétel válasza ugyanúgy számít mindhárom platformon |
| v0.4.197 | 2026-10-01 | a titkosítás közös fixtúrája, a gép burkol, a telefon nyit |
| v0.4.196 | 2026-10-01 | a menetek számai ugyanazok mindhárom platformon |
| v0.4.195 | 2026-10-01 | a statisztika számai ugyanazok mindhárom platformon |
| v0.4.194 | 2026-10-01 | a heti visszatekintés mondatának közös fixtúrája |
| v0.4.193 | 2026-10-01 | a fixtúra a zárlat-ablakokat is nézi |
| v0.4.192 | 2026-10-01 | a fixtúra a részleges szabályt is nézi |
| v0.4.191 | 2026-10-01 | a párosító kód közös fixtúrája |
| v0.4.190 | 2026-10-01 | a fixtúra a menetrendet is nézi |
| v0.4.189 | 2026-10-01 | a bővítmény nem marad szűrő nélkül egy elvesző üzenettől |
| v0.4.188 | 2026-10-01 | a görög szigma esete is a jegyzetben |
| v0.4.187 | 2026-10-01 | a fixtúra a munkamenet-döntést is nézi |
| v0.4.186 | 2026-10-01 | a szinkron plafonjai is őrizve |
| v0.4.185 | 2026-10-01 | ugyanaz a döntés mindhárom platformon, kimondva |
| v0.4.184 | 2026-10-01 | egy új szinkron-mező nem maradhat ki a fixtúrából |
| v0.4.183 | 2026-10-01 | a fixtúra az adag-számlálót is nézi |
| v0.4.182 | 2026-10-01 | a fixtúra a döntést is nézi |
| v0.4.181 | 2026-10-01 | a fixtúra a használati statisztika egyesítését is nézi |
| v0.4.180 | 2026-09-30 | a fixtúra a naplót is fésüli |
| v0.4.179 | 2026-09-30 | a fixtúra a közeli rekordokat is fésüli |
| v0.4.178 | 2026-09-30 | a README is elmondja, amit az app már tud |
| v0.4.177 | 2026-09-30 | a részleges szabályok jele |
| v0.4.176 | 2026-09-30 | a gép egyezés-kulcsa az adag-szabályt is nézi |
| v0.4.175 | 2026-09-30 | a fixtúra az oldal-rekord minden mezőjét fésüli |
| v0.4.174 | 2026-09-30 | a fixtúra a kulcsszavakat és a megbízottat is fésüli |
| v0.4.173 | 2026-09-30 | a fixtúra a különbséget is nézi |
| v0.4.172 | 2026-09-30 | a rejtett lista kártyája kimondja, hogy a rejtés a fiók egészére szól |
| v0.4.171 | 2026-09-30 | a rejtés a fiók egészére szól, a weboldalon is; a tükör ellenőrzőlistája |
| v0.4.170 | 2026-09-30 | a rejtés a fiók egészére szól |
| v0.4.169 | 2026-09-30 | a levétel-szabály a magban |
| v0.4.168 | 2026-09-30 | ami rejtve van, az zárva is van, a weboldalon is |
| v0.4.167 | 2026-09-30 | a fedőnév levétele is a zár mögött |
| v0.4.166 | 2026-09-30 | a fedőnév zárja |
| v0.4.165 | 2026-09-27 | a rejtett lista zárja |
| v0.4.164 | 2026-09-24 | az őszinte korlátok teljesebb listája |
| v0.4.163 | 2026-09-24 | a közeleg-a-keret finomabb kis keretnél |
| v0.4.162 | 2026-09-24 | a README és a weboldal a közeledő napi keretről |
| v0.4.161 | 2026-09-24 | közeleg a napi keret a böngészőben is |
| v0.4.160 | 2026-09-24 | közeleg a napi keret |
| v0.4.159 (nem kapott saját kiadást) | 2026-09-24 | a törlés-védelem a threat-model térképén |
| v0.4.158 | 2026-09-24 | törlés-védelem az iPhone-on is |
| v0.4.157 | 2026-09-24 | törlés-védelem az Androidon |
| v0.4.156 | 2026-09-18 | a hét napjainak nevei is az őrben |
| v0.4.155 | 2026-09-18 | a bővítmény tükör-állandói mind az őrben |
| v0.4.154 | 2026-09-18 | a bővítmény is a sorozat-küszöb őrében |
| v0.4.153 | 2026-09-18 | a sorozat küszöbe egy helyen |
| v0.4.152 | 2026-09-18 | a sorozat a hónap- és évfordulón |
| v0.4.151 | 2026-09-18 | a leghosszabb sorozat a böngésző lapjain is |
| v0.4.150 | 2026-09-18 | a leghosszabb sorozat ott is, ahol a döntés van |
| v0.4.149 | 2026-09-18 | a menet-sorozat őszinte korlátja |
| v0.4.148 | 2026-09-18 | a doksik a csúcs-nap és a menet-nap egybeeséséről |
| v0.4.147 | 2026-09-18 | amikor a csúcs-nap a menet-nap |
| v0.4.146 | 2026-09-18 | a heti mondat a leghosszabb sorozatot is mondja |
| v0.4.145 | 2026-09-18 | a README és a weboldal a menet-sorozatról |
| v0.4.144 | 2026-09-18 | a menet-sorozat ott is, ahol a döntés van |
| v0.4.143 | 2026-09-18 | a menet-sorozat a böngészőben |
| v0.4.142 | 2026-09-18 | a leghosszabb sorozat |
| v0.4.141 | 2026-09-18 | menet-sorozat |
| v0.4.140 | 2026-09-18 | az Android szűrő-értesítés sora a mért idő napján is, a tükör táblája |
| v0.4.139 | 2026-09-18 | a weboldal és a munkamenet-doksi az értesítés ablak-gombjáról |
| v0.4.138 | 2026-09-18 | a felugró lap kimondja, ha a csúcs-óra a menet-órád is |
| v0.4.137 | 2026-09-18 | egy koppintás az értesítésről az ablakig |
| v0.4.136 | 2026-09-18 | a README, a weboldal és az architektúra az este tükör-újdonságairól |
| v0.4.135 | 2026-09-18 | amikor a csúcs-óra a menet-óra |
| v0.4.134 | 2026-09-18 | a mért idő napja ott is, ahol a döntés van |
| v0.4.133 | 2026-09-18 | a böngésző lapjai mondják, ha a menet-órát ablak fedi |
| v0.4.132 | 2026-09-18 | az Android szűrő-értesítés sora a menet-napon és a menet-órában is |
| v0.4.131 | 2026-09-18 | ablak a menet-órára a böngésző lapjairól is |
| v0.4.130 | 2026-09-18 | ablak a menet-órára a javaslat kártyájáról is |
| v0.4.129 | 2026-09-18 | a menet-óra fedése |
| v0.4.128 | 2026-09-18 | előjelzés a menet-óra előtt |
| v0.4.127 | 2026-09-18 | a menet-óra ott is, ahol a döntés van |
| v0.4.126 | 2026-09-18 | a README és a weboldal a délután tükör-újdonságairól |
| v0.4.125 | 2026-09-18 | ablak a menet-órára |
| v0.4.124 | 2026-09-18 | a heti mondat a menet-órát is mondja |
| v0.4.123 | 2026-09-18 | a menet-óra |
| v0.4.122 | 2026-09-18 | a heti mondat a mért idő napját is mondja |
| v0.4.121 | 2026-09-18 | a mért idő napja |
| v0.4.120 | 2026-09-18 | a menet-nap a böngészőben |
| v0.4.119 | 2026-09-18 | a menet-nap ott is, ahol a döntés van |
| v0.4.118 (nem kapott saját kiadást) | 2026-09-18 | a README és a weboldal a mai tükör-újdonságokról |
| v0.4.117 | 2026-09-18 | a heti mondat a menet-napot is mondja |
| v0.4.116 | 2026-09-18 | a menet-nap |
| v0.4.115 | 2026-09-18 | a hét napjainak sávja |
| v0.4.114 | 2026-09-18 | a csúcs-nap ott is, ahol a kísértés van |
| v0.4.113 | 2026-09-18 | a heti mondat a csúcs-napot is mondja |
| v0.4.112 | 2026-09-18 | csomag felvétele a telefonon |
| v0.4.111 | 2026-09-18 | a csúcs-nap |
| v0.4.110 | 2026-09-18 | az ablak szerint indult menet mindenhol kimondva |
| v0.4.109 | 2026-09-18 | a heti mondat mondja, ha a csúcs-órát nem fedi ablak |
| v0.4.108 | 2026-09-18 | a felugró lap mondja, ha a csúcs-órát ablak fedi |
| v0.4.107 | 2026-09-18 | az ablak nyoma a csomag során |
| v0.4.106 | 2026-09-18 | menetek ablakból |
| v0.4.105 | 2026-09-18 | ablak a csúcs-órára a javaslat kártyájáról is |
| v0.4.104 | 2026-09-18 | ablak a csúcs-órára a böngészőből is |
| v0.4.103 | 2026-09-18 | ablak a csúcs-órára a telefonon is |
| v0.4.102 | 2026-09-18 | a bővítmény is rajzolja a harminc napot |
| v0.4.101 | 2026-09-18 | megakadások harminc napja |
| v0.4.100 | 2026-09-18 | változásnapló a dokumentációban |
| v0.4.99 (nem kapott saját kiadást) | 2026-09-18 | az adag a héten a heti mondatban és az oldal sorában |
| v0.4.98 | 2026-09-18 | adag-betelések a héten |
| v0.4.97 | 2026-09-18 | óra-tengely és a keret sora a héten betelt napokkal |
| v0.4.96 | 2026-09-18 | a keret betelt napjai |
| v0.4.95 | 2026-09-18 | a heti mondat a lefedett csúcs-órát is mondja |
| v0.4.94 | 2026-09-18 | egy kattintás a tiltó lapról a menetig |
| v0.4.93 | 2026-09-18 | egy kattintás a felugró lapról a menetig (a v0.4.92 tartalmával) |
| v0.4.92 (nem kapott saját kiadást) | 2026-09-18 | a csúcs-óra le van-e fedve |
| v0.4.91 | 2026-09-18 | a javaslat kártyája a gépi kezdőlapon is |
| v0.4.90 | 2026-09-18 | a csúcs-óra ott is, ahol a kísértés van |
| v0.4.89 | 2026-09-18 | az órák sávja |
| v0.4.88 | 2026-09-18 | a könyv törölhető |
| v0.4.87 | 2026-09-18 | futó menet mellett nincs javaslat |
| v0.4.86 | 2026-09-18 | a heti mondat megosztható |
| v0.4.85 | 2026-09-18 | a próbamező a telefon ítéletét is mondja; a v0.4.84 tartalmával |
| v0.4.84 (nem kapott saját kiadást) | 2026-09-18 | ami a héten nem fogott, a telefonokon is |
| v0.4.83 | 2026-09-18 | ami a héten nem fogott |
| v0.4.82 | 2026-09-18 | mi újság a letöltőoldalon |
| v0.4.81 | 2026-09-18 | ablak a csúcs-órára |
| v0.4.80 | 2026-09-18 | egy koppintás az értesítésről a menetig, a telefonokon is; a v0.4.78–v0.4.79 tartalmával |
| v0.4.79 (nem kapott saját kiadást) | 2026-09-18 | egy kattintás az értesítésről a menetig |
| v0.4.78 (nem kapott saját kiadást) | 2026-09-18 | a nulla hét is mondat a statisztikán |
| v0.4.77 | 2026-09-18 | melyik kulcsszó dolgozik |
| v0.4.76 | 2026-09-18 | az előző hét a bővítmény lapján is |
| v0.4.75 | 2026-09-18 | a feloldások az előző héthez képest |
| v0.4.74 | 2026-09-18 | a menetek az előző héthez képest |
| v0.4.73 | 2026-09-18 | a hét az előző héthez képest |
| v0.4.72 | 2026-09-18 | melyik szabály dolgozik, a telefonon is |
| v0.4.71 | 2026-09-18 | egy kattintás a rétegből is; a v0.4.68–v0.4.70 tartalmával |
| v0.4.70 (nem kapott saját kiadást) | 2026-09-18 | mi lenne ezzel a címmel? próbamező a gépen |
| v0.4.69 (nem kapott saját kiadást) | 2026-09-18 | mi lenne ezzel? próbamező a telefonon |
| v0.4.68 (nem kapott saját kiadást) | 2026-09-18 | a kulcsszó a telefonon is tilt |
| v0.4.67 | 2026-09-18 | a csúcs-oldal a bővítményben is |
| v0.4.66 | 2026-09-18 | melyik oldal akaszt meg a legtöbbször |
| v0.4.65 | 2026-09-18 | egy kattintás a mondattól a menetig, a gépen is |
| v0.4.64 | 2026-09-18 | ha nem kéred, csendben marad |
| v0.4.63 | 2026-09-18 | az előjelzés a kezdőlapon is, a hét okonként a bővítményben |
| v0.4.62 | 2026-09-18 | melyik szabály dolgozik |
| v0.4.61 | 2026-09-18 | egy koppintás a mondattól a menetig |
| v0.4.60 | 2026-09-18 | előjelzés a csúcs-óra előtt |
| v0.4.59 | 2026-09-18 | a sokadik megakadásnál a telefon is javasol |
| v0.4.58 | 2026-09-18 | mikor jár a kéz magától, a telefonon is |
| v0.4.57 | 2026-09-18 | a sokadik megakadásnál egy lépést javasol |
| v0.4.56 | 2026-09-18 | mikor jár a kéz magától |
| v0.4.55 | 2026-09-18 | a hét alakja a megakadásokra |
| v0.4.54 | 2026-09-18 | hétfő reggeli emlékeztető iPhone-on |
| v0.4.53 | 2026-09-18 | a megakadás a rétegben és az értesítésben |
| v0.4.52 | 2026-09-18 | kulcsszó-javaslatok egy koppintással |
| v0.4.51 | 2026-09-18 | kulcsszó a lap címsorában is |
| v0.4.50 | 2026-09-18 | megakadások a telefonon és a tiltó lapon |
| v0.4.49 | 2026-09-18 | kulcsszavak a telefonon is szerkeszthetők |
| v0.4.48 | 2026-09-18 | megakadás-számláló a böngészőben |
| v0.4.47 | 2026-09-18 | kulcsszó-szabályok a böngészőben |
| v0.4.46 | 2026-09-18 | a félbemaradt kísérletek a visszatekintésben |
| v0.4.45 | 2026-09-18 | a megbízott a böngészőben és a rétegben is |
| v0.4.44 | 2026-09-18 | a gépi napló sorát a segéd írja |
| v0.4.43 | 2026-09-18 | az idézőjel-pár egy sorban (a szöveg-ellenőrző fogta ki) |
| v0.4.42 | 2026-09-18 | heti napló |
| v0.4.41 | 2026-09-18 | a visszatekintés a telefonon is |
| v0.4.40 | 2026-09-18 | javaslat a mérésből; README |
| v0.4.39 | 2026-09-18 | indok |
| v0.4.38 | 2026-09-18 | kategória-csomagok |
| v0.4.37 | 2026-09-18 | a gépi sáv-gombok is |
| v0.4.36 | 2026-09-18 | telefonos ablak-módosítás, androidos értesítés, véletlen-tesztek |
| v0.4.35 | 2026-09-17 | a zárlat-ablak a telefonon is szerkeszthető |
| v0.4.34 | 2026-09-17 | zárlat-ablak, és a telefonon indított zárlat is felmegy |
| v0.4.33 | 2026-09-17 | zárlat a böngészőben és a rétegben, nyugodt szinkron |
| v0.4.32 | 2026-09-17 | zárlat, és a mérés adag mellett sem kapcsolható ki |
| v0.4.31 | 2026-09-17 | adag-szabály öt perces szünettel, saját értékkel |
| v0.4.30 | 2026-09-13 | nehezebb próbatétel, visszaszámláló nélkül |
| v0.4.29 | 2026-09-06 | az óra-védelem az app kilövését is túléli |
