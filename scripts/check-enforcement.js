#!/usr/bin/env node
// Tényleg MEGKÉRDEZI-e valaki a döntést hozó függvényt.
//
// MIÉRT LÉTEZIK. Ennek a projektnek a visszatérő hibafajtája nem a rossz
// logika, hanem a HUZALOZATLAN logika: a mag megvan, teszt is van rá, csak
// éppen senki nem hívja. Semmi nem hasal el tőle — se fordítás, se teszt —, az
// app hibátlannak látszik, a tiltás meg nem történik meg. A felhasználó pedig
// azt hiszi, védve van.
//
// Az „Új csomag” gomb így volt kezelő nélkül egy kiadáson át. Egy nem hívott
// `Focus.verdict` ennél sokkal rosszabb: ott a munkamenet látszana futni, a
// telefon meg mindent beengedne.
//
// A fordítás ezt SOHA nem fogja ki: egy nem hívott függvény tökéletesen
// érvényes kód.
//
// MIT FED. A lista lentebb pontosan megmondja, de csoportosítva ezek:
//
//   - a blokklista tényleges alkalmazása (hosts fájl, DNS-szűrő, alagút);
//   - ami eldönti, melyik név kerül a tiltásba (szünet, menetrend, napi keret);
//   - a munkamenet fehérlistája mind a négy felületen;
//   - a munkamenet naplója: lezárás, egyesítés, összegzés;
//   - a súrlódás eszkalációja (a fok kiszámítása);
//   - a részleges tiltás a böngészőben;
//   - a szinkron körei;
//   - a frissítés-keresés;
//   - két figyelmeztetés, ami nélkül a felhasználó nem tudná meg, hogy a
//     munkamenetet épp nem érvényesíti senki.
//
// MIT NEM FED — és ezt ki kell mondani, mert egy harmincegy pontos ellenőrző
// könnyen ad hamis biztonságérzetet:
//
//   - ez SZÖVEGET keres, nem hívási gráfot. Ha a hívás egy soha le nem futó
//     ágban áll, az ellenőrző elégedett;
//   - ha a döntést MEGKÉRDEZIK, de az eredményét eldobják, nem szól;
//   - ha rossz bemenettel hívják (más `now`, más lista), nem szól;
//   - ha a függvény maga romlik el, nem szól — arra a tesztek vannak.
//
// Vagyis ez azt garantálja, hogy a döntés a HELYÉN van, nem azt, hogy jó. A
// kettő közül viszont az elsőt nem fogta ki eddig SEMMI, és a projekt hibái
// épp abból a fajtából valók.
//
// Futtatás: node scripts/check-enforcement.js

const fs = require('fs');
const path = require('path');

const ROOT = __dirname.replace(/\/scripts$/, '');

/**
 * Egy huzalozás: melyik fájlban KELL szerepelnie melyik hívásnak, és mi
 * veszne el, ha nem szerepelne.
 *
 * A `needle` szándékosan a HÍVÁS neve, nem egy import: importálni lehet
 * használat nélkül is.
 */
