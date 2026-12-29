package ru.wear.dns

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.PagerDefaults
import androidx.wear.compose.foundation.pager.PagerState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import kotlinx.coroutines.launch

@Composable
internal fun PrimaryPages(
    app: WearDns, pager: PagerState, home: TransformingLazyColumnState,
    settings: TransformingLazyColumnState, open: (String) -> Unit, editor: (String) -> Unit,
    activate: () -> Unit, select: (Dns, Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page, animationSpec=tween(180)) } }
    BackHandler(enabled = pager.currentPage == 1) { go(0) }
    HorizontalPagerScaffold(pagerState = pager) {
        HorizontalPager(
            state = pager,
            gestureInclusion = PagerDefaults.gestureInclusion(pager, edgeZoneFraction = .72f),
            flingBehavior = PagerDefaults.snapFlingBehavior(
                state = pager, maxFlingPages = 1,
                snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
            ),
            rotaryScrollableBehavior = null
        ) { page ->
            val content: @Composable () -> Unit = {
                Box(Modifier.fillMaxSize().padding(bottom = 14.dp).clipToBounds()) {
                    if (page == 0) {
                        val state by app.state.collectAsStateWithLifecycle()
                        HomePage(state,home,open,editor,activate,select,
                            retry={ if (state.status == R.string.write_error) app.refresh() else app.checkDns() },
                            settings={ go(1) })
                    } else SettingsPage(settings,open) { go(0) }
                }
            }
            // AnimatedPage clips to a circle even on rectangular displays.
            if (LocalConfiguration.current.isScreenRound) {
                AnimatedPage(pageIndex = page, pagerState = pager, content = content)
            } else content()
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.DnsSummary(s: Ui, name: String, onDetails: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val spec = LocalTransform.current
    val config = LocalConfiguration.current
    val compact = config.screenWidthDp / config.fontScale < 180
    val status = when {
        !s.canChange() -> s.issue()
        s.pendingDns != null -> R.string.applying_profile
        s.status == R.string.working -> R.string.working_short
        else -> s.status
    }
    val color = when {
        status == R.string.working_short -> mint
        !s.canChange() || status.queryFailed() || status == R.string.write_error ||
            status == R.string.invalid || s.pauseReason != null -> warning
        else -> muted
    }
    ChildButton(
        onClick = onDetails, contentPadding = PaddingValues(vertical = 3.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .transformedHeight(this,spec)
            .minimumVerticalContentPadding(if (config.isScreenRound) ListHeaderDefaults.minimumTopListContentPadding else 0.dp)
            .semantics { onClick(label = strings.getString(R.string.diagnostics), action = null) },
        transformation = SurfaceTransformation(spec)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label(ctx.routeName(s.route, compact),MaterialTheme.typography.bodyExtraSmall)
            val titleStyle = when {
                compact || name.length > 16 -> MaterialTheme.typography.titleSmall
                else -> MaterialTheme.typography.titleMedium
            }
            val safeInset = if (config.isScreenRound && name.length > 16) 8.dp else 0.dp
            Text(name, modifier=Modifier.padding(horizontal=safeInset),
                style=titleStyle, color=MaterialTheme.colorScheme.onBackground,
                textAlign=TextAlign.Center, maxLines=3, overflow=TextOverflow.Ellipsis)
            Label(strings.getString(status),MaterialTheme.typography.bodySmall,color)
        }
    }
}

@Composable
internal fun HomePage(
    s: Ui, list: TransformingLazyColumnState, open: (String) -> Unit, editor: (String) -> Unit,
    activate: () -> Unit, select: (Dns, Boolean) -> Unit, retry: () -> Unit, settings: () -> Unit
) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val c = s.config
    val target = s.pendingDns ?: s.dns
    val active = remember(c.profiles,target) { c.current(target) }
    val title = active?.let(ctx::title) ?: target?.let(ctx::dnsName) ?: strings.getString(R.string.unavailable)
    val favorites = remember(c.profiles,c.favoriteOrder,active?.id) {
        c.favorites().filterNot { it.id == active?.id }
    }
    WatchList("home",state=list) {
        item(key = "summary",contentType = "summary") { DnsSummary(s,title) { open("info") } }
        if (!s.allowed) {
            item { DnsButton(strings.getString(R.string.activate),press=activate) }
        } else if (!s.canChange()) {
            item { DnsButton(strings.getString(R.string.diagnostics)) { open("info") } }
        } else {
            if (s.pendingDns == null && (s.status.queryFailed() || s.status == R.string.write_error)) {
                item { DnsButton(strings.getString(R.string.retry),press=retry) }
                val good = c.lastGood(s.route)?.takeUnless { s.dns?.matches(it) == true }
                val recovery = good ?: c.previous?.takeUnless { s.dns?.matches(it) == true }
                if (recovery != null) item {
                    DnsButton(strings.getString(if (good == null) R.string.restore else R.string.last_good),
                        ctx.dnsName(recovery)) { select(recovery, good == null) }
                }
            }
            items(favorites,key={ "quick-" + it.id },contentType={ "quick" }) { profile ->
                DnsButton(ctx.title(profile),hold={ editor(profile.id) }) { select(profile.dns,false) }
            }
        }
        item(key="catalog") {
            DnsButton(strings.getString(R.string.all_profiles),flat=true) { open("profiles") }
        }
        item(key="settings") {
            IconButton(onClick=settings,modifier=Modifier.size(48.dp)
                .minimumVerticalContentPadding(if (LocalConfiguration.current.isScreenRound)
                    ButtonDefaults.minimumVerticalListContentPadding else 0.dp)) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription=strings.getString(R.string.settings),
                    tint=muted)
            }
        }
    }
}

