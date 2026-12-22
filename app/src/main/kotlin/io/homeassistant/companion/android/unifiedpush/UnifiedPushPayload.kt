package io.homeassistant.companion.android.unifiedpush

import io.homeassistant.companion.android.common.util.AnySerializer
import io.homeassistant.companion.android.common.util.MapAnySerializer
import io.homeassistant.companion.android.common.util.kotlinJsonMapper
import java.math.BigDecimal

private const val AUTHENTICATION_REQUIRED = "authenticationRequired"
private val ACTION_FIELDS = mapOf("action" to "key", "title" to "title", "uri" to "uri", "behavior" to "behavior")
private val UNSET_VALUES = setOf(null, "", false, 0)
private val RESERVED_KEYS = setOf("actions", "message", "title", "webhook_id", "server_id")
private val RESERVED_PREFIX = Regex("^(action_\\d+_|reply_history_)")

/**
 * Converts the JSON Home Assistant sends to a UnifiedPush endpoint into the flat string map the official FCM relay
 * delivers, so both routes behave the same in the app.
 * Mapping: https://github.com/home-assistant/mobile-apps-fcm-push/blob/main/functions/android.js
 *
 * Two deliberate differences: fields the relay does not know are kept, and a button whose authentication flag is
 * present but is not plainly `false` requires unlocking.
 */
internal fun parseUnifiedPushPayload(json: String): Map<String, String> {
    val notification = kotlinJsonMapper.decodeFromString(MapAnySerializer, json)
    val registrationInfo = notification["registration_info"] as? Map<*, *>
    return buildMap {
        (notification["data"] as? Map<*, *>)?.let { data ->
            data.forEach { (key, value) ->
                val name = key.toString()
                if (name !in RESERVED_KEYS && !RESERVED_PREFIX.containsMatchIn(name)) put(name, value.toFieldString())
            }
            (data["actions"] as? List<*>)?.forEachIndexed { index, action ->
                if (action is Map<*, *>) putAction("action_${index + 1}_", action)
            }
        }
        putIfSet("message", notification["message"])
        putIfSet("title", notification["title"])
        putIfSet("webhook_id", registrationInfo?.get("webhook_id"))
    }
}

private fun MutableMap<String, String>.putAction(prefix: String, action: Map<*, *>) {
    ACTION_FIELDS.forEach { (source, target) -> putIfSet(prefix + target, action[source]) }
    val flags = action.filterKeys { it.toString().replace("_", "").equals(AUTHENTICATION_REQUIRED, ignoreCase = true) }
    if (flags.values.any { !it.toString().trim().equals("false", ignoreCase = true) }) {
        put(prefix + AUTHENTICATION_REQUIRED, "true")
    }
}

private fun MutableMap<String, String>.putIfSet(key: String, value: Any?) {
    if (value !in UNSET_VALUES) put(key, value.toFieldString())
}

private fun Any?.toFieldString(): String = when (val value = withPlainNumbers()) {
    is Map<*, *>, is List<*> -> kotlinJsonMapper.encodeToString(AnySerializer, value)
    else -> value.toString()
}

/** Whole numbers lose their decimal part (`12.0` becomes `12`), as they do in the relay; NaN becomes null. */
private fun Any?.withPlainNumbers(): Any? = when (this) {
    is Map<*, *> -> mapValues { (_, value) -> value.withPlainNumbers() }
    is List<*> -> map { it.withPlainNumbers() }
    is Double -> when {
        !isFinite() -> null
        else -> runCatching { BigDecimal.valueOf(this).longValueExact() }.getOrDefault(this)
    }
    else -> this
}