const WIRES = [
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'Focus.verdict',
    lost: 'az androidos DNS-szűrő nem venné figyelembe a munkamenetet — a '
      + 'fehérlista látszólag futna, a telefon meg mindent beengedne',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'Focus.verdict',
    lost: 'az iPhone alagútja nem venné figyelembe a munkamenetet',
  },
  // A FIREFOX KANÁRIJA: a szabály a magban (DohCanary) tesztelt, de csak akkor
  // ér valamit, ha a DNS-kezelő meg is kérdezi — enélkül egy alapbeállítású
  // Firefox a saját titkosított DNS-ével a szűrő mellett oldana fel.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'DohCanary.matches(',
    lost: 'Androidon a Firefox alapból bekapcsolt DoH-ja megkerülné a szűrőt',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'DohCanary.matches(',
    lost: 'iPhone-on a Firefox alapból bekapcsolt DoH-ja megkerülné a szűrőt',
  },
  // A TITKOSÍTOTT DNS NYOMA: a felismerés a magban (DohHosts) tesztelt, de
  // csak akkor ér valamit, ha a szűrő feljegyzi, és a felület ki is mondja —
  // enélkül egy kézzel beállított DoH-s böngésző csendben kerülné meg a
  // szűrőt, és az app közben zöldet mutatna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'DohHosts.hostOf(name)',
    lost: 'Androidon a szűrő nem jegyezné fel, ha valami saját titkosított DNS-t keres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'it.copy(dohSeenHost = dohHost, dohSeenAt = now)',
    lost: 'Androidon a titkosított DNS nyoma nem kerülne az állapotba — a kártya sosem szólna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'if (dohHost != null && PrivateDns.strictHostname(this) == null) {',
    lost: 'Androidon a szigorú Privát DNS saját kérdése (dns.google…) nyomként íródna, és a beállítás kikapcsolása után a kártya egy böngészőt gyanúsítana',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'DohHosts.shouldNote(cur.dohSeenHost, cur.dohSeenAt, dohHost, now, cur.dohDismissedHosts)',
    lost: 'Androidon egy már „értem”-mel némított név kitúrná a még nem látott, másik nyomot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'DohHosts.cardText(dohShown, state.dohSeenAt, state.dohDismissedHosts, now, android = true)',
    lost: 'Androidon a titkosított DNS nyomáról nem szólna kártya',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'DohHosts.dismiss(it.dohDismissedHosts, dohShown)',
    lost: 'Androidon az „Értem” azt a nevet némítaná, amit a szűrő közben feljegyzett — egy nevet, amit a felhasználó nem is látott',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'BreakerStore.mutate { SyncClient.keepLocal(r.state, it, r.folded) }',
    lost: 'Androidon a szinkron a régi pillanatképpel visszaírná, amit közben a szűrő vagy egy gomb írt (az „Értem”, a DoH-nyom, a megakadások)',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'let host = DohHosts.hostOf(name)',
    lost: 'iPhone-on az alagút nem jegyezné fel, ha valami saját titkosított DNS-t keres',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: '$0.dohSeenHost = host',
    lost: 'iPhone-on a titkosított DNS nyoma nem kerülne az állapotba — a kártya sosem szólna',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'DohHosts.shouldNote(prevHost: dohLast?.host ?? store.state.dohSeenHost,\n'
      + '                               prevAt: dohLast?.at ?? store.state.dohSeenAt,\n'
      + '                               host: host, now: now, dismissed: store.state.dohDismissedList) {\n'
      + '            dohLast = (host, now)',
    lost: 'iPhone-on a ritkítás a később frissülő állapotból döntene: egy DoH-indulás A- és AAAA-kérdése kétszer írná a lemezt, és egy némított név kitúrná a másik nyomot',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'dismissed: store.state.dohDismissedList, now: now, android: false)',
    lost: 'iPhone-on a titkosított DNS nyomáról nem szólna kártya',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: '$0.dohDismissedHosts = DohHosts.dismiss($0.dohDismissedList, shown)',
    lost: 'iPhone-on az „Értem” azt a nevet némítaná, amit a tunnel közben a lemezre írt — egy nevet, amit a felhasználó nem is látott',
  },
  {
    file: 'ios/App/SyncCard.swift',
    needle: '_ = store.mutate { $0 = SyncClient.keepLocal(r.state, $0) }',
    lost: 'iPhone-on a szinkron a régi pillanatképpel visszaírná, amit közben a tunnel vagy egy gomb írt (az „Értem”, a DoH-nyom, a megakadások)',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: '                    dohBanner\n',
    lost: 'iPhone-on a DoH-kártya megvan, de a főképernyő nem mutatja',
  },
  {
    file: 'extension/content.js',
    needle: 'await fetchConfigWithRetry()',
    lost: 'a lap egyetlen elvesző üzenettől szűrő és csatorna-idő-mérés nélkül maradna újratöltésig — csendben',
  },
  {
    file: 'extension/background.js',
    needle: 'effectiveFocus(link, now)',
    lost: 'a böngésző-bővítmény nem érvényesítené a fehérlistát a gépen',
  },
  // A HETI ABLAK APP NÉLKÜL. A segéd az ablak menetét az app nélkül is
  // elindítja, a böngészőben viszont csak a bővítmény tarthatja be — és ő csak
  // abból tud róla, amit a híd előre leküldött. Ha a lánc bármelyik szeme
  // kiesik, az app bezárása megint az ablak feloldása lenne, csendben.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusWindows: upcomingWindows(',
    lost: 'a segéd nem mondaná meg a hídnak a heti ablakokat — a böngésző csak futó app mellett tartaná be őket',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'if (!run) return { running: false, windows };',
    lost: 'a híd nem küldené le a heti ablakokat, amikor épp nem fut menet — a böngésző az app nélkül nem tudna róluk',
  },
  {
    file: 'extension/app-link.js',
    needle: 'windows: cleanFocusWindows(focus.windows)',
    lost: 'a bővítmény nem tárolná a heti ablakokat — az app bezárása az ablak feloldása lenne',
  },
  // AZ APP A HÁTTÉRBEN. A mérés — amiből a napi keret és az adag fogy — és a
  // gépi értesítések az appban futnak. Ha a bezárás megint leállítaná az
  // appot, vagy bejelentkezéskor nem indulna, egy kattintás (vagy egy
  // újraindítás) ingyen kikapcsolná a keretet: semmi nem hasalna el tőle.
  {
    file: 'desktop/src/main/main.ts',
    needle: "if (closeAction(quitting) === 'close') return;",
    lost: 'az ablak bezárása leállítaná az appot — vele a mérést, a napi keretet és az adagot',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'ensureLoginStart();',
    lost: 'az app bejelentkezéskor nem indulna — újraindítás után a mérés állna, amíg valaki meg nem nyitja',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const visible = !startsHidden(process.argv);\n      createWindow({ show: visible });',
    lost: 'a bejelentkezéskori indítás ablakkal nyílna — vagy a kapcsoló hatástalan volna',
  },
  // A MÉRÉS-ŐR. Bekapcsolva a kilépés sem kapcsolja ki a keretet: ha az app
  // nem jelentkezik, a keretes oldalak zárva. Három szem: a hosts-blokk
  // kérdezi, a segéd köti be a jelenlét-figyelőt, a kérések a jelek. Ha
  // bármelyik kiesik, a kapcsoló a felületen bekapcsoltnak látszik, és semmit
  // nem tesz — csendben.
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: '!closedForMissingMeasurement(site, required, appPresent, now)',
    lost: 'a mérés-őr bekapcsolva sem zárná a keretes oldalakat — a kilépés továbbra is kikapcsolná a keretet',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'setPresenceProbe(() => appPresent(appLastSeen, lastTickAt, Date.now()));',
    lost: 'a hosts-blokk mindig jelen lévőnek látná az appot — a mérés-őr hatástalan volna',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'deps.noteClient?.(Date.now());',
    lost: 'a segéd sosem látná az app jelét — a mérés-őr futó app mellett is zárna',
  },
  // …és a böngésző tiltó lapja is tudja, miért zár a mérés-őr: a híd leküldi
  // az őrzött hosztokat, a bővítmény a hallgató app mellett ezekre a saját
  // lapját adja a DNS csupasz hibaoldala helyett.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'if (!needsMeasurement(site)) continue;',
    lost: 'a híd nem küldené le a mérés-őr hosztjait — app nélkül a böngésző csak egy névfeloldási hibát mutatna',
  },
  // A GÉPI ÉRTESÍTÉS a fő folyamatból megy: a felület böngészős értesítésének
  // hibáját az Electron nem adja tovább, ezért ha a rendszer visszautasít egy
  // értesítést, azt csak a fő folyamat `failed` eseménye mondja meg. Ha a lánc
  // bármelyik szeme kiesik, a figyelmeztetés némán elmarad, és a beállítások
  // lapja sem szól.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'registerNotifyIpc(showMain, ',
    lost: 'a felület kérésére senki nem küldene értesítést — a szünet vége, a betelő keret némán elmaradna',
  },
  // macOS-en az engedély-kérdés a látható ablakkal jön, nem egy valódi
  // figyelmeztetéssel — az elveszne, amíg a kérdés kint van.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'if (visible) primeNotifications();',
    lost: 'macOS-en az engedély-kérdés az első valódi figyelmeztetéssel jönne, és az a figyelmeztetés elveszne',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const showMain = () => {\n    primeNotifications();',
    lost: 'a rejtve indult app előhozásakor macOS-en nem jönne az engedély-kérdés',
  },
  {
    file: 'desktop/src/main/notify.ts',
    needle: "ipcMain.handle('breaker:notify', ",
    lost: 'a felület kérését senki nem fogadná — a próba-gomb a híd hibáját mondaná, az értesítések elmaradnának',
  },
  {
    file: 'desktop/src/main/notify.ts',
    needle: '\n  n.show();\n',
    lost: 'az értesítés elkészülne, de a rendszer sosem kapná meg',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "sendNotification(mainNotifyId(), 'Breaker — a háttérben fut tovább'",
    lost: 'a háttérben futás jelzése a közös úton kívül menne — a visszautasítása elveszne, és sosem próbálkozna újra',
  },
  // A Windows-értesítés COM-azonosítója rögzített, és az eltávolító ugyanezt
  // veszi le (build/installer.nsh) — különben a felhasználói Start menüben
  // egy halott Breaker parancsikon maradna.
  {
    file: 'desktop/src/main/main.ts',
    needle: "if (process.platform === 'win32') app.setToastActivatorCLSID(TOAST_ACTIVATOR_CLSID);",
    lost: 'az Electron véletlen azonosítót választana, amit az eltávolító nem tud levenni',
  },
  {
    file: 'desktop/electron-builder.yml',
    needle: '  include: build/installer.nsh',
    lost: 'az eltávolító nem venné le a felhasználói parancsikont és a COM-bejegyzést',
  },
  {
    file: 'desktop/src/main/notify.ts',
    needle: "n.on('failed', ",
    lost: 'a rendszer visszautasítását senki nem hallaná — a beállítások lapja sosem mondaná ki',
  },
  {
    file: 'desktop/src/main/preload.ts',
    needle: "ipcRenderer.on('breaker:notify-event', ",
    lost: 'az értesítés sorsa nem jutna vissza a felületre',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'window.breaker.onNotifyEvent?.(onNotifyEvent);',
    lost: 'a felület nem hallgatná az értesítések sorsát — a visszautasítás sora sosem jelenne meg',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "} else if (ev.kind === 'failed') {\n    noteNotifyDelivery(Date.now());",
    lost: 'a visszautasított értesítés nem kerülne a beállítások lapjára',
  },
  {
    file: 'extension/background.js',
    needle: 'if (measureGuardFor(link, hostOf(url), now)) {',
    lost: 'a tiltó lap nem mondaná meg, hogy a mérés-őr zár — és hogy az app elindítása nyitja',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "'set_require_measurement'",
    lost: 'a mérés-őr kapcsolója nem kérné a segédtől a váltást',
  },
  // A ZÁRLAT-ABLAK APP NÉLKÜL. Ugyanez a lánc a zárlatra: a segéd az ablak
  // zárlatát az app nélkül is elindítja, és ha a lap nem tud róla, olyan
  // feloldást ígér, ami nincs.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'upcomingLockdownWindows(s.lockdownWindows',
    lost: 'a híd nem küldené le a zárlat-ablakokat — zárva lévő app mellett a tiltó lap feloldást ígérne a zárlat alatt',
  },
  // AZ APP SZABÁLYÁNAK ÚTJA. A részleges szabály tiltó lapja alapból a
  // bővítmény saját útját mondja (beállítások, tíz perc). Az appból jött
  // szabálynál ez hazugság: ott az app útja él, zárlat alatt egyik sem.
  {
    file: 'extension/background.js',
    needle: "if (hit.rule?.fromApp === true) q.set('ruleFrom', 'app');",
    lost: 'az app szabályának tiltó lapja a bővítmény tíz perces útját ígérné — zárlat alatt is',
  },
  {
    file: 'extension/blocked.js',
    needle: "if (params.get('ruleFrom') === 'app') {",
    lost: 'az app szabályának tiltó lapja a bővítmény tíz perces útját ígérné — zárlat alatt is',
  },
  {
    file: 'extension/app-link.js',
    needle: 'for (const w of l?.windows ?? [])',
    lost: 'a tiltó lap nem tudna a tárolt zárlat-ablakról — app nélkül feloldást ígérne, ami nincs',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'summarizeFocus',
    lost: 'a munkamenet-statisztika üresen állna, mert senki nem számolná ki',
  },
  // A MÉRÉS KÉZBESÍTÉSE. A segéd minden mintát ellenőriz, és amit nem fogad
  // el, azt szó nélkül eldobja — a kérés attól még sikeres. Ha ezt a két
  // pontot bárki kiveszi, a mért idő megint némán elvész: a szonda dolgozik,
  // a felület nullát mutat, és a napi keret sosem fogy el.
  {
    file: 'desktop/src/main/tracker.ts',
    needle: 'delivery.record',
    lost: 'a mérés nem venné észre, ha a segéd sorozatban egyetlen mintát sem '
      + 'rögzít — a mért idő némán elveszne, figyelmeztetés nélkül',
  },
  // MIKOR MÉRTÜNK UTOLJÁRA. Enélkül a statisztikán a nulla néma marad: nem
  // lehet megmondani belőle, hogy tényleg nem használtad a gépet, vagy a mérés
  // hasalt el. A segédnek fel kell jegyeznie, a felületnek ki kell írnia.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'usageLastSampleAt = s.at',
    lost: 'a segéd nem jegyezné fel, mikor mért utoljára — a statisztikán a '
      + 'nulla megkülönböztethetetlen maradna az elhasalt méréstől',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'Utoljára mért idő',
    lost: 'az utolsó mérés ideje nem jutna képernyőre',
  },
  // MIKOR MÉRTÜNK UTOLJÁRA — a TELEFONON is. A nulla ott ugyanolyan néma, mint
  // a gépen: nem derül ki belőle, hogy tényleg nem használtad a készüléket,
  // vagy hogy a mérés hasalt el.
  {
    file: 'android/app/src/main/java/hu/breaker/app/usage/UsageTracker.kt',
    needle: 'usageLastSampleAt = latest',
    lost: 'a telefon nem jegyezné fel, mikor mért utoljára',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'lastSampleLine(lastSampleAt)',
    lost: 'a telefonon az utolsó mérés ideje nem jutna képernyőre',
  },
  // AZ APP-IDŐKORLÁT LÁNCA: a mérő, az őr, a kidobás és a kapuk. Bármelyik
  // kiesésével a kártya ott áll, a játék meg megy tovább.
  {
    file: 'android/app/src/main/java/hu/breaker/app/apps/AppLimitService.kt',
    needle: '.also { it.start() }',
    lost: 'az app-időkorlát őre el sem indulna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/apps/AppLimitGuard.kt',
    needle: 'AppLimitMeter.tick(front, now, clock(now))',
    lost: 'az app-időkorlát nem mérne semmit',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppLimitCard.kt',
    needle: 'message, System.currentTimeMillis(), alsoLocks,',
    lost: 'a vele záruló appok kiválasztása sehová nem mentődne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/apps/AppLimitGuard.kt',
    needle: 'runCatching { show(hit, now) }',
    lost: 'a letelt idejű app fölött nem jelenne meg a felhasználó mondata',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/apps/AppLimitGuard.kt',
    needle: 'onCannotKick(hit.limit)',
    lost: 'engedély nélkül az app-időkorlát csendben lenne hatástalan',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'appCounters = fresh.appCounters',
    lost: 'egy szinkron-kör visszavonhatná a futó app-kizárást',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'val plan = planLoosening(state, Kind.PAUSE, siteId, now)\n            val session = SessionRec(\n                id = BreakerStore.newId("ses"), kind = Kind.PAUSE, siteId = siteId, minutes = null,\n                steps = armCurrent(plan.steps, 0, now), stepIndex = 0, createdAt = now,\n                pendingAppPackage = packageName, pendingAppLimit = next,',
    lost: 'az app-időkorlát lazítása próbatétel nélkül menne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppLimitCard.kt',
    needle: 'if (hasLimits) AppLimitService.ensure(context)',
    lost: 'az első app-időkorlát felvétele után semmi nem figyelne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BootReceiver.kt',
    needle: 'AppLimitService.ensure(context)',
    lost: 'újraindítás vagy frissítés után az app-időkorlát nem indulna újra',
  },
  // A CSATORNA-SZŰRŐ LÁNCA. Négy szem, és bármelyik kiesésével a szűrő
  // némán díszletté válik: az appban ott áll, a böngésző meg mindent enged.
  {
    file: 'extension/background.js',
    needle: 'channelVerdict(url, link.channels)',
    lost: 'a böngésző nem kérdezné meg a csatorna-szűrőt — az appban minden '
      + 'beállítva, és mégis minden csatorna nyílna',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: '.filter((f) => f.enabled)',
    lost: 'a bekapcsolt szűrők nem jutnának le a hídra a bővítményhez',
  },
  {
    file: 'desktop/src/main/rules-bridge.ts',
    // A tű a VÁLASZ teste, nem a mezőnevek: a puszta felsorolás a
    // Promise.all szétszedésében is szerepel, és az elfedte a törlést.
    needle: 'BRIDGE_PROTOCOL, rules, focus, channels',
    lost: 'a híd válaszából kimaradna a csatorna-lista',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'renderChannelCard(status!)',
    lost: 'a csatorna-szűrők kártyája nem jelenne meg — a szűrő láthatatlan '
      + 'és kezelhetetlen lenne',
  },
  // A CSATORNA-SZŰRŐ MÁSODIK RÉTEGE: a hírfolyam-tisztítás és a lejátszó-lap
  // feltöltője. Ez öt szem, és mindegyik kiesése néma: a bővítmény betöltődik,
  // a régi réteg működik, csak épp a videók maradnának elérhetők.
  {
    file: 'extension/manifest.json',
    // E nélkül a tartalom-szkript importja NÉMÁN hal meg, és vele a rejtés
    // meg a feltöltő-keresés is — a bővítmény-füstteszt ezt fogta ki először.
    needle: '"channels.js"',
    lost: 'a tartalom-szkript nem tudná betölteni a csatorna-magot',
  },
  {
    file: 'extension/content.js',
    needle: 'chan.channelVerdict(href, pageFilters)',
    lost: 'a nem engedélyezett csatornák videókártyái ott maradnának a '
      + 'hírfolyamban',
  },
  {
    file: 'extension/content.js',
    needle: "type: 'breaker:page-author'",
    lost: 'a lejátszó-oldal feltöltőjéről senki nem szólna a háttérnek',
  },
  {
    file: 'extension/background.js',
    needle: 'authorVerdict(sender.url',
    lost: 'a feltöltő-jelzésből nem lenne döntés — a rossz csatorna videója '
      + 'lejátszódna',
  },
  {
    file: 'extension/background.js',
    needle: 'channels: link.channels',
    lost: 'a tartalom-szkript nem kapná meg a szűrőket, tehát se rejtés, se '
      + 'feltöltő-keresés',
  },
  {
    file: 'extension/background.js',
    // A tiltás MÁSODIK hálója. Az onBeforeNavigate egyetlen esély: ha a
    // szolgáltatás-worker ébredés közben elejti, a tiltott lap némán átmegy.
    // A redundancia törlésétől semmi nem hasal el — pont ezért kell ide.
    needle: 'chrome.webNavigation.onCommitted.addListener',
    lost: 'a tiltás második hálója tűnne el — egy elejtett esemény némán '
      + 'átengedne egy tiltott lapot',
  },
  // A CSATORNA-IDŐ HÁRMASA: mérés a lapon, írás a háttérben, lista a
  // beállításokon. Bármelyik kiesése néma: a szűrő ugyanúgy tilt, csak a
  // „melyik csatorna vitte az időt” kérdésre nem felelne senki.
  {
    file: 'extension/content.js',
    needle: 'if (pageFilters.length > 0) ensureTicker();',
    lost: 'a csatorna-idő órája el sem indulna — a mérés némán nulla maradna',
  },
  {
    file: 'extension/background.js',
    // A tű a SORBA FŰZÖTT hívás, nem a puszta név: az a definícióban is
    // szerepel, és elfedné a hívás törlését.
    needle: 'timeWrite.then(() => recordChannelTime(msg))',
    lost: 'a jelentett másodperceket senki nem írná be — a mérő dolgozna, '
      + 'a tár üres maradna',
  },
  {
    file: 'extension/options.js',
    needle: 'void renderChannelTime();',
    lost: 'a mért csatorna-idő ki lenne számolva, képernyőre nem jutna',
  },
  // A CSATORNA-SZŰRŐK SZINKRONJA. A kör és a számláló-léptetés két külön
  // szem: a kör nélkül a szűrők sosem indulnak útnak, a léptetés nélkül a
  // lazítás sosem nyerne a másik gépen — és egyik hiánya sem hasal el.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'await syncChannelsRound(state, acc, key)',
    lost: 'a csatorna-szűrők sosem érnének át a másik gépre — az appban minden '
      + 'rendben látszana',
  },
  {
    file: 'desktop/src/helper/revisions.ts',
    needle: 'bumpChannelsRevision(state, deviceId, now)',
    lost: 'a szűrő-változás nem léptetne számlálót — a lazítás sosem nyerne a '
      + 'másik gépen, a szigorítás pedig egy régi állapottal is felülíródhatna',
  },
  // AZ ADAG-SZABÁLY LÁNCA. A számláló a mérésből gyűlik, a tiltás a hosts
  // fájlból lesz — négy szem két platformon, és bármelyik kiesése néma:
  // a beállítás ott áll a felületen, az oldal meg csak nem zár be soha.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'noteBurstUsage(b.rule, state.bursts[b.id]',
    lost: 'a gépen mért idő nem gyűlne az adagba — az adag sosem telne be',
  },
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: 'state.bursts?.[site.id]',
    lost: 'a betelt adag nem jutna el a hosts fájlig — a hűtés csak kijelzés '
      + 'lenne, tiltás nem',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/usage/UsageTracker.kt',
    needle: 'BurstLogic.noteUsage(rule, bursts[siteId]',
    lost: 'a telefonon mért idő nem gyűlne az adagba',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Store.kt',
    needle: 'state.bursts[site.id]',
    lost: 'a telefonon a betelt adag nem tiltana — a DNS-szűrő nem tudna róla',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'openBurstDialog(site)',
    lost: 'az adag-szabályt nem lehetne beállítani — a mag ott lenne, kapcsoló '
      + 'nélkül',
  },
  // A ZÁRVA-MAGYARÁZAT LÁNCA. A tiltást a DNS tartja, ez a lánc csak a
  // MIÉRT-et viszi a böngészőig — de pont ezért a kiesése a legcsendesebb:
  // minden tiltana tovább, csak a felhasználó bámulna megint nyers hibalapot.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'closedReason: why?.reason',
    lost: 'a segéd nem mondaná meg a zárás okát — a híd üres listát adna, a '
      + 'tiltó lap némán kimaradna',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: '!site.blockedNow || !site.closedReason',
    lost: 'a zárva-lista nem épülne fel a hídra — a bővítmény sosem tudná meg, '
      + 'mi van zárva és miért',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'window: isWindowRun(run, packs)',
    lost: 'a híd nem mondaná meg a bővítménynek, hogy a menet a heti ablak '
      + 'szerint indult — a felugró és a tiltó lap gombnyomásnak hinné',
  },
  {
    file: 'extension/background.js',
    needle: "if (hit.focus.window === true) q.set('window', '1')",
    lost: 'a tiltó lap nem tudná meg, hogy a menet az ablak szerint indult — '
      + 'a sor, ami ezt kimondja, örökre rejtve maradna',
  },
  {
    file: 'extension/background.js',
    needle: 'closedFor(link, hostOf(url), now)',
    lost: 'a bővítmény nem kérdezné meg, zárva-e az oldal — a hűtött oldalra '
      + 'megint a nyers DNS-hibalap jönne',
  },
  // A JAVASLAT a telefon felvevő kártyáján: a mérés tudja, mire ment el a hét,
  // a mag kiválogatja — ha a felület nem kérdezné, a sor csendben hiányozna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'UsageLogic.suggestBlocks(',
    lost: 'a telefon felvevő kártyáján nem lenne javaslat — a mérés tudná, a '
      + 'felület nem mondaná',
  },
  // PÁRBAN ZÁROLÁS: a megbízott lépése a bíró EGY kapuján kerül a terv végére.
  // A mag (partner.ts, Partner.kt, Partner.swift) teszttel megvan — ha a kapu
  // nem tenné rá, a megbízott a tárban ülne, és a lazítás nélküle menne. A
  // felületen pedig a lépést ki kell tudni rajzolni, különben a kísérlet
  // egy üres lapon állna meg — se hiba, se továbblépés.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: "plan.steps.push({ id: newId('st'), type: 'PARTNER', name: p.name, partnerId: partnerId(p) });",
    lost: 'a gépen a megbízott a tárban ülne, és minden lazítás az ő jelmondata '
      + 'nélkül menne — a mag megvan, a bíró nem kérné',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'Step.Partner(BreakerStore.newId("st"), it.name, PartnerLogic.partnerId(it))',
    lost: 'a telefonon a gépen felvett megbízott nem jelentene semmit — a '
      + 'szinkron lehozná, a bíró nem kérné a jelmondatát',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: '.partner(id: BreakerStore.shared.newId("st"), name: p.name, partnerId: PartnerLogic.partnerId(p))',
    lost: 'iPhone-on a gépen felvett megbízott nem jelentene semmit — a '
      + 'szinkron lehozná, a bíró nem kérné a jelmondatát',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "case 'PARTNER': buildPartner(box, session, step)",
    lost: 'a gépen a megbízott lépése üres lapon állna meg — se mező, se hiba, '
      + 'se továbblépés',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'is Step.Partner -> PartnerStepUi(step, ::submit)',
    lost: 'a telefonon a megbízott lépése üres lapon állna meg',
  },
  {
    file: 'ios/App/ChallengeView.swift',
    needle: 'case .partner(let id, let name, _):',
    lost: 'iPhone-on a megbízott lépése üres lapon állna meg',
  },
  // A FÉLBEMARADT KÍSÉRLET könyvelése az EGY helyen, ahol minden nem
  // végigvitt kísérlet átmegy (dropSession). Ha kiesne, a visszatekintés
  // csak a feloldásokat mondaná — a tükör fele hiányozna, csendben.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'state.droppedAttempts = [...(state.droppedAttempts ?? []).filter(',
    lost: 'a gépen a félbemaradt kísérlet nem lenne könyvelve — a visszatekintés '
      + 'csak a feloldásokat mondaná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'droppedAttempts = state.droppedAttempts.filter {',
    lost: 'a telefonon a félbemaradt kísérlet nem lenne könyvelve',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'state.droppedAttempts = (state.droppedAttempts ?? []).filter {',
    lost: 'iPhone-on a félbemaradt kísérlet nem lenne könyvelve',
  },
  // A KULCSSZÓ-SZABÁLYOK: a híd leadja a listát, a háttér illeszt, a lap
  // kimondja; a segéd a levételt próbatételhez köti. Ha bármelyik kiesne, a
  // lista a tárban ülne, és a cím nyitva maradna — semmi nem hasalna el.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'return s.keywords ?? [];',
    lost: 'a híd nem adná le a kulcsszavakat — a bővítmény nem tudna róluk',
  },
  {
    file: 'extension/background.js',
    needle: 'keywordHit(link.keywords ?? [], url)',
    lost: 'a bővítmény tárolná a kulcsszavakat, de nem illesztené a címre — a '
      + 'tiltás elmaradna',
  },
  {
    file: 'extension/blocked.js',
    needle: "params.get('keyword')",
    lost: 'a kulcsszó-tiltás a részleges szabály lapján állna meg — a lap nem '
      + 'mondaná, melyik szó fogta meg',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'if (s.pendingKeywords !== undefined) {',
    lost: 'a kulcsszó levételének próbatétele végigmenne, de a lista maradna — '
      + 'vagy a bíró oldal-feloldást adna helyette',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "'set_keywords'",
    lost: 'a kulcsszavak kártyája nem érné el a segédet — a gomb nem csinálna semmit',
  },
  // A KULCSSZAVAK A TELEFONON: a bíró a levételt próbatételhez köti, a
  // teljesítés a függő listát ülteti be, a felület a bírót hívja. Ha a
  // teljesítés ága kiesne, a kifizetett levétel némán elveszne; ha a felület
  // a tárba írna a bíró helyett, a levétel egy koppintás lenne.
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'if (s.pendingKeywords != null) {',
    lost: 'Androidon a kifizetett kulcsszó-levétel némán elveszne',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'if let words = s.pendingKeywords {',
    lost: 'iPhone-on a kifizetett kulcsszó-levétel némán elveszne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'Referee.setKeywords(',
    lost: 'Androidon a kulcsszó nem a bírón át menne — a levétel egy koppintás lenne',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'Referee.setKeywords(',
    lost: 'iPhone-on a kulcsszó nem a bírón át menne — a levétel egy koppintás lenne',
  },
  // A SZŰRŐ MEGAKADÁSAI a telefonon: a szolgáltatás/tunnel könyvel a LISTA
  // tiltásánál, a heti mondat mondja. Ha a bekötés kiesne, a mag és a teszt
  // megvolna — a szám mindig nulla lenne, és semmi nem jelezné. Ha a feltétel
  // a munkamenet tiltását is számolná, a háttér-forgalom százat mondana.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'if (reason != null && name != null && FilterHitLogic.shouldCount(hitSeen, name, now))',
    lost: 'Androidon a szűrő nem (csak a lista és a kulcsszó tiltásánál) könyvelné a megakadásokat',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'if let reason = FilterHitLogic.reasonOf(verdict), let name, FilterHitLogic.shouldCount(&hitSeen, name, now: now)',
    lost: 'iPhone-on a tunnel nem (csak a lista és a kulcsszó tiltásánál) könyvelné a megakadásokat',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'filterHits7d = FilterHitLogic.hits7d(st.filterHits, now),',
    lost: 'Androidon a heti mondat nem mondaná a megakadásokat',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'filterHits7d: FilterHitLogic.hits7d(st.filterHits ?? [:], now: now)',
    lost: 'iPhone-on a heti mondat nem mondaná a megakadásokat',
  },
  {
    file: 'extension/blocked.js',
    needle: "changes['breaker.hits']",
    lost: 'a tiltó lap nem mondaná, hányadszor ma — a könyv csak a felugró lapon látszana',
  },
  // A KULCSSZÓ A CÍMSORBAN: a tartalom-szkript jelez, a háttér dönt. Ha a
  // jelzés vagy a kezelő kiesne, a címsor-találat némán átmenne — a webcím
  // szabálya elfedné, hogy a másik fele nem működik.
  {
    file: 'extension/content.js',
    needle: "type: 'breaker:title-hit'",
    lost: 'a tartalom-szkript nem jelezné a címsor kulcsszavát',
  },
  {
    file: 'extension/background.js',
    needle: "if (msg?.type !== 'breaker:title-hit') return false;",
    lost: 'a háttér nem döntene a címsor kulcsszaváról — a jelzés a semmibe menne',
  },
  // A MEGAKADÁS OTT IS, AHOL A KÍSÉRTÉS VAN: a réteg lába és az Android
  // értesítése a mai számot mondja. Ha kiesne, a könyv megvolna — csak pont
  // ott nem látszana, ahol számít.
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: '|| stopWayLine(status)) + hitsLine(status);',
    lost: 'a gyorsbillentyűs réteg nem mondaná a mai megakadásokat',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.hitsToday(st.filterHits, now)',
    lost: 'az Android értesítése nem mondaná a mai megakadásokat',
  },
  // A HÉTFŐ REGGELI EMLÉKEZTETŐ iPhone-on: a mondat az appban születik, az
  // értesítés odahív. Ha a bekötés kiesne, a napló sora megvolna — csak
  // senki nem tudna róla.
  {
    file: 'ios/App/ContentView.swift',
    needle: 'DigestReminder.reschedule()',
    lost: 'iPhone-on senki nem tudna a heti visszatekintésről — az értesítés nem szólna',
  },
  // A MEGAKADÁSOK NAPRÓL NAPRA a három statisztikán: ha a rajz bekötése
  // kiesne, a sor megvolna, a hét alakja nem — és senki nem hiányolná.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "'hitsWeekBlock', 'hitsWeekChart'",
    lost: 'a gépi statisztika nem rajzolná a megakadások hetét',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'filterHitDays = FilterHitLogic.daySeries(state.filterHits, now, 7),',
    lost: 'az Android statisztika nem rajzolná a megakadások hetét',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'FilterHitLogic.daySeries(store.state.filterHits ?? [:], now: now, count: 7)',
    lost: 'az iPhone statisztika nem rajzolná a megakadások hetét',
  },
  // A SOKADIK MEGAKADÁS javaslata: ha a bekötés kiesne, a lépcsők megvolnának
  // a magban — csak senki nem szólna.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'showHitNudge(status!.browserHitsToday ?? 0, nowForBurst);',
    lost: 'a gép nem javasolna lépést a sokadik megakadásnál',
  },
  {
    file: 'extension/blocked.js',
    needle: '+ hitsNudge(n);',
    lost: 'a tiltó lap nem javasolna lépést a sokadik megakadásnál',
  },
  // AZ ÓRÁK a telefonon: ha a szolgáltatás/tunnel nem könyvelné, a csúcs-óra
  // mindig üres lenne, és senki nem hiányolná.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.recordHour(it.filterHitHours, day, hour)',
    lost: 'Androidon a szűrő nem könyvelné az órákat — a csúcs-óra mindig üres',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'FilterHitLogic.recordHour($0.filterHitHours ?? [:], day: day, hour: hour)',
    lost: 'iPhone-on a tunnel nem könyvelné az órákat — a csúcs-óra mindig üres',
  },
  // A SOKADIK megakadás a telefonon: a mag tudja a lépcsőt, de ha a szolgáltatás
  // nem szólna és a lap nem mondaná, a javaslat sosem érne el senkihez.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.nudgeText(step), NUDGE_CHANNEL_ID',
    lost: 'Androidon a szolgáltatás nem szólna a sokadik megakadásnál',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'FilterHitLogic.nudgeText(nudge)',
    lost: 'az Android kezdőlapja nem javasolna lépést a sokadik megakadásnál',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'FilterHitLogic.nudgeText(step)',
    lost: 'az iPhone kezdőlapja nem javasolna lépést a sokadik megakadásnál',
  },
  // A HÓNAP a bővítmény beállítás-lapján: a saját könyvből, ugyanazzal a szabállyal.
  {
    file: 'extension/options.js',
    needle: 'const showMonth = monthHasOlderHits(month);',
    lost: 'a bővítmény beállítás-lapja nem rajzolná a hónap alakját',
  },
  // A MEGAKADÁSOK HARMINC NAPJA: a segéd a hónapot adja, a három statisztika rajzolja.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsMonth: browserHitsSeries(state.browserHits, now, 30),',
    lost: 'a segéd nem adná a státuszba a hónap megakadásait',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'renderHitsMonth(status?.browserHitsMonth ?? []);',
    lost: 'a gépi statisztika nem rajzolná a megakadások harminc napját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'filterHitMonth = FilterHitLogic.daySeries(state.filterHits, now, 30),',
    lost: 'az Android statisztika nem kapná meg a hónap megakadásait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'DailyChart(filterHitMonth)',
    lost: 'az Android statisztika nem rajzolná a megakadások harminc napját',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'MonthBars(series: hitMonth)',
    lost: 'az iPhone statisztikája nem rajzolná a megakadások harminc napját',
  },
  // AZ ADAG A HÉTEN a heti mondatban és az oldal sorában: a két építő és a két sor.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'burstTripsWeek: state.sites.reduce((a, s) => a + burstTripsInDays(state.burstTripLog, s.id, dayKeysBack(now, 7)), 0),',
    lost: 'a gépi heti mondat nem mondaná az adag heti beteléseit',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'burstTripsWeek = st.sites.sumOf { BurstLogic.tripsInDays(st.burstTripLog, it.id, UsageLogic.dayKeysBack(now, 7)) },',
    lost: 'az Android heti mondat nem mondaná az adag heti beteléseit',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "if (weekTrips > trips) label += ` · a héten ${weekTrips}×`;",
    lost: 'a gépi adag-sor nem mondaná a hét beteléseit',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'weekTrips = BurstLogic.tripsInDays(state.burstTripLog, site.id, UsageLogic.dayKeysBack(now, 7)),',
    lost: 'az Android adag-sor nem kapná meg a hét beteléseit',
  },
  // A BETELÉSEK KÖNYVE: a betelés a könyvbe is megy, a takarítás hét napot tart,
  // a státusz a hét összegét adja — ha bármelyik kiesne, a hét sora üres vagy hazug.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'state.burstTripLog = noteBurstTrip(state.burstTripLog, b.id, today);',
    lost: 'a segéd nem könyvelné a betelést a hét könyvébe',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'burstTripsWeek: burstTripsInDays(state.burstTripLog, s.id, dayKeysBack(now, 7)),',
    lost: 'a státusz nem adná a hét adag-beteléseit',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'sweepBurstTripLog(state.burstTripLog, state.sites.map((s) => s.id), dayKeysBack(now, 7))',
    lost: 'a betelések könyve nem takarítana — a régi napok bent maradnának',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/usage/UsageTracker.kt',
    needle: 'tripLog = BurstLogic.noteTrip(tripLog, siteId, today)',
    lost: 'Androidon a betelés nem menne a hét könyvébe',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'BurstLogic.tripsInDays(state.burstTripLog, site.id, days)',
    lost: 'az Android statisztika nem kapná meg a hét adag-beteléseit',
  },
  // A KERET SORA a héten betelt napokkal: a segéd oldalanként számol, a sor mondja.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'limitFullDays7d: limitFullDays(state.usage, [s], now).days,',
    lost: 'a segéd nem adná a keret sorába a héten betelt napokat',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "if (full7 > 0) label += ` · a héten ${full7} napon betelt`;",
    lost: 'a gépi keret sora nem mondaná a héten betelt napokat',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'LimitLogic.limitFullDays(usage, listOf(site.domain to site.dailyLimitSeconds), now).days',
    lost: 'az Android keret sora nem mondaná a héten betelt napokat',
  },
  // A KERET BETELT NAPJAI: a mag számol, a statisztika és a heti mondat mondja
  // — ha a bekötés kiesne, a keret csendben dolgozna, és senki nem tudná, hányszor.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'limitFullDays: limitFullDays(state.usage, state.sites, now),',
    lost: 'a segéd nem adná a statisztikába a keret betelt napjait',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "const fullLine = limitFullLine(statsData.limitFullDays ?? { days: 0, bySite: [] }, statLabel);",
    lost: 'a gépi statisztika nem mondaná a keret betelt napjait',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'limitFullDays: limitFullDays(state.usage, state.sites, now).days,',
    lost: 'a gépi heti mondat nem mondaná a keret betelt napjait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'limitFullDays = LimitLogic.limitFullDays(state.usage, state.sites.map { it.domain to it.dailyLimitSeconds }, now),',
    lost: 'az Android statisztika nem kapná meg a keret betelt napjait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'LimitLogic.limitFullLine(it, labelOf)',
    lost: 'az Android statisztika nem mondaná a keret betelt napjait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'limitFullDays = LimitLogic.limitFullDays(st.usage, st.sites.map { it.domain to it.dailyLimitSeconds }, now).days,',
    lost: 'az Android heti mondat nem mondaná a keret betelt napjait',
  },
  // A HETI MONDAT a lefedett csúcs-óráról: a három építő adja a csomag nevét;
  // ha kiesne, a mondat a csúcsot mondaná, az ablakot nem — csendben.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'browserHitsPeakPack: peak ? packCoveringHour(state.focusPacks ?? [], peak.hour)?.name ?? null : null,',
    lost: 'a gépi heti mondat nem mondaná a lefedett csúcs-órát',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'filterHitsPeakPack = FilterHitLogic.peakHour(st.filterHitHours, now)?.let { Focus.packCoveringHour(st.focusPacks, it.first)?.name },',
    lost: 'az Android heti mondat nem mondaná a lefedett csúcs-órát',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: '.flatMap { Focus.packCoveringHour(st.focusPacks ?? [], hour: $0.hour)?.name },',
    lost: 'az iPhone heti mondata nem mondaná a lefedett csúcs-órát',
  },
  // EGY KATTINTÁS a felugró lapról a menetig: a híd végpontja, az app bírói
  // útja és a gomb — ha bármelyik bekötés kiesne, a gomb ott lenne, a menet nem.
  {
    file: 'extension/popup.js',
    needle: 'const r = await startFocusInApp(packId, minutes);',
    lost: 'a felugró lap gombja nem indítana menetet',
  },
  {
    file: 'desktop/src/main/rules-bridge.ts',
    needle: 'await deps.startFocus(b.packId, b.minutes as number);',
    lost: 'a híd nem indítaná a menetet',
  },
  {
    file: 'extension/blocked.js',
    needle: 'const r = await startFocusInApp(packId, minutes);',
    lost: 'a tiltó lap gombja nem indítana menetet',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "await client.call('focus_start', { packId, minutes });",
    lost: 'a híd menet-indítása nem érne el a bíróig',
  },
  // LE VAN-E FEDVE a csúcs-óra: a mag tudja, melyik csomag ablaka fedi; ha a
  // három statisztika bekötése kiesne, a gomb ablakot kínálna arra, ami már van.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "const covering = peak ? packCoveringHour(status?.focusPacks ?? [], peak.hour) : null;",
    lost: 'a gépi statisztika nem mondaná, hogy a csúcs-óra le van fedve',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: '?.let { Focus.packCoveringHour(state.focusPacks, it.first) }',
    lost: 'az Android statisztika nem mondaná, hogy a csúcs-óra le van fedve',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'Focus.packCoveringHour(store.state.focusPacks ?? [], hour: peak.hour)',
    lost: 'az iPhone statisztikája nem mondaná, hogy a csúcs-óra le van fedve',
  },
  // A JAVASLAT kártyája a gépi kezdőlapon és az Android sáv sora a csúcs-órában:
  // amit az értesítés mond, a lap is mondja — ha a bekötés kiesne, csak az
  // (kikapcsolható) értesítés maradna.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'renderSuggestCard(nowForBurst);',
    lost: 'a gépi kezdőlap nem mutatná a javaslat kártyáját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.isPeakNow(FilterHitLogic.peakHour(st.filterHitHours, now), now)',
    lost: 'az Android szűrő-értesítés sora nem mondaná a csúcs-órát',
  },
  // A CSÚCS-ÓRA a kísértés helyén: a mag tudja, most van-e; ha az öt hely
  // bekötése kiesne, a csúcs csak a statisztikán állna, a pillanatban nem.
  {
    file: 'extension/blocked.js',
    needle: 'peakNowText(peakNow(state, today, new Date().getHours()))',
    lost: 'a tiltó lap nem mondaná a csúcs-órában, hogy most van',
  },
  {
    file: 'extension/popup.js',
    needle: 'peakText(peakNow(book, dayKey(), new Date().getHours()))',
    lost: 'a felugró lap nem mondaná a hét csúcsát',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'peakNowText(st.browserHitsPeak ?? null, st.now)',
    lost: 'a réteg lába nem mondaná a csúcs-órában, hogy most van',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'peakNow?.let { Text(FilterHitLogic.peakNowText(it)',
    lost: 'az Android kezdőlap kártyája nem mondaná a csúcs-órát',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'Text(FilterHitLogic.peakNowText(inPeak))',
    lost: 'az iPhone kezdőlap kártyája nem mondaná a csúcs-órát',
  },
  // AZ ÓRÁK SÁVJA: a rekeszek összeadva megvannak a magban; ha a státusz nem
  // vinné, vagy a statisztika nem rajzolná, a csúcs egy szám maradna alak nélkül.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsHours: browserHitsByHour(state.browserHits, now),',
    lost: 'a segéd nem adná a státuszba az órák sávját',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderHourStrip($('hitsHourStrip'), status?.browserHitsHours ?? [], peak);",
    lost: 'a gépi statisztika nem rajzolná az órák sávját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'filterHitHours = FilterHitLogic.byHour(state.filterHitHours, now),',
    lost: 'Androidon a statisztika nem kapná meg az órák sávját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'HourStrip(filterHitHours, peakHour = hour, peakCount = count)',
    lost: 'az Android statisztika nem rajzolná az órák sávját',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'HourStrip(hours: FilterHitLogic.byHour(store.state.filterHitHours ?? [:], now: now),',
    lost: 'az iPhone statisztikája nem rajzolná az órák sávját',
  },
  // AZ ELŐJELZÉS a csúcs-óra előtt: a mag tudja, mikor; ha a három bekötés
  // kiesne, a csúcs-óra csak a statisztikán állna, és senki nem szólna előre.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'showPeakWarning(status!.browserHitsPeak ?? null, nowForBurst);',
    lost: 'a gép nem szólna a csúcs-óra előtt',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'maybePeakWarning(st, now)',
    lost: 'Androidon a szolgáltatás nem szólna a csúcs-óra előtt',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'PeakReminder.reschedule(peak: peak, canStart:',
    lost: 'iPhone-on az app nem ütemezné az előjelzést a csúcs-óra előtt',
  },
  // EGY KOPPINTÁS a mondattól a menetig: ha a gomb kiesne, a javaslat csak
  // szöveg maradna — a csomagkártya egy görgetéssel lejjebb, és senki nem
  // hiányolná.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'Referee.startFocus(pick.id, pick.defaultMinutes, System.currentTimeMillis())',
    lost: 'az Android javaslat-kártyája nem indítana menetet egy koppintásra',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'Referee.startFocus(packId: pick.id, minutes: pick.defaultMinutes, now: nowMs())',
    lost: 'az iPhone javaslat-kártyája nem indítana menetet egy koppintásra',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: "lastUsedPackId: lastUsedPack(state.focusPacks ?? [], state.focusLog ?? [])?.id ?? null,",
    lost: 'a segéd nem választana csomagot a gépi javaslat gombjának — a gomb sosem látszana',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "call<StatusData>('focus_start', { packId: pick.id, minutes: pick.defaultMinutes })",
    lost: 'a gépi statisztika gombja nem indítana menetet egy kattintásra',
  },
  // MELYIK oldal akaszt meg a legtöbbször: a bővítmény küldi az élbolyt, a
  // segéd a lista tételéhez rendeli, a mondat és a statisztika mondja; a
  // telefonon a szűrő könyvel. Ha egy láncszem kiesne, a sor mindig üres lenne.
  {
    file: 'extension/hits.js',
    needle: 'if (topHosts.length) row.topHosts = topHosts;',
    lost: 'a bővítmény nem küldené az élbolyt a hídra — a gépi csúcs-oldal mindig üres',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsTop: browserHitsTopSite(state.browserHits, now, state.sites),',
    lost: 'a segéd státusza nem mondaná a csúcs-oldalt',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'browserHitsTop: browserHitsTopSite(state.browserHits, now, state.sites),',
    lost: 'a heti mondat nem mondaná a csúcs-oldalt',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'statLabel(top.label)',
    lost: 'a gépi statisztika nem mondaná a csúcs-oldalt',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.recordSite(it.filterHitHosts, day, site)',
    lost: 'Androidon a szűrő nem könyvelné oldalanként — a csúcs-oldal mindig üres',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'FilterHitLogic.recordSite($0.filterHitHosts ?? [:], day: day, site: site)',
    lost: 'iPhone-on a tunnel nem könyvelné oldalanként — a csúcs-oldal mindig üres',
  },
  // MELYIK szabály dolgozik a telefonon: az ok az ítéletből (lista, kulcsszó),
  // a könyv okonként, a statisztika sora. Ha a horog nem könyvelné, a sor
  // mindig üres lenne — és a fehérlista-blokk oknak számítva a sor hazudna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.recordSite(it.filterHitReasons, day, reason)',
    lost: 'Androidon a szűrő nem könyvelné okonként — a sor mindig üres',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'FilterHitLogic.recordSite($0.filterHitReasons ?? [:], day: day, site: reason)',
    lost: 'iPhone-on a tunnel nem könyvelné okonként — a sor mindig üres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'FilterHitLogic.reasonLine(filterHitsReasons)',
    lost: 'az Android statisztikája nem mondaná az okokat',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'FilterHitLogic.reasonLine(reasons)',
    lost: 'az iPhone statisztikája nem mondaná az okokat',
  },
  // A HÉT AZ ELŐZŐ HÉTHEZ KÉPEST: a bővítmény két hetet küld, a segéd és a
  // telefonok az előző hetet is összegzik, a statisztika és a heti mondat mondja.
  // Ha a híd egy hetet vinne, az előző hét mindig nulla lenne — és a sor csendben eltűnne.
  {
    file: 'extension/hits.js',
    needle: 'export function hitsReport(state, today, count = REPORT_DAYS)',
    lost: 'a híd csak egy hetet vinne — az előző hét a gépen mindig nulla',
  },
  // MELYIK KULCSSZÓ DOLGOZIK: a bővítmény a fogó szóval könyvel, a hídra a nap
  // élbolya megy, a gépi kártya és a beállítás-lap mondja. Ha a háttér nem adná
  // át a szót, a könyv üres maradna — és a sor csendben elmaradna.
  {
    file: 'extension/background.js',
    needle: "recordHit(await loadHits(), today, reason, hostOf(url) ?? '', new Date(now).getHours(), keyword)",
    lost: 'a bővítmény nem könyvelné a fogó kulcsszót — a kulcsszavankénti sor mindig üres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'FilterHitLogic.recordSite(it.filterHitKeywords, day, keyword)',
    lost: 'Androidon a szűrő nem könyvelné a fogó kulcsszót — a sor mindig üres',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'FilterHitLogic.recordSite($0.filterHitKeywords ?? [:], day: day, site: keyword)',
    lost: 'iPhone-on a tunnel nem könyvelné a fogó kulcsszót — a sor mindig üres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'filterHitsIdleKeywords = FilterHitLogic.idleKeywords(state.keywords, FilterHitLogic.keywordsWeek(state.filterHitKeywords, now)),',
    lost: 'az Android statisztikája nem mondaná, melyik szó nem fogott',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'FilterHitLogic.idleKeywords(store.state.keywords ?? [], rows: kws)',
    lost: 'az iPhone statisztikája nem mondaná, melyik szó nem fogott',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'FilterHitLogic.keywordLine(filterHitsKeywords)',
    lost: 'az Android statisztikája nem mondaná, melyik kulcsszó dolgozik',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'FilterHitLogic.keywordLine(kws)',
    lost: 'az iPhone statisztikája nem mondaná, melyik kulcsszó dolgozik',
  },
  {
    file: 'extension/options.js',
    needle: 'idleKeywordsText(idleKeywords(link.keywords ?? [], kwRows))',
    lost: 'a bővítmény beállítás-lapja nem mondaná, melyik szó nem fogott',
  },
  {
    file: 'extension/options.js',
    needle: 'keywordsText(kwRows)',
    lost: 'a bővítmény beállítás-lapja nem mondaná kulcsszavanként a hetet',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsKeywords: browserHitsByKeyword(state.browserHits, now),',
    lost: 'a segéd státusza nem mondaná kulcsszavanként a hetet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'hitsKeywordLine(st.browserHitsKeywords ?? [])',
    lost: 'a gépi kulcsszó-kártya nem mondaná, melyik szó dolgozik',
  },
  {
    file: 'extension/options.js',
    needle: "$('hitsPrev').textContent = trend ?? '';",
    lost: 'a bővítmény beállítás-lapja nem mérné a hetet az előző héthez',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsPrev7d: browserHitsPrev7d(state.browserHits, now),',
    lost: 'a segéd státusza nem mondaná az előző hetet',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'browserHitsPrev7d: browserHitsPrev7d(state.browserHits, now),',
    lost: 'a gépi heti mondat nem mondaná az előző hetet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'hitsTrendText(status?.browserHits7d ?? 0, status?.browserHitsPrev7d ?? 0)',
    lost: 'a gépi statisztika nem mondaná a hetet az előző héthez képest',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'filterHitsPrev7d = FilterHitLogic.hitsPrev7d(st.filterHits, now),',
    lost: 'Androidon a heti mondat nem mondaná az előző hetet',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'filterHitsPrev7d: FilterHitLogic.hitsPrev7d(st.filterHits ?? [:], now: now)',
    lost: 'iPhone-on a heti mondat nem mondaná az előző hetet',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'FilterHitLogic.trendText(filterHits7d, filterHitsPrev7d)',
    lost: 'az Android statisztikája nem mondaná a hetet az előző héthez képest',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'FilterHitLogic.trendText(',
    lost: 'az iPhone statisztikája nem mondaná a hetet az előző héthez képest',
  },
  // AZ ELŐZŐ HÉT MENETEI a mostani mellett: a segéd és a telefonok összegzik, a
  // statisztika és a heti mondat mondja. Ha a hívó nem adná, a mező null, és a
  // sor csendben elmaradna — a mag tudná, a felület nem.
  // A NULLA HÉT IS MONDAT, ha volt mihez mérni: a statisztika blokkja üres héten
  // is marad, ha az előző héten volt megakadás vagy menet — különben a két
  // szám csak a heti mondatban élne, a lapon csendben eltűnne.
  // EGY KATTINTÁS AZ ÉRTESÍTÉSRŐL a menetig: a sokadik megakadás és az
  // előjelzés értesítése indít. Ha a kattintás-kezelő esne ki, az értesítés
  // ígérne („Kattints, és indul”), és nem történne semmi.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'startAction(cur, now, NOTIF_NUDGE_ID)',
    lost: 'az Android sokadik-megakadás értesítésén nincs gomb a menetig',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'startAction(st, now, NOTIF_PEAK_ID)',
    lost: 'az Android előjelzésén nincs gomb a menetig',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/FocusStartReceiver.kt',
    needle: 'Referee.startFocus(packId, minutes, now)',
    lost: 'az Android értesítés gombja nem indítana menetet — az ígéret üres',
  },
  {
    file: 'ios/App/PeakReminder.swift',
    needle: 'if canStart { content.categoryIdentifier = NoticeActions.category }',
    lost: 'az iPhone előjelzésén nincs gomb a menetig',
  },
  {
    file: 'ios/App/NoticeActions.swift',
    needle: 'try? Referee.startFocus(packId: pick.id, minutes: pick.defaultMinutes, now: now)',
    lost: 'az iPhone értesítés gombja nem indítana menetet — az ígéret üres',
  },
  {
    file: 'ios/App/BreakerApp.swift',
    needle: 'NoticeActions.shared.register()',
    lost: 'az iPhone értesítés gombjának nincs kezelője — a koppintás elveszne',
  },
  // ABLAK A CSÚCS-ÓRÁRA: a mondattól a heti ablakig egy kattintás — a bíró
  // dönt (felvenni ingyen). Ha a gomb nem hívná, a mondat ígérne, és nem történne semmi.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "('focus_recurrence', { packId: w.pick.id, band: peakWindowBand(w.peak.hour) })",
    lost: 'a csúcs-óra gombja nem tenne heti ablakot — az ígéret üres',
  },
  // A TELEFONOKON IS: a gomb a bírót hívja (csak felvesz), és a telefon a csomag
  // jelét is írja a léptetésben — különben a gép egy ugyanabban a körben tett
  // szerkesztése a fésülésben csendben letörölné az ablakot.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'runCatching { Referee.addFocusWindow(p.id, band, nowMs) }',
    lost: 'az Android csúcs-óra gombja nem tenne heti ablakot — az ígéret üres',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'try Referee.addFocusWindow(packId: pick.pack.id, band: pick.band, now: Date().timeIntervalSince1970 * 1000)',
    lost: 'az iPhone csúcs-óra gombja nem tenne heti ablakot — az ígéret üres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncRevisions.kt',
    needle: 'for ((id, f) in packFps) if (prevFps[id] != f) { marks[id] = rev; owns.remove(id) }',
    lost: 'a telefon csomag-szerkesztése jel nélkül menne — a gép ugyanabban a körben tett szerkesztése csendben letörölné',
  },
  {
    file: 'ios/Shared/SyncRevisions.swift',
    needle: 'for (id, f) in packFps where prevFps[id] != f { marks[id] = Int(newRev); owns[id] = nil }',
    lost: 'az iPhone csomag-szerkesztése jel nélkül menne — a gép ugyanabban a körben tett szerkesztése csendben letörölné',
  },
  // A BÖNGÉSZŐBŐL IS: a tiltó lap és a felugró lap gombja a hídon teszi fel az
  // ablakot; a híd a bírón át, és csak ablak nélküli csomagra — a csere
  // lazíthat, arról a bíró próbatételt kezdene, amit a híd nem indíthat el.
  {
    file: 'desktop/src/main/rules-bridge.ts',
    needle: 'await deps.addFocusWindow(b.packId, b.hour as number);',
    lost: 'a híd ablak-végpontja nem hívná a felvevőt — a lap gombja üres ígéret',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "await client.call('focus_recurrence', { packId, band: peakWindowBand(hour) }) as { applied?: boolean };",
    lost: 'a híd ablak-felvevője nem a bírón menne át — az ablak nem kerülne fel',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "if (pack.recurrence) throw new Error('Ennek a csomagnak már van heti ablaka — az appban szerkeszthető.');",
    lost: 'a híd ablakos csomagra is menne — a csere lazíthat, és a bíró próbatételt kezdene a hídról',
  },
  {
    file: 'extension/popup.js',
    needle: 'const r = await addFocusWindowInApp(packId, hour);',
    lost: 'a felugró lap ablak-gombja nem a hídon tenne ablakot — az ígéret üres',
  },
  {
    file: 'extension/blocked.js',
    needle: 'const r = await addFocusWindowInApp(packId, hour);',
    lost: 'a tiltó lap ablak-gombja nem a hídon tenne ablakot — az ígéret üres',
  },
  // LE VAN-E FEDVE a felugró lapon: a híd leadja a fedő csomagot, a lap kimondja.
  {
    file: 'desktop/src/main/main.ts',
    needle: "peakPack: covering?.name ?? null, focusDay, focusHourNow, focusHour, focusHourPack, sameHour, focusStreak, focusLongestStreak, limitSoon };",
    lost: 'a híd nem adná le a csúcs-órát fedő csomagot — a felugró lap nem mondaná',
  },
  {
    file: 'extension/popup.js',
    needle: 'peakCoverText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a felugró lap nem mondaná, hogy a csúcs-órában magától indul a menet',
  },
  // A HETI MONDAT mondja, ha a csúcs-órát nem fedi ablak — csak ha lehetne rá tenni.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'peakWindowOffer: peak ? peakWindowPick(state.focusPacks ?? [], state.focusLog, null, peak.hour, now) !== null : false,',
    lost: 'a gépi heti mondat nem mondaná, hogy a csúcs-órára lehetne ablakot tenni',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'peakWindowOffer = Focus.peakWindowPick(st.focusPacks, st.focusLog, null, FilterHitLogic.peakHour(st.filterHitHours, now)?.first, now) != null,',
    lost: 'az Android heti mondat nem mondaná, hogy a csúcs-órára lehetne ablakot tenni',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.peakWindowOffer = Focus.peakWindowPick(',
    lost: 'az iPhone heti mondat nem mondaná, hogy a csúcs-órára lehetne ablakot tenni',
  },
  // A HETI MONDAT a csúcs-napot is mondja — a statisztika sora, mindhárom platformon.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'browserHitsWeekday: peakWeekday(browserHitsByWeekday(state.browserHits, now)),',
    lost: 'a gépi heti mondat nem mondaná a csúcs-napot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'filterHitsWeekday = FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(st.filterHits, now)),',
    lost: 'az Android heti mondat nem mondaná a csúcs-napot',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.filterHitsWeekday = FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(st.filterHits ?? [:], now: now))',
    lost: 'az iPhone heti mondat nem mondaná a csúcs-napot',
  },
  // A CSÚCS-NAP ott is, ahol a kísértés van: a tiltó lap, a felugró lap, a gépi
  // kártya és a réteg lába, a két telefon kezdőlapja a csúcs-napon kimondja.
  {
    file: 'extension/blocked.js',
    needle: 'peakDayNowText(peakDayNow(state, today, new Date().getDay()))',
    lost: 'a tiltó lap a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'extension/popup.js',
    needle: 'peakDayNowText(peakDayNow(book, dayKey(), new Date().getDay()))',
    lost: 'a felugró lap a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const dayLine = peakDayNowText(status?.browserHitsWeekday ?? null, now).trim();',
    lost: 'a gépi javaslat-kártya a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'peakDayNowText(st.browserHitsWeekday ?? null, st.now)',
    lost: 'a réteg lába a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'peakDay?.let { Text(FilterHitLogic.peakDayNowText(it), style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android kezdőlap kártyája a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if let onPeakDay { Text(FilterHitLogic.peakDayNowText(onPeakDay)).font(.footnote) }',
    lost: 'az iPhone kezdőlap kártyája a csúcs-napon nem mondaná, hogy ma van',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '(if (peakDay) " · ma a csúcs-nap" else "")',
    lost: 'az Android szűrő-értesítés sora a csúcs-napon nem mondaná, hogy ma van',
  },
  // A HÉT NAPJAINAK SÁVJA a csúcs-nap mondata alatt — a négy felületen.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsWeekdays: browserHitsByWeekday(state.browserHits, now),',
    lost: 'a segéd nem adná le a hét napjainak sávját, a gépi statisztika üresen rajzolná',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderWeekdayStrip($('hitsWeekdayStrip'), status?.browserHitsWeekdays ?? [], wd);",
    lost: 'a gépi statisztika nem rajzolná a hét napjainak sávját',
  },
  {
    file: 'extension/options.js',
    needle: 'dayStrip.hidden = weekday === null;',
    lost: 'a bővítmény beállítás-lapja nem rajzolná a hét napjainak sávját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'WeekdayStrip(filterHitWeekdays, peakDay = day, peakCount = count)',
    lost: 'az Android statisztika nem rajzolná a hét napjainak sávját',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'WeekdayStrip(days: byDay, peakDay: wd.day, peakCount: wd.count)',
    lost: 'az iPhone statisztika nem rajzolná a hét napjainak sávját',
  },
  // A MENET-NAP: melyik napon ülsz le a legtöbbször — a csúcs-nap tükre, mindhárom statisztikán.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusWeekdays: focusByWeekday(state.focusLog, now),',
    lost: 'a segéd nem adná le a menet-napot, a gépi statisztika nem mondaná',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderWeekdayStrip($('focusWeekdayStrip'), statsData?.focusWeekdays ?? [], fwd, (n) => `${n} menet`);",
    lost: 'a gépi statisztika nem mondaná és nem rajzolná a menet-napot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'WeekdayStrip(focusWeekdays, peakDay = day, peakCount = count)',
    lost: 'az Android statisztika nem mondaná és nem rajzolná a menet-napot',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'WeekdayStrip(days: focusByDay, peakDay: fwd.day, peakCount: fwd.count)',
    lost: 'az iPhone statisztika nem mondaná és nem rajzolná a menet-napot',
  },
  // A HETI MONDAT a menet-napot is mondja — a statisztika sora, mindhárom platformon.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'focusWeekday: peakWeekday(focusByWeekday(state.focusLog, now)),',
    lost: 'a gépi heti mondat nem mondaná a menet-napot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'focusWeekday = FilterHitLogic.peakWeekday(Focus.byWeekday(st.focusLog, now)),',
    lost: 'az Android heti mondat nem mondaná a menet-napot',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.focusWeekday = FilterHitLogic.peakWeekday(Focus.byWeekday(st.focusLog ?? [], now: now))',
    lost: 'az iPhone heti mondat nem mondaná a menet-napot',
  },
  // A MENET-NAP ott is, ahol a döntés van: a gépi kártya és a réteg lába, a két telefon kezdőlapja a menet-napon kimondja.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusWeekday: peakWeekday(focusByWeekday(state.focusLog, now)),',
    lost: 'a segéd nem adná le a menet-napot a státuszban, a kártya és a réteg hallgatna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const focusDayLine = focusDayNowText(status?.focusWeekday ?? null, now).trim();',
    lost: 'a gépi javaslat-kártya a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'focusDayNowText(st.focusWeekday ?? null, st.now)',
    lost: 'a réteg lába a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'focusDay?.let { Text(Focus.dayNowText(it), style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android kezdőlap kártyája a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if let onFocusDay { Text(Focus.dayNowText(onFocusDay)).font(.footnote) }',
    lost: 'az iPhone kezdőlap kártyája a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  // A MENET-NAP a böngészőben: az app a hídon leadja, a felugró lap és a tiltó lap a gomb mellett mondja.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const focusDay = isPeakDayNow(s.focusWeekday ?? null, Date.now());',
    lost: 'az app nem adná le a hídon, hogy ma a menet-nap van — a böngésző lapjai hallgatnának',
  },
  {
    file: 'extension/popup.js',
    needle: 'const fd = focusDayText(link, Date.now(), CLOSED_FRESH_MS) + focusHourNowText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a felugró lap a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  {
    file: 'extension/blocked.js',
    needle: 'const fd = focusDayText(link, Date.now(), CLOSED_FRESH_MS) + focusHourNowText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a tiltó lap a menet-napon nem mondaná, hogy ma szoktál leülni',
  },
  // A MÉRT IDŐ NAPJA: melyik napon megy el a legtöbb idő — a gépi és az Android statisztikán.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'usageWeekdays: usageByWeekday(state.usage, now),',
    lost: 'a segéd nem adná le a mért idő napját, a gépi statisztika nem mondaná',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderWeekdayStrip($('usageWeekdayStrip'), statsData.usageWeekdays ?? [], uwd, (n) => `átlag ${formatDuration(Math.round(n / 4))}`);",
    lost: 'a gépi statisztika nem mondaná és nem rajzolná a mért idő napját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'WeekdayStrip(usageWeekdays, peakDay = day, peakCount = count)',
    lost: 'az Android statisztika nem mondaná és nem rajzolná a mért idő napját',
  },
  // A HETI MONDAT a mért idő napját is mondja — a gépen és Androidon (iPhone-on nincs mérés).
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'usageWeekday: peakWeekday(usageByWeekday(state.usage, now)),',
    lost: 'a gépi heti mondat nem mondaná a mért idő napját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'usageWeekday = FilterHitLogic.peakWeekday(UsageLogic.byWeekday(st.usage, now)),',
    lost: 'az Android heti mondat nem mondaná a mért idő napját',
  },
  // A MENET-ÓRA: mikor ülsz le a legtöbbször — a csúcs-óra tükre, mindhárom statisztikán.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusHours: focusByHour(state.focusLog, now),',
    lost: 'a segéd nem adná le a menet-órát, a gépi statisztika nem mondaná',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderHourStrip($('focusHourStrip'), statsData?.focusHours ?? [], fh, (n) => `${n} menet`);",
    lost: 'a gépi statisztika nem mondaná és nem rajzolná a menet-órát',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'HourStrip(focusHours, peakHour = hour, peakCount = count)',
    lost: 'az Android statisztika nem mondaná és nem rajzolná a menet-órát',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'HourStrip(hours: focusByHour, peakHour: fh.hour, peakCount: fh.count)',
    lost: 'az iPhone statisztika nem mondaná és nem rajzolná a menet-órát',
  },
  // A HETI MONDAT a menet-órát is mondja — a statisztika sora, mindhárom platformon.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'const fh = peakFocusHour(focusByHour(state.focusLog, now));',
    lost: 'a gépi heti mondat nem mondaná a menet-órát',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'focusHour = Focus.peakHour(Focus.byHour(st.focusLog, now)),',
    lost: 'az Android heti mondat nem mondaná a menet-órát',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.focusHour = Focus.peakHour(Focus.byHour(st.focusLog ?? [], now: now))',
    lost: 'az iPhone heti mondat nem mondaná a menet-órát',
  },
  // ABLAK A MENET-ÓRÁRA: a csúcs-óra gombjának párja — a három statisztikán, a bíró útján.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('focusHourWindowBtn').addEventListener('click', () => void addFocusHourWindow($('focusHourNote')));",
    lost: 'a gépi statisztika menet-óra gombja nem tenne ablakot — a gomb ott lenne, a kattintás semmi',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'focusHourWindowLabel = Focus.peakHour(Focus.byHour(state.focusLog, now))?.first',
    lost: 'az Android statisztika nem kínálna ablakot a menet-órára',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'Button("Heti ablak a menet-órára: \\(pick.pack.name), \\(recurrenceLabel(pick.band))") {',
    lost: 'az iPhone statisztika nem kínálna ablakot a menet-órára',
  },
  // A MENET-ÓRA ott is, ahol a döntés van: a gépi kártya és a réteg lába, a telefonok kezdőlapja, a híd és a böngésző lapjai.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusHour: peakFocusHour(focusByHour(state.focusLog, now)),',
    lost: 'a segéd nem adná le a menet-órát a státuszban, a kártya, a réteg és a híd hallgatna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const focusHourLine = focusHourNowText(status?.focusHour ?? null, now).trim();',
    lost: 'a gépi javaslat-kártya a menet-órában nem mondaná, hogy most szoktál elkezdeni',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'focusHourNowText(st.focusHour ?? null, st.now)',
    lost: 'a réteg lába a menet-órában nem mondaná, hogy most szoktál elkezdeni',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const focusHourNow = isFocusHourNow(s.focusHour ?? null, Date.now());',
    lost: 'az app nem adná le a hídon, hogy most a menet-óra van — a böngésző lapjai hallgatnának',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'focusHourNow?.let { Text(Focus.hourNowText(it), style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android kezdőlap kártyája a menet-órában nem mondaná, hogy most szoktál elkezdeni',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if let inFocusHour { Text(Focus.hourNowText(inFocusHour)).font(.footnote) }',
    lost: 'az iPhone kezdőlap kártyája a menet-órában nem mondaná, hogy most szoktál elkezdeni',
  },
  // ELŐJELZÉS a menet-óra előtt — a csúcs-óra előjelzésének tükre, a három platformon.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'showFocusHourWarning(status!.focusHour ?? null, status!.browserHitsPeak ?? null, nowForBurst);',
    lost: 'a gép nem szólna a menet-óra előtt — az előjelzés megvan, csak senki nem hívja',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'maybeFocusHourWarning(st, now)',
    lost: 'az Android-szolgáltatás nem szólna a menet-óra előtt',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'FocusHourReminder.reschedule(peak: focusHourKey.isEmpty ? nil : focusHour, canStart:',
    lost: 'az iPhone nem ütemezné a menet-óra előjelzését',
  },
  // A MENET-SOROZAT: a statisztika sora és a heti mondat mindhárom platformon.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusStreak: focusDayStreak(state.focusLog, now),',
    lost: 'a gépi statisztika nem kapná meg a menet-sorozatot',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusLongestStreak: focusLongestStreak(state.focusLog, now),',
    lost: 'a gépi statisztika nem kapná meg a leghosszabb sorozatot',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('focusStreakNote').textContent = streakText;",
    lost: 'a gépi statisztika nem mondaná a menet-sorozatot',
  },
  {
    file: 'desktop/src/shared/digest.ts',
    needle: 'if (streakLine) parts.push(streakLine);',
    lost: 'a gépi heti mondat nem mondaná a menet-sorozatot',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'focusStreak: focusDayStreak(state.focusLog, now),',
    lost: 'a segéd naplója nem számolná a menet-sorozatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'Focus.streakText(focusStreak, focusLongestStreak).takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android statisztika nem mondaná a menet-sorozatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'focusStreak = Focus.dayStreak(st.focusLog, now),',
    lost: 'az Android heti mondat nem számolná a menet-sorozatot',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'longest: Focus.longestStreak(store.state.focusLog ?? [], now: now)) {',
    lost: 'az iPhone statisztikája nem mondaná a menet-sorozatot',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.focusStreak = Focus.dayStreak(st.focusLog ?? [], now: now)',
    lost: 'az iPhone heti mondata nem számolná a menet-sorozatot',
  },
  // A LEGHOSSZABB SOROZAT a heti mondatban: a mostani mellett, zárójelben — a három építő adja.
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'focusLongestStreak: focusLongestStreak(state.focusLog, now),',
    lost: 'a gépi heti mondat nem kapná meg a leghosszabb sorozatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'focusLongestStreak = Focus.longestStreak(st.focusLog, now),',
    lost: 'az Android heti mondat nem kapná meg a leghosszabb sorozatot',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'input.focusLongestStreak = Focus.longestStreak(st.focusLog ?? [], now: now)',
    lost: 'az iPhone heti mondata nem kapná meg a leghosszabb sorozatot',
  },
  // A MÉRT IDŐ NAPJA az Android szűrő-értesítésének sorában is.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '(if (usageDay) " · ma a legnagyobb nap" else "")',
    lost: 'az Android szűrő-értesítés sora nem mondaná a mért idő napját',
  },
  // AMIKOR A CSÚCS-ÓRA A MENET-ÓRA a felugró lapon: a híd leadja, a lap kimondja.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const sameHour = !!(fh && peak && fh.hour === peak.hour);',
    lost: 'a híd nem adná le, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'extension/popup.js',
    needle: '+ sameHourText(link, Date.now(), CLOSED_FRESH_MS);',
    lost: 'a felugró lap nem mondaná, hogy a csúcs-óra a menet-óra',
  },
  // EGY KOPPINTÁS az értesítésről az ablakig: az előjelzés második gombja a telefonokon.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'windowAction(st, now, peak.first, NOTIF_PEAK_ID, "csúcs-órára")',
    lost: 'az Android csúcs-óra előjelzésén nem lenne ablak-gomb',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'windowAction(st, now, peak.first, NOTIF_FOCUS_HOUR_ID, "menet-órára")',
    lost: 'az Android menet-óra előjelzésén nem lenne ablak-gomb',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/FocusWindowReceiver.kt',
    needle: 'Referee.addFocusWindow(packId, Focus.peakWindowBand(hour), now)',
    lost: 'az Android ablak-gomb nem venné fel az ablakot',
  },
  {
    file: 'ios/App/NoticeActions.swift',
    needle: 'if response.actionIdentifier == Self.windowAction { Self.addWindow(userInfo: response.notification.request.content.userInfo) }',
    lost: 'az iPhone ablak-gombja nem venné fel az ablakot',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'PeakReminder.reschedule(peak: peak, canStart: Focus.lastUsedPack(store.state.focusPacks ?? [], log: store.state.focusLog ?? []) != nil, window: peakWin)',
    lost: 'az iPhone csúcs-óra előjelzése nem kapná meg az ablak jelöltjét',
  },
  // AMIKOR A CSÚCS-ÓRA A MENET-ÓRA: a statisztika és a heti mondat kimondja mindhárom platformon.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('sameHourNote').textContent = sameHour;",
    lost: 'a gépi statisztika nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'desktop/src/shared/digest.ts',
    needle: 'if (sameHour) parts.push(sameHour);',
    lost: 'a gépi heti mondat nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'Focus.sameHourText(filterHitsPeak, hour to count)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android statisztika nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'Focus.sameHourText(input.filterHitsPeak, input.focusHour)?.let { parts.add(it) }',
    lost: 'az Android heti mondat nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'if let same = Focus.sameHourText(FilterHitLogic.peakHour(store.state.filterHitHours ?? [:], now: now), fh) {',
    lost: 'az iPhone statisztikája nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'if let same = Focus.sameHourText(input.filterHitsPeak, input.focusHour) { parts.append(same) }',
    lost: 'az iPhone heti mondata nem mondaná ki, hogy a csúcs-óra a menet-óra',
  },
  // AMIKOR A CSÚCS-NAP A MENET-NAP: a statisztika és a heti mondat kimondja — mindhárom platformon.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('sameDayNote').textContent = sameDay;",
    lost: 'a gépi statisztika nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  {
    file: 'desktop/src/shared/digest.ts',
    needle: 'if (sameDay) parts.push(sameDay);',
    lost: 'a heti mondat nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'Focus.sameDayText(filterHitsWeekday, day to count)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android statisztika nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'Focus.sameDayText(input.filterHitsWeekday, input.focusWeekday)?.let { parts.add(it) }',
    lost: 'az Android heti mondat nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'if let same = Focus.sameDayText(FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(store.state.filterHits ?? [:], now: now)), fwd) {',
    lost: 'az iPhone statisztikája nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'if let same = Focus.sameDayText(input.filterHitsWeekday, input.focusWeekday) { parts.append(same) }',
    lost: 'az iPhone heti mondata nem mondaná ki, ha a csúcs-nap a menet-nap',
  },
  // A MÉRT IDŐ NAPJA ott is, ahol a döntés van: a gépi kártya és a réteg lába, az Android kártya.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'usageWeekday: peakWeekday(usageByWeekday(state.usage, now)),',
    lost: 'a státusz nem vinné a mért idő napját a kártyának és a rétegnek',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (usageDayLine) lines.push(usageDayLine);',
    lost: 'a gépi kártya nem mondaná, hogy ma megy el a legtöbb idő',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: '+ usageDayNowText(st.usageWeekday ?? null, st.now)',
    lost: 'a réteg lába nem mondaná, hogy ma megy el a legtöbb idő',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'usageDay?.let { Text(UsageLogic.dayNowText(it), style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android kártya nem mondaná, hogy ma megy el a legtöbb idő',
  },
  // A MENET-SOROZAT ott is, ahol a döntés van: a gépi kártya és a réteg lába, a telefonok kártyája, az Android sáv.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (streakLine) lines.push(streakLine);',
    lost: 'a gépi kártya nem mondaná a menet-sorozatot',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: '+ streakPart(st);',
    lost: 'a réteg lába nem mondaná a menet-sorozatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'streakLine?.let { Text(it, style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android kártya nem mondaná a menet-sorozatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '(if (streak >= Focus.STREAK_MIN_DAYS) " · $streak napja minden nap" else "")',
    lost: 'az Android szűrő-értesítés sora nem mondaná a menet-sorozatot',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if let streakLine { Text(streakLine).font(.footnote) }',
    lost: 'az iPhone kártyája nem mondaná a menet-sorozatot',
  },
  // A MENET-ÓRA FEDÉSE a böngésző lapjain: a híd leadja, a lap kimondja.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const focusHourPack = fh && (!peak || peak.hour !== fh.hour) ? packCoveringHour(packs, fh.hour)?.name ?? null : null;',
    lost: 'a híd nem adná le a menet-órát fedő csomagot',
  },
  {
    file: 'extension/popup.js',
    needle: '+ focusHourCoverText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a felugró lap nem mondaná, hogy a menet-órát ablak fedi',
  },
  {
    file: 'extension/blocked.js',
    needle: '+ focusHourCoverText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a tiltó lap nem mondaná, hogy a menet-órát ablak fedi',
  },
  // A MENET-SOROZAT a böngészőben: a segéd a státuszban adja, a híd leadja, a lapok a gomb mellett mondják.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const focusStreak = s.focusStreak ?? 0;',
    lost: 'a híd nem adná le a menet-sorozatot — a böngésző lapjai hallgatnának',
  },
  {
    file: 'extension/app-link.js',
    needle: 'const focusStreak = Number.isInteger(raw.focusStreak) && raw.focusStreak >= 0 ? raw.focusStreak : 0;',
    lost: 'a bővítmény eldobná a menet-sorozatot a híd válaszából',
  },
  {
    file: 'extension/app-link.js',
    needle: 'const focusLongestStreak = Number.isInteger(raw.focusLongestStreak) && raw.focusLongestStreak >= 0 ? raw.focusLongestStreak : 0;',
    lost: 'a bővítmény eldobná a leghosszabb sorozatot a híd válaszából',
  },
  {
    file: 'extension/popup.js',
    needle: '+ focusStreakText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a felugró lap nem mondaná a menet-sorozatot',
  },
  {
    file: 'extension/blocked.js',
    needle: '+ focusStreakText(link, Date.now(), CLOSED_FRESH_MS)',
    lost: 'a tiltó lap nem mondaná a menet-sorozatot',
  },
  // KÖZELEG A NAPI KERET a böngészőben: a híd a kész sort adja, a lapok mondják.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const limitSoon = s.hideSiteList === true ? \'\' : limitSoonLine((s.sites ?? []).map((site) => ({',
    lost: 'a híd nem adná le a közeledő napi keretet',
  },
  // A LISTA ZÁRJA: a rejtett blokklista felfedése a készülék azonosítását kéri —
  // mind a három platformon, és a híd két oldalán is. Ha bármelyik kimarad, a
  // rejtés visszacsúszik egykoppintásos összecsukó gombbá.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: '} else ListLock.prompt(host,',
    lost: 'Androidon a Megnyitás megint azonosítás nélkül fedné fel a listát',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'ListLock.prompt(reason: "A blokklista megnyitása',
    lost: 'iPhone-on a Megnyitás megint azonosítás nélkül fedné fel a listát',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: '? await window.breaker.authenticate(',
    lost: 'a gépen a Lista megnyitása megint azonosítás nélkül fedné fel a listát',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "ipcMain.handle('breaker:authenticate', async (_e, reason: string) => {",
    lost: 'a fő folyamat nem szolgálná ki az azonosítást — a felület kapuja üresbe futna',
  },
  {
    file: 'desktop/src/main/preload.ts',
    needle: "authenticate: (reason) => ipcRenderer.invoke('breaker:authenticate', reason),",
    lost: 'a híd nem adná át az azonosítás-kérést a fő folyamatnak',
  },
  // A FEDŐNÉV ZÁRJA: a valódi cím előhívása ugyanazon a kapun át — mind a három platformon.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'onSuccess = { listLockNote = null; reveal() },',
    lost: 'Androidon a Mutasd megint azonosítás nélkül mutatná a fedőnév mögötti címet',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'ListLock.prompt(reason: "A valódi cím megmutatása',
    lost: 'iPhone-on a Mutasd megint azonosítás nélkül mutatná a fedőnév mögötti címet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (await gateReveal(`A valódi cím megmutatása:',
    lost: 'a gépen a Mutasd megint azonosítás nélkül mutatná a fedőnév mögötti címet',
  },
  // A FEDŐNÉV LEVÉTELE felfed — ugyanaz a kapu, az átnevezés nem; mind a három platformon.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'onSuccess = { listLockNote = null; apply() },',
    lost: 'Androidon a fedőnév levétele megint azonosítás nélkül fedné fel a valódi címet',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'ListLock.prompt(reason: "A fedőnév levétele',
    lost: 'iPhone-on a fedőnév levétele megint azonosítás nélkül fedné fel a valódi címet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const removing = isAliasRemoval(site.alias, value);',
    lost: 'a gépen a fedőnév levétele megint azonosítás nélkül fedné fel a valódi címet',
  },
  // A LEVÉTEL-SZABÁLY A MAGBAN: a három felület ugyanazt az egy függvényt hívja
  // (isAliasRemoval / isRemoval), nem három saját változatot hord.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'val removing = AliasLogic.isRemoval(site.alias, text)',
    lost: 'Androidon a levétel-szabály kikerülne a magból — három felület, három szabály',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let removing = AliasLogic.isRemoval(site.alias, text)',
    lost: 'iPhone-on a levétel-szabály kikerülne a magból — három felület, három szabály',
  },
  {
    file: 'extension/app-link.js',
    needle: "const limitSoon = typeof raw.limitSoon === 'string' ? [...raw.limitSoon].slice(0, 80).join('') : '';",
    lost: 'a bővítmény eldobná a közeledő keret sorát a híd válaszából',
  },
  {
    file: 'extension/popup.js',
    needle: '+ limitSoonText(link, Date.now(), CLOSED_FRESH_MS);',
    lost: 'a felugró lap nem szólna a közeledő napi keretről',
  },
  {
    file: 'extension/blocked.js',
    needle: '+ limitSoonText(link, Date.now(), CLOSED_FRESH_MS);',
    lost: 'a tiltó lap nem szólna a közeledő napi keretről',
  },
  // A MENET-NAP és a MENET-ÓRA az Android szűrő-értesítésének sorában is.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '(if (focusDay) " · ma a menet-nap" else "")',
    lost: 'az Android szűrő-értesítés sora nem mondaná a menet-napot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '(if (focusHourNow) " · most a menet-óra" else "")',
    lost: 'az Android szűrő-értesítés sora nem mondaná a menet-órát',
  },
  // ABLAK A MENET-ÓRÁRA a böngésző lapjairól is: a híd leadja, a lapok gombja a hídon teszi.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const focusHour = fh && (!peak || peak.hour !== fh.hour) && !pick.recurrence && !packCoveringHour(packs, fh.hour) ? fh.hour : null;',
    lost: 'a híd nem adná le a menet-órát, amire a lap ablakot tehet',
  },
  {
    file: 'extension/popup.js',
    needle: "const fwb = focusHourWindowButton(link, Date.now(), CLOSED_FRESH_MS);",
    lost: 'a felugró lap nem kínálná a menet-óra ablakát',
  },
  {
    file: 'extension/blocked.js',
    needle: "const fwb = focusHourWindowButton(link, Date.now(), CLOSED_FRESH_MS);",
    lost: 'a tiltó lap nem kínálná a menet-óra ablakát',
  },
  // ABLAK A MENET-ÓRÁRA a javaslat kártyájáról is — a három kezdőlapon.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('suggestFocusHourBtn').textContent = fwin ? focusHourWindowLabel(fwin.pick, fwin.hour) : '';",
    lost: 'a gépi javaslat-kártya nem kínálná a menet-óra ablakát',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: '}) { Text("Heti ablak a menet-órára: ${p.name}, ${recurrenceLabel(band)}") }',
    lost: 'az Android kezdőlap kártyája nem kínálná a menet-óra ablakát',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let fwin = Focus.peakWindowPick(store.state.focusPacks ?? [], log: store.state.focusLog ?? [],',
    lost: 'az iPhone kezdőlapjának kártyája nem kínálná a menet-óra ablakát',
  },
  // A MENET-ÓRA FEDÉSE: ha egy csomag ablaka fedi a menet-órát, a statisztika és a heti mondat kimondja.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "? `A menet-órában magától indul: ${fhCover.name} (${recurrenceLabel(fhCover.recurrence)}).` : '';",
    lost: 'a gépi statisztika nem mondaná, hogy a menet-órát ablak fedi',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'focusHourPack: fh && fhOwn ? packCoveringHour(state.focusPacks ?? [], fh.hour)?.name ?? null : null,',
    lost: 'a gépi heti mondat nem mondaná a menet-óra fedését',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'focusHourPack?.let { Text("A menet-órában magától indul: $it.", style = MaterialTheme.typography.bodySmall) }',
    lost: 'az Android statisztika nem mondaná, hogy a menet-órát ablak fedi',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'let pack = Focus.packCoveringHour(store.state.focusPacks ?? [], hour: fh.hour), let band = pack.recurrence {',
    lost: 'az iPhone statisztikája nem mondaná, hogy a menet-órát ablak fedi',
  },
  // AZ ABLAK SZERINT INDULT menet a rétegben és az Android értesítésén is kimondva.
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: "if (isWindowRun(run, status.focusPacks)) left.append(document.createTextNode(' · a heti ablak szerint indult'));",
    lost: 'a réteg nem mondaná, hogy a menet az ablak szerint indult — aki nem maga indította, nem tudná, miért fut',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'if (Focus.isWindowRun(run, st.focusPacks)) R.string.vpn_focus_window_text else R.string.vpn_focus_text,',
    lost: 'az Android értesítés nem mondaná, hogy a menet az ablak szerint indult',
  },
  // A CSÚCS-NAP: a négy hét csúcs-napja a statisztikán — a gépen, a telefonokon és a bővítmény lapján.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsWeekday: peakWeekday(browserHitsByWeekday(state.browserHits, now)),',
    lost: 'a segéd nem adná le a csúcs-napot — a statisztika hallgatna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('hitsWeekdayNote').textContent = wd ? peakWeekdayText(wd) : '';",
    lost: 'a gépi statisztika nem mondaná a négy hét csúcs-napját',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'filterHitsWeekday = FilterHitLogic.peakWeekday(FilterHitLogic.byWeekday(state.filterHits, now)),',
    lost: 'az Android statisztika nem mondaná a négy hét csúcs-napját',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'if let wd = FilterHitLogic.peakWeekday(byDay) {',
    lost: 'az iPhone statisztika nem mondaná a négy hét csúcs-napját',
  },
  {
    file: 'extension/options.js',
    needle: 'const weekday = peakWeekday(byDay);',
    lost: 'a bővítmény beállítás-lapja nem mondaná a négy hét csúcs-napját',
  },
  // CSOMAG FELVÉTELE a telefonon: a kártya gombja a bírót hívja — csak felvétel.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'runCatching { Referee.addFocusPack(name, sites.split(',
    lost: 'az Android csomag-felvevő gombja nem hívná a bírót — a telefonon nem lenne csomag',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'try Referee.addFocusPack(',
    lost: 'az iPhone csomag-felvevő gombja nem hívná a bírót — a telefonon nem lenne csomag',
  },
  // A JAVASLAT KÁRTYÁJÁRÓL IS — gépen és telefonon: a mondat alatt a gomb ugyanoda fut.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('suggestWindowBtn').addEventListener('click', () => void addPeakWindow($('suggestText')));",
    lost: 'a gépi javaslat-kártya ablak-gombja nem tenne ablakot — az ígéret üres',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'runCatching { Referee.addFocusWindow(p.id, band, System.currentTimeMillis()) }',
    lost: 'az Android javaslat-kártya ablak-gombja nem tenne ablakot — az ígéret üres',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'try Referee.addFocusWindow(packId: win.pack.id, band: win.band, now: nowMs())',
    lost: 'az iPhone javaslat-kártya ablak-gombja nem tenne ablakot — az ígéret üres',
  },
  // MENETEK ABLAKBÓL: a lezárás írja a naplósorra, hogy az ablakból indult — ha
  // nem írná, a statisztika és a heti mondat sosem mondaná, dolgozik-e az ablak.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: "closeRun(run, pack?.name ?? 'Ismeretlen csomag', endedAt, stopped, isWindowRun(run, state.focusPacks ?? []))",
    lost: 'a gépi lezárás nem írná a naplósorra, hogy ablakból indult — a mondat sosem mondaná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'Focus.closeRun(run, pack?.name ?: "Ismeretlen csomag", endedAt, stopped, Focus.isWindowRun(run, state.focusPacks))',
    lost: 'az Android lezárás nem írná a naplósorra, hogy ablakból indult — a mondat sosem mondaná',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'window: Focus.isWindowRun(run, packs: state.focusPacks ?? []))',
    lost: 'az iPhone lezárás nem írná a naplósorra, hogy ablakból indult — a mondat sosem mondaná',
  },
  {
    file: 'desktop/src/shared/digest.ts',
    needle: "const win = f.windowRuns > 0 ? `, ${f.windowRuns} ablakból` : '';",
    lost: 'a heti mondat nem mondaná az ablakból indult meneteket',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'val win = if (f.windowRuns > 0) ", ${f.windowRuns} ablakból" else ""',
    lost: 'az Android heti mondat nem mondaná az ablakból indult meneteket',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'let win = f.windowRuns > 0 ? ", \\(f.windowRuns) ablakból" : ""',
    lost: 'az iPhone heti mondat nem mondaná az ablakból indult meneteket',
  },
  // AZ ABLAK NYOMA a csomag során: a héten hányszor indult magától — a három sor.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'windowRuns7d: windowRunsByPack(state.focusLog, startOfDay(now) - 6 * 86_400_000, now),',
    lost: 'a segéd nem adná le csomagonként az ablak-meneteket — a csomag sora hallgatna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const winRuns = status?.windowRuns7d?.[pack.id] ?? 0;',
    lost: 'a gépi csomag sora nem mondaná, hányszor indult magától a héten',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'val winRuns = Focus.windowRunsByPack(state.focusLog, UsageLogic.startOfDay(nowMs) - 6 * 86_400_000L, nowMs)[pack.id] ?: 0',
    lost: 'az Android csomag sora nem mondaná, hányszor indult magától a héten',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let winRuns = Focus.windowRunsByPack(store.state.focusLog ?? [], since: weekStart, now: now)[pack.id] ?? 0',
    lost: 'az iPhone csomag sora nem mondaná, hányszor indult magától a héten',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: '{ onClick: () => void startSuggestedSession(true) }',
    lost: 'a gépi értesítés kattintása nem indítana menetet — az ígéret üres',
  },
  {
    // …és a kattintás a fő folyamatból vissza is jön: enélkül a fenti teendő
    // sosem futna le.
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'h?.onClick?.();',
    lost: 'a gépi értesítés kattintása nem jutna el a teendőig',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "status = await call<StatusData>('focus_start', { packId: pick.id, minutes: pick.defaultMinutes });",
    lost: 'a javaslat gombja és értesítése nem indítana menetet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "(n) => `${n} megakadás`, (status?.browserHitsPrev7d ?? 0) > 0);",
    lost: 'a gépi megakadás-blokk üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const show = !!week && (week.sessions > 0 || (prev?.sessions ?? 0) > 0);',
    lost: 'a gépi munkamenet-blokk üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'if (filterHitDays.any { it.second > 0.0 } || filterHitsPrev7d > 0) {',
    lost: 'az Android megakadás-blokkja üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'if (week.sessions == 0 && (prevWeek?.sessions ?: 0) == 0) return',
    lost: 'az Android munkamenet-blokkja üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: '|| FilterHitLogic.hitsPrev7d(store.state.filterHits ?? [:], now: now) > 0 {',
    lost: 'az iPhone megakadás-blokkja üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'if focusWeek.sessions > 0 || focusPrevWeek.sessions > 0 {',
    lost: 'az iPhone munkamenet-blokkja üres héten eltűnne, az előző hét mellett is',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'focusPrevWeek: summarizeFocusPrevWeek(state.focusLog, now),',
    lost: 'a segéd statisztikája nem adná az előző hét meneteit',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'focusPrevWeek: summarizeFocusPrevWeek(state.focusLog, now),',
    lost: 'a gépi heti mondat nem mondaná az előző hét meneteit',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'Az előző héten ${prev.sessions} menet',
    lost: 'a gépi statisztika nem mondaná az előző hét meneteit',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'focusPrevWeek = Focus.summarizeFocusPrevWeek(st.focusLog, now),',
    lost: 'Androidon a heti mondat nem mondaná az előző hét meneteit',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'focusPrevWeek: Focus.summarizeFocusPrevWeek(st.focusLog ?? [], now: now)',
    lost: 'iPhone-on a heti mondat nem mondaná az előző hét meneteit',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'Az előző héten ${it.sessions} menet',
    lost: 'az Android statisztikája nem mondaná az előző hét meneteit',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'Az előző héten \\(focusPrevWeek.sessions) menet',
    lost: 'az iPhone statisztikája nem mondaná az előző hét meneteit',
  },
  // AZ ELŐZŐ HÉT FELOLDÁSAI a mostani mellett: a tükör harmadik mércéje is két
  // hetet mond — a segéd a státuszban és a heti mondatban, a telefonok a heti mondatban.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'unlocksPrev7d: state.unlockLog.filter((t) => t >= now - 14 * 24 * 3600_000 && t < now - 7 * 24 * 3600_000).length,',
    lost: 'a segéd státusza nem mondaná az előző hét feloldásait',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'unlocksPrev7d: state.unlockLog.filter((t) => t >= now - 14 * 24 * 3600_000 && t < now - 7 * 24 * 3600_000).length,',
    lost: 'a gépi heti mondat nem mondaná az előző hét feloldásait',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: '(az előző héten ${st.unlocksPrev7d})',
    lost: 'a gépi nehézség-sor nem mondaná az előző hét feloldásait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'unlocksPrev7d = st.unlockLog.count { it >= weekAgo - 7 * 24 * 3600_000L && it < weekAgo },',
    lost: 'Androidon a heti mondat nem mondaná az előző hét feloldásait',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'unlocksPrev7d: st.unlockLog.filter { $0 >= weekAgo - 7 * 24 * 3_600_000 && $0 < weekAgo }.count',
    lost: 'iPhone-on a heti mondat nem mondaná az előző hét feloldásait',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Digest.kt',
    needle: 'filterHitsTop = FilterHitLogic.topSite(st.filterHitHosts, now),',
    lost: 'Androidon a heti mondat nem mondaná a csúcs-oldalt',
  },
  {
    file: 'ios/Shared/Digest.swift',
    needle: 'filterHitsTop: FilterHitLogic.topSite(st.filterHitHosts ?? [:], now: now)',
    lost: 'iPhone-on a heti mondat nem mondaná a csúcs-oldalt',
  },
  // A KULCSSZÓ a telefonon a hosztnévben tilt: a mag tudja, de ha a szolgáltatás
  // vagy a tunnel nem adná át a listát, a kulcsszó továbbra is csak utazna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Focus.kt',
    needle: 'KeywordLogic.keywordInHost(keywords, h) != null',
    lost: 'Androidon az ítélet nem nézné a kulcsszót — a kulcsszó nem tiltana',
  },
  {
    file: 'ios/Shared/Focus.swift',
    needle: 'KeywordLogic.keywordInHost(keywords, h) != nil',
    lost: 'iPhone-on az ítélet nem nézné a kulcsszót — a kulcsszó nem tiltana',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'BreakerStore.state.value.keywords,',
    lost: 'Androidon a szolgáltatás nem adná át a kulcsszavakat az ítéletnek',
  },
  {
    file: 'ios/PacketTunnel/PacketTunnelProvider.swift',
    needle: 'keywords: store.state.keywords ?? []',
    lost: 'iPhone-on a tunnel nem adná át a kulcsszavakat az ítéletnek',
  },
  // MI LENNE EZZEL? A próbamező ugyanazt az ítéletet kérdezi, mint a szűrő.
  // Ha a lap egy saját, egyszerűsített szabályt írna ki, a próba hazudna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'Focus.explain(',
    lost: 'az Android próbamezője nem a szűrő ítéletét mondaná',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'Focus.explain(probeInput,',
    lost: 'az iPhone próbamezője nem a tunnel ítéletét mondaná',
  },
  // A KÖNYV TÖRLÉSE: a megakadások könyve a tiéd — a bővítményben az app is
  // felejt (üres jelentés), a telefonon minden könyv megy.
  {
    file: 'extension/options.js',
    needle: "try { await pushHits([]); } catch {",
    lost: 'a bővítmény könyvének törlése után az app nem felejtene',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'it.copy(filterHits = emptyMap(), filterHitHours = emptyMap(), filterHitHosts = emptyMap(), filterHitReasons = emptyMap(), filterHitKeywords = emptyMap())',
    lost: 'az Android könyv-törlése nem törölne minden könyvet',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: '$0.filterHitKeywords = nil',
    lost: 'az iPhone könyv-törlése nem törölne minden könyvet',
  },
  // FUTÓ MENET MELLETT NINCS JAVASLAT: a sokadik megakadás és az előjelzés
  // értesítése hallgat, amíg a menet tart — a lépés, amit ajánlanánk, már megvan.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (focusIsRunning(status?.focusRun ?? null, now)) return;\n  const step = hitNudgeStep(today);',
    lost: 'a gép futó menet alatt is javasolna menetet',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (focusIsRunning(status?.focusRun ?? null, now)) return;\n  const key = peakWarnKey(peak, now);',
    lost: 'a gép futó menet alatt is előjelezne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '!cur.quietSuggestions && BreakerStore.runningFocus(now) == null',
    lost: 'az Android futó menet alatt is javasolna menetet',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '        if (BreakerStore.runningFocus(now) != null) return\n        val peak = FilterHitLogic.peakHour(st.filterHitHours, now) ?: return',
    lost: 'az Android futó menet alatt is előjelezne',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let quiet = store.state.quietSuggestions == true || store.runningFocus(now) != nil',
    lost: 'az iPhone futó menet alatt is előjelezne',
  },
  // A HETI MONDAT MEGOSZTHATÓ: a gépen a vágólapra, a telefonokon a rendszer
  // megosztójával. Ha a gomb nem tenné, a mondat csak nézhető maradna.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'await navigator.clipboard.writeText(text);',
    lost: 'a gépi heti mondat nem másolható',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, digestNow)',
    lost: 'az Android heti mondata nem osztható meg',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'ShareLink(item: digestNow)',
    lost: 'az iPhone heti mondata nem osztható meg',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "const phone = host ? keywordInHost(status?.keywords ?? [], host) : null;",
    lost: 'a gépi próbamező nem mondaná a telefon ítéletét — ugyanaz a szó ott mást tesz',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "const hit = keywordHit(status?.keywords ?? [], url);",
    lost: 'a gépi próbamező nem a bővítmény kulcsszó-ítéletét mondaná',
  },
  // EGY KATTINTÁS a rétegből: a segéd választja a csomagot, a réteg gombja
  // indítja. Ha a státusz nem hozná, a gomb az első csomagra esne vissza — nem
  // hiba, de nem is az, amit ígérünk.
  {
    file: 'desktop/src/helper/server.ts',
    needle: "browserHitsKeywords: browserHitsByKeyword(state.browserHits, now),\n    lastUsedPackId: lastUsedPack(",
    lost: 'a segéd státusza nem választana csomagot a réteg gombjának',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'void start(pack, pack.defaultMinutes)',
    lost: 'a réteg gombja nem indítana menetet egy kattintásra',
  },
  // MELYIK szabály dolgozik: az okok a hídon átjönnek, a segéd tartja — ha a
  // státusz vagy a lap nem mondaná, a bontás csak a bővítmény lapján maradna.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'browserHitsReasons: browserHitsByReason(state.browserHits, now),',
    lost: 'a segéd státusza nem mondaná az okokat — a gépi sor mindig üres',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "hitsReasonLine(status?.browserHitsReasons ?? [])",
    lost: 'a gépi statisztika nem mondaná, melyik szabály dolgozik',
  },
  {
    file: 'extension/options.js',
    needle: 'hitsReasonText(hitsWeekByReason(state, today))',
    lost: 'a bővítmény beállítás-lapja nem mondaná, melyik szabály dolgozik',
  },
  // AZ ELŐJELZÉS a lapon is: amit az értesítés mond, a kezdőlap kártyája is —
  // a gombbal együtt. Ha kiesne, a csúcs-óra előtt csak a sáv szólna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'FilterHitLogic.peakWarnText(it)',
    lost: 'az Android kezdőlapja nem mondaná az előjelzést a csúcs-óra előtt',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'FilterHitLogic.peakWarnText(soon)',
    lost: 'az iPhone kezdőlapja nem mondaná az előjelzést a csúcs-óra előtt',
  },
  // HA NEM KÉRED, csendben marad: a kapcsoló a bekötéseket tartja csendben. Ha
  // egy kiesne, a kapcsoló egy semmit nem csináló kapcsoló lenne — és a
  // felhasználó azt hinné, hogy az app nem tartja be, amit ígért.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (quietSuggestions()) return;',
    lost: 'a gép a kapcsoló ellenére is szólna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'if (st.quietSuggestions) return',
    lost: 'Androidon a szolgáltatás a kapcsoló ellenére is szólna a csúcs-óra előtt',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: '&& !cur.quietSuggestions',
    lost: 'Androidon a szolgáltatás a kapcsoló ellenére is szólna a sokadik megakadásnál',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let peak = quiet ? nil : FilterHitLogic.peakHour(',
    lost: 'iPhone-on az előjelzés a kapcsoló ellenére is ütemezve maradna',
  },
  // A MEGAKADÁS-SZÁMLÁLÓ lánca: a háttér könyvel, a link átadja, a híd
  // fogadja, a segéd tartja, a mondat és a statisztika mondja. Ha bármelyik
  // láncszem kiesne, a bővítmény lapja továbbra is számolna — az app viszont
  // nullát mondana, és semmi nem jelezné.
  {
    file: 'extension/background.js',
    needle: "await recordHitNow(details.tabId, details.url, hit.reason, Date.now(), hit.keyword ?? '');",
    lost: 'a bővítmény nem könyvelné a megakadásokat — a számláló mindig nulla lenne',
  },
  {
    file: 'extension/background.js',
    needle: 'if (r?.ok) await pushHitsNow();',
    lost: 'a könyv nem menne át az appba — a heti mondat és a statisztika nem tudna róla',
  },
  {
    file: 'desktop/src/main/rules-bridge.ts',
    needle: "if (method === 'POST' && path === '/hits') {",
    lost: 'a híd nem fogadná a könyvet — a bővítmény hibát kapna rá',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "await client.call('browser_hits', { source, days });",
    lost: 'a híd fogadná a könyvet, de a segédig nem érne el',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: "case 'browser_hits': {",
    lost: 'a segéd nem tartaná a könyvet — a statisztika és a mondat nulla',
  },
  {
    file: 'desktop/src/helper/digest-journal.ts',
    needle: 'browserHits7d: browserHits7d(state.browserHits, now),',
    lost: 'a heti mondat nem mondaná a megakadásokat',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'megakadás a böngészőben',
    lost: 'a statisztika sora nem mondaná a megakadásokat',
  },
  // A MEGBÍZOTT a böngészőben: a híd leadja a nevét, a háttér a lap címére
  // teszi, a lap lába kimondja. Bármelyik kiesne, a tiltó lap a próbatétel
  // útját mondaná — a megbízott nélkül, pont a kísértés pillanatában.
  {
    file: 'desktop/src/main/main.ts',
    needle: "? { name: [s.partner.name, ...(s.partnerCo ?? []).map((p) => p.name)].join(', ') }",
    lost: 'a híd nem adná le a megbízottat — a tiltó lap a feloldás útját az ő '
      + 'jelmondata nélkül mondaná',
  },
  {
    file: 'extension/background.js',
    needle: "q.set('partner', hit.partner)",
    lost: 'a bővítmény tudna a megbízottról, de a tiltó lap címére nem tenné — '
      + 'a láb hallgatna róla',
  },
  {
    file: 'extension/blocked.js',
    needle: 'el.textContent = t ?? withPartner(fallback);',
    lost: 'a tiltó lap lába a megbízott nélkül mondaná a feloldás útját',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: '|| stopWayLine(status))',
    lost: 'a réteg lába a leállítás útját a megbízott nélkül mondaná',
  },
  // A GÉPEN a heti napló sorát a segéd időzítője írja, az app nélkül is. Ha a
  // hívás kiesne, a mag és a tesztje megmaradna — csak a sor nem íródna soha.
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'journalTick(state, Date.now())',
    lost: 'a gépen a heti napló sora sosem íródna az app nélkül — a mag megvan, '
      + 'a segéd köre nem hívná',
  },
  // iPhone-on a HETI NAPLÓ sora az app körében íródik, és a statisztika az
  // élő mondatot mutatja — ha bármelyik kiesne, a mag ott lenne, a napló nem.
  {
    file: 'ios/App/ContentView.swift',
    needle: 'DigestLogic.due(store.state.digestWeekKey, now: now)',
    lost: 'iPhone-on a heti napló sora sosem íródna — a mag megvan, az app '
      + 'köre nem kérdezné',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'DigestLogic.inputFor(store.state, now: now)',
    lost: 'iPhone-on a statisztika nem mutatná, mi szólna most — a napló '
      + 'sorai címke nélkül, magyarázat nélkül állnának',
  },
  // A HÉTFŐ REGGELI VISSZATEKINTÉS a telefonon a szolgáltatás köréből szól. A
  // mag (Digest.kt) teszttel együtt megvan — ha a kör nem kérdezné meg, a
  // telefon sosem szólna, és semmi nem hasalna el tőle.
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'runCatching { maybeDigest() }',
    lost: 'a telefonon a hétfő reggeli visszatekintés sosem szólna — a mag '
      + 'megvan, csak a kör nem kérdezné meg',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'DigestLogic.due(st.digestWeekKey, now)',
    lost: 'a visszatekintés vagy minden körben szólna, vagy sosem — az '
      + 'esedékesség és az „egy hétről egyszer” a mag döntése',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'BreakerStore.coolingSites(now)',
    lost: 'a telefonon a futó hűtésről senki nem szólna — a böngésző hibalapja '
      + 'meghibásodásnak látszana, nem szünetnek',
  },
  // A SZIGORÚ PRIVÁT DNS a telefon legcsendesebb kiskapuja: a rendszer a VPN
  // mellett, TLS-en viszi a névfeloldást, a szűrő nem látja. Kényszeríteni
  // nem tudjuk, kimondani igen — a főképernyőn ÉS az értesítésben; ha
  // bármelyik hallgatna, a telefon zöldet mutatna egy megkerült szűrő mellett.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'PrivateDns.strictHostname(context)',
    lost: 'a főképernyő zöldet mutatna, miközben a szigorú Privát DNS megkerüli '
      + 'a szűrőt',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'PrivateDns.strictHostname(this)',
    lost: 'a tartós értesítés „Védelem aktív”-ot mondana egy megkerült szűrő '
      + 'mellett — pont ott, ahova a telefonon nézni lehet',
  },
  // Ugyanez a gépen két szem: a lépegető megkérdezése és a kirakás. Bármelyik
  // kiesésével minden fordulna tovább — csak épp senki nem szólna.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'stepBurstNotices(',
    lost: 'a gépen a betelésről és a szünet leteltéről senki nem szólna — aki '
      + 'nem az appot nézi, annak a hűtés némán történne',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'showBurstNotice(n, nowForBurst)',
    lost: 'a lépegető mondanivalója a padlóra esne — kiszámolt, kirakatlan '
      + 'értesítés lenne',
  },
  // A MÉRÉS ŐSZINTESÉGE. A tiltott oldal hibalapján mért idő nem használat:
  // ha mégis könyvelődne, a statisztika hazudna, és a hibalap-percek előre
  // ürítenék a napi keretet. Androidon a tiltott DNS-kérés eleve nem kelt
  // észlelést; a gépen ez az egy kapu dönt.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'blockReasonNow(sampleSite, state.usage, s.at',
    lost: 'a hibalapon mért percek a statisztikába és a napi keretbe folynának '
      + '— a mérés hazudna, a keret magától fogyna',
  },
  // A MÉRÉS TÖRLÉSE ÉS A KERET. A keret a MAI mért időből fogy, tehát a mai
  // vödör törlése azonnal újratölti — próbatétel nélkül, korlátlanul. A mérés
  // KIKAPCSOLÁSA emiatt régóta tiltott keret mellett; a törlés viszont kapu
  // nélkül állt, és pontosan ugyanezt tudta. A kapu mindkét magban egy hívás,
  // amit semmi más nem fogna ki.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'clearUsage(state.usage, hasLimit,',
    lost: 'a „Statisztika törlése” gomb ingyen, akárhányszor újratöltené a napi '
      + 'keretet — miközben a keret emelése próbatétel',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'UsageLogic.clearUsage(state.usage, hasLimit, now)',
    lost: 'a telefonon a Törlés gomb ingyen újratöltené a napi keretet',
  },
  // AZ ÓRA-VÉDELEM ALAPVONALA A LEMEZRŐL. Amíg memóriában élt, az app
  // kilövése + óra-előreállítás ingyen rövidítette a várakozást: az első kör
  // csak új alapvonalat vett fel. A hívás kiesése ezt némán visszahozná — a
  // kód fordulna, a tesztek a memóriás alapvonallal is átmennének.
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'BreakerStore.loadLastTick()',
    lost: 'a telefonon az app kilövése után az óra előreállítása ingyen '
      + 'megrövidítené a várakozást és a törlés türelmi idejét',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'BreakerStore.shared.loadLastTick()',
    lost: 'iPhone-on az alagút újraindulása után az óra előreállítása ingyen '
      + 'megrövidítené a várakozást',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'Referee.clearUsage(',
    lost: 'a Törlés gomb a kapu MELLETT törölne — a keret megint ingyen '
      + 'újratöltődne',
  },
  // A MAI NAP KÜLÖN LISTÁJA. A mag régóta kiszámolta (`topToday`), csak épp
  // senki nem kérdezte meg — a felhasználó kérte ki magának a funkciót.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "renderBarList($('topToday')",
    lost: 'a mai nap listája megint csak ki lenne számolva, kirajzolva nem',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/StatsScreen.kt',
    needle: 'BarList(summary.topToday',
    lost: 'a telefonon a mai nap listája nem jutna képernyőre',
  },
  // A DIAGNOSZTIKA-SZÖVEG. A leggyakoribb kérdés ennél a funkciónál az, hogy
  // miért nulla a mai nap; a válasz mindig ugyanabból a néhány adatból jön ki.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'diagnosticsText()',
    lost: 'a mérés állapotát megint képernyőképekből kellene kitalálni',
  },
  // A SZONDA HATÁRIDEJE. A `probing` jelző csak a kör BEFEJEZÉSEKOR törlődik,
  // tehát egyetlen beragadt lekérdezés a folyamat hátralévő életére megállítja
  // a mérést — és a szonda-egészség sem szólal meg, mert az hibát számol, nem
  // elmaradást. A felhasználó csak a nullát látja.
  {
    file: 'desktop/src/main/tracker.ts',
    // A tű a HÍVÁS, nem a név: az `import` sor a hívás törlése után is
    // tartalmazná a nevet, és az őr hallgatna. Ez a második eset ma, ahol a
    // puszta név elfedte a törlést — a szűkítés nem finomkodás.
    needle: 'withDeadline<Foreground | null>(',
    lost: 'egy beragadt előtér-lekérdezés némán megállítaná a mérést a folyamat '
      + 'hátralévő életére, figyelmeztetés nélkül',
  },
  // A KÉT ENGEDÉLY-ESET. Ugyanaz a nulla, két külön teendővel: aki még soha nem
  // adta meg az engedélyt, annak meg kell adnia; akitől a rendszer frissítéskor
  // visszavette, annak ÚJRA. Egy közös mondat az egyik felét rossz helyre küldi.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'trackerState!.neverWorked',
    lost: 'a frissítés utáni engedélyvesztés ugyanazt a mondatot kapná, mint az '
      + 'első indítás — pedig a teendő más',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    // A tű a MONDAT, nem a mezőnév: a `samplesDropped` a típusdeklarációkban
    // is szerepel, tehát a megjelenítés törlése után is „megvolt” — az első
    // próbám pont ezen csúszott át. A szöveg viszont csak ott van, ahol
    // tényleg képernyőre kerül.
    needle: 'nem sikerül eltárolni',
    lost: 'az elveszett mérési minták nem jutnának képernyőre: a felhasználó '
      + 'ugyanazt a nullát látná, mint engedélyhiánynál, rossz teendővel',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'syncFocusRound',
    lost: 'a munkamenet sosem érne át a többi eszközre',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'syncFocusRound',
    lost: 'az androidos szinkron nem hozná le a munkamenetet',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'syncFocusRound',
    lost: 'az iPhone szinkronja nem hozná le a munkamenetet',
  },

  // A KÖZÖS KERET BLOBJA egy szabállyal olvasódik: csak JSON-szám, ASCII nap,
  // a plafon fölött a legnagyobbak. Ha egy kliens visszatér a saját
  // JSON-olvasójához (`optDouble`, `as? Double`), a keret ott más ütemben telik
  // be — a fixtúra a magot nézi, nem a hívót.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'parseTodayDigest(decrypt(key, d.payload), d.deviceId)',
    lost: 'a gép a tömbként érkező másodperceket is elfogadná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'LimitLogic.parseTodayDigest(SyncCrypto.decrypt(key, blob), deviceId)',
    lost: 'az Android a szövegként írt számot is percnek venné a közös keretben',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Store.kt',
    needle: 'LimitLogic.secondsOf(',
    lost: 'a mentett közös keret a szövegként írt számot is percnek venné',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'LimitLogic.parseTodayDigest(text, deviceId: deviceId)',
    lost: 'az iPhone az igaz/hamisat is másodpercnek venné a közös keretben',
  },

  // A DRÓTON JÖTT LISTÁK elemenként tűrnek, mint a gépen. Ha az iPhone
  // visszatér az egyben-dekódoláshoz, egyetlen rossz rekord az egész listát
  // viszi: a kör üresnek látja a kiszolgálót, és a saját listáját tolja fel —
  // a munkamenetnél a kiesett csomag jele ráadásul sírkőnek látszik.
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'guard let decoded = SyncMerge.sitesFromJson(text)',
    lost: 'az iPhone egy rossz oldal-rekord miatt az egész listát üresnek látná, és a sajátját tolná fel',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'FocusSync.fromJson(text, fallbackDevice: acc.deviceId, now: now)',
    lost: 'az iPhone egy rossz csomag miatt az egész munkamenet-dokumentumot eldobná',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'packs = c.lossyArray(Focus.Pack.self, .packs)',
    lost: 'az iPhone egy rossz csomag miatt az összes csomagot elveszítené',
  },
  {
    file: 'ios/Shared/Focus.swift',
    needle: 'name = c.lenient(String.self, .name) ?? ""',
    lost: 'egy rossz nevű csomag azonosítója nem lenne „látott” — a jele sírkőnek látszana, a csomag mindenhol törlődne',
  },
  {
    file: 'ios/Shared/SyncMerge.swift',
    needle: 'let hostsValue = c.lossyStrings(.hostnames)',
    lost: 'az iPhone egy nem szöveg hosztnév miatt az egész oldalt eldobná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'addedAt = numberOf(o, "addedAt")?.toLong() ?: 0',
    lost: 'az Android a szövegként írt számot számnak venné, a hiányzó felvételi időre az egész oldalt eldobná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'val packId = stringOf(e, "packId").orEmpty()',
    lost: 'az Android a szám-azonosítójú naplósort is megtartaná (az optString szöveggé teszi)',
  },

  // A MUNKAMENET-DOKUMENTUM TÖBBI MEZŐJE is elemenként és típus szerint: egy
  // rossz zárlat-ablak vagy kulcsszó csak magát viszi, a szövegként írt szám
  // nem szám. Ha egy olvasó visszatér a kényszerítő `opt…`-hoz vagy az egyben
  // dekódoláshoz, ugyanaz a blob eszközönként más zárlatot és más listát ad.
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'lockdownWindows = c.lenient([Lossy<LockdownLogic.LockdownWindow>].self, .lockdownWindows)?',
    lost: 'az iPhone egy rossz zárlat-ablak miatt az összeset elveszítené',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'keywords = c.lenient([Lossy<String>].self, .keywords)?.compactMap { $0.value }',
    lost: 'az iPhone egy nem szöveg kulcsszó miatt az összeset elveszítené',
  },
  {
    file: 'ios/Shared/Lockdown.swift',
    needle: 'until = c.lenient(Double.self, .until) ?? 0',
    lost: 'az iPhone egy szövegként írt kezdés miatt az egész zárlatot eldobná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'LockdownLogic.parse(numberOf(l, "until") ?: 0.0, numberOf(l, "startedAt"))',
    lost: 'az Android a szövegként írt zárlat-véget is időnek venné',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: '.filter { it in 0..6 }.toSet()',
    lost: 'az Android egy rossz nap miatt az egész zárlat-ablakot eldobná, a gép csak a napot',
  },
  {
    file: 'desktop/src/shared/lockdown.ts',
    needle: 'startMin: numberOnly(w.startMin), endMin: numberOnly(w.endMin)',
    lost: 'a gép a „540” szöveget és a null-t is percnek venné egy zárlat-ablakban',
  },

  // A TÖBBI ESZKÖZ MÉRÉSE is a gép szabálya szerint: csak pozitív JSON-szám a
  // másodperc (az igaz nem egy), és egy rossz érték csak magát viszi.
  {
    file: 'ios/Shared/UsageStats.swift',
    needle: 'guard let n = v as? NSNumber, CFGetTypeID(n as CFTypeRef) != CFBooleanGetTypeID() else { continue }',
    lost: 'az iPhone az igazat 1 másodpercnek venné egy másik eszköz mérésében',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'val v = numberOf(so, k) ?: continue',
    lost: 'az Android a „600” szöveget számnak venné, és egy rossz érték miatt az egész napot eldobná',
  },

  // A MENETREND A DRÓTON: a rosszul formált sáv kiesik, a többi marad, és a
  // gép döntése nem hasalhat el rajta. Ha egy olvasó visszatér a nyers
  // átvételhez vagy a szigorú dekódoláshoz, egy hibás sáv a gépen a döntést,
  // a telefonon az egész oldalt (a szinkronon az egész listát) viszi.
  {
    file: 'desktop/src/shared/schedule.ts',
    needle: 'const bands = (Array.isArray(s.bands) ? s.bands : []).filter(isValidBand);',
    lost: 'a gép döntése kivételt dobna egy nem tömb sávlistán',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'schedule: scheduleIn(s.schedule),',
    lost: 'a gép a dróton jött menetrendet nyersen tartaná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'schedule = o.optJSONObject("schedule")?.let { scheduleFromJson(it) },',
    lost: 'az Android egy nem objektum menetrend miatt az egész oldalt eldobná',
  },
  {
    file: 'ios/Shared/Schedule.swift',
    needle: 'bands = c.lossyArray(Band.self, .bands)',
    lost: 'az iPhone egy rosszul formált sáv miatt az egész oldalt eldobná',
  },

  // A CSOMAG NEVE egy szabállyal tisztul a felvételkor és a fogadáskor is. Ha
  // egy hívó visszatér a saját `trim`/`take`/`prefix`-éhez, a név eszközönként
  // más lesz — a gép UTF-16-os vágása egy emodzsit félbe vágott, és a fél az
  // iPhone olvasóján az egész munkamenet-dokumentumot vitte.
  {
    file: 'desktop/src/shared/focus.ts',
    needle: 'const name = normalizePackName(p.name)',
    lost: 'a gép UTF-16-ban vágná a csomag nevét, egy emodzsit félbe',
  },
  {
    file: 'desktop/src/shared/sync/focus-merge.ts',
    needle: 'packName: logPackName(e.packName)',
    lost: 'a gép a naplósor nevét UTF-16-ban vágná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'Focus.normalizePackName(it)',
    lost: 'az Android a saját szóköz-fogalmával és UTF-16-ban vágná a fogadott csomag nevét',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'Focus.logPackName(',
    lost: 'az Android UTF-16-ban vágná a fogadott naplósor nevét',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'val cleanName = Focus.normalizePackName(name)',
    lost: 'az Android a felvételkor csak a szóközt, a tabot és a sorvéget vonná össze',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'let name = Focus.normalizePackName(p.name)',
    lost: 'az iPhone grafémában vágná a fogadott csomag nevét',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'raw.log.compactMap(cleanLogEntry)',
    lost: 'az iPhone a naplósor nevét se nem vágná, se az üreset nem pótolná',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'guard let cleanName = Focus.normalizePackName(name)',
    lost: 'az iPhone a felvételkor a saját szóköz-fogalmával és grafémában vágna',
  },

  // A PRÓBATÉTEL VÁLASZA — a fejszámolás számának és a memória-kódnak a
  // tisztítása a kimondott, közös szabály szerint, nem a nyelv sajátja szerint.
  // A hibás válasz ára itt nagy (a lánc elölről, új kód): ha egy motor a saját
  // `parseInt`/`toLongOrNull`/`Int()`-jére tér vissza, ugyanaz a beírás két
  // eszközön kétfelé dől — és semmi nem hasal el tőle.
  {
    file: 'desktop/src/shared/challenges.ts',
    needle: 'const given = parseMathAnswer(answer)',
    lost: 'a gép a „157abc”-t 157-nek venné, és a szemét átmenne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/ChallengeEngine.kt',
    needle: 'val given = parseMathAnswer(answer)',
    lost: 'az Android a nem latin számjegyet is számnak venné, a belső tabot nem',
  },
  {
    file: 'ios/Shared/ChallengeEngine.swift',
    needle: 'if let given = parseMathAnswer(answer)',
    lost: 'az iPhone a belső nem törő szóközt nem vágná ki a számból',
  },
  {
    file: 'desktop/src/shared/challenges.ts',
    needle: 'cleanCodeAnswer(answer) === step.code',
    lost: 'a gép a kódot a saját trim-jével tisztítaná — a szabály kimondatlan maradna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/ChallengeEngine.kt',
    needle: 'cleanCodeAnswer(answer) == step.code',
    lost: 'az Android a kód mellől a BOM-ot nem vágná le',
  },
  {
    file: 'ios/Shared/ChallengeEngine.swift',
    needle: 'cleanCodeAnswer(answer) == code',
    lost: 'az iPhone a kód mellől a sorvéget nem vágná le',
  },
  {
    file: 'ios/Shared/ChallengeEngine.swift',
    needle: 'sameText(answer, text)',
    lost: 'az iPhone az NFD átgépelést is elfogadná, a gép és az Android nem',
  },

  // A JELSZÓ HOSSZA — ugyanazzal a mércével mindhárom magban (kódpont, NFKC
  // után). Ha a kliens a nyelv saját `length`/`count`-jára hagyatkozik,
  // ugyanaz a jelszó az egyik eszközön elmegy, a másikon „rövid” — és a
  // fixtúra ezt nem fogja ki, mert az a magot nézi, nem a hívót.
  {
    file: 'desktop/src/shared/sync/crypto.ts',
    needle: 'passwordLength(password) < MIN_PASSWORD_LENGTH',
    lost: 'a gép a jelszót UTF-16 egységben mérné — öt emodzsi átmenne tízként',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'SyncCrypto.passwordLength(password)',
    lost: 'az Android a jelszót UTF-16 egységben, NFKC nélkül mérné',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'SyncCrypto.passwordLength(password)',
    lost: 'az iPhone a jelszót grafémában mérné — a gépen elment jelszó itt elbukna',
  },

  // A MENET LEZÁRÁSA. Ha ezt nem hívja senki, a menet a saját idejében
  // „lejár” ugyan (az `isRunning` hamisat ad rá), de a naplóba SOHA nem kerül
  // be — és a statisztikából pont azok a menetek hiányoznának, amiket a
  // felhasználó végigvitt. Az a statisztika rosszabb a semminél: azt mondaná,
  // hogy sosem sikerül.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'closeIfEnded',
    lost: 'a gépen a magától lejárt menet nem kerülne a statisztikába',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'Focus.closeIfEnded',
    lost: 'a telefonon a magától lejárt menet nem kerülne a statisztikába',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'Focus.closeIfEnded',
    lost: 'az iPhone-on a magától lejárt menet nem kerülne a statisztikába',
  },

  // A NAPLÓ EGYESÍTÉSE. Enélkül a szinkron az „utolsó író nyer” szabályt
  // követné a naplóra is: a másik eszköz sorai csendben eltűnnének, és a
  // felhasználó azt látná, hogy fél hete nem dolgozott.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'mergeLog',
    lost: 'a gépen a többi eszköz menetei kiesnének a statisztikából',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'FocusSync.mergeLog',
    lost: 'a telefonon a többi eszköz menetei kiesnének a statisztikából',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'FocusSync.mergeLog',
    lost: 'az iPhone-on a többi eszköz menetei kiesnének a statisztikából',
  },

  // A STATISZTIKA KISZÁMOLÁSA a két telefonon. A gépen ezt a segéd végzi
  // (`summarizeFocus` fentebb); itt a felület kéri el.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'Focus.summarizeFocus',
    lost: 'a telefonon a munkamenet-statisztika üresen állna',
  },
  {
    file: 'ios/App/StatsView.swift',
    needle: 'Focus.summarizeFocus',
    lost: 'az iPhone-on a munkamenet-statisztika üresen állna',
  },

  // A FIGYELMEZTETÉS arról, hogy a fehérlistát a gépen nem érvényesíti senki.
  // A logika megvan, de ha nem hívja senki, a felhasználó ugyanúgy nem tudja
  // meg — és pont ez a funkció lényege.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'renderFocusExtensionWarning',
    lost: 'az appban nem derülne ki, hogy a bővítmény nincs összekötve',
  },
  // AZ ÖNTESZT. A zöld korong csak akkor igaz, ha a rendszer feloldója a
  // tiltott neveket a tiltó címre oldja. Két szem: a segéd kérdezzen magától,
  // és a felület mondja ki, ha szivárog — bármelyik nélkül a hamis zöld marad.
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'runSelfTest(activeHostnames(state',
    lost: 'az önteszt sosem futna le magától — a hamis zöld maradna, a segéd '
      + 'tudná, a felület nem',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'status!.selfTest?.leaking',
    lost: 'a szivárgó önteszt nem jutna a státusz-korongra — a segéd mérné, '
      + 'a felület zöldet mutatna',
  },
  // A HOSZTNEVEK SZERKESZTÉSE. A felvétel a hosts fájlba ír, a levétel
  // próbatétel — ha a parancs nem a refereen menne át, a levétel egy gomb lenne.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'referee.startHostnameChange(',
    lost: 'a hosztnév levétele nem a refereen menne át — egy gomb lenne, '
      + 'próbatétel nélkül',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'openHostnamesDialog(site)',
    lost: 'a hosztnevek szerkesztése nem lenne elérhető — a mag ott lenne, '
      + 'kapcsoló nélkül',
  },
  // AZ ISMÉTLŐDŐ MUNKAMENET. A heti ablak három helyen indít (segéd, Android,
  // iPhone); ha bármelyikből kiesik, azon az eszközön a reggeli menet csendben
  // elmarad, és a felhasználó azt hiszi, be van állítva. A levétel kapuja a
  // referee: ha a parancs nem azon menne át, az ablak egy kikapcsoló lenne.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'const due = dueRecurrence(state.focusPacks',
    lost: 'a gépen az ablak sosem indítana menetet — a beállítás ott lenne, hatás nélkül',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'Focus.dueRecurrence(next.focusPacks',
    lost: 'a telefonon az ablak sosem indítana menetet — a gép nélkül a reggel szabad lenne',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'let due = Focus.dueRecurrence(',
    lost: 'az iPhone-on az ablak sosem indítana menetet — a gép nélkül a reggel szabad lenne',
  },
  // A RÁRÉTEGZŐDŐ ABLAK. Egy másik csomag futó menetét az ablak nem állítja
  // le (ablakot felvenni ingyen van — egy most kezdődő, kétperces ablak így
  // próbatétel nélkül véget vetett egy kétórás menetnek), hanem rárétegződik:
  // amíg tart, csak az mehet, amit mindkét csomag enged. Ha a lánc bármelyik
  // szeme kiesik, vagy megint a leállítás, vagy az ablak listája nem
  // érvényesül a futó menet alatt — csendben.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'if (due && !isRunning(state.focusRun, now)) {',
    lost: 'az ablak a kezdetén megint lezárná a futó menetet — egy ingyen felvett ablak '
      + 'próbatétel nélkül véget vetne egy hosszú menetnek',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'state.focusRun = windowRunFor(due, state.focusLog, now);',
    lost: 'a rárétegződés utáni ablak-menet az ablak kezdetével indulna — a napló '
      + 'ugyanazt az órát kétszer írná, a heti összegző többet mondana, mint amennyi volt',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'const eff = effectivePack(packs, state.focusRun, state.focusLog, now);',
    lost: 'a segéd nem mondaná meg a hatásos listát — a futó menet alatt a rárétegződő '
      + 'ablak sehol nem érvényesülne a gépen',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'allowSites: s.focusEffective?.allowSites ?? pack?.allowSites ?? [],',
    lost: 'a híd a futó menet csomagjának listáját küldené, nem a hatásosat — az ablak '
      + 'alatt a böngésző a tágabb listát engedné',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'focusPack = own && st.focusEffective',
    lost: 'az app-figyelmeztetés a csomag listáját nézné, nem a hatásosat — az ablak '
      + 'alatt egy nem engedett app szó nélkül futhatna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'if (due != null && !Focus.isRunning(next.focusRun, now)) {',
    lost: 'a telefonon az ablak megint lezárná a futó menetet — és a lezárás sora a '
      + 'szinkronnal a többi eszközön is leállítaná, próbatétel nélkül',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'next = next.copy(focusRun = Focus.windowRunFor(due, next.focusLog, now))',
    lost: 'a telefon ablak-menete az ablak kezdetével indulna — a napló ugyanazt az órát kétszer írná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Store.kt',
    needle: 'return Focus.effectivePack(state.focusPacks, state.focusRun, state.focusLog, now)',
    lost: 'az androidos DNS-szűrő a futó menet csomagját nézné, nem a hatásosat — az '
      + 'ablak alatt a tágabb lista jönne be',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'if !Focus.isRunning(state.focusRun, now: now),',
    lost: 'az iPhone-on az ablak megint lezárná a futó menetet — és a lezárás sora a '
      + 'szinkronnal a többi eszközön is leállítaná, próbatétel nélkül',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'state.focusRun = Focus.windowRunFor(due, log: state.focusLog ?? [], now: now)',
    lost: 'az iPhone ablak-menete az ablak kezdetével indulna — a napló ugyanazt az órát kétszer írná',
  },
  {
    file: 'ios/Shared/Store.swift',
    needle: 'Focus.effectivePack(state.focusPacks ?? [], run: state.focusRun, log: state.focusLog ?? [], now: now)',
    lost: 'az iPhone alagútja a futó menet csomagját nézné, nem a hatásosat — az ablak '
      + 'alatt a tágabb lista jönne be',
  },
  {
    file: 'extension/app-link.js',
    needle: 'for (const w of ws) sites = intersectSites(sites, w.allowSites);',
    lost: 'app nélkül a böngésző a futó menet vagy az ablak listáját engedné, nem a '
      + 'kettő metszetét',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'referee.setFocusRecurrence(',
    lost: 'az ablak levétele nem a refereen menne át — egy gomb lenne, próbatétel nélkül',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'expandsAllowList(packs[at].allowSites, pack.allowSites)',
    lost: 'az ablakos csomag fehérlistája a Mentéssel ingyen bővülne — a Mentés lenne '
      + 'az ablak kikapcsolója',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'find((p) => p.id === packId)?.recurrence',
    lost: 'az ablakos csomag a Törlés gombbal ingyen tűnne el — törölni és újra felvenni '
      + 'kerülné meg a levétel próbatételét',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'isWindowRun(run, state.focusPacks ?? [])) {',
    lost: 'a levétel próbatétele alatt beért ablak menete kézi menetként futna tovább az '
      + 'ablak végéig, egy második próbatétel mögött',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "'focus_recurrence'",
    lost: 'az ablak beállítása nem lenne elérhető — a mag ott lenne, kapcsoló nélkül',
  },
  // A BŐVÍTMÉNY MAPPÁJA. Ha az app nem tartaná frissen, a böngészőben egy régi
  // bővítmény futna egy új app mellett — és a felület egy mappára mutatna,
  // amit senki nem frissít.
  {
    file: 'desktop/src/main/main.ts',
    needle: "setupExtensionFolder(app.getPath('userData')",
    lost: 'a bővítmény mappája nem frissülne — a böngészőben régi bővítmény '
      + 'futna egy új app mellett, a felület meg egy nem frissülő mappára mutatna',
  },
  // A MENTETT GYORSBILLENTYŰ. Ha a fő folyamat nem a mentett kombinációt
  // regisztrálná, a felület mást mutatna, mint ami a rendszerben él — az
  // átállítás látszólag sikerülne, a réteg meg a régire (vagy semmire) nyílna.
  {
    file: 'desktop/src/main/main.ts',
    needle: "setupOverlayShortcut(app.getPath('userData'))",
    lost: 'a mentett kombináció nem regisztrálódna indításkor — a felület mást '
      + 'mutatna, mint ami a rendszerben él',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'extWarning',
    lost: 'a gyorsbillentyűs rétegben nem derülne ki, hogy nincs bővítmény',
  },

  // AMIÉRT AZ EGÉSZ APP VAN. A blokklista a hosts fájlba írásával lép életbe;
  // ha ezt nem hívja senki, az app tökéletesnek LÁTSZIK — a lista ott van, a
  // felület zöld, az állapot „védve” —, és közben SEMMI nincs tiltva.
  //
  // Ez a legrosszabb elképzelhető néma hiba ebben a projektben, és éppen ezért
  // állt eddig őrizetlenül: annyira alapvető, hogy eszünkbe sem jutott.
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'applyBlocklist',
    lost: 'a gépen SEMMI nem lenne tiltva — a hosts fájlba nem kerülne be a lista',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'watchHosts',
    lost: 'a hosts fájlból kézzel kitörölt blokk nem kerülne vissza',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'applyDohPolicies',
    lost: 'a böngésző saját DNS-e megkerülné a tiltást',
  },
  // A Windows-ág a közös listából írja a házirendet (Chrome, Edge, Chromium,
  // Brave és a Firefox registry-kulcsa). Ha a hívás kimarad, a lista és a
  // teszt rendben van, a házirend mégsem kerül fel.
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: 'for (const c of windowsDohCommands()) await run(c.cmd, c.args);',
    lost: 'Windowson egyetlen böngésző DoH-ja sem kapcsolódna ki — a hosts-tiltás a böngészőben csendben nem érvényesülne',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'scripts/win-doh-probe.ps1',
    lost: 'senki nem nézné meg valódi Windowson, hogy a házirend felkerül, és az eltávolító csak a mieinket veszi le',
  },
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: "['write', FIREFOX_MAC_DOMAIN, FIREFOX_MAC_ENABLE_KEY, '-bool', 'true']",
    lost: 'macOS-en a Firefox egyetlen házirendet sem olvasna — a DNSOverHTTPS ott állna, hatás nélkül',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'scripts/mac-doh-probe.sh',
    lost: 'senki nem nézné meg valódi macOS-en, hogy a házirend (a Firefox kapcsolójával) felkerül, és az eltávolító python nélkül is lefut',
  },
  {
    file: 'desktop/scripts/mac-doh-probe.sh',
    needle: 'uninstall() { env PATH="$NOPY_PATH" sh scripts/uninstall-macos.sh; }',
    lost: 'a macOS-próba az eltávolítót a futó pythonjával futtatná — egy pythont hívó eltávolító zöld maradna, a gyári Macen pedig megállna a hosts-blokknál',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'line.textContent = dohLockLine(st);',
    lost: 'a DoH-zár sora nem a böngészőnként olvasott állapotot mondaná (a Firefoxot a Chromium-családdal együtt visszakapcsolhatónak)',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "window.addEventListener('focus', () => {\n    if (!$('themePanel').classList.contains('hidden')) void refreshDohLockState();",
    lost: 'a profil telepítése után, a Rendszerbeállításokból visszatérve a DoH-zár sora a régi állapotot mondaná',
  },
  // A macOS DoH-zár profil: a fő folyamat regisztrálja a mentést, a felület
  // köti be a gombot. Ha bármelyik kimarad, a doksi egy nem létező lehetőséget
  // ígér.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'registerDohProfileIpc();',
    lost: 'Macen a DoH-zár profil gombja nem csinálna semmit — a fő folyamat nem hallgatná a kérést',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'setupDohProfile();',
    lost: 'Macen a DoH-zár profil doboza sosem jelenne meg',
  },
  {
    file: 'desktop/src/main/doh-profile.ts',
    needle: "ipcMain.handle('breaker:doh-lock-state'",
    lost: 'Macen a DoH-zár doboza nem tudná megmondani, érvényben van-e a kötelező tilalom',
  },

  // A SÚRLÓDÁS ESZKALÁCIÓJA. Enélkül minden próbatétel a legkönnyebb fokon
  // maradna, és a „nem lesz könnyebb attól, hogy sokszor csinálod” ígéret
  // csendben megszűnne — a táblázat ott lenne, csak épp senki nem kérdezné meg.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'computeTier',
    lost: 'a gépen minden feloldás a legkönnyebb próbatételt kapná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'ChallengeEngine.computeTier',
    lost: 'a telefonon minden feloldás a legkönnyebb próbatételt kapná',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'ChallengeEngine.computeTier',
    lost: 'az iPhone-on minden feloldás a legkönnyebb próbatételt kapná',
  },

  // A RÉSZLEGES TILTÁS a böngészőben. A bővítmény két forrásból dolgozik: a
  // saját szabályaiból és az appból lehúzottakból. Ha a kettő összefésülése
  // (`withAppRules`) kimaradna, az appban felvett szabályok SOHA nem hatnának
  // — a felületen ott állnának, a böngésző meg átengedné őket.
  {
    file: 'extension/background.js',
    needle: 'withAppRules',
    lost: 'az appban felvett részleges szabályok nem hatnának a böngészőben',
  },
  {
    file: 'extension/background.js',
    needle: 'firstMatch',
    lost: 'a bővítmény semmilyen szabályt nem alkalmazna',
  },
  {
    file: 'extension/background.js',
    needle: 'dueForRefresh',
    lost: 'a bővítmény befagyna az első listánál, és nem venné át a változásokat',
  },

  // AMI ELDÖNTI, MELYIK NÉV KERÜL A TILTÁSBA. Itt találkozik a lista az
  // idővel: a szünet, a menetrend és a NAPI KERET mind ezen a döntésen
  // keresztül hat. Ha nem kérdeznénk meg, a keret csendben nem csinálna
  // semmit — a felületen ott ketyegne a mérő, elfogyna, és nem történne
  // semmi. Ugyanígy a menetrend: a beállított sáv díszlet lenne.
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: 'isBlockedNowWithLimit',
    lost: 'a gépen a szünet, a menetrend és a napi keret egyike sem hatna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Store.kt',
    needle: 'LimitLogic.isBlockedNowWithLimit',
    lost: 'a telefon szűrője nem venné figyelembe a keretet és a menetrendet',
  },
  {
    file: 'ios/Shared/Store.swift',
    needle: 'LimitLogic.isBlockedNowWithLimit',
    lost: 'az iPhone alagútja nem venné figyelembe a keretet és a menetrendet',
  },

  // A FRISSÍTÉS. „Olyan egyszerű, mint egy áruházból” — ez az ígéret azon áll,
  // hogy az app magától MEGNÉZI, van-e újabb verzió. Ha a keresés hívása
  // kimaradna, semmi nem hibázna: az app menne tovább, a felhasználó meg
  // hónapokig a régi verziót futtatná, benne minden azóta javított hibával.
  // Épp azért csendes, mert a frissítés hiánya nem hibaüzenet — csak nem
  // történik semmi.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'initUpdater',
    lost: 'az asztali app soha nem venné észre, hogy van újabb verzió',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'UpdateChecker.check',
    lost: 'a telefon soha nem venné észre, hogy van újabb verzió',
  },

  // A MUNKAMENET-SZINKRON HIBÁJA mind a három felületen látszik. A leggyakoribb
  // ok egy régi fiókkiszolgáló, ami nem ismeri a `focus` gyűjteményt: a gépen
  // elindított menet ilyenkor SOSEM ér át, és a felhasználó semmiből nem tudná
  // meg, miért — azt hinné, a funkció rossz. A hibát rögzíteni kevés; ki is
  // kell írni, különben csak az állapotban ül.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'focusSyncError',
    lost: 'a gépen nem derülne ki, hogy a munkamenet szinkronja elhasalt',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'focusSyncError',
    lost: 'a telefonon nem derülne ki, hogy a munkamenet szinkronja elhasalt',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'focusSyncError',
    lost: 'az iPhone-on nem derülne ki, hogy a munkamenet szinkronja elhasalt',
  },

  // A FELADÁS ADÓSSÁGA. Aki félbehagy egy próbatételt, ugyanazt a párost kapja
  // vissza egy ideig — enélkül a „feladom” INGYENES ÚJRASORSOLÁS lenne: nem
  // tetszik a kapott páros, feladom, húzok újat, amíg könnyű nem jön.
  //
  // Ha a `forcedCombo` kimaradna a terv készítéséből, semmi nem hasalna el: a
  // terv elkészülne, csak épp frissen sorsolva. Az egész ígéret — hogy nem
  // lesz könnyebb attól, hogy sokszor csinálod — csendben megszűnne.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'forcedCombo(state, comboSiteId, now)',
    lost: 'a gépen a feladás ingyenes újrasorsolássá válna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'forcedCombo(',
    lost: 'a telefonon a feladás ingyenes újrasorsolássá válna',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'forcedCombo(',
    lost: 'az iPhone-on a feladás ingyenes újrasorsolássá válna',
  },

  // A ZÁRLAT. Ez a legkönnyebben elveszíthető tiltás az egész appban, mert a
  // hiánya SEMMIT nem tör el: a próbatétel elindul, a felhasználó megcsinálja,
  // az oldal kinyílik — pontosan úgy, ahogy zárlat nélkül. Csak épp az az
  // egyetlen dolog szűnt meg csendben, aminek szándékosan nincs visszaútja.
  //
  // A kapu mindhárom magban EGY függvény, és mindhárom magban a TERV KÉSZÍTÉSE
  // megy rajta át — nem tíz külön ellenőrzés, amiből egy lemaradhat.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'assertUnlocked(state, now)',
    lost: 'a gépen a zárlat alatt is el lehetne indítani egy feloldást',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'requireUnlocked(',
    lost: 'a telefonon a zárlat alatt is el lehetne indítani egy feloldást',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'requireUnlocked(',
    lost: 'az iPhone-on a zárlat alatt is el lehetne indítani egy feloldást',
  },
  // A zárlat a SZINKRONON is átjön: enélkül csak azon az eszközön élne, ahol
  // elindították — a másik telefon meg nyitva maradna, és pont az a kibúvó.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'state.lockdown = merged.lockdown',
    lost: 'a másik eszközön indított zárlat sosem érne ide',
  },
  {
    file: 'desktop/src/shared/sync/focus-merge.ts',
    needle: 'mergeLockdown(local.lockdown, incoming.lockdown)',
    lost: 'a zárlat a fésülésben elveszne, és a régebbi állapot feloldana',
  },
  // A tiltó lap zárlat alatt NEM ígérhet feloldást. Ha a vég nem jutna el a
  // lapra, a láb azt írná, hogy az appban próbatétellel feloldható — pedig
  // zárlat alatt pont az az út nincs. Nem hibás tiltás, hanem hazug lap.
  {
    file: 'extension/background.js',
    needle: 'const lock = effectiveLockdown(link, now);',
    lost: 'a tiltó lap zárlat alatt is próbatételt ígérne',
  },
  {
    file: 'extension/blocked.js',
    needle: "paintFoot(document.getElementById('closedFoot'), t.foot)",
    lost: 'a tiltó lap lába zárlat alatt is a feloldás útját mondaná',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'liveLockdown(s.lockdown, now)',
    lost: 'a híd nem adná ki a zárlat végét, a bővítmény semmit nem tudna róla',
  },
  // A ZÁRLAT-ABLAK. Az ablak nem új érvényesítés, hanem egy időzítő a
  // meglévő elé: a kör az ablak végéig szóló zárlatot ír, és a kapu az ablakot
  // a kör ELŐTT is látja. Ha bármelyik kimaradna, semmi nem hasalna el — csak
  // a „hétköznap 9-től 17-ig” ablak nem zárna semmit, vagy egy jól időzített
  // feloldás átcsúszna az ablak kezdése és az első kör között.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'windowLockdown(state.lockdown, state.lockdownWindows ?? [], now)',
    lost: 'a gépen a zárlat-ablak nem írna zárlatot, és a kapu sem látná',
  },
  // Az ablak zárlatát az óra-ugrás elnyelése nem tolja el: az ablak vége az
  // ablak vége. Enélkül a laptop alvása hosszabbítaná a hétköznapot, és a gép
  // meg a telefon két különböző zárlatot látna ugyanarról a napról.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'isWindowLockdown(state.lockdown, state.lockdownWindows ?? [])',
    lost: 'a gépen az alvás eltolná az ablak zárlatának végét',
  },
  // Az ablakok a szinkronon a JELÜKKEL járnak: a levétel próbatétellel jár,
  // ami lépteti a jelet — enélkül a másik eszköz csomag-szerkesztése (ami a
  // blob rev-jét lépteti) feltámasztaná a levett ablakot, vagy elvinné a
  // frissen felvettet.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'state.lockdownWindows = merged.lockdownWindows',
    lost: 'a másik eszközön felvett zárlat-ablak sosem érne ide',
  },
  {
    file: 'desktop/src/shared/sync/focus-merge.ts',
    needle: 'windowsMerged(local, incoming)',
    lost: 'az ablakok a fésülésben elvesznének, vagy az újabb blob döntene a jel helyett',
  },
  {
    file: 'desktop/src/helper/revisions.ts',
    needle: 'markWindows(state);',
    lost: 'az ablak-lista sosem kapna jelet, és a levétel nem érne át',
  },
  // A telefonok ugyanezt: a kör zárlatot ír az ablakból, a kapu az ablakot
  // a kör előtt is látja, és a szinkron az ablakot a jelével viszi.
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'LockdownLogic.windowLockdown(',
    lost: 'a telefonon a zárlat-ablak nem írna zárlatot',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'lockdownWindows = merged.lockdownWindows',
    lost: 'a telefonra sosem érne át a gépen felvett zárlat-ablak',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'LockdownLogic.windowLockdown(',
    lost: 'az iPhone-on a zárlat-ablak nem írna zárlatot',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'current.lockdownWindows = merged.lockdownWindows',
    lost: 'az iPhone-ra sosem érne át a gépen felvett zárlat-ablak',
  },

  // A HOSTS FÁJL ŐREI. A szinkronon jött hosztnevek a root-tulajdonú hosts
  // fájlba mennek; egy soremeléses „név” tetszőleges sort írna bele — bármely
  // oldal átirányítását. Két háló: a forrásnál (a szinkron beolvasója) és a
  // nyelőnél (a blokk kiírása). Egyik kiesése sem hasal el sehol.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'cleanHostnames(s.hostnames)',
    lost: 'a szinkronon jött hosztnév szűrés nélkül menne a hosts fájlba',
  },
  {
    file: 'desktop/src/shared/blocklist.ts',
    needle: 'if (normalizeHostname(h) !== h) continue;',
    lost: 'a hosts-blokk kiírása bármilyen szöveget sorként írna a fájlba',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: '.filter { Blocklist.isCanonicalHostname(it) }',
    lost: 'a telefon a szinkronon jött szemét-hosztnevet tovább hordozná a gép felé',
  },
  {
    file: 'ios/Shared/SyncMerge.swift',
    needle: 'return cleanIncoming((top.value ?? []).compactMap { $0.value })',
    lost: 'az iPhone a szinkronon jött szemét-hosztnevet tovább hordozná a gép felé',
  },
  // A REJTÉS A FIÓK EGÉSZÉRE SZÓL: a `hideSiteList` a jelével utazik a
  // munkamenet-dokumentumban. Három hely, ahol csendben elveszhet: a bejövő
  // normalizálás (újraépíti a rekordot), az egyezés-kulcs (ha nincs benne, a
  // cseréje „nincs mit feltölteni”), és az átvétel az állapotba. Az elsőt a
  // fixtúra-visszajátszás egyszer már kifogta a Swiftben — a másik kettőt nem
  // fogná ki, ezért tű mindhárom nyelvre.
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'hideSiteList: (raw.hideSiteList ?? false) ? true : nil,',
    lost: 'az iPhone normalizálása eldobná a rejtést — a telefonon bekapcsolt rejtés sosem állna be',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: '+ "//\\(hide)//\\(f.hideSiteListRev ?? 0)//\\(f.rev)"',
    lost: 'az iPhone-on a rejtés cseréje nem számítana különbségnek — azonos rev mellett nem menne fel és nem íródna be',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'current.hideSiteList = (merged.hideSiteList ?? false) ? true : nil',
    lost: 'az iPhone a fésült rejtést nem venné át az állapotba',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'hideSiteList = o.opt("hideSiteList") == true,',
    lost: 'a telefon a dróton jött rejtést eldobná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/FocusSync.kt',
    needle: '//${if (f.hideSiteList) 1 else 0}//${f.hideSiteListRev ?: 0}//${f.rev}',
    lost: 'a telefonon a rejtés cseréje nem számítana különbségnek — azonos rev mellett nem menne fel és nem íródna be',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'hideSiteList = merged.hideSiteList,',
    lost: 'a telefon a fésült rejtést nem venné át az állapotba',
  },
  {
    file: 'desktop/src/shared/sync/focus-merge.ts',
    needle: 'hideSiteListRev: f.hideSiteListRev ?? 0,',
    lost: 'a gépen a rejtés cseréje nem számítana különbségnek — azonos rev mellett nem menne fel és nem íródna be',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'if (merged.hideSiteList === true) state.hideSiteList = true;',
    lost: 'a gép a fésült rejtést nem venné át az állapotba',
  },
  // A REJTETT LISTA KÁRTYÁJA fiókkal kimondja, hogy a rejtés a fiók egészére
  // szól; fiók nélkül csendben marad. Ha a sor kiesne, a rejtés csendben
  // hatna a többi eszközre — a felhasználó a gépen keresné, miért rejtett.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const account = st.sync?.accountId',
    lost: 'a gépen a rejtett lista kártyája nem mondaná ki, hogy a rejtés a fiók egészére szól',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'val account = if (state.sync != null)',
    lost: 'Androidon a rejtett lista kártyája nem mondaná ki, hogy a rejtés a fiók egészére szól',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let account = store.state.sync != nil',
    lost: 'iPhone-on a rejtett lista kártyája nem mondaná ki, hogy a rejtés a fiók egészére szól',
  },
  // A GÉP EGYEZÉS-KULCSA az oldal-rekordnál: minden utazó mezőt néznie kell. A
  // telefonok szerkezeti egyenlőséggel hasonlítanak, ott nem tud kimaradni
  // semmi; a gép kanonikus kulcsából az adag-szabály egyszer kimaradt.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 's.burstSeconds ?? null, s.cooldownSeconds ?? null,',
    lost: 'a gép egyezés-kulcsa nem nézné az adag-szabályt — egy csak ebben eltérő fésült rekord nem íródna be és nem menne fel',
  },
  // A RÉSZLEGES SZABÁLYOK JELEI: a fésülés szabályonként a jel szerint dönt
  // mindhárom nyelven; a gép a léptetésben jelöl, az Android a bírónál (a
  // felvételkor és a kifizetett levétel teljesítésekor). Ha a jelek nem érnének
  // a fésült rekordba, vagy a telefon nem jelölne, a kifizetett levétel sírkő
  // nélkül menne — a többi eszköz listája visszahozná.
  {
    file: 'desktop/src/shared/sync/merge.ts',
    needle: 'const { rules, marks, mark } = mergeRules(a, b);',
    lost: 'a gépen a szabályok jelei nem érnének a fésült rekordba — a kifizetett levétel sírköve elveszne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncMerge.kt',
    needle: 'val merged = mergeRules(a, b)',
    lost: 'Androidon a szabályok jelei nem érnének a fésült rekordba — a kifizetett levétel sírköve elveszne',
  },
  {
    file: 'ios/Shared/SyncMerge.swift',
    needle: 'let merged = mergeRules(a, b)',
    lost: 'iPhone-on a szabályok jelei nem érnének a fésült rekordba — a kifizetett levétel sírköve elveszne',
  },
  {
    file: 'desktop/src/helper/revisions.ts',
    needle: 'markRules(site);',
    lost: 'a szabályok sosem kapnának jelet a gépen — a kifizetett levétel sírkő nélkül menne, és visszajönne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'markRule(it.copy(rules = rules + rule), rule)',
    lost: 'Androidon a felvett szabály jel nélkül menne — egy nagyobb jelű régi sírkő elvihetné',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'else if (s.pendingRuleRemoval != null) markRule(',
    lost: 'Androidon a kifizetett szabály-levétel sírkő nélkül menne — a gép régi listája visszahozná',
  },
  // A SZÖVEG-TISZTÍTÁS a kimondott szóköz-készleten át. Ha egy mag a saját
  // platform-fogalmához nyúlna vissza, a BOM és a nem törő szóköz megint
  // máshol lenne szóköz, és a megbízott jelmondata az egyik eszközön nem
  // nyitna; a fixtúra (text-cases.json) csak a következő CI-körben szólna.
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Alias.kt',
    needle: 'TextLogic.collapseSpaces(value)',
    lost: 'az androidos fedőnév és indok a Java regex ASCII-szóközével tisztulna — a nem törő szóköz belül maradna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Keywords.kt',
    needle: 'TextLogic.trimSpaces(',
    lost: 'az androidos kulcsszó a BOM-ot nem venné szóköznek — a gépen felvett kulcsszó a telefonon más lenne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Partner.kt',
    needle: 'TextLogic.collapseSpaces(Normalizer.normalize(raw, Normalizer.Form.NFKC))',
    lost: 'az androidos jelmondat kanonikus alakja eltérne a gépétől — a megbízott jelmondata a telefonon nem nyitna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Blocklist.kt',
    needle: 'TextLogic.trimSpaces(input)',
    lost: 'az androidos domain-tisztítás a BOM-os beillesztést elutasítaná, a gép elfogadná',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'TextLogic.takeCodePoints(it, AliasLogic.MAX_ALIAS_LENGTH)',
    lost: 'az androidos fedőnév-mező UTF-16 egységben vágna — egy emodzsi fele maradna a mezőben',
  },
  {
    file: 'ios/Shared/Alias.swift',
    needle: 'TextLogic.collapseSpaces(value)',
    lost: 'az iPhone fedőneve és indoka a Swift szóköz-fogalmával tisztulna — a BOM belül maradna',
  },
  {
    file: 'ios/Shared/Keywords.swift',
    needle: 'TextLogic.trimSpaces(TextLogic.controlsToSpaces(nfkc))',
    lost: 'az iPhone kulcsszava a BOM-ot nem venné szóköznek — a gépen felvett kulcsszó a telefonon más lenne',
  },
  {
    file: 'ios/Shared/Keywords.swift',
    needle: 'TextLogic.lowercase(TextLogic.trimSpaces(TextLogic.controlsToSpaces(nfkc)))',
    lost: 'az iPhone kulcsszava a görög szó végi szigmát σ-nak írná, a gép és az Android ς-nek — más bájtsor a dróton',
  },
  {
    file: 'ios/Shared/Partner.swift',
    needle: 'TextLogic.lowercase(clean(raw))',
    lost: 'az iPhone jelmondatának kisbetűje eltérne a gépétől a görög szó végi szigmán — a lenyomat nem egyezne',
  },
  {
    file: 'ios/Shared/Partner.swift',
    needle: 'TextLogic.collapseSpaces(raw.precomposedStringWithCompatibilityMapping)',
    lost: 'az iPhone jelmondatának kanonikus alakja eltérne a gépétől — a megbízott jelmondata nem nyitna',
  },
  {
    file: 'ios/Shared/Blocklist.swift',
    needle: 'TextLogic.trimSpaces(input)',
    lost: 'az iPhone domain-tisztítása a BOM-os beillesztést elutasítaná, a gép elfogadná',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'TextLogic.takeScalars($0, AliasLogic.maxAliasLength)',
    lost: 'az iPhone fedőnév-mezője grafémát számolna — negyven zászló férne bele, a mag húszat tartana meg',
  },
  // A csomag és a megbízott neve a mag plafonjánál áll meg a telefonon is —
  // különben a mentés csendben levágná, amit a mező még mutatott.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'TextLogic.takeCodePoints(it, Focus.MAX_PACK_NAME)',
    lost: 'az androidos csomagnév-mező hosszabbat engedne, mint amit a felvétel megtart',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'TextLogic.takeCodePoints(it, PartnerLogic.MAX_PARTNER_NAME)',
    lost: 'az androidos megbízott-mező hosszabbat engedne, mint amit a mentés megtart',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'TextLogic.takeScalars($0, Focus.maxPackName)',
    lost: 'az iPhone csomagnév-mezője hosszabbat engedne, mint amit a felvétel megtart',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'TextLogic.takeScalars($0, PartnerLogic.maxPartnerName)',
    lost: 'az iPhone megbízott-mezője hosszabbat engedne, mint amit a mentés megtart',
  },
  {
    file: 'desktop/src/shared/alias.ts',
    needle: "[...cleaned].slice(0, max).join('')",
    lost: 'a gép fedőneve és indoka UTF-16 egységben vágna — egy fél emodzsi menne a dróton a telefonokig',
  },
  {
    file: 'extension/app-link.js',
    needle: 'headers: { [TOKEN_HEADER]: link.token, ...extra },',
    lost: 'a bővítmény nem mondaná meg az appnak, hogy inkognitóban nem fut — a munkamenet kártyája hallgatna róla',
  },
  {
    file: 'desktop/src/main/rules-bridge.ts',
    needle: "deps.notePull?.({ incognito: ih === '1' ? true : ih === '0' ? false : null });",
    lost: 'a híd elnyelné a bővítmény inkognitó-jelét — az app nem tudná, hogy ott a munkamenet nem érvényesül',
  },
  {
    file: 'desktop/src/main/rules-bridge-ipc.ts',
    needle: 'if (info.incognito !== null) lastIncognito = info.incognito;',
    lost: 'a felület sosem kapná meg a bővítmény inkognitó-állapotát',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (fresh && info.incognito === false) {',
    lost: 'a munkamenet kártyája nem mondaná ki, hogy inkognitóban a fehérlista nem érvényesül',
  },
  {
    file: 'extension/content.js',
    needle: 'recheckTimer = setInterval(recheck, RECHECK_MS);',
    lost: 'a menet indulásakor vagy a keret beteltekor már nyitott lap nyitva maradna — a videó ment volna tovább',
  },
  {
    file: 'extension/background.js',
    needle: "void enforce('újranézés', { tabId, url, frameId: 0 }, { record: false, defer: msg.editing === true })",
    lost: 'a lap újranézési kérése válasz nélkül maradna: a nyitott lapot senki nem zárná le',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const warning = foregroundWarning(focusPack, focusStartedAt, fg, now);',
    lost: 'a munkamenet a böngészőt appként nézné: az engedett oldalon dolgozót is hárompercenként megszólítaná',
  },
  {
    file: 'desktop/src/main/tracker.ts',
    needle: 'if (WIN_BROWSERS.has(name.toLowerCase())) fg.browser = true;',
    lost: 'Windowson a böngésző nem kapná meg a jelét — a menet appként nézné',
  },
  {
    file: 'desktop/src/renderer/overlay.ts',
    needle: 'bridge.onOverlayWarn?.(() => { void refresh(); });',
    lost: 'a már látszó réteg nem venné észre az új figyelmeztetést — a következő előhívásig csendben várna',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'extensionNoIncognito: extensionIncognitoOff(),',
    lost: 'a réteg nem mondaná ki, hogy a bővítmény inkognitóban nem fut',
  },
  {
    file: 'desktop/src/main/tracker.ts',
    needle: 'const fg = withTabHint(probed, this.deps.tabHint?.() ?? null, Date.now());',
    lost: 'vak szonda mellett a böngészőidő appként könyvelődne — az oldal napi kerete és adagja nem fogyna',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'tabHint: () => extensionTabHint(),',
    lost: 'a bővítmény jele sosem jutna el a mérőig',
  },
  {
    file: 'desktop/src/main/rules-bridge-ipc.ts',
    needle: 'noteTab: (hint) => { lastTab = { focused: hint.focused, host: hint.host, at: Date.now() }; },',
    lost: 'a híd elnyelné a bővítmény jelét — a mérő nem tudná, melyik oldal van elöl',
  },
  {
    file: 'extension/background.js',
    needle: 'chrome.windows.onFocusChanged.addListener(() => { void sendTabHint(); });',
    lost: 'a bővítmény nem szólna, ha a böngésző háttérbe kerül — az app egy régi oldalra könyvelhetné egy másik app perceit',
  },
  {
    file: 'extension/content.js',
    needle: "const p = chrome.runtime.sendMessage({ type: 'breaker:recheck', editing: editingNow() });",
    lost: 'a lap gépelés közben is a tiltó lapra futna — a félkész szöveg elveszne',
  },
  {
    file: 'extension/background.js',
    needle: 'const rule = firstMatch(withAppRules(activeRules(state, now, lockUntil), link.rules), url);',
    lost: 'zárlat alatt a bővítmény saját szabályának függő levétele kijutna — a zárlat ígérete megtörne',
  },
  {
    file: 'extension/background.js',
    needle: 'if (lockUntil > now && state.rules.some((r) => r.removeAt !== null)) void cancelPendingRemovals();',
    lost: 'a zárlat nem vonná vissza a bővítmény saját szabályainak függő levételét',
  },
  {
    file: 'extension/options.js',
    needle: 'if (lockUntil > now) await cancelPendingRemovals();',
    lost: 'a beállítás-lap zárlat alatt is a levétel visszaszámlálását mutatná',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'state.bursts = shiftCooldowns(state.bursts, last, shift);',
    lost: 'az óra előretekerése egy egész hűtést (adag-szünetet) átugorna a gépen',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'val bursts = BurstLogic.shiftCooldowns(state.bursts, last, shift)',
    lost: 'az óra előretekerése egy egész hűtést (adag-szünetet) átugorna Androidon',
  },

  // A MENETREND SAJÁT SÁVJA. A szerkesztő eddig csak a három sablont ismerte:
  // egy nem sablon sávot (egy másik eszközről, a szinkronon át) az „Alkalmaz”
  // csendben eldobott — „sávokban szabad” módban ingyen, mert a kevesebb
  // szabad idő szigorítás. Ha egy szerkesztő visszatér a sablon-pipákhoz, a
  // saját sáv megint elveszik, és semmi nem hasal el tőle.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "for (const band of mode === 'always' ? [] : current.bands) {",
    lost: 'a gépi menetrend-szerkesztő egy nem sablon sávot csendben eldobna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'if (custom.hasDays()) {',
    lost: 'a gépi menetrend-szerkesztőben nem lehetne saját sávot megadni',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'val current = site.schedule?.takeIf { it.mode != ScheduleLogic.Mode.ALWAYS }?.bands ?: emptyList()',
    lost: 'az Android menetrend-szerkesztője egy nem sablon sávot csendben eldobna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'if (bands.none { LockdownLogic.windowKey(it) == LockdownLogic.windowKey(band) }) bands.add(band)',
    lost: 'az Android menetrend-szerkesztőjében nem lehetne saját sávot megadni',
  },
  {
    file: 'ios/App/ScheduleEditor.swift',
    needle: 'let current: [ScheduleLogic.Band] = site.schedule.map { $0.mode == .always ? [] : $0.bands } ?? []',
    lost: 'az iPhone menetrend-szerkesztője egy nem sablon sávot csendben eldobna',
  },
  {
    file: 'ios/App/ScheduleEditor.swift',
    needle: 'days: customDays.sorted(), startMin: minutes(customStart), endMin: end == 0 ? 1440 : end)',
    lost: 'az iPhone menetrend-szerkesztőjében nem lehetne saját sávot megadni',
  },

  // A MENETREND KÖVETKEZŐ VÁLTÁSA a sorban: a szabad sáv vége és a zárt sáv
  // nyitása tény, nem meglepetés. A mag megvan mindhárom nyelven, a fixtúra
  // őrzi — ezek a tűk azt, hogy a felület tényleg ki is mondja.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const closes = scheduleCloseAt(site.schedule!, now);',
    lost: 'a gépi sor nem mondaná, mikor zár a menetrend szerint szabad oldal',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'ScheduleLine(site, now)',
    lost: 'az Android kártyája nem mondaná, mikor vált a menetrend',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if let line = scheduleFlips.line(schedule, now: now) {',
    lost: 'az iPhone sora nem mondaná, mikor vált a menetrend',
  },

  // A SZÜNET VÉGE ELŐRE: a mag megvan mindhárom nyelven (tesztekkel, a mondat
  // a szöveg-fixtúrában) — ezek a tűk azt őrzik, hogy szól is valaki.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const pauses = stepPauseNotices(',
    lost: 'a gép nem szólna előre, mielőtt a szünet véget ér',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'runCatching { maybePauseEndNotice() }',
    lost: 'az Android nem szólna előre, mielőtt a szünet véget ér',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'PauseReminders.reschedule(views, now: now)',
    lost: 'az iPhone nem ütemezné a szünet vége előtti értesítést',
  },
  // AZ ÓRA ÁLLÍTÁSA. Az elnyelés minden parancs előtt fut (nem csak a 15 mp-es
  // körben); visszafelé a szünet vége is visszacsúszik; és a jövőben véget ért
  // naplósor nem költi el az ablakot. Bármelyik kiesése egy-egy kiskapu volt.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'referee.absorbClock(state, now);',
    lost: 'a parancs a nyers órával futna az ugrás utáni résben — a várakozás azonnal átvehető',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'absorbClock(state, Date.now());',
    lost: 'az időzített szinkron-kör az ugrás utáni résben lejártnak látná a zárlatot',
  },
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'if (site.pauseUntil !== null && Number.isFinite(site.pauseUntil)) site.pauseUntil += jump;',
    lost: 'az óra visszaállítása megnyújtaná a kifizetett szünetet, és feltámasztaná a lejártat',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Referee.kt',
    needle: 'site.pauseUntil?.let { p -> site.copy(pauseUntil = p + jump) } ?: site',
    lost: 'az Androidon az óra visszaállítása megnyújtaná a szünetet',
  },
  {
    file: 'ios/Shared/Referee.swift',
    needle: 'if let p = copy.pauseUntil { copy.pauseUntil = p + jump }',
    lost: 'az iPhone-on az óra visszaállítása megnyújtaná a szünetet',
  },
  {
    file: 'desktop/src/shared/focus.ts',
    needle: '&& e.endedAt <= now + FUTURE_LOG_TOLERANCE_MS);',
    lost: 'a jövőben véget ért naplósor elköltené az ablakot — az óra előre-vissza állítása leállítaná az ablak-menetet',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/Focus.kt',
    needle: 'it.endedAt <= now + FUTURE_LOG_TOLERANCE_MS',
    lost: 'az Androidon a jövőben véget ért naplósor elköltené az ablakot',
  },
  {
    file: 'ios/Shared/Focus.swift',
    needle: '$0.endedAt <= now + futureLogToleranceMs',
    lost: 'az iPhone-on a jövőben véget ért naplósor elköltené az ablakot',
  },
  // A WINDOWS-SEGÉD KAPUJA. Az alapértelmezett pipe-leíró a nem emelt appnak
  // csak olvasást adott: az app egyetlen kérést sem tudott küldeni. A pipe
  // most mindenkinek írható, de csak a kulcsot bemutató kapcsolat kap szót —
  // ha a kapu kiesne, bárki vezérelhetné a SYSTEM-segédet; ha a kulcs nem
  // menne át, az app megint süket volna.
  {
    file: 'desktop/src/helper/server.ts',
    needle: "if (!authed) throw new RefereeError(UNAUTHORIZED_TEXT, 'UNAUTHORIZED');",
    lost: 'a kulcsos segéd kulcs nélkül is végrehajtaná a parancsokat — bárki vezérelhetné',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'server.listen({ path: sock, readableAll: true, writableAll: true },',
    lost: 'a Windows-segéd pipe-ja a nem emelt appnak csak olvasható maradna — az app süket',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'const clientKeySha256 = keyHashFromArgs(process.argv);',
    lost: 'a segéd nem olvasná ki a kulcs-lenyomatot — a pipe zárva maradna',
  },
  {
    file: 'desktop/src/main/install.ts',
    needle: 'windowsLauncherCommand(process.execPath, keyHash)',
    lost: 'a telepítő nem adná át a kulcs-lenyomatot a segédnek',
  },
  // A WINDOWS-SEGÉD FELADATA. A v0.4.257 előtt a schtasks /TR idézése a
  // Program Files útnál elbukott: a védelem Windowson fel sem települt. Most az
  // exe és a kapcsolók külön mennek, és a feladat egy őrző szolgáltatás
  // beállításaival (akkumulátoron is, időkorlát nélkül, hiba után újra) —
  // a régit a segéd induláskor maga javítja.
  {
    file: 'desktop/src/shared/install-script.ts',
    needle: '  $action = New-ScheduledTaskAction -Execute ${psSingleQuoted(exe)} -Argument ${psSingleQuoted(`--helper ${CLIENT_KEY_ARG}${keyHash}`)}`,',
    lost: 'a segéd feladata egyetlen idézett szövegben kapná az exe-t — a Program Files útnál a telepítés elbukna',
  },
  {
    file: 'desktop/src/shared/install-script.ts',
    needle: '  `  $settings = ${WINDOWS_TASK_SETTINGS_PS}`,',
    lost: 'a segéd feladata a Feladatütemező alapértékein ülne: akkumulátoron nem indul, 72 óra után leáll',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: '  repairTaskSettings(log);',
    lost: 'a régebben felvett Windows-feladat a rossz beállításain maradna',
  },
  // A WINDOWS-SEGÉD ÁLLAPOTMAPPÁJA. A ProgramData öröklött jogaival a state.json
  // (benne a szinkron kulcsai) minden helyi felhasználónak olvasható volt, és
  // egy előre odatett fájlon át az állapot átvehető — admin nélküli lazítás.
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'if (!process.env.BREAKER_STATE) hardenStateDir(path.dirname(stateFilePath()), log);',
    lost: 'a Windows-segéd állapotmappája a ProgramData jogait örökölné: bárki olvassa, bárki tehet bele fájlt',
  },
  {
    file: 'desktop/src/helper/state.ts',
    needle: "fs.writeFileSync(tmp, JSON.stringify(state, null, 2), { mode: 0o600, flag: 'wx' });",
    lost: 'az állapot egy előre odatett fájlba íródhatna, és az átnevezés után az odatevőé lenne',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "new HelperClient(process.platform === 'win32' ? { key: readHelperKey } : {})",
    lost: 'az app nem mutatná be a kulcsot — a Windows-segéd elutasítaná',
  },
  {
    file: 'desktop/src/main/helper-client.ts',
    needle: "this.send('hello', { key })",
    lost: 'a kliens nem kezdené a kapcsolatot a kulccsal',
  },
  // AZ ADAG-SZABÁLY A GÉP DRÓTJÁN IS. A v0.4.227 előtt kimaradt: a telefon
  // szabályát a gép egy ingyenes szerkesztése mindenhonnan letörölte, a gépen
  // beállított pedig sosem ért át. A fel nem ment régi szabály az első körben
  // friss szigorításként kerül fel.
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'burstSeconds: s.burstSeconds, cooldownSeconds: s.cooldownSeconds,',
    lost: 'a gép nem tenné a drótra az adag-szabályt — egy fedőnév-szerkesztés letörölné a telefonét',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'burstSeconds: m.burstSeconds, cooldownSeconds: m.cooldownSeconds,',
    lost: 'a gép nem venné át a telefonon beállított adag-szabályt',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'reapplyUnsyncedBursts(mergeSiteLists(mine, incoming), state.sites, acc.deviceId, now)',
    lost: 'a frissítés előtt beállított, fel nem ment adag-szabályt egy telefonos írás letörölné',
  },
  // A VÉGIGMENT TÖRLÉS SÍRKÖVE. A fésülés tudja (merge.ts `isGone`), de ha a
  // bíró nem tesz sírkövet, vagy a kör nem viszi és nem osztja szét, akkor a
  // végigment törlés a fiókból minden körben visszajön (a gép félpercenként
  // húz, az oldal egy pillanatra a hosts fájlba is visszakerül), és egy régi
  // eszköz rekordja feltámasztja — semmi nem hasal el tőle.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'else buryDeleted(state, site);',
    lost: 'a végigment, kifizetett törlés helyén nem maradna sírkő — a fiókból minden körben visszajönne',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'const mine = toSyncSites([...state.sites, ...gone], acc.deviceId);',
    lost: 'a sírkövek nem mennének a fésülésbe — egy régi eszköz rekordja feltámasztaná a törölt oldalt',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'const incoming = settleIncoming(remote, localIds, now);',
    lost: 'a fiókban maradt, végigment törlés nem lenne sírkő — a domain szerinti összevonás az újra felvett oldalt is vinné',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'const split = splitMerged(merged, localIds, now);',
    lost: 'a fésült sírkövek a tiltólistára kerülnének — a törölt oldal minden körben visszajönne',
  },
  // A DOMAIN SZERINTI ÖSSZEVONÁS az újabban felvett azonosítót tartja — a
  // régi, később átért törlés így nem viszi el az újra felvett oldalt. Ha a
  // sorrend megfordul, semmi nem hasal el, csak a sírkő megint elvinné. És
  // ahol a sor egy másik azonosítóba olvadt, a helyi állapota vele megy:
  // különben egy futó hűtés ingyen leesne, a kifizetett szünet elveszne.
  {
    file: 'desktop/src/shared/sync/merge.ts',
    needle: 'byDomain.set(s.domain, mine ? foldInto(s, mine) : s);',
    lost: 'az összevonás a régebbi azonosítót tartaná — egy később átért régi törlés az újra felvett oldalt is vinné',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncMerge.kt',
    needle: 'byDomain[s.domain] = if (mine == null) s else foldInto(s, mine)',
    lost: 'a telefonon az összevonás a régebbi azonosítót tartaná — egy régi törlés az újra felvett oldalt is vinné',
  },
  {
    file: 'ios/Shared/SyncMerge.swift',
    needle: 'byDomain[s.domain] = byDomain[s.domain].map { foldInto(s, $0) } ?? s',
    lost: 'az iPhone-on az összevonás a régebbi azonosítót tartaná — egy régi törlés az újra felvett oldalt is vinné',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'const folded = foldedIds(state.sites, merged);',
    lost: 'a gép nem tudná, melyik sora olvadt egy másik azonosítóba — a hűtése és a szünete elveszne',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'carryFolded(state, folded);',
    lost: 'az összevont sor adag-számlálója és próbatétel-adóssága tiszta lappal indulna — egy futó hűtés ingyen leesne',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'state.sites = fromSyncSites(split.sites, state.sites, folded);',
    lost: 'az összevont sor elvesztené a kifizetett szünetét',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: 'if (state.session && target !== undefined) state.session = { ...state.session, siteId: target };',
    lost: 'a futó próbatétel a beolvasztott azonosítóra szólna — a végigcsinált próbatétel semmit nem oldana fel',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'val session = state.session?.let { s -> folded[s.siteId]?.let { s.copy(siteId = it) } ?: s }',
    lost: 'a telefonon a futó próbatétel a beolvasztott azonosítóra szólna — a teljesítése nem hatna',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'if let s = state.session, let to = folded[s.siteId] { state.session?.siteId = to }',
    lost: 'az iPhone-on a futó próbatétel a beolvasztott azonosítóra szólna — a teljesítése nem hatna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'current = carryFolded(current, folded).copy(',
    lost: 'a telefonon az összevont sor adag-számlálója tiszta lappal indulna — egy futó hűtés ingyen leesne',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'sites = fromSyncSites(split.sites, current.sites, folded),',
    lost: 'a telefonon az összevont sor elvesztené a kifizetett szünetét',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'carryFolded(&current, folded)',
    lost: 'az iPhone-on az összevont sor próbatétel-adóssága elveszne — a feladott próbatétel újrasorsolható lenne',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'current.sites = fromSyncSites(split.sites, current.sites, folded)',
    lost: 'az iPhone-on az összevont sor elvesztené a kifizetett szünetét',
  },
  // AZ ABLAKOS CSOMAG OSZTÁLYA: a kifizetett ablak-lazítás számlálója és a
  // győztes osztály saját jele. A logika a fésülésben van; ha a bíró nem
  // bélyegez, vagy a kör nem viszi fel őket, semmi nem hasal el — csak egy
  // elavult eszköz átnevezése visszahozza a próbatétellel levett ablakot.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'state.focusPackLoosens = { ...(state.focusPackLoosens ?? {}), [packId]: (state.focusPackLoosens?.[packId] ?? 0) + 1 };',
    lost: 'a kifizetett ablak-levétel számláló nélkül menne — egy elavult eszköz ingyenes átnevezése visszahozná az ablakot',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: '...(state.focusPackLoosens ? { packLoosens: state.focusPackLoosens } : {}),',
    lost: 'a gépen kifizetett ablak-levétel számlálója nem menne fel — a többi eszközön a régi ablak nyerne',
  },
  {
    file: 'desktop/src/helper/sync-client.ts',
    needle: '...(state.focusPackOwnMarks ? { packOwnMarks: state.focusPackOwnMarks } : {}),',
    lost: 'az osztály-döntés nyoma nem menne fel — három eszköznél a sorrendtől függne, melyik csomag-változat marad',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/SyncClient.kt',
    needle: 'packLoosens = current.focusPackLoosens,',
    lost: 'a telefon nem vinné fel a kifizetett ablak-levétel számlálóját — a saját feltöltése eltüntetné a fiókból',
  },
  {
    file: 'ios/Shared/SyncClient.swift',
    needle: 'packLoosens: current.focusPackLoosens,',
    lost: 'az iPhone nem vinné fel a kifizetett ablak-levétel számlálóját — a saját feltöltése eltüntetné a fiókból',
  },
  // A FUTÓ MENET csomagja a törlés ellen is marad — de a kifizetetten levett
  // ablaka nem jöhet vissza vele (a három nyelvben ugyanaz a sor).
  {
    file: 'desktop/src/shared/sync/focus-merge.ts',
    needle: 'const base = pick ?? withoutWindow(held[0] ?? pn ?? po);',
    lost: 'a futó menet a kifizetetten levett ablakot is visszahozná a törölt csomaggal',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/core/FocusSync.kt',
    needle: 'val base = pick ?: (held.firstOrNull() ?: pn ?: po)?.copy(recurrence = null)',
    lost: 'a telefonon a futó menet a kifizetetten levett ablakot is visszahozná a törölt csomaggal',
  },
  {
    file: 'ios/Shared/FocusSync.swift',
    needle: 'guard let base = pick ?? revived else { return nil }',
    lost: 'az iPhone-on a futó menet a kifizetetten levett ablakot is visszahozná a törölt csomaggal',
  },
  // A NEM VÉGES VÉGIDŐ NEM SZIGORÍTÁS. A `NaN < current` hamis: a socketen
  // jött `"x"` a menetet NaN véggel írta el — ami nem fut, vagyis próbatétel
  // nélkül, zárlat alatt is leállt. A bíró elutasítja, a közös szabály
  // lazításnak veszi.
  {
    file: 'desktop/src/helper/referee.ts',
    needle: 'if (nextEndsAt !== null && !Number.isFinite(nextEndsAt)) {',
    lost: 'a segéd bírója elfogadná a NaN végidőt — egy szöveg próbatétel nélkül leállítaná a menetet',
  },
  {
    file: 'desktop/src/shared/focus.ts',
    needle: 'return !(Number.isFinite(nextEndsAt) && nextEndsAt >= currentEndsAt);',
    lost: 'a nem véges végidő szigorításnak számítana — a menet próbatétel nélkül leállna',
  },
  {
    file: 'ios/Shared/Focus.swift',
    needle: '!(nextEndsAt.isFinite && nextEndsAt >= currentEndsAt)',
    lost: 'az iPhone a nem véges végidőt szigorításnak venné',
  },
  // A SZÜNET VÉGE CSAK AKKOR SZÓL, HA UTÁNA TÉNYLEG ZÁR. Egy nyitott
  // menetrend-sávban véget érő szünet után az oldal nyitva marad, és a
  // „mindjárt újra zárva” hamis volna. A döntés a magé (`closesAfterPause`,
  // fixtúrával); ezek a tűk azt őrzik, hogy minden szóló hely kérdezze.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'closesAfterPause(s, state.usage, state.sharedToday, state.bursts?.[s.id])',
    lost: 'a segéd nem mondaná meg, hogy az oldal a szünet végén zárul-e — a gép hamisan szólna',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'closes: s.closesAfterPause ?? true,',
    lost: 'a gép akkor is azt mondaná, hogy „újra zárva”, ha a szünet után nyitva marad',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: '(site.closesAfterPause ?? true)',
    lost: 'a böngésző lapja akkor is azt mondaná, hogy a szünet után zárva, ha nyitva marad',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'LimitLogic.closesAfterPause(site, st.usage, st.sharedToday, st.bursts[site.id])',
    lost: 'az Android akkor is azt mondaná, hogy „újra zárva”, ha a szünet után nyitva marad',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'LimitLogic.closesAfterPause($0, UsageStats.State(), shared)',
    lost: 'az iPhone akkor is ütemezné a „mindjárt újra zárva” szót, ha a szünet után nyitva marad',
  },
  // A KERET ELŐJELZÉSE SZÜNET ALATT HALLGAT: a kifizetett szünet a keretet is
  // legyőzi, a keret fogyása akkor nem zárás (arról a szünet vége szól).
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'paused: s.pauseUntil !== null && s.pauseUntil > nowForBurst,',
    lost: 'a gép szünet alatt is azt mondaná, hogy fogy a keret — pedig akkor nem zár',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'paused = site.pauseUntil != null && site.pauseUntil > now,',
    lost: 'az Android szünet alatt is azt mondaná, hogy fogy a keret — pedig akkor nem zár',
  },

  // A HETI ABLAK MENETE ELŐTT TÍZ PERCCEL szól mindhárom app — a zárlat-ablak
  // előjelzésének tükre. A döntés a magé (`windowRunStartingSoon`, a
  // fixtúrában is); ezek a tűk azt őrzik, hogy a döntésből szó is legyen.
  {
    file: 'desktop/src/helper/server.ts',
    needle: 'windowRunStartingSoon(state.focusPacks ?? [], state.focusRun, state.focusLog, now)',
    lost: 'a segéd nem mondaná meg a felületnek, hogy mindjárt indul a heti ablak menete',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'showFocusWindowSoonNotice(status!.focusWindowSoon, nowForBurst);',
    lost: 'a gép nem szólna előre, mielőtt a heti ablak menete elindul',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'val focusSoon = Focus.windowRunStartingSoon(st.focusPacks, run, st.focusLog, now)',
    lost: 'az Android nem nézné, mindjárt indul-e a heti ablak menete',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'runCatching { notifyFocusWindowSoon(focusSoon, now) }',
    lost: 'az Android nem szólna előre, mielőtt a heti ablak menete elindul',
  },
  {
    file: 'ios/App/WindowReminders.swift',
    needle: 'let plan = lockPlan + Focus.windowReminderPlan(packs, used: lockPlan.count)',
    lost: 'az iPhone nem ütemezné a heti ablak menete előtti értesítést',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'WindowReminders.reschedule(windows, packs: packs)',
    lost: 'az iPhone nem követné a csomagok ablakait az emlékeztetőkkel',
  },

  // A DRÓTON JÖTT ABSZURD IDŐ NEM ÁLLÍTHATJA LE AZ IPHONE-APPOT. A Swift
  // `Int(_:)` a tartományon kívüli értéken összeomlik; a zárlat vége
  // magasvízjelként terjed, tehát egy hibás eszköz egyetlen értéke minden
  // indításkor elvinné az appot. A formázók a telítő `clampedInt`-en át alakítanak.
  {
    file: 'ios/Shared/Lockdown.swift',
    needle: 'let total = max(0, clampedInt((ms / 1000).rounded(.up)))',
    lost: 'egy abszurd zárlat-vég a szinkronról leállítaná az iPhone-appot',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'let total = max(0, clampedInt(ceil(ms / 1000)))',
    lost: 'egy abszurd törlési idő a szinkronról leállítaná az iPhone-appot',
  },
  {
    file: 'ios/Shared/UsageStats.swift',
    needle: 'let s = clampedInt(max(0, seconds.rounded()))',
    lost: 'egy másik eszköz abszurd mérése (vagy a napló egy abszurd menete) leállítaná az iPhone-appot a statisztikán és a szinkron kártyáján',
  },

  // A NAPI KERET VÉGE ELŐRE: a mag megvan (gép, Android, tesztekkel) — ezek a
  // tűk azt őrzik, hogy szól is valaki, mielőtt a keret betelik.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'const limits = stepLimitNotices(',
    lost: 'a gép nem szólna előre, mielőtt a napi keret betelik',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/vpn/BreakerVpnService.kt',
    needle: 'runCatching { maybeLimitSoonNotice() }',
    lost: 'az Android nem szólna előre, mielőtt a napi keret betelik',
  },

  // A BÖNGÉSZŐ LAPJA IS ELŐRE SZÓL: az app leadja a közelgő zárásokat, a háttér
  // az újranézés válaszába teszi, a lap sávot tesz ki. Ha egy láncszem kiesik,
  // semmi nem hasal el — a lap egyszerűen némán fut a tiltó lapra, mint eddig.
  {
    file: 'desktop/src/main/rules-bridge.ts',
    needle: "deps.getSoon ? deps.getSoon() : Promise.resolve([]),",
    lost: 'a híd nem adná le a közelgő zárásokat a bővítménynek',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "push({ kind: 'pause', at: site.pauseUntil });",
    lost: 'az app nem mondaná meg a bővítménynek, mikor ér véget egy szünet',
  },
  {
    file: 'extension/app-link.js',
    needle: 'const soon = cleanSoon(body?.soon);',
    lost: 'a bővítmény nem tárolná a közelgő zárásokat',
  },
  {
    file: 'extension/background.js',
    needle: 'soonestClose(await loadLink(), hostOf(url), Date.now())',
    lost: 'az újranézés válasza nem vinné a lapnak a közelgő zárást',
  },
  {
    file: 'extension/background.js',
    needle: 'const a = closingSoonFor(link, host, now);',
    lost: 'az app jelzett zárásai (szünet, menetrend, keret) kimaradnának a sávból',
  },
  {
    file: 'extension/content.js',
    needle: 'showSoonBanner(r.soon);',
    lost: 'a lap nem tenné ki a zárás előtti sávot',
  },
  // Az ADAG is szól előre: az app leadja a hátralévő aktív másodperceket, a
  // bővítmény a sávban kimondja (a szünet hosszával).
  {
    file: 'desktop/src/main/main.ts',
    needle: "push({ kind: 'burst', left: burstLeft, of: rule.burstSeconds, cool: rule.cooldownSeconds });",
    lost: 'az app nem mondaná meg a bővítménynek, mikor telik be egy adag — a lap figyelmeztetés nélkül zárulna',
  },
  {
    file: 'extension/app-link.js',
    needle: "} else if (e.kind === 'burst' && Number.isFinite(e.left) && e.left > 0",
    lost: 'a bővítmény eldobná az adag jelét, és a sáv nem szólna',
  },
  // A bezárás a ZÁRÁSRA szól, nem a fajtára: a × a sávon MOST álló zárást
  // jegyzi, és ha a háttér már nem mond semmit, a bezárás elévül — különben
  // egy bezárt keret-sáv után a lap élete végéig nem jönne több.
  {
    file: 'extension/content.js',
    needle: 'soonDismissed = soonShown;',
    lost: 'a × a sáv születésekori fajtáját jegyezné — ha közben másik zárás állt rajta, az visszajönne',
  },
  {
    file: 'extension/content.js',
    needle: 'if (soonDismissed === key) return hideSoonBanner();',
    lost: 'egy bezárt zárás mellett a másik fajta sávja elavult szöveggel ott maradna',
  },
  {
    file: 'extension/background.js',
    needle: 'const b = focusStartingSoonFor(link, host, now);',
    lost: 'a lap nem szólna a heti ablakos munkamenet indulása előtt',
  },
  // AZ INDÍTÁSI FÜSTPRÓBA (src/main/smoke.ts). A próba csak akkor ér valamit,
  // ha a fő ablakot nézi, ha a becsomagolt appon nem keres frissítést, és ha
  // a CI meg a kiadás tényleg futtatja — különben egy el sem induló build
  // ugyanúgy kimehetne, mint előtte.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'if (SMOKE) watchSmoke(win);',
    lost: 'a füstpróba nem nézné a felületet: csak a fő folyamat feléledését látná',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: 'initUpdater({ checks: !SMOKE });',
    lost: 'a füstpróba a becsomagolt appon frissítést keresne, és egy talált verziót letöltene',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'xvfb-run -a npx electron . --smoke-test --no-sandbox',
    lost: 'a CI nem nézné, hogy az Electron-app egyáltalán feláll-e',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'npx electron . --smoke-test\n',
    lost: 'a Windows-only indulási utat (tálca) semmi nem futtatná a kiadás előtt',
  },
  {
    file: '.github/workflows/release.yml',
    needle: 'run: bash scripts/smoke-packaged.sh',
    lost: 'egy el sem induló becsomagolt app kimehetne kiadásként — és az automatikus frissítéssel minden gépre',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'run: bash scripts/smoke-packaged.sh',
    lost: 'a becsomagolt app indulása csak a kiadás napján derülne ki, nem a pushnál',
  },
  // A MACOS RENDSZERKÖVETELMÉNYE. Az Electron időnként feljebb emeli a
  // legrégebbi macOS-t; a régi frissítő az ott el nem induló verziót is
  // felrakná, és a régi példányt az indítás előtt törli. A `darwinNN` nevű
  // csomagot csak az nézi meg, aki tudja, mit jelent — és régebbi gépen nem
  // tölt le semmit, hanem kimondja.
  {
    file: 'desktop/src/main/mac-updater.ts',
    needle: 'pickMacUpdate(assets, process.arch, systemVersion)',
    lost: 'a régebbi macOS-re is letöltené és felrakná az ott el nem induló verziót',
  },
  {
    file: 'desktop/src/main/mac-updater.ts',
    needle: 'systemVersion = process.getSystemVersion()',
    lost: 'a gép valódi rendszerverziója helyett üres szöveggel döntene — és így soha nem frissítene',
  },
  {
    file: 'desktop/src/main/updater.ts',
    needle: 'osTooOld: update ? update.tooOld : undefined',
    lost: 'a felület nem tudná meg, miért nincs frissítés ezen a Macen',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: 'macTooOldText(s.osTooOld)',
    lost: 'a fiók-panel nem mondaná ki, hogy a következő verzió ezen a Macen már nem fut',
  },
  {
    file: 'website/download.js',
    needle: '/-darwin\\d+\\.zip$/.test(n)',
    lost: 'a letöltőoldal az automatikus frissítés csomagját kézi letöltésként kínálná',
  },
  {
    file: 'desktop/scripts/smoke-packaged.sh',
    needle: 'BREAKER_SMOKE_OUT="$out" "$exe" --smoke-test',
    lost: 'a becsomagolt app füstpróbája le sem futna, csak a csomag meglétét nézné',
  },
  // A KIKAPCSOLT ÉRTESÍTÉS A TELEFONON. A gép csak utólag tudja meg, ha a
  // rendszer egy értesítést visszautasít; a telefon előre: a rendszer
  // megmondja. Ha a kérdés vagy a kártya kiesik, a szünet vége, a betelő keret
  // és a heti ablak előjelzése némán elmaradna — és semmi nem hasalna el tőle.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'NotificationAccess.enabled(context)',
    lost: 'Androidon kikapcsolt értesítéseknél a szünet vége, a betelő keret és a heti '
      + 'ablak előjelzése némán elmaradna',
  },
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'NotificationAccess.settingsIntent(context)',
    lost: 'a kártya kimondaná, de nem vinne el a kapcsolóig',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'if notificationsDenied { notificationsSection }',
    lost: 'iPhone-on kikapcsolt értesítéseknél a szünet vége és a heti ablak előjelzése '
      + 'némán elmaradna',
  },
  {
    file: 'ios/App/ContentView.swift',
    needle: 'notificationsCheckedAt = now\n                refreshNotificationAccess()',
    lost: 'a kártya sosem jelenne meg: senki nem kérdezné a rendszert',
  },
  // WINDOWSON AZ ÉRTESÍTÉS AZONOSÍTÓJA. Az Electron magától
  // „electron.app.Breaker”-t mondana; a telepítő parancsikonja az appId-t
  // viseli. Ha a kettő elválik, a Windows nem köti az értesítést a telepített
  // apphoz — és semmi nem hasal el tőle.
  // A PLAY-CSOMAG NEM FRISSÍTI MAGÁT. A közvetlen letöltésű APK a GitHubról
  // frissül; a Play-ből telepített app csak a Play-en át — a telepítési
  // engedély a Play-ben önfrissítésre nem adható. Ha az íz-elválasztás bármelyik
  // szeme kiesik, semmi nem hasal el — csak a Play utasítja el a csomagot.
  {
    file: 'android/app/src/main/java/hu/breaker/app/ui/AppUi.kt',
    needle: 'if (BuildConfig.SELF_UPDATE) update = UpdateChecker.check()',
    lost: 'a Play-ből telepített app is a GitHubról akarná frissíteni magát',
  },
  {
    file: 'android/app/build.gradle.kts',
    needle: 'buildConfigField("boolean", "SELF_UPDATE", "false")',
    lost: 'a Play-íz is bekapcsolt önfrissítővel épülne',
  },
  {
    file: 'android/app/src/play/AndroidManifest.xml',
    needle: 'android:name="android.permission.REQUEST_INSTALL_PACKAGES"\n        tools:node="remove"',
    lost: 'a Play-csomag telepítési engedélyt kérne — a Play ezt önfrissítésre nem adja',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'bash ../scripts/check-play-bundle.sh',
    lost: 'a Play-csomag manifestjét a push nem nézné meg, csak a kiadás',
  },
  {
    file: '.github/workflows/release.yml',
    needle: 'run: bash ../scripts/check-play-bundle.sh',
    lost: 'a kiadás telepítési engedélyt kérő Play-csomagot is feltöltene',
  },
  // AZ ŐR (#149). A segéd az app binárisán fut: ha az appot törlik, a hosts-
  // blokk befagyott volna abban az állapotban, ahogy épp állt — ami szünetben
  // volt, nyitva marad, a menetrend és a keret nem zár többé. Ingyenes lazítás,
  // egy Kukába húzással. Az őr ilyenkor a szigorú blokkot tartja; ha bármelyik
  // szeme kiesik, semmi nem hasal el — csak a törlés megint lazít.
  {
    file: 'desktop/src/helper/index.ts',
    needle: '    writeStrictBlock(state, Date.now(), log);\n    try {\n      applyBlocklist(state, Date.now());',
    lost: 'a szigorú blokk nem követné a lista változását — az app törlése után egy régi lista tiltana',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: 'writeStrictBlock(state, Date.now(), log);\n        applyBlocklist(state, Date.now());',
    lost: 'egy eltűnt szigorú blokkot a segéd körei nem írnák vissza',
  },
  {
    file: 'desktop/src/helper/index.ts',
    needle: '  setupGuard(log);',
    lost: 'az őr nem települne: az app törlése megint befagyasztaná a tiltást',
  },
  // A kód-figyelő csak naplóz: egy kilépés után a launchd (vagy az őr) azt
  // indítaná újra rendszerjoggal, ami épp az app mappájában van. Hogy a segéd
  // sehol nem lép ki, azt a guard-helper teszt nézi.
  {
    file: 'desktop/src/helper/index.ts',
    needle: "      if (verdict === 'changed' || verdict === 'gone') {\n        watch.base = mark;",
    lost: 'a segéd naplója percenként ismételné, hogy az app frissült vagy eltűnt — vagy kilépne, és egy fájlművelet cserélné a rendszerjoggal futó kódot',
  },
  // Az őr csak szigorít: a hosts mostani blokkjának tiltó sorai is maradnak
  // (unió). Nélküle egy elavult szigorú blokk egy épp tiltott nevet kivenne.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: 'sort -u "$WORK/s" "$WORK/h"',
    lost: 'macOS-en az őr egy elavult szigorú blokkal kivenne egy épp tiltott nevet',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'    $cur.Add($l)',\n    '    if ($l -cmatch $BlockRe) { [void]$set.Add($l) }',",
    lost: 'Windowson az őr egy elavult szigorú blokkal kivenne egy épp tiltott nevet',
  },
  // Egy félbemaradt írás (záró nélküli nyitó jelölő) után álló saját sorokat
  // (például a Docker bejegyzéseit) az őr nem törölheti: csak a tiltó sorok és
  // a mi megjegyzésünk kerül a blokkba.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: `'grep -Ev -- "$BLOCK|^# Breaker:" "$WORK/ur" >> "$WORK/out0"; [ $? -le 1 ] || exit 0',`,
    lost: 'macOS-en az őr kitörölné a félbemaradt blokk utáni saját hosts-sorokat',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "-and -not $l.StartsWith('# Breaker:', [StringComparison]::Ordinal)) { $tail.Add($l) }\",\n    '  }',\n    '  while ($out.Count -gt 0 -and $out[$out.Count - 1].Length -eq 0) { $out.RemoveAt($out.Count - 1) }',\n    '  foreach ($l in $tail) { $out.Add($l) }',",
    lost: 'Windowson az őr kitörölné a félbemaradt blokk utáni saját hosts-sorokat',
  },
  // Az őr a hosts fájlt egy cserével írja: egy betelt lemez vagy egy leállítás
  // sem hagyhat félig írt fájlt (abból az IPv6-sorok vesznek el elsőként).
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: 'chmod 644 "$TMPH" && mv -f "$TMPH" "$HOSTS"',
    lost: 'macOS-en az őr helyben írná a hosts fájlt — egy betelt lemezen csonka blokk maradna',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'      try { [IO.File]::Replace($tmp, $hostsFile, [NullString]::Value) }',",
    lost: 'Windowson az őr helyben írná a hosts fájlt — egy betelt lemezen csonka blokk maradna',
  },
  // Windowson a segéd SYSTEM-ként az app exe-jét futtatja: csak a Program Files
  // alól telepítjük, az őr máshonnan nem indítja, és az app tartósan kéri az
  // áttelepítést (egy már máshonnan futó segédnél a gombot senki nem nyomja).
  {
    file: 'desktop/src/main/install.ts',
    needle: 'const problem = windowsInstallLocationProblem(process.execPath, process.env);\n  if (problem) throw new Error(problem);',
    lost: 'Windowson egy sima felhasználó által írható mappából telepítenénk a SYSTEM-segédet',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "\"    if ($s1.state -eq 'Ready' -and -not (Exe-Trusted $s1.exe)) {\",",
    lost: 'a Windows-őr egy Program Files-on kívüli (kicserélhető) exe-t indítana SYSTEM-ként',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "(process.platform === 'win32' && app.isPackaged && !windowsExeTrusted(process.execPath, process.env)",
    lost: 'a Program Files-on kívül telepített Windows-appban senki nem mondaná ki, hogy a védelme megkerülhető',
  },
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "$('installLocationBanner').classList.remove('hidden');",
    lost: 'a telepítési hely sávja sosem jelenne meg',
  },
  {
    file: 'desktop/src/main/preload.ts',
    needle: "installLocation: () => ipcRenderer.invoke('breaker:install-location'),",
    lost: 'a telepítési hely sávja a hídon át sosem kapna választ',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "ipcMain.handle('breaker:install-location', () =>",
    lost: 'a telepítési hely kérdésére a főfolyamat nem felelne',
  },
  // A „Háttérszolgáltatás frissítése” hibája külön, felolvasott elembe megy —
  // a sáv szövegét a következő frissítés újraírná.
  {
    file: 'desktop/src/renderer/renderer.ts',
    needle: "err.textContent = r.ok ? '' : `A frissítés nem sikerült: ${r.error}`;",
    lost: 'a háttérszolgáltatás frissítésének hibája egy pillanat alatt eltűnne',
  },
  // Közvetlenül írás előtt újranéz: ha közben a segéd elindult, az őr nem ír —
  // különben a kettő felváltva írná a hosts fájlt.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'  $now = (Get-State).s',\n    \"  if (-not ($now -eq 'gone' -or ($now -eq 'present' -and $why -eq 'dead'))) { return }\",",
    lost: 'Windowson az őr egy épp elinduló segéddel felváltva írná a hosts fájlt',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'# Közvetlenül írás előtt még egyszer: ha közben a segéd elindult, nem írunk.',\n    'still || exit 0',",
    lost: 'macOS-en az őr egy épp elinduló segéddel felváltva írná a hosts fájlt',
  },
  // Ha a csere nem megy (egy program nyitva tartja a hosts fájlt), helyben ír —
  // különben az őr ilyenkor soha nem írna; és ideiglenes fájl nem marad.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'      catch {',\n    '        Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue',\n    '        [IO.File]::WriteAllBytes($hostsFile, $bytes)',",
    lost: 'Windowson egy a hosts fájlt nyitva tartó program mellett az őr sosem írna',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'  } finally {',\n    '    if ([IO.File]::Exists($tmp)) { Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue }',",
    lost: 'Windowson egy félbemaradt írás ideiglenes fájlja a hosts mellett maradna',
  },
  // A nem induló segéd: az app a helyén, a segéd mégsem fut — enélkül egy
  // félig törölt app (vagy egy elrontott app.asar) ugyanúgy befagyasztaná a
  // tiltást, mint a törlés.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'    WHY=dead',",
    lost: 'macOS-en a helyén lévő, de el nem induló segéd mellett a tiltás befagyna',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'    if ($deadFor -ge $deadAfter -and -not ((Installing) -and $deadFor -lt $installCap)) {',\n    \"      try { Apply-Strict 'dead' } catch { Log (\" + msg('hiba: ') + ' + $_.Exception.Message) }',\n    '    }',",
    lost: 'Windowson a helyén lévő, de el nem induló segéd mellett a tiltás befagyna (vagy egy írási hiba az indítást is elvinné)',
  },
  // Windowson az őr a segéd állapotmappájába nem ír: ha azt valaki törli, egy
  // sima felhasználó újra létrehozhatja, és egy SYSTEM-írást máshova irányíthat.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: '`$goneMark = Join-Path $guardDir \'${GUARD_GONE_FILE}\'`',
    lost: 'a Windows-őr a sima felhasználó által újra létrehozható mappába írna, SYSTEM-ként',
  },
  // A feladat nem fájlként futtatja az őrt: egy „csak aláírt szkript”
  // csoportházirend azt csendben letiltaná.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: '-EncodedCommand ${encodePowerShell(windowsGuardLoader(guardPath))}',
    lost: 'egy csoportházirend mellett a Windows-őr csendben sosem futna',
  },
  {
    file: 'desktop/src/shared/protocol.ts',
    needle: "export const HELPER_VERSION = '0.7.0';",
    lost: 'frissítés után a régi segéd (őr nélkül) futna tovább, és az app nem szólna',
  },
  {
    file: 'desktop/src/helper/guard.ts',
    needle: "ensureUninstallCopy();\n      if (process.platform === 'darwin') await ensureGuardMac();",
    lost: 'a szigorú blokk magyarázata egy nem létező eltávolítóra mutatna',
  },
  {
    file: 'desktop/scripts/copy-static.js',
    needle: "for (const f of ['uninstall-macos.sh', 'uninstall-windows.ps1'])",
    lost: 'az eltávolító nem kerülne a csomagba — a segéd nem tudna másolatot tenni belőle',
  },
  {
    file: 'desktop/scripts/uninstall-macos.sh',
    needle: 'launchctl bootout system/hu.breaker.guard',
    lost: 'a teljes eltávolítás után az őr a hosts-blokkot visszaírná, örökre',
  },
  {
    file: 'desktop/scripts/uninstall-windows.ps1',
    needle: 'schtasks /Delete /F /TN "BreakerGuard"',
    lost: 'a teljes eltávolítás után az őr a hosts-blokkot visszaírná, örökre',
  },
  {
    file: 'desktop/src/main/install.ts',
    needle: 'const problem = macInstallLocationProblem(process.execPath);',
    lost: 'lemezképről telepített segéd a leválasztáskor megállna, és ott az őr sem lép közbe',
  },
  // A SYSTEM-KÉNT FUTÓ SEGÉD SEMMIT NEM A PATH-BÓL INDÍT. Egy név szerinti
  // `ipconfig` vagy `reg` a munkakönyvtárból vagy a PATH-ból jön — ami oda
  // kerül, rendszerjoggal futna. Semmi nem hasalna el tőle.
  {
    file: 'desktop/src/helper/hosts.ts',
    needle: "await run(system32('ipconfig.exe'), ['/flushdns']);",
    lost: 'a SYSTEM-ként futó segéd az ipconfig-ot a PATH-ból indítaná',
  },
  {
    file: 'desktop/src/helper/doh-policy.ts',
    needle: "cmd: system32('reg.exe')",
    lost: 'a SYSTEM-ként futó segéd a reg-et a PATH-ból indítaná',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "if (process.platform === 'win32') app.setAppUserModelId(APP_ID);",
    lost: 'Windowson az értesítések nem a telepített Breakerhez tartoznának: se név, se ikon, '
      + 'és a Gépház listáján sem „Breaker” néven állnának',
  },
  // #151: A SEGÉD CSOMAGJA. A védett futtatókörnyezet (macOS) ebből települ, és
  // ebből frissül csendben. Ha a build nem írja, vagy a Mac-csomagba nem kerül
  // be, semmi nem hasal el — csak a segéd marad az app-csomagban.
  {
    file: 'desktop/package.json',
    needle: 'node scripts/check-esm-specifiers.js && node scripts/pack-helper-payload.js"',
    lost: 'a build nem írná meg a segéd csomagját — a védett futtatókörnyezet nem tudna települni',
  },
  {
    file: 'desktop/package.json',
    needle: '"dist": "npm run build && node scripts/sign-helper-manifest.js && electron-builder"',
    lost: 'a kiadott csomag leírója aláíratlan maradna — a telepített segédek csak jelszóval frissülnének',
  },
  {
    file: 'desktop/electron-builder.yml',
    needle: '  extraResources:\n    - from: dist-payload/helper\n      to: helper',
    lost: 'a Mac-csomagban nem lenne ott a segéd csomagja',
  },
  // Rootként csak a Node beépített moduljai: egy npm-függőség a segéd
  // zárlatában a függőség teljes ellátási láncának rendszerjogot adna.
  {
    file: 'desktop/scripts/pack-helper-payload.js',
    needle: "} else if (!isBuiltin(spec)) {\n        throw new PackError(",
    lost: 'egy npm-függőség észrevétlenül rootként futna a védett futtatókörnyezetben',
  },
  {
    file: 'desktop/scripts/pack-helper-payload.js',
    needle: 'parseManifest(manifestBytes);',
    lost: 'a build olyan leírót is kiírhatna, amit a segéd elutasít — a csendes frissítés sosem menne át',
  },
  // #151: az őr a védett futtatókörnyezetet csak megbízható állapotban indítja
  // újra, és egy félbemaradt csendes frissítést visszaállít.
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'    if [ \"$LAYOUT\" = root ] && ! rt_trusted; then',",
    lost: 'az őr egy megbízhatatlan futtatókörnyezetet is újraindítana, rootként',
  },
  {
    file: 'desktop/src/shared/guard-script.ts',
    needle: "'if [ \"$LAYOUT\" = root ] && [ \"$S\" != alive ]; then',\n    '  pending_rollback',",
    lost: 'egy el nem induló csendesen frissített segéd után nem állna vissza az előzőre — csak a szigorú blokk jönne',
  },
  // #151: a csendes frissítés csak aláírt, újabb, el nem bukott csomagot vesz
  // át — és a .pending előbb íródik, mint a link átáll (az őr ebből áll vissza).
  {
    file: 'desktop/src/helper/update.ts',
    needle: "manifest = verifyManifest(\n        fs.readFileSync(path.join(inDir, 'manifest.json')),",
    lost: 'a segéd aláíratlan csomagot is átvenne — egy fájlművelet az app mappájában rendszerjogot adna',
  },
  {
    file: 'desktop/src/helper/update.ts',
    needle: 'if (!isNewer(manifest.appVersion, d.ownAppVersion)) {',
    lost: 'egy régebbi, ismert hibájú aláírt csomag visszahozható volna',
  },
  {
    file: 'desktop/src/helper/update.ts',
    needle: "if (badPayloads(d.root).has(payload.sha)) return { ok: false, error: 'bad' };",
    lost: 'egy el nem induló csomagot a segéd újra és újra átvenne',
  },
  {
    file: 'desktop/src/helper/update.ts',
    needle: "fs.writeFileSync(path.join(d.root, '.pending'), `${id}\\n${d.ownId}\\n`, { mode: 0o600 });\n      const tmp = path.join(d.root, '.current.new');",
    lost: 'egy el nem induló frissítés után az őrnek nem volna mire visszaállnia',
  },
  {
    file: 'desktop/src/helper/server.ts',
    needle: "case 'helper_update_offer': {",
    lost: 'a felület ajánlata sosem jutna el a segédig — a segéd csak jelszóval frissülne',
  },
  {
    file: 'desktop/scripts/sign-helper-manifest.js',
    needle: "if (!crypto.verify(null, bytes, pub, Buffer.from(sig, 'base64'))) throw new SignError('az aláírás nem ellenőrizhető vissza');",
    lost: 'egy rossz aláírás csak a felhasználók gépén derülne ki',
  },
  {
    file: 'desktop/scripts/sign-helper-manifest.js',
    needle: 'manifest = verifyManifest(bytes, fs.readFileSync(fromSig, \'utf8\'), releaseKeys);',
    lost: 'a Mac-csomagba ellenőrizetlen aláírás kerülne — a segédek a kiadást elutasítanák',
  },
  // #151: AZ APP A VÉDETT FUTTATÓKÖRNYEZETBE TELEPÍT, és felkínálja a saját
  // csomagját. Ha a telepítő a régi parancsot futtatná, semmi nem hasalna el —
  // csak a root segéd megint a felhasználó által írható app-csomagból futna (K1).
  {
    file: 'desktop/src/main/install.ts',
    needle: 'const appleScript = `do shell script ${appleScriptString(macRootCommand(script))}`',
    lost: 'a telepítő nem a védett futtatókörnyezetbe telepítene — a root segéd az app-csomagból futna',
  },
  {
    file: 'desktop/src/main/main.ts',
    needle: "await updateClient!.call('helper_update_offer', { bundle: helperBundleDir(),",
    lost: 'az app sosem kínálná fel a saját csomagját — a segéd minden kiadásnál jelszót kérne',
  },
  // Az ajánlat a saját kapcsolatán: a segéd kapcsolatonként sorban válaszol, és
  // egy frissítés percekig tart — a felület kérései mögötte tíz másodperc után
  // elbuknának, és a felület „nincs telepítve” kártyát mutatna.
  {
    file: 'desktop/src/main/main.ts',
    needle: 'const updateClient = ownBuild ? new HelperClient({ timeoutMs: 20 * 60_000 }) : null;',
    lost: 'egy csendes frissítés alatt a felület azt hinné, nincs védelem, és fölöslegesen jelszót kérne',
  },
  {
    file: 'desktop/src/shared/node-download.ts',
    needle: "idle = setTimeout(() => ac.abort(new Error('elakadt')), limits.idleMs);",
    lost: 'egy elakadt letöltés a telepítést és a csendes frissítést is az app újraindításáig fogná',
  },
  // A kiadás: a kulcs csak az aláíró jobban; a Mac-csomag az aláírt leírót
  // csak a bájtra egyező csomag mellé veszi át.
  {
    file: '.github/workflows/release.yml',
    needle: 'run: node desktop/scripts/sign-helper-manifest.js --release "$RUNNER_TEMP/helper"',
    lost: 'a kiadás leírója aláíratlan maradna — a telepített segédek csak jelszóval frissülnének',
  },
  // A kulcs mellett nem fut függőség: az aláíró a lefordított kódot nem tölti
  // be (a kulcslistát a forrásból olvassa), és a kulcsos job nem is fordít.
  {
    file: 'desktop/scripts/sign-helper-manifest.js',
    needle: 'function sign({ dir, release = false, pem, testPubkey, keys } = {}) {\n  const releaseKeys = keys || readReleaseKeys();',
    lost: 'az aláíró a lefordított (függőség írta) kódot töltené be a kiadási kulcs mellett',
  },
  {
    file: '.github/workflows/ci.yml',
    needle: 'cmp "$RUNNER_TEMP/helper-linux/payload.tar" "$RUNNER_TEMP/helper-mac/payload.tar"',
    lost: 'hogy a Linuxon és a macOS-en épített csomag bájtra egyezik-e, csak a kiadás napján derülne ki',
  },
  {
    file: '.github/workflows/release.yml',
    needle: 'node scripts/sign-helper-manifest.js --adopt "$RUNNER_TEMP/helper-manifest"',
    lost: 'a Mac-csomagba nem az aláírt leíró kerülne, vagy egy másik buildé',
  },
  {
    file: '.github/workflows/release.yml',
    needle: '    environment: helper-signing\n',
    lost: 'az aláíró kulcs a környezet védelme (jóváhagyó, ág-szabály) nélkül volna elérhető',
  },
  // A felkínált fájlokat a segéd a felkínáló jogaival olvassa: egy keménylink
  // vagy egy közben kicserélt link sem visz el egy csak root által olvasható fájlhoz.
  {
    file: 'desktop/src/shared/runtime-shell.ts',
    needle: '`  limited ${o.copySeconds} ${o.tools.asUser} "#$READ_AS" /bin/sh -c',
    lost: 'a sima felhasználó a frissítési ajánlattal root-fájlokat olvastathatna be a segéddel',
  },
  {
    file: 'desktop/src/helper/update.ts',
    needle: 'macFetchScript({ bundle: offer.bundle, nodeTar: offer.nodeTar ?? null, readAs: d.readAs }, d.shellOptions)',
    lost: 'a felkínált fájlokat rootként olvasná be',
  },
  // A CI-próba a csendes frissítést a próba saját kulcsával nézi.
  {
    file: '.github/workflows/ci.yml',
    needle: 'PROBE_KEY: ${{ runner.temp }}/probe-key.pem',
    lost: 'a macOS-próba nem tudna aláírt csomagot felkínálni — a csendes frissítés útja próbálatlan maradna',
  },
];

