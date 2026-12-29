package ru.wear.dns

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun AboutDetail(caption: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(Modifier.fillMaxWidth().padding(vertical=4.dp).semantics(mergeDescendants=true) {}) {
        Label(caption,MaterialTheme.typography.bodyExtraSmall)
        Label(value,MaterialTheme.typography.labelMedium,color)
    }
}

@Composable
internal fun AboutPage(app: WearDns, open: (String) -> Unit, back: () -> Unit) {
    val strings = LocalResources.current
    val allowed by app.observe { it.allowed }
    WatchList("about",back) {
        item {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Image(painterResource(ru.wear.activation.R.drawable.wear_logo),
                    contentDescription=null, modifier=Modifier.size(36.dp))
                Label("WearDNS",MaterialTheme.typography.titleMedium,MaterialTheme.colorScheme.onSurface)
                Label(strings.getString(R.string.version_build,BuildConfig.VERSION_NAME,BuildConfig.VERSION_CODE),
                    MaterialTheme.typography.bodySmall,mint)
            }
        }
        item { Label(strings.getString(R.string.app_summary)) }
        item { AboutDetail(strings.getString(R.string.idea_author),"KamidashiVM") }
        item { AboutDetail(strings.getString(R.string.developer),"ChatGPT") }
        item {
            AboutDetail(strings.getString(R.string.dns_permission),
                strings.getString(if (allowed) R.string.access_granted else R.string.grant),
                if (allowed) mint else warning)
        }
        item { DnsButton(strings.getString(R.string.license),"GPL-3.0-only") { open("license") } }
        item { DnsButton(strings.getString(R.string.version_history)) { open("versions") } }
    }
}

@Composable
internal fun VersionsPage(back: () -> Unit) {
    val strings = LocalResources.current
    WatchList("versions",back) {
        item { PageTitle(strings.getString(R.string.version_history)) }
        item { Label(BuildConfig.VERSION_NAME, MaterialTheme.typography.labelLarge, MaterialTheme.colorScheme.onSurface) }
        item { Label(strings.getString(R.string.notes_100)) }
    }
}

@Composable
internal fun LicensePage(back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val lines by produceState<List<String>?>(null,ctx) {
        value = withContext(Dispatchers.IO) {
            ctx.assets.open("LICENSE").bufferedReader().useLines { it.map(String::trim).toList() }
        }
    }
    WatchList("license",back) {
        item { PageTitle("GPL-3.0-only") }
        val content = lines
        if (content == null) item { Label(strings.getString(R.string.loading)) }
        else itemsIndexed(content,key={ index, _ -> index },contentType={ _, _ -> "license" }) { _, line ->
            if (line.isEmpty()) Spacer(Modifier.height(6.dp))
            else Text(line,Modifier.fillMaxWidth(),style=MaterialTheme.typography.bodySmall)
        }
    }
}
