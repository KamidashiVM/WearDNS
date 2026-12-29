package ru.wear.dns

import androidx.wear.compose.material3.MaterialTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.itemsIndexed
import java.text.DateFormat
import java.util.Date

@Composable
internal fun EventRow(c: Config, event: ChangeEvent) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale,event.at) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,locale).format(Date(event.at))
    }
    val result = when (event.result) {
        "working" -> R.string.working
        "failed" -> R.string.failed
        "unconfirmed" -> R.string.unconfirmed
        "timeout" -> R.string.timeout
        "offline" -> R.string.offline
        "applied" -> R.string.applied
        "write_error" -> R.string.write_error
        else -> R.string.unchecked
    }
    val cause = strings.getString(if (event.cause=="rule") R.string.rules else R.string.event_manual)
    val profile = event.profileId?.let(c::profile)
    Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(18.dp)).padding(9.dp)) {
        Label(date,MaterialTheme.typography.bodyExtraSmall)
        Label(ctx.routeName(event.route) + " · " + cause,MaterialTheme.typography.bodyExtraSmall)
        Label(profile?.let(ctx::title) ?: strings.getString(
            if (event.profileId == null) R.string.system_dns else R.string.removed_profile),MaterialTheme.typography.bodyMedium,MaterialTheme.colorScheme.onBackground)
        Label(strings.getString(result),MaterialTheme.typography.bodyExtraSmall,when(result) {
            R.string.working -> mint
            R.string.applied, R.string.unchecked -> muted
            else -> warning
        })
    }
}

@Composable
internal fun HistoryPage(app: WearDns, back: () -> Unit) {
    val strings = LocalResources.current
    val c by app.observe { it.config }
    var confirm by rememberSaveable { mutableStateOf(false) }
    WatchList("history",back) {
        item { PageTitle(strings.getString(R.string.history)) }
        if (c.history.isEmpty()) item { Label(strings.getString(R.string.empty_history)) }
        else {
            item {
                DnsButton(strings.getString(if (confirm) R.string.confirm_history else R.string.clear_history),
                    symbol="×", tint=warning) {
                    if (confirm) { app.clearHistory(); confirm=false } else confirm=true
                }
            }
            itemsIndexed(c.history,key={ index, e -> "${e.at}-$index" },contentType={ _, _ -> "event" }) { _, event -> EventRow(c,event) }
        }
    }
}