/**
 * Megjegyzések nélküli kód.
 *
 * Mind a négy nyelv (Kotlin, Swift, JS, TS) ugyanazt a két alakot használja.
 * A sztringeket szándékosan nem bántjuk: egy sztringbe írt hívásnév olyan
 * ritka, hogy nem éri meg érte egy fél elemzőt írni — a megjegyzés viszont
 * gyakori, mert minden magyarázat mellette áll.
 */
function stripComments(text) {
  return text
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/^\s*\/\/.*$/gm, '')
    .replace(/\s\/\/.*$/gm, '');
}

/**
 * A `#`-es nyelvek (YAML, shell, PowerShell) megjegyzése. Egy CI-lépést a
 * legkönnyebb úgy kikapcsolni, hogy a sora elé `#` kerül — a tű szövege attól
 * még ott áll, és az ellenőrző zöld maradna, miközben a próba sosem fut. Csak
 * az EGÉSZ soros megjegyzés megy: a sor végi ` #…` egy parancs része is lehet
 * (`$#`, egy idézett „#címke”), és egy kikapcsolt lépés úgyis egész sorokból áll.
 */
function stripHashComments(text) {
  return text.replace(/^\s*#.*$/gm, '');
}

const HASH_COMMENTED = /\.(ya?ml|sh|ps1)$/;

const problems = [];
for (const wire of WIRES) {
  const full = path.join(ROOT, wire.file);
  if (!fs.existsSync(full)) {
    problems.push({ ...wire, why: 'a fájl nincs meg' });
    continue;
  }
  // A MEGJEGYZÉSEKET KI KELL SZEDNI. Az első változat nem tette, és pont
  // ezért nem fogta ki a szándékosan elrontott hívást: a fájl tetején lévő
  // magyarázó megjegyzés is tartalmazta a nevet, tehát az ellenőrző a saját
  // dokumentációt találta meg, nem a kódot. Egy ellenőrző, ami a
  // megjegyzésekre reagál, pont akkor hallgat, amikor szólnia kellene.
  const raw = fs.readFileSync(full, 'utf8');
  const text = HASH_COMMENTED.test(wire.file) ? stripHashComments(raw) : stripComments(raw);
  const uses = text.split(wire.needle).length - 1;
  if (uses === 0) problems.push({ ...wire, why: 'nincs benne hívás' });
}

if (problems.length === 0) {
  console.log(`huzalozás OK (${WIRES.length} döntési pont a helyén)`);
  process.exit(0);
}

console.error('Huzalozatlan döntés — a logika megvan, de senki nem hívja:\n');
for (const p of problems) {
  console.error(`  ${p.file}: ${p.needle} (${p.why})`);
  console.error(`    elveszne: ${p.lost}\n`);
}
console.error('Ez a projekt visszatérő hibafajtája: semmi nem hasal el tőle,');
console.error('az app hibátlannak látszik, a tiltás meg nem történik meg.');
process.exit(1);