private data class Setting(val page: String, val label: Int, val icon: Int)
private val menu = listOf(
    Setting("rules", R.string.rules, R.drawable.ic_rules),
    Setting("favorites", R.string.favorites, R.drawable.ic_star),
    Setting("info", R.string.diagnostics, R.drawable.ic_diagnostics),
    Setting("history", R.string.history, R.drawable.ic_history),
    Setting("transfer", R.string.transfer_menu, R.drawable.ic_transfer),
    Setting("language", R.string.language, R.drawable.ic_language),
    Setting("about", R.string.about, R.drawable.ic_about)
)

@Composable
private fun SettingsPage(list: TransformingLazyColumnState, open: (String) -> Unit, back: () -> Unit) {
    val strings = LocalResources.current
    val config = LocalConfiguration.current
    val compact = config.screenWidthDp / config.fontScale < 180
    WatchList("settings",state=list) {
        item { PageTitle(strings.getString(R.string.settings)) }
        items(menu,key={ it.page },contentType={ "setting" }) { item ->
            val spec = LocalTransform.current
            ChildButton(
                onClick={ open(item.page) },
                modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
                    .transformedHeight(this,spec)
                    .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                transformation=SurfaceTransformation(spec),
                contentPadding=PaddingValues(horizontal=if (compact) 6.dp else 10.dp, vertical=4.dp),
                icon={ Icon(painterResource(item.icon), null, modifier=Modifier.size(18.dp), tint=muted) },
                label={ Text(strings.getString(item.label),style=if (compact) MaterialTheme.typography.labelSmall
                    else MaterialTheme.typography.labelMedium, maxLines=2, overflow=TextOverflow.Ellipsis) }
            )
        }
        item { DnsButton(strings.getString(R.string.back),flat=true,press=back) }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun HomePreview() {
    MaterialTheme(colorScheme=watchColors) {
        AppScaffold(timeText={}) {
            HomePage(Ui(ready=true, allowed=true, route=Route.WIFI, dns=defaults[1].dns, status=R.string.working),
                rememberWatchListState(), {}, {}, {}, { _, _ -> }, {}, {})
        }
    }
}
