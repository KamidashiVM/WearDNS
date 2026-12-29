package ru.wear.dns

import androidx.wear.compose.material3.MaterialTheme

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.wear.compose.foundation.lazy.items
import kotlinx.coroutines.*
import ru.wear.activation.ProfileTransfer
import ru.wear.activation.TransferActivity

private class Preview(val before: Config, val after: Config) {
    private val old = before.profiles.associateBy(Profile::id)
    private val new = after.profiles.associateBy(Profile::id)
    val added = after.profiles.filter { it.id !in old }
    val changed = after.profiles.filter { it.id in old && it != old[it.id] }
    val removed = before.profiles.filter { it.id !in new }
    val unchanged = matches(before)
    fun matches(c: Config) = c.profiles == after.profiles && c.favorites() == after.favorites() &&
        c.wifi == after.wifi && c.bt == after.bt
}

@Composable
internal fun TransferPage(app: WearDns, back: () -> Unit) {
    val ctx = LocalContext.current
    val strings = LocalResources.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<Preview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableIntStateOf(0) }

    fun runWork(status: Int, failure: Int, task: suspend () -> Int) {
        if (busy) return
        busy = true
        message = status
        scope.launch {
            try { message = task() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = failure }
            finally { busy = false }
        }
    }
    fun readFile(read: () -> ByteArray) {
        runWork(R.string.tr_reading,R.string.tr_invalid) {
            val current = app.state.value.config
            val change = withContext(Dispatchers.IO) { Preview(current,parseProfiles(read())) }
            if (change.unchanged) R.string.tr_unchanged
            else { preview = change; 0 }
        }
    }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runWork(R.string.tr_saving,R.string.tr_error) {
            val current = app.state.value.config
            withContext(Dispatchers.IO) {
                val bytes = current.exportProfiles()
                requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
            }
            R.string.tr_done
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readFile { ProfileTransfer.read(requireNotNull(ctx.contentResolver.openInputStream(uri))) }
    }
    val bluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val bytes = result.data?.getByteArrayExtra(ProfileTransfer.DATA)
            if (bytes != null) readFile { bytes } else message = R.string.tr_sent
        }
    }
    fun transfer(send: Boolean) {
        val current = app.state.value.config
        runWork(R.string.tr_reading, R.string.tr_error) {
            val intent = Intent(ctx,TransferActivity::class.java).putExtra("language",current.language)
            if (send) intent.putExtra(ProfileTransfer.DATA,withContext(Dispatchers.IO) { current.exportProfiles() })
            bluetooth.launch(intent)
            0
        }
    }

    val pending = preview
    if (pending == null) {
        WatchList("transfer",back) {
            item { PageTitle(strings.getString(R.string.tr_title)) }
            if (message != 0) item { Label(strings.getString(message),MaterialTheme.typography.bodyMedium) }
            if (!busy) {
                item { Label(strings.getString(R.string.tr_hint)) }
                item { DnsButton(strings.getString(R.string.tr_file_out),symbol="↑") {
                    runCatching { create.launch("WearDNS.json") }.onFailure { message = R.string.tr_no_picker }
                } }
                item { DnsButton(strings.getString(R.string.tr_file_in),symbol="↓") {
                    runCatching { pick.launch(arrayOf("*/*")) }.onFailure { message = R.string.tr_no_picker }
                } }
                item { Label(strings.getString(R.string.tr_bluetooth)) }
                item { DnsButton(strings.getString(R.string.tr_phone_out),symbol="↑") { transfer(true) } }
                item { DnsButton(strings.getString(R.string.tr_phone_in),symbol="↓") { transfer(false) } }
                item { Label(strings.getString(R.string.tr_file_size)) }
            }
        }
        return
    }

    BackHandler { if (!busy) preview = null }
    val c = pending.after
    fun rule(id: String) = c.profile(id)?.let(ctx::title) ?: strings.getString(R.string.unchanged)
    WatchList("preview") {
        item { PageTitle(strings.getString(R.string.tr_import)) }
        item { Label(strings.getString(R.string.tr_summary,pending.added.size,pending.changed.size,pending.removed.size)) }
        item { Label(strings.getString(R.string.tr_change),MaterialTheme.typography.bodySmall,warning) }
        item { Label(strings.getString(R.string.wifi) + " · " + rule(c.wifi)) }
        item { Label(strings.getString(R.string.bt) + " · " + rule(c.bt)) }
        item { Label(strings.getString(R.string.tr_stars) + " · " + c.favorites().joinToString { ctx.title(it) }.ifEmpty { "—" }) }
        for ((type,list) in listOf(R.string.tr_new to pending.added,R.string.tr_changed to pending.changed,
            R.string.tr_removed to pending.removed)) {
            if (list.isNotEmpty()) item { Label(strings.getString(type),MaterialTheme.typography.bodyMedium,mint) }
            items(list,key={ "$type-${it.id}" },contentType={ "transfer" }) { p -> Label(ctx.title(p) + " · " + ctx.dnsName(p.dns)) }
        }
        if (busy) item { Label(strings.getString(R.string.tr_saving)) }
        else {
            item { DnsButton(strings.getString(if (pending.before.enabled) R.string.tr_pause else R.string.tr_apply),symbol="✓") {
                runWork(R.string.tr_saving,R.string.tr_error) {
                    app.importProfiles(pending.before,c).join()
                    val now = app.state.value.config
                    preview = null
                    if (!now.enabled && pending.matches(now)) R.string.tr_loaded else R.string.tr_conflict
                }
            } }
            item { DnsButton(strings.getString(R.string.tr_cancel)) { preview = null } }
        }
    }
}
