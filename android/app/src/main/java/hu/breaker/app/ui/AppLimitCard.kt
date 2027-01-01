package hu.breaker.app.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import hu.breaker.app.apps.AppLimitAccess
import hu.breaker.app.apps.AppLimitService
import hu.breaker.app.core.AppLimitLogic
import hu.breaker.app.core.AppState
import hu.breaker.app.core.BurstLogic
import hu.breaker.app.core.Referee
import hu.breaker.app.core.TextLogic
import hu.breaker.app.usage.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val APP_USE_CHOICES_MIN = listOf(5, 8, 10, 15, 30)
private val APP_LOCK_CHOICES_MIN = listOf(5, 10, 15, 30, 60)

/**
 * APP-IDŐKORLÁT: ennyi használat után kidob, ennyi ideig nem enged vissza, és a
 * kijelzőre a felhasználó saját mondatát írja, ha adott meg. Más appok is
 * zárulhatnak vele.
 */
@Composable
internal fun AppLimitCard(
    state: AppState, now: Long,
    onOpenChallenge: () -> Unit, onError: (String) -> Unit, onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val running by AppLimitService.running.collectAsState()
    // Az első korlát felvételekor, és minden megnyitáskor: ha a rendszer közben
    // leállította, innen mindig visszaindítható.
    val hasLimits = state.appLimits.isNotEmpty()
    LaunchedEffect(hasLimits) { if (hasLimits) AppLimitService.ensure(context) }
    var picking by remember { mutableStateOf(false) }
    // Amit épp szerkesztünk: csomagnév és név. A szabályt az állapotból olvassuk.
    var editing by remember { mutableStateOf<AppLimitAccess.AppChoice?>(null) }
    // A két engedélyt a rendszertől kérdezzük, pár másodpercenként újra: a
    // beállításokból visszatérve magától frissül.
    val usageOk = remember(now / 2000) { UsageTracker.hasUsageAccess(context) }
    val overlayOk = remember(now / 2000) { AppLimitAccess.canShowOverlay(context) }

    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("App-időkorlát")
            Text(
                "Egy telefonos app — például egy játék — ennyi használat után kidob, és ennyi ideig nem " +
                    "enged vissza. Más appokat is zárhat magával, és ha akarod, a saját mondatodat írja ki. " +
                    "Felvenni és szigorítani azonnal megy; lazítani vagy levenni próbatétel. Másik VPN " +
                    "mellett is működik.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (state.appLimits.isNotEmpty()) MissingAccess(context, usageOk, overlayOk, running)
            state.appLimits.forEach { limit ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AppLimitRow(
                    limit, state, now,
                    onEdit = { editing = AppLimitAccess.AppChoice(limit.packageName, limit.label) },
                    onRemove = {
                        try {
                            if (!Referee.removeAppLimit(limit.packageName, System.currentTimeMillis()).applied) onOpenChallenge()
                        } catch (e: Referee.RefereeException) {
                            onError(e.message ?: "Ismeretlen hiba")
                        }
                    },
                )
            }
            if (state.appLimits.size < AppLimitLogic.MAX_LIMITS) {
                Button(onClick = { picking = true }) { Text("App hozzáadása") }
            }
            Text(
                "Őszinte korlát: ez nem rendszerzár. Pár másodperc késéssel dob ki, és a rendszer " +
                    "beállításaiban az engedélye visszavonható. Csak ezen a telefonon él, a többi " +
                    "eszközödre nem megy át.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (picking) {
        AppPickerDialog(
            taken = state.appLimits.map { it.packageName }.toSet(),
            onDismiss = { picking = false },
            onPick = { picking = false; editing = it },
        )
    }
    editing?.let { app ->
        AppLimitDialog(
            app = app,
            current = state.appLimits.find { it.packageName == app.packageName },
            others = state.appLimits.filter { it.packageName != app.packageName }
                .map { AppLimitLogic.AppRef(it.packageName, it.label) },
            onDismiss = { editing = null },
            onSaved = { editing = null; onSaved() },
            onChallenge = { editing = null; onOpenChallenge() },
        )
    }
}

/** Ami nélkül a korlát nem dob ki senkit — kimondva, a gombbal, ami odavisz. */
@Composable
private fun MissingAccess(context: Context, usageOk: Boolean, overlayOk: Boolean, running: Boolean) {
    if (usageOk && overlayOk && running) return
    Text(
        "Most nem dob ki: hiányzik hozzá valami.",
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error,
    )
    if (!running) {
        Text("Az időkorlát háttérszolgáltatása nem fut.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { AppLimitService.ensure(context) }) { Text("Elindítás") }
    }
    if (!usageOk) {
        Text("Használati hozzáférés: ebből látja a Breaker, melyik app van elöl.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { context.startActivity(UsageTracker.usageAccessIntent()) }) {
            Text("Használati hozzáférés megadása")
        }
    }
    if (!overlayOk) {
        Text(
            "Megjelenítés más alkalmazások felett: e nélkül a mondatod nem írható a játék fölé, és a " +
                "rendszer a kidobást sem engedi.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = { context.startActivity(AppLimitAccess.overlaySettingsIntent(context)) }) {
            Text("Megjelenítés engedélyezése")
        }
    }
    if (!usageOk || !overlayOk) {
        Text(
            "Ha a kapcsoló szürke: Beállítások → Alkalmazások → Breaker → a jobb felső három pont → " +
                "Korlátozott beállítások engedélyezése, aztán próbáld újra.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLimitRow(
    limit: AppLimitLogic.AppLimit, state: AppState, now: Long, onEdit: () -> Unit, onRemove: () -> Unit,
) {
    val lock = AppLimitLogic.lockOn(limit.packageName, state.appLimits, state.appCounters, now)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(limit.label, fontWeight = FontWeight.Bold)
        Text(
            "${limit.rule.burstSeconds / 60} perc használat után ${limit.rule.cooldownSeconds / 60} perc szünet",
            style = MaterialTheme.typography.bodySmall,
        )
        if (limit.alsoLocks.isNotEmpty()) {
            Text("Vele zárul: ${limit.alsoLocks.joinToString { it.label }}", style = MaterialTheme.typography.bodySmall)
        }
        if (lock != null) {
            Text(
                "Szünet: még ${AppLimitLogic.countdown(lock.until - now)}" +
                    if (lock.source.packageName != limit.packageName) " (${lock.source.label} ideje telt le)" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
            )
        }
        if (limit.message.isNotEmpty()) {
            Text("„${limit.message}”", style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onEdit) { Text("Módosítás…") }
            TextButton(onClick = onRemove) { Text("Levétel…") }
        }
    }
}

/** A telepített appok; null, amíg töltődik. */
@Composable
private fun rememberInstalledApps(): List<AppLimitAccess.AppChoice>? {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppLimitAccess.AppChoice>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            runCatching { AppLimitAccess.launchableApps(context) }.getOrDefault(emptyList())
        }
    }
    return apps
}

@Composable
private fun AppPickerDialog(taken: Set<String>, onDismiss: () -> Unit, onPick: (AppLimitAccess.AppChoice) -> Unit) {
    val apps = rememberInstalledApps()
    var query by remember { mutableStateOf("") }
    val shown = (apps ?: emptyList()).filter {
        it.packageName !in taken && it.label.contains(query.trim(), ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Melyik app?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Keresés, pl. Retro Bowl") }, modifier = Modifier.fillMaxWidth(),
                )
                if (apps == null) {
                    Text("Betöltés…", style = MaterialTheme.typography.bodySmall)
                } else if (shown.isEmpty()) {
                    Text("Nincs ilyen app a listán.", style = MaterialTheme.typography.bodySmall)
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { it.packageName }) { app ->
                        Text(
                            app.label,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(app) }.padding(vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

/**
 * Mely appok záruljanak együtt ezzel. Elöl a már korlátozottak állnak, mert
 * leggyakrabban azok kellenek; de bármelyik telepített app választható, saját
 * korlát nélkül is.
 */
@Composable
private fun AlsoLocksDialog(
    app: AppLimitAccess.AppChoice, chosen: List<AppLimitLogic.AppRef>, others: List<AppLimitLogic.AppRef>,
    onDismiss: () -> Unit, onDone: (List<AppLimitLogic.AppRef>) -> Unit,
) {
    val apps = rememberInstalledApps()
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(chosen) }
    // A kiválasztott, de azóta letörölt app is a listán marad: levenni így is lehessen.
    val all = (others + chosen + (apps ?: emptyList()).map { AppLimitLogic.AppRef(it.packageName, it.label) })
        .distinctBy { it.packageName }
        .filter { it.packageName != app.packageName && it.label.contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mi záruljon vele?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Ha letelik az időd itt: ${app.label}, a szünet végéig ezek sem nyílnak meg.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (others.any { o -> picked.none { it.packageName == o.packageName } }) {
                    OutlinedButton(onClick = { picked = (picked + others).distinctBy { it.packageName } }) {
                        Text("Az összes korlátozott app")
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Keresés") }, modifier = Modifier.fillMaxWidth(),
                )
                if (apps == null) Text("Betöltés…", style = MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(all, key = { it.packageName }) { ref ->
                        val on = picked.any { it.packageName == ref.packageName }
                        Row(
                            Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox) { want ->
                                picked = if (want) picked + ref else picked.filter { it.packageName != ref.packageName }
                            }.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Text(ref.label)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(picked) }) { Text("Kész") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
}

@Composable
private fun AppLimitDialog(
    app: AppLimitAccess.AppChoice, current: AppLimitLogic.AppLimit?, others: List<AppLimitLogic.AppRef>,
    onDismiss: () -> Unit, onSaved: () -> Unit, onChallenge: () -> Unit,
) {
    var alsoLocks by remember { mutableStateOf(current?.alsoLocks ?: emptyList()) }
    var pickingAlso by remember { mutableStateOf(false) }
    var useMin by remember { mutableStateOf(current?.rule?.burstSeconds?.let { (it / 60).toInt() }) }
    var lockMin by remember { mutableStateOf(current?.rule?.cooldownSeconds?.let { (it / 60).toInt() }) }
    var message by remember { mutableStateOf(current?.message ?: "") }
    // A hiba ITT áll, nem a dialógus bezárása után: a beírt mondat ne vesszen el.
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Időkorlát: ${app.label}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ennyi használat után dobjon ki…", style = MaterialTheme.typography.labelMedium)
                MinuteChoices(APP_USE_CHOICES_MIN, useMin) { useMin = it }
                MinuteField(
                    value = useMin, max = BurstLogic.MAX_BURST_MINUTES,
                    label = "vagy saját érték (perc)", onValue = { useMin = it },
                )
                Text("…és ennyi ideig ne engedjen vissza:", style = MaterialTheme.typography.labelMedium)
                MinuteChoices(APP_LOCK_CHOICES_MIN, lockMin) { lockMin = it }
                MinuteField(
                    value = lockMin, max = BurstLogic.MAX_COOLDOWN_MINUTES,
                    label = "vagy saját érték (perc)", onValue = { lockMin = it },
                )
                Text("Mi záruljon vele? (nem kötelező)", style = MaterialTheme.typography.labelMedium)
                Text(
                    if (alsoLocks.isEmpty()) "Csak ez az app zárul." else alsoLocks.joinToString { it.label },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { pickingAlso = true }) { Text("Appok kiválasztása…") }
                OutlinedTextField(
                    value = message,
                    // Kódpontban vágunk a mag plafonjánál, hogy a mező azt mutassa, amit elment.
                    onValueChange = { message = TextLogic.takeCodePoints(it, AppLimitLogic.MAX_MESSAGE) },
                    label = { Text("Üzenet (nem kötelező)") },
                    placeholder = { Text("Olvass könyvet inkább.") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Ha egy szünetnyi ideig nem nyitod meg, a számláló elölről indul. Szigorítani azonnal " +
                        "megy; több használat, rövidebb szünet vagy egy vele záruló app kivétele próbatétel.",
                    style = MaterialTheme.typography.bodySmall,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val r = Referee.setAppLimit(
                        app.packageName, app.label, useMin?.let { it * 60L }, lockMin?.let { it * 60L },
                        message, System.currentTimeMillis(), alsoLocks,
                    )
                    if (r.applied) onSaved() else onChallenge()
                } catch (e: Referee.RefereeException) {
                    error = e.message
                }
            }) { Text("Mentés") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Mégse") } },
    )
    if (pickingAlso) {
        AlsoLocksDialog(
            app = app, chosen = alsoLocks, others = others,
            onDismiss = { pickingAlso = false },
            onDone = { alsoLocks = it; pickingAlso = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MinuteChoices(choices: List<Int>, selected: Int?, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (min in choices) {
            if (selected == min) Button(onClick = { onPick(min) }) { Text("$min perc") }
            else OutlinedButton(onClick = { onPick(min) }) { Text("$min perc") }
        }
    }
}
