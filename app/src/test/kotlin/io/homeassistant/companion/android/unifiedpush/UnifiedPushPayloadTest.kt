package io.homeassistant.companion.android.unifiedpush

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * `push/fcm_relay_output.json` is what the official relay (mobile-apps-fcm-push `functions/android.js`, commit
 * c28d04cbf540001cb8f7352f166c88b93a30cfc0) produces for `push/fcm_relay_input.json`, which sets every field it knows.
 */
class UnifiedPushPayloadTest {

    private fun resource(name: String) = checkNotNull(javaClass.getResource("/push/$name")).readText()

    private fun authFlag(button: String): String? {
        val parsed = parseUnifiedPushPayload("""{"message":"m","data":{"actions":[$button]}}""")
        return parsed["action_1_authenticationRequired"]
    }

    @Test
    fun `Given every relay field When parsed Then the result equals the FCM relay output`() {
        val expected = Json.decodeFromString<Map<String, String>>(resource("fcm_relay_output.json"))

        assertEquals(expected.toSortedMap(), parseUnifiedPushPayload(resource("fcm_relay_input.json")).toSortedMap())
    }

    @ParameterizedTest
    @ValueSource(strings = ["true", "\"true\"", "\"True\"", "null", "\"\"", "\"yes\"", "1", "0", "[]", "{}"])
    fun `Given a flag that is not plainly false When parsed Then unlocking is required`(flag: String) {
        assertEquals("true", authFlag("""{"action":"A","title":"T","authenticationRequired":$flag}"""))
    }

    @ParameterizedTest
    @ValueSource(strings = ["authentication_required", "AuthenticationRequired", "authenticationrequired"])
    fun `Given a misspelled flag name When parsed Then unlocking is required`(name: String) {
        assertEquals("true", authFlag("""{"action":"A","title":"T","$name":true}"""))
    }

    @ParameterizedTest
    @ValueSource(strings = ["false", "\"false\"", "\"False\""])
    fun `Given a flag that is false When parsed Then unlocking is not required`(flag: String) {
        assertNull(authFlag("""{"action":"A","title":"T","authenticationRequired":$flag}"""))
    }

    @Test
    fun `Given no flag When parsed Then unlocking is not required`() {
        assertNull(authFlag("""{"action":"A","title":"T"}"""))
    }

    @Test
    fun `Given flattened keys in data When parsed Then they cannot replace the real values`() {
        val parsed = parseUnifiedPushPayload(
            """
            {"message":"m","registration_info":{"webhook_id":"real"},"data":{
              "actions":[{"action":"A","title":"T","authenticationRequired":true}],
              "action_1_authenticationRequired":"false","action_2_key":"X","webhook_id":"other","server_id":"9"}}
            """.trimIndent(),
        )

        assertEquals("true", parsed["action_1_authenticationRequired"])
        assertEquals("real", parsed["webhook_id"])
        assertFalse("action_2_key" in parsed)
        assertFalse("server_id" in parsed)
    }

    @Test
    fun `Given a field the relay does not know When parsed Then it is kept`() {
        val parsed = parseUnifiedPushPayload("""{"message":"m","data":{"action_data":{"entity_id":"lock.front"}}}""")

        assertEquals("""{"entity_id":"lock.front"}""", parsed["action_data"])
    }

    @Test
    fun `Given numbers JSON cannot express When parsed Then the message still arrives`() {
        val parsed = parseUnifiedPushPayload("""{"message":"m","data":{"timeout":NaN,"list":[Infinity,1]}}""")

        assertEquals(mapOf("message" to "m", "timeout" to "null", "list" to "[null,1]"), parsed)
    }

    @Test
    fun `Given no data When parsed Then only the message is present`() {
        assertEquals(mapOf("message" to "m"), parseUnifiedPushPayload("""{"message":"m","title":null}"""))
    }
}
