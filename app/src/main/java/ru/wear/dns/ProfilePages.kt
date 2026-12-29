package ru.wear.dns

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.material3.*
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
internal fun TransformingLazyColumnItemScope.ProfileButton(p: Profile, selected: Boolean = false, hold: (() -> Unit)? = null, press: () -> Unit) {
    DnsButton(LocalContext.current.title(p), if (p.dns.mode==STRICT) p.dns.host.orEmpty() else "",
        selected, marks[p.icon], colors[p.color], hold, press=press)
}

@Composable
internal fun ProfilesPage(app: WearDns, page: String, open: (String) -> Unit, editor: (String) -> Unit,
                          select: (Dns) -> Unit, back: () -> Unit) {
    val strings = LocalResources.current
    val profiles by app.observe { it.config.profiles }
    val current by app.observe { it.pendingDns ?: it.dns }
    val canWrite by app.observe { it.canChange() }
    val managing = page == "manage"
    val editable = managing || !canWrite
    WatchList(page, back) {
        item { PageTitle(strings.getString(if (managing) R.string.manage else R.string.all_profiles)) }
        if (!managing) item { DnsButton(strings.getString(R.string.manage),symbol="≡") { open("manage") } }
        item { DnsButton(strings.getString(R.string.add),symbol="+") { editor("") } }
        if (managing) item { DnsButton(strings.getString(R.string.favorites),symbol="☆") { open("favorites") } }
        if (!canWrite) item { DnsButton(strings.getString(R.string.grant),strings.getString(R.string.edit_only),
            symbol="!", tint=warning) { open("info") } }
        else item { Label(strings.getString(if (managing) R.string.tap_edit else R.string.hold),MaterialTheme.typography.bodyExtraSmall) }
        items(profiles, key={ it.id },contentType={ "profile" }) { p ->
            ProfileButton(p, current?.matches(p.dns) == true, if (editable) null else ({ editor(p.id) })) {
                if (editable) editor(p.id) else select(p.dns)
            }
        }
    }
}

private fun Config.changeFavorite(id: String, replace: String? = null): Config {
    val ids = favorites().map { it.id }
    return when {
        id in ids -> withFavorites(ids - id)
        ids.size < 3 -> withFavorites(ids + id)
        replace in ids -> withFavorites(ids.map { if (it == replace) id else it })
        else -> this
    }
}

private fun <T> List<T>.moveUp(entry: T): List<T> {
    val index = indexOf(entry)
    return if (index <= 0) this else toMutableList().apply { add(index-1, removeAt(index)) }
}

@Composable
internal fun FavoritesPage(app: WearDns, back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val c by app.observe { it.config }
    val favorites = remember(c.profiles,c.favoriteOrder) { c.favorites() }
    val others = remember(c.profiles) { c.profiles.filterNot { it.star } }
    var candidate by rememberSaveable { mutableStateOf("") }
    val state = rememberWatchListState()
    val replacing = c.profile(candidate)
    if (replacing != null) {
        BackHandler { candidate = "" }
        WatchList("replace", { candidate = "" }) {
            item { PageTitle(strings.getString(R.string.replace_favorite)) }
            item { Label(ctx.title(replacing),MaterialTheme.typography.bodyMedium,MaterialTheme.colorScheme.onBackground) }
            items(favorites, key={ it.id },contentType={ "profile" }) { old ->
                ProfileButton(old) {
                    app.edit { it.changeFavorite(replacing.id, old.id) }
                    candidate = ""
                }
            }
        }
        return
    }
    WatchList("favorites",back,state) {
        item { PageTitle(strings.getString(R.string.favorites)) }
        item { Label(strings.getString(R.string.limit),MaterialTheme.typography.bodyExtraSmall) }
        itemsIndexed(favorites, key={ _, p -> p.id },contentType={ _, _ -> "favorite" }) { index, p ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label("${index + 1} · ${ctx.title(p)}",MaterialTheme.typography.labelMedium,colors[p.color])
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (index > 0) FavoriteAction("↑",strings.getString(R.string.up) + " · " + ctx.title(p)) {
                        app.edit { config ->
                            config.withFavorites(config.favorites().map { it.id }.moveUp(p.id))
                        }
                    }
                    FavoriteAction("−",strings.getString(R.string.unfavorite) + " · " + ctx.title(p)) {
                        app.edit { config -> config.withFavorites(config.favorites().map { it.id } - p.id) }
                    }
                }
            }
        }
        item { Label(strings.getString(if (favorites.size < 3) R.string.add_favorite else R.string.full),MaterialTheme.typography.bodySmall,mint) }
        items(others, key={ it.id },contentType={ "profile" }) { p ->
            ProfileButton(p) {
                if (favorites.size >= 3) candidate = p.id else app.edit { it.changeFavorite(p.id) }
            }
        }
    }
}

