package ru.wear.dns

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import ru.wear.activation.ProfileTransfer
import java.io.StringReader

private const val FORMAT = "WearDNS"
private const val VERSION = 1

internal fun Config.exportProfiles(): ByteArray {
    val data = JSONObject().put("format", FORMAT).put("version",VERSION)
        .put("profiles",profiles.toJson()).put("favorites",JSONArray(favorites().map { it.id }))
        .put("wifi",wifi).put("bt",bt).toString().toByteArray()
    require(data.size <= ProfileTransfer.MAX_BYTES)
    return data
}

private fun JsonReader.string(): String {
    require(peek() == JsonToken.STRING)
    return nextString()
}

private fun JsonReader.number(): Int {
    require(peek() == JsonToken.NUMBER)
    return nextString().toInt()
}

private inline fun JsonReader.fields(read: (String) -> Unit) {
    val keys = hashSetOf<String>()
    beginObject()
    while (hasNext()) {
        val key = nextName()
        require(keys.add(key))
        read(key)
    }
    endObject()
}

private val safeId = Regex("[a-zA-Z0-9._-]{1,253}")

private fun JsonReader.profile(): Profile {
    var id = ""
    var name = ""
    var host: String? = null
    var mode = ""
    var icon = -1
    var color = -1
    var star: Boolean? = null
    fields { key ->
        when (key) {
            "id" -> id = string()
            "name" -> name = string()
            "host" -> host = string().lowercase()
            "mode" -> mode = string()
            "star" -> star = nextBoolean()
            "icon" -> icon = number()
            "color" -> color = number()
            else -> error("Unknown profile field")
        }
    }
    require(id.matches(safeId) && id != KEEP && id != "resume" && id != "open")
    require(name.isNotBlank() && name.length <= 32 && name.none { it.isISOControl() })
    require(icon in 0..3 && color in 0..4)
    if (mode == STRICT) require(id != AUTO && id != OFF && validHost(requireNotNull(host)))
    else require((mode == AUTO || mode == OFF) && id == mode && host == null)
    return Profile(id,name,Dns(mode,host),requireNotNull(star),color,icon)
}

// The file replaces only the catalog and its bindings. It cannot grant access or supply live device state.
internal fun parseProfiles(data: ByteArray): Config {
    require(data.size in 1..ProfileTransfer.MAX_BYTES)
    return JsonReader(StringReader(data.decodeToString(throwOnInvalidSequence = true))).use { reader ->
        var version = -1
        var format = ""
        val profiles = mutableListOf<Profile>()
        val ids = hashSetOf<String>()
        val hosts = hashSetOf<String>()
        val favorites = mutableListOf<String>()
        var hasFavorites = false
        var wifi = ""
        var bt = ""
        reader.fields { key ->
            when (key) {
                "format" -> format = reader.string()
                "version" -> version = reader.number()
                "wifi" -> wifi = reader.string()
                "bt" -> bt = reader.string()
                "profiles" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val p = reader.profile()
                        require(ids.add(p.id))
                        p.dns.host?.let { require(hosts.add(it)) }
                        profiles.add(p)
                    }
                    reader.endArray()
                }
                "favorites" -> {
                    hasFavorites = true
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val id = reader.string()
                        require(favorites.size < 3 && id !in favorites)
                        favorites.add(id)
                    }
                    reader.endArray()
                }
                else -> error("Unknown catalog field")
            }
        }
        require(reader.peek() == JsonToken.END_DOCUMENT && format == FORMAT && version == VERSION)
        require(AUTO in ids && OFF in ids && (wifi == KEEP || wifi in ids) && (bt == KEEP || bt in ids))
        require(hasFavorites && profiles.filter { it.star }.map { it.id }.toSet() == favorites.toSet())
        Config(profiles = profiles, wifi = wifi, bt = bt, favoriteOrder = favorites)
    }
}
