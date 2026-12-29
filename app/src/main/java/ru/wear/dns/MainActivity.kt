package ru.wear.dns

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.foundation.LocalAmbientModeManager
import androidx.wear.compose.foundation.rememberAmbientModeManager
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.*
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ru.wear.activation.PairActivity

@Composable
internal fun <T> WearDns.observe(select: (Ui) -> T): State<T> {
    val flow = remember(this, select) { state.map(select).distinctUntilChanged() }
    val initial = remember(flow) { select(state.value) }
    return flow.collectAsStateWithLifecycle(initialValue = initial)
}

class MainActivity : ComponentActivity() {
    private val app get() = application as WearDns
    private var session by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = savedInstanceState?.getInt("session") ?: 0
        setContent {
            val language by app.observe { it.config.language }
            val configuration = LocalConfiguration.current
            val localized = remember(configuration, language) { this@MainActivity.localized(language) }
            // Older watches and local JVM tests may not provide the Wear SDK shared library.
            val ambientSupported = remember { "wear-sdk" in packageManager.systemSharedLibraryNames.orEmpty() }
            CompositionLocalProvider(LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
                LocalAmbientModeManager provides if (ambientSupported) rememberAmbientModeManager() else null) {
                MaterialTheme(colorScheme = watchColors) {
                    Feedback(app)
                    AppScaffold(timeText = {}) {
                        key(session) {
                            Dashboard(app, intent.getStringExtra("page")) {
                                startActivity(Intent(this@MainActivity,PairActivity::class.java)
                                    .putExtra("language", app.state.value.config.language))
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        session++
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("session",session)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() { super.onStart(); app.shown(true) }
    override fun onStop() { app.shown(false); super.onStop() }
}

@Composable
private fun Feedback(app: WearDns) {
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    LaunchedEffect(owner, view) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = app.state.value
            app.state.collect { now ->
                when {
                    now.errorFeedback != last.errorFeedback -> view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                    now.feedback != last.feedback -> view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
                last = now
            }
        }
    }
}

@Composable
private fun Dashboard(app: WearDns, start: String?, activate: () -> Unit) {
    val strings = LocalResources.current
    val ready by app.observe { it.ready && it.status != R.string.loading }
    if (!ready) {
        val status by app.observe { it.status }
        WatchList("loading") {
            item { PageTitle("WearDNS") }
            item { Label(strings.getString(status)) }
            if (status != R.string.loading) item { DnsButton(strings.getString(R.string.retry)) { app.refresh() } }
        }
        return
    }

    var pages by rememberSaveable { mutableStateOf(arrayListOf("home").apply {
        if (start == "profiles" || start == "favorites" || start == "info") add(start)
    }) }
    var editing by rememberSaveable { mutableStateOf("") }
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    val home = rememberWatchListState()
    val settings = rememberWatchListState()

    fun back() {
        if (pages.size > 1) pages = ArrayList(pages.dropLast(1))
    }
    fun select(dns: Dns, restore: Boolean = false) {
        if (restore) app.restore(dns) else app.select(dns)
        home.requestScrollToItem(0)
        if (pager.currentPage != 0) scope.launch { pager.scrollToPage(0) }
        if (pages.size > 1) pages = arrayListOf("home")
    }

    NavDisplay(
        backStack = pages,
        onBack = ::back,
        sceneStrategy = rememberSwipeDismissableSceneStrategy(),
        entryProvider = { key ->
            NavEntry(key) { page ->
                fun open(dest: String) {
                    if (pages.last() == page && dest !in pages) pages = ArrayList(pages + dest)
                }
                fun editor(id: String) { editing = id; open("edit") }
                when (page) {
                    "home" -> PrimaryPages(app, pager, home, settings, ::open, ::editor, activate, ::select)
                    "profiles", "manage" -> ProfilesPage(app, page, ::open, ::editor, { select(it) }, ::back)
                    "edit" -> EditorPage(app, editing, ::back)
                    "favorites" -> FavoritesPage(app, ::back)
                    "language" -> LanguagePage(app, ::back)
                    "info" -> DiagnosticsPage(app, activate, ::select, ::back)
                    "rules" -> RulesPage(app, ::open, ::back)
                    "wifi", "bt" -> AssignmentPage(app, page, ::back)
                    "history" -> HistoryPage(app, ::back)
                    "transfer" -> TransferPage(app, ::back)
                    "about" -> AboutPage(app, ::open, ::back)
                    "versions" -> VersionsPage(::back)
                    "license" -> LicensePage(::back)
                }
            }
        }
    )
}

private fun Ui.ruleTitle(ctx: Context) = when {
    !config.enabled -> ctx.getString(R.string.off_rules)
    !running -> ctx.getString(R.string.paused)
    config.manual != null -> ctx.getString(R.string.manual)
    route == Route.NONE -> ctx.getString(R.string.offline)
    route == Route.OTHER -> ctx.getString(R.string.unknown_route)
    else -> config.profile(config.rule(route))?.let(ctx::title) ?: ctx.getString(R.string.unchanged)
}

internal fun Int.queryFailed() = this == R.string.failed || this == R.string.timeout ||
    this == R.string.unconfirmed || this == R.string.offline

@Composable
private fun LanguagePage(app: WearDns, back: () -> Unit) {
    val strings = LocalResources.current
    val language by app.observe { it.config.language }
    WatchList("language", back) {
        item { PageTitle(strings.getString(R.string.language)) }
        for ((code,title) in listOf("" to strings.getString(R.string.system),"ru" to "Русский","en" to "English")) {
            item { DnsButton(title,selected=language==code) { app.edit { it.copy(language=code) } } }
        }
    }
}

@Composable
private fun DiagnosticsPage(app: WearDns, activate: () -> Unit, select: (Dns, Boolean) -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val s by app.state.collectAsStateWithLifecycle()
    val c = s.config
    WatchList("info", back) {
        item { PageTitle(strings.getString(R.string.diagnostics)) }
        item { Label(strings.getString(s.status),MaterialTheme.typography.bodyMedium,if (s.status.queryFailed()) warning else MaterialTheme.colorScheme.onBackground) }
        if (!s.allowed) {
            item { DnsButton(strings.getString(R.string.activate),strings.getString(R.string.setup),press=activate) }
            item { Label(strings.getString(R.string.permission),MaterialTheme.typography.bodySmall,warning) }
            item { Label(strings.getString(R.string.package_id)) }
            item { DnsButton(strings.getString(R.string.check_access)) { app.refresh() } }
        } else if (s.dns == null) item { DnsButton(strings.getString(R.string.retry)) { app.refresh() } }
        if (s.status==R.string.working && s.elapsed != null) item { Label(strings.getString(R.string.time_ms,s.elapsed),MaterialTheme.typography.bodyMedium,mint) }
        if (s.dns != null && s.pendingDns == null && s.status != R.string.checking) item {
            DnsButton(strings.getString(R.string.check),strings.getString(R.string.query)) { app.checkDns() }
        }
        item { Label(ctx.routeName(s.route) + "\n" + (s.dns?.let(ctx::dnsName) ?: strings.getString(R.string.no_access))) }
        if (s.route != Route.NONE && s.dns != null) item {
            Label(strings.getString(if (s.secure) R.string.active_mode else R.string.inactive_mode),MaterialTheme.typography.bodyExtraSmall,
                if (s.secure) mint else muted)
        }
        item { Label(strings.getString(R.string.hint),MaterialTheme.typography.bodyExtraSmall) }
        if (s.canChange()) {
            c.lastGood(s.route)?.takeUnless { s.dns?.matches(it) == true }?.let { dns ->
                item { DnsButton(strings.getString(R.string.last_good),ctx.dnsName(dns)) { select(dns,false) } }
            }
            c.previous?.let { dns -> item {
                DnsButton(strings.getString(R.string.restore),ctx.dnsName(dns)) { select(dns,true) }
            } }
            c.original?.let { dns -> item {
                DnsButton(strings.getString(R.string.original),ctx.dnsName(dns)) { select(dns,true) }
            } }
        }
    }
}

@Composable
private fun RulesPage(app: WearDns, open: (String) -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val s by app.state.collectAsStateWithLifecycle()
    val c = s.config
    WatchList("rules", back) {
        item { PageTitle(strings.getString(R.string.rules)) }
        item { Label(ctx.routeName(s.route, compact = true) + " · " + s.ruleTitle(ctx)) }
        if (s.running) item { Label(strings.getString(R.string.rules_running),MaterialTheme.typography.bodyExtraSmall,mint) }
        if (c.enabled && !s.running) item { Label(strings.getString(R.string.service_blocked),MaterialTheme.typography.bodyExtraSmall,warning) }
        s.pauseReason?.let { reason -> item { Label(strings.getString(reason),MaterialTheme.typography.bodySmall,warning) } }
        item { DnsButton(strings.getString(R.string.wifi),c.profile(c.wifi)?.let(ctx::title) ?: strings.getString(R.string.unchanged)) { open("wifi") } }
        item { DnsButton(strings.getString(R.string.bt),c.profile(c.bt)?.let(ctx::title) ?: strings.getString(R.string.unchanged)) { open("bt") } }
        item { Label(strings.getString(R.string.explain),MaterialTheme.typography.bodyExtraSmall) }
        if (c.bt==AUTO || c.wifi==AUTO) item { Label(strings.getString(R.string.insecure),MaterialTheme.typography.bodyExtraSmall,warning) }
        if (!s.canChange()) item { DnsButton(strings.getString(s.issue())) { open("info") } }
        else if (!s.running || c.manual != null) item {
            val action = when {
                c.manual != null -> R.string.resume_rules
                c.enabled || s.pauseReason == R.string.external -> R.string.resume
                else -> R.string.enable
            }
            DnsButton(strings.getString(action),symbol="▶") { app.auto(true); back() }
        }
        if (c.enabled) item { DnsButton(strings.getString(R.string.disable),strings.getString(R.string.keep)) { app.auto(false); back() } }
        c.history.firstOrNull()?.let { event ->
            item { Label(strings.getString(R.string.last_event),MaterialTheme.typography.bodyMedium,mint) }
            item { EventRow(c, event) }
        }
        item { DnsButton(strings.getString(R.string.history)) { open("history") } }
    }
}

@Composable
private fun AssignmentPage(app: WearDns, page: String, back: () -> Unit) {
    val strings = LocalResources.current
    val wifi = page == "wifi"
    val profiles by app.observe { it.config.profiles }
    val id by app.observe { if (wifi) it.config.wifi else it.config.bt }
    fun assign(next: String) {
        app.edit { if (wifi) it.copy(wifi=next) else it.copy(bt=next) }
        back()
    }
    WatchList(page, back) {
        item { PageTitle(strings.getString(if (wifi) R.string.wifi else R.string.bt)) }
        item { DnsButton(strings.getString(R.string.unchanged),selected=id==KEEP) { assign(KEEP) } }
        items(profiles, key={ it.id },contentType={ "profile" }) { p -> ProfileButton(p,id==p.id) { assign(p.id) } }
    }
}
