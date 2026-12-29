package ru.wear.dns

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.store by preferencesDataStore("dns")
private val legacy = stringPreferencesKey("config")
private val catalog = stringPreferencesKey("catalog")
private val settings = stringPreferencesKey("settings")
private val changes = stringPreferencesKey("changes")
private const val SCHEMA = 2

private fun Dns.json() = JSONObject().put("mode",mode).put("host",host)
private fun JSONObject.dns() = Dns(opt("mode") as? String, opt("host") as? String)

internal fun List<Profile>.toJson() = JSONArray().also { items ->
    for (p in this) {
        items.put(p.dns.json().put("id",p.id).put("name",p.name).put("star",p.star)
            .put("color",p.color).put("icon",p.icon))
    }
}

private fun List<ChangeEvent>.encodeHistory() = JSONArray().also { items ->
    for (e in take(20)) {
        items.put(JSONObject().put("at", e.at).put("route", e.route.name)
            .put("profileId", e.profileId).put("cause", e.cause).put("result", e.result))
    }
}.toString()

private fun Config.runtimeJson() = JSONObject().put("version",SCHEMA)
    .put("wifi",wifi).put("bt",bt).put("enabled",enabled).put("manual",manual?.name)
    .put("original",original?.json()).put("previous",previous?.json()).put("expected",expected?.json())
    .put("language",language).put("goodWifi",goodWifi?.json()).put("goodBt",goodBt?.json())
    .put("favoriteOrder",JSONArray(favoriteOrder)).toString()

suspend fun Context.persist(c: Config, previous: Config? = null) = withContext(Dispatchers.IO) {
    // Migrate only on a successful write. All keys commit in one transaction.
    store.edit { fields ->
        if (fields[catalog] == null || previous?.profiles != c.profiles)
            fields[catalog] = c.profiles.toJson().toString()
        if (fields[changes] == null || previous?.history != c.history)
            fields[changes] = c.history.encodeHistory()
        if (fields[settings] == null || previous == null ||
            previous.copy(profiles = c.profiles, history = c.history) != c)
            fields[settings] = c.runtimeJson()
        fields.remove(legacy)
    }
    Unit
}

suspend fun Context.loadConfig(): Config? = withContext(Dispatchers.IO) {
    val fields = store.data.first()
    val old = fields[legacy]
    val obj = when {
        fields[settings] != null -> JSONObject(fields[settings]!!).also { require(it.getInt("version") == SCHEMA) }
        old != null -> JSONObject(old)
        else -> {
            check(fields[catalog] == null && fields[changes] == null)
            return@withContext null
        }
    }
    val items = if (fields[settings] != null) JSONArray(requireNotNull(fields[catalog])) else obj.getJSONArray("profiles")
    val profiles = List(items.length()) { i ->
        val p = items.getJSONObject(i)
        Profile(p.getString("id"),p.getString("name"),p.dns(),p.getBoolean("star"),
            p.getInt("color").coerceIn(0,4),p.getInt("icon").coerceIn(0,3))
    }
    require(profiles.isNotEmpty() && profiles.distinctBy { it.id }.size == profiles.size)
    val order = obj.optJSONArray("favoriteOrder")?.let { a -> List(a.length()) { a.getString(it) } }
        ?: profiles.filter { it.star }.map { it.id }
    val history = fields[changes]?.let { raw ->
        val records = JSONArray(raw)
        List(minOf(20,records.length())) { i ->
            val record = records.getJSONObject(i)
            ChangeEvent(record.getLong("at"),Route.valueOf(record.getString("route")),
                record.opt("profileId") as? String,record.getString("cause"),record.getString("result"))
        }
    }.orEmpty()
    Config(profiles, obj.getString("wifi"),obj.getString("bt"),obj.getBoolean("enabled"),
        (obj.opt("manual") as? String)?.let { Route.valueOf(it) },
        obj.optJSONObject("original")?.dns(),obj.optJSONObject("previous")?.dns(),
        obj.optJSONObject("expected")?.dns(),
        obj.optString("language").takeIf { it == "ru" || it == "en" }.orEmpty(),
        obj.optJSONObject("goodWifi")?.dns(),obj.optJSONObject("goodBt")?.dns(),order,history)
}