@Composable
private fun FavoriteAction(symbol: String, title: String, action: () -> Unit) {
    FilledTonalIconButton(onClick=action, modifier=Modifier.size(48.dp).semantics { contentDescription=title }) {
        Text(symbol,color=mint,style=MaterialTheme.typography.titleMedium,modifier=Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun Field(label: String, text: String, host: Boolean = false, error: String? = null, change: (String) -> Unit) {
    Column {
        Label(label,MaterialTheme.typography.bodyExtraSmall)
        BasicTextField(text,change,Modifier.fillMaxWidth().heightIn(min=48.dp)
            .semantics { contentDescription=label }
            .clip(RoundedCornerShape(18.dp)).background(panel).padding(13.dp),
            singleLine=true,cursorBrush=SolidColor(mint),
            keyboardOptions=KeyboardOptions(keyboardType=if(host) KeyboardType.Uri else KeyboardType.Text),
            textStyle=MaterialTheme.typography.bodyMedium.copy(color=MaterialTheme.colorScheme.onSurface))
        if (error != null) Label(error,MaterialTheme.typography.bodyExtraSmall,warning)
    }
}

@Composable
internal fun EditorPage(app: WearDns, id: String, back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val c by app.observe { it.config }
    val old = c.profile(id)
    val custom = old == null || old.dns.mode == STRICT
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var host by rememberSaveable { mutableStateOf(old?.dns?.host.orEmpty()) }
    var star by rememberSaveable { mutableStateOf(old?.star == true) }
    var swap by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableIntStateOf(old?.icon ?: 0) }
    var color by rememberSaveable { mutableIntStateOf(old?.color ?: 0) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val list = rememberWatchListState()
    val scope = rememberCoroutineScope()
    val favorites = remember(c.profiles,c.favoriteOrder) { c.favorites().filterNot { it.id==id } }
    val full = star && favorites.size >= 3
    val domain = host.trim().lowercase()
    val domainIssue = remember(domain,c.profiles) {
        when {
            !custom -> null
            !validHost(domain) -> R.string.enter_domain
            c.profiles.any { it.id!=id && it.dns.host.equals(domain,true) } -> R.string.duplicate
            else -> null
        }
    }
    if (deleting && old != null) {
        BackHandler { deleting = false }
        DeletePage(app,c,old,{ deleting=false },back)
        return
    }
    WatchList("edit",back,list) {
        item { PageTitle(strings.getString(if (old == null) R.string.new_profile else R.string.profile)) }
        if (custom) {
            item {
                val error = if (attempted && name.isBlank()) strings.getString(R.string.enter_name) else null
                Field(strings.getString(R.string.name),name,error=error) { name=it.take(32) }
            }
            item {
                val error = if (attempted || host.isNotEmpty()) domainIssue?.let { strings.getString(it) } else null
                Field(strings.getString(R.string.domain),host,true,error) { host=it }
            }
        } else item { Label(ctx.title(requireNotNull(old)),MaterialTheme.typography.labelMedium,MaterialTheme.colorScheme.onBackground) }
        for (group in colors.indices.chunked(3)) item {
            Row(horizontalArrangement=Arrangement.Center) {
                group.forEach { index ->
                    val desc = strings.getString(R.string.color,index+1)
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .semantics { contentDescription=desc; selected=color==index }
                        .clickable(role=Role.RadioButton) { color=index }
                        .padding(8.dp).background(colors[index],CircleShape),
                        contentAlignment=Alignment.Center) {
                        if (color==index) Text("✓",color=MaterialTheme.colorScheme.background)
                    }
                }
            }
        }
        item { DnsButton(strings.getString(R.string.icon),symbol=marks[icon],tint=colors[color]) { icon=(icon+1)%marks.size } }
        item { DnsButton(strings.getString(R.string.tile),strings.getString(R.string.limit),star,"☆") { star=!star } }
        if (full) {
            item { Label(strings.getString(R.string.replace_favorite),MaterialTheme.typography.bodySmall,warning) }
            items(favorites,key={ it.id },contentType={ "profile" }) { p -> ProfileButton(p,p.id==swap) { swap=p.id } }
        }
        if (!full || favorites.any { it.id==swap }) item {
            DnsButton(strings.getString(R.string.save),symbol="✓") {
                if (name.isBlank() || domainIssue != null) {
                    attempted=true
                    scope.launch { list.scrollToItem(if (name.isBlank()) 1 else 2) }
                } else {
                    val updated = Profile(old?.id ?: UUID.randomUUID().toString(), name.trim(),
                        if (custom) Dns(STRICT,domain) else requireNotNull(old).dns,star,color,icon)
                    app.edit { config ->
                        val records = if (old==null) config.profiles + updated
                            else config.profiles.map { if(it.id==id) updated else it }
                        val ids = config.favorites().map { it.id }
                        val order = when {
                            !star -> ids - id
                            id in ids -> ids
                            ids.size < 3 -> ids + updated.id
                            else -> ids.map { if (it == swap) updated.id else it }
                        }
                        config.copy(profiles=records).withFavorites(order)
                    }
                    back()
                }
            }
        }
        if (old != null && old.id != c.profiles.firstOrNull()?.id) item {
            DnsButton(strings.getString(R.string.up),symbol="↑") {
                app.edit { config ->
                    val current = config.profile(id) ?: return@edit config
                    val order = config.favorites().map { it.id }
                    config.copy(profiles=config.profiles.moveUp(current)).withFavorites(order)
                }
            }
        }
        if (old != null && custom) item {
            DnsButton(strings.getString(R.string.delete),symbol="×",tint=warning) { deleting=true }
        }
    }
}

@Composable
private fun DeletePage(app: WearDns, c: Config, profile: Profile, cancel: () -> Unit, done: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val id = profile.id
    val assigned = listOfNotNull(
        strings.getString(R.string.wifi).takeIf { id==c.wifi },
        strings.getString(R.string.bt).takeIf { id==c.bt }
    )
    var replacement by rememberSaveable { mutableStateOf<String?>(null) }
    val choice = replacement
    val list = rememberWatchListState()
    val scope = rememberCoroutineScope()
    fun choose(next: String) {
        replacement=next
        scope.launch { list.scrollToItem(0) }
    }
    WatchList("delete",cancel,list) {
        item { Label(strings.getString(R.string.delete_profile,ctx.title(profile)),MaterialTheme.typography.titleSmall,warning) }
        if (assigned.isNotEmpty()) {
            item { Label(strings.getString(R.string.replace_rule,assigned.joinToString(" · "))) }
            if (choice != null) item {
                Label(c.profile(choice)?.let(ctx::title) ?: strings.getString(R.string.unchanged),MaterialTheme.typography.bodyMedium,mint)
            }
        }
        if (assigned.isEmpty() || choice != null) item {
            DnsButton(strings.getString(R.string.confirm),symbol="×",tint=warning) {
                app.edit { config -> config.remove(id,choice ?: KEEP) }
                done()
            }
        }
        item { DnsButton(strings.getString(R.string.cancel_delete),press=cancel) }
        if (assigned.isNotEmpty()) {
            item { DnsButton(strings.getString(R.string.unchanged),selected=choice==KEEP) { choose(KEEP) } }
            items(c.profiles.filterNot { it.id==id },key={ it.id },contentType={ "profile" }) { p ->
                ProfileButton(p,choice==p.id) { choose(p.id) }
            }
        }
    }
}
