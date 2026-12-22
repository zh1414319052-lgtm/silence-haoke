package me.lucky.silence.updates

import me.lucky.silence.updates.HaokeUpdateModels.Availability
import me.lucky.silence.updates.HaokeUpdateModels.Config
import me.lucky.silence.updates.HaokeUpdateModels.Device
import me.lucky.silence.updates.HaokeUpdateModels.ResultKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Comprehensive unit & interoperability tests for Haoke v2 signed updates in Silence:
 * - RFC 8032 Ed25519 vectors & malleability rejection
 * - Server-generated Android v2 signed fixtures (none / published / withdrawn)
 * - Real live haoke.org Ed25519 signature verification & cross-product rejection for Silence
 * - Expiry, rollback, tampering, identity/channel/cert mismatch, URL & notes safety
 * - Debounce, bounded retries, present() fail-closed persistence, Later/Ignore/migration
 */
class HaokeUpdatesTest {
    companion object {
        private const val FIXTURE_NOW = 1791158400000L // 2026-10-05T00:00:00.000Z
        private const val FIXTURE_KEY_ID = "haoke-v2-isolated-test"
        private const val FIXTURE_PUBKEY_B64 = "8K/areUIrRnmHuxk/2IV6E2F714KSsrFl5r71luewbc="
        private const val FIXTURE_SOFTWARE_ID = "v2-muuqbrwg-product"
        private const val FIXTURE_APP_ID = "org.haoke.v2muuqbrwg"
        private const val FIXTURE_CERT = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"

        // Silence Haoke formal release identity constants (public metadata only)
        private const val SILENCE_SOFTWARE_ID = "2c954b64cc07c82c"
        private const val SILENCE_APP_ID = "me.lucky.silence"
        private const val SILENCE_RELEASE_CERT =
            "2634cbd6f8e2b791b666fef1cde457f95662387ea292320c69f9a56dfc33dc01"

        private const val ANDROID_NONE_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\"," +
                "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MCwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJub25lIiwicmVsZWFzZSI6bnVsbH0=\"," +
                "\"signature\":\"xpwkdRUWpwBWHHIij1SeX0RcQruAEQOw/tB9z4b9AnhG8Bj2hD4O86J2fMV3I3L/mVZ/CNZzeTs5vAm+xF52AA==\"}"

        private const val ANDROID_PUBLISHED_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\"," +
                "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MSwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJwdWJsaXNoZWQiLCJyZWxlYXNlIjp7InJlbGVhc2VJZCI6InJlbGVhc2UtMSIsInNvZnR3YXJlSWQiOiJ2Mi1tdXVxYnJ3Zy1wcm9kdWN0IiwidmVyc2lvbkNvZGUiOjEwLCJ2ZXJzaW9uTmFtZSI6IjEuMCIsInB1Ymxpc2hlZEF0IjoiMjAyNi0xMC0wNVQwMDowMDowMC4wMDBaIiwibm90ZXMiOnsiemgiOiLpmpTnprvmtYvor5XniYjmnKwiLCJlbiI6Iklzb2xhdGVkIHRlc3QgcmVsZWFzZSJ9LCJwYWdlVXJsIjoiaHR0cHM6Ly9oYW9rZS5vcmcvc29mdHdhcmUvdjItbXV1cWJyd2ctcHJvZHVjdC9yZWxlYXNlcy92Mi9BbmRyb2lkL3N0YWJsZS9yZWxlYXNlLTEiLCJhcnRpZmFjdCI6eyJkaXN0cmlidXRpb24iOiJkaXJlY3QiLCJzaGEyNTYiOiJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiIiwic2l6ZUJ5dGVzIjoxMjM0NTYsIm1pbk9TIjoiMjMiLCJhcmNoaXRlY3R1cmVzIjpbImFybTY0LXY4YSJdLCJhY3Rpb25VcmwiOiJodHRwczovL2hhb2tlLm9yZy9hcGkvY2xpZW50LXVwZGF0ZXMvdjIvcmVsZWFzZXMvdjItbXV1cWJyd2ctcHJvZHVjdC9BbmRyb2lkL3N0YWJsZS9yZWxlYXNlLTEvZG93bmxvYWQifX19\"," +
                "\"signature\":\"vVmJDWXjbDwGW5hbh1F9/B8NHnDnp3b+V4KvahONou0ulCb5E+jPiXbzAj8+yqsKkNiAMdRD+wBq/OeYuC8HAQ==\"}"

        private const val ANDROID_WITHDRAWN_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\"," +
                "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MiwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJ3aXRoZHJhd24iLCJyZWxlYXNlIjpudWxsfQ==\"," +
                "\"signature\":\"G6oI3UXXdFllIK+Q2OiaAM/BJjsnvIm7MR48cxzEl+K6LYmIgXXv201+Mxh6wEsB779WrXrf/iJQI+SJ24msAA==\"}"

        private const val WINDOWS_NONE_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\"," +
                "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IldpbmRvd3MiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYXV0aGVudGljb2RlIiwicHVibGlzaGVyIjoiQ049SGFva2UgVGVzdCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MCwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJub25lIiwicmVsZWFzZSI6bnVsbH0=\"," +
                "\"signature\":\"EcwP5CsLV3AZcOMrxY0aj0pogslnReTqFDEgwa+yhgqFOat6Hbz19bTsrvtQrX8ZAABur7z608gObwD2qtiKCA==\"}"

        private const val LIVE_HAOKE_OTHER_PRODUCT_PAYLOAD_B64 =
            "eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IldpbmRvd3MiLCJzb2Z0d2FyZUlkIjoiMWRmNWNlMTBmY2QxNmY0MiIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UuaHVuZHJlZGZsb29ydG93ZXIiLCJjaGFubmVsIjoic3RhYmxlIiwiaWRlbnRpdHkiOnsia2luZCI6ImF1dGhlbnRpY29kZSIsInB1Ymxpc2hlciI6IkNOPUhhb2tlIFRvb2xzIChIdW5kcmVkRmxvb3JUb3dlciBPcmlnaW5hbCkiLCJjZXJ0aWZpY2F0ZVNoYTI1NiI6ImZmODE5OWM1Y2Q5ZDliMzYxNTJjZTlkYWMxZDAyMmY5YjIxMGNhMGQ0YTcyOTM2MGFhYzA3YmU4NDQyOWFhODEifSwicmV2aXNpb24iOjEsImlzc3VlZEF0IjoiMjAyNi0xMi0xMVQwMzowMDowMC4wMDBaIiwiZXhwaXJlc0F0IjoiMjAyNi0xMi0xMlQwMzowMDowMC4wMDBaIiwic3RhdHVzIjoicHVibGlzaGVkIiwicmVsZWFzZSI6eyJyZWxlYXNlSWQiOiJ3aW4tdjEtMC0wLTEwMDAwIiwic29mdHdhcmVJZCI6IjFkZjVjZTEwZmNkMTZmNDIiLCJ2ZXJzaW9uQ29kZSI6MTAwMDAsInZlcnNpb25OYW1lIjoiMS4wLjAiLCJwdWJsaXNoZWRBdCI6IjIwMjYtMTItMDFUMDM6NTg6NTQuOTAwWiIsIm5vdGVzIjp7InpoIjoi44CK55m+5bGC5aGU44CL77yISHVuZHJlZEZsb29yVG93ZXLvvIl2MS4wLjAgV2luZG93cyA2NCDkvY3mraPlvI/niYjpppblj5HvvJpcbjEuIOWFqOaWsCAzRCDlrp7ml7bnjq/nu5XkuLvmoIfpopjoj5zljZXjgIHlrozmlbTorr7nva7kuK3lv4PvvIjnlLvotKgv5YWo5bGPL+WeguebtOWQjOatpS/kuLvpn7Pph4/kuI7oh6rpgILlupTog4zmma/pn7PkuZAv6byg5qCH54G15pWP5bqmL+inhui3nS/lj6/pgInml6DmlYzop6PljovlvIDlhbPvvInkuI7liLbpnLjpgJrlhbMv5oiY6LSl57uT566X6Zet546v77ybXG4yLiDlhoXnva4gMTAwIOenjeWOn+WIm+eDreihgOi2heiDveWKm+S4jiAzMiDnp43kuJPlsZ4gM0Qg54mp55CG5ryU5Ye677yM6YG15b6q546w5a6e6YeN5Yqb5LiO6buE6YeR5YWo6LKM6KeC6LWP6Led56a777ybXG4zLiAxMTIg57Gz55m+5bGC5oC75aGUIDgg5bGC54us56uL5Y+v56C05Z2P6L+e6ZSB5Z2N5aGMICsg6Z2S5rqq6ZWHIDY1IOagi+W7uuetkeWPr+avgeS4juS4gOmUruWkjeWOnyArIOWunuaXtuS6pOS6kua1geS9k+awtOS4juWunuaXtuWkqeawlOaYvOWknOiBlOWKqO+8m1xuNC4g54us56uLIFgg6ZSu5o6o6Zeo5YWl5a6k77yI5LiN5LiOIEUg6ZSuIDIg5Y+36LaF6IO95Yqb5Yay56qB77yJ44CB5bGA5Z+f572RL+iTneeJmSA4IOS6uuiBlOacuuS4jiAzIOS9jeWHu+adgOS4jeWIt+aWsOW8uuaVjCBCb3Nz77ybXG41LiDmoIflh4YgV2luZG93cyDlronoo4XlkJHlr7zvvIhTZXR1cC5leGXvvInmlK/mjIHpgInnm67lvZXjgIHlv6vmjbfmlrnlvI/jgIHopobnm5bljYfnuqfkv53nlZnlrZjmoaPkuI7ns7vnu5/ljbjovb3vvJvlhbPkuo7pobXlhoXnva7mtannp5Hlt6Xlhbfnq5nlhaXlj6PkuI4gRWQyNTUxOSDnrb7lkI3niYjmnKzmm7TmlrDmo4Dmn6XjgIIiLCJlbiI6Ikh1bmRyZWRGbG9vclRvd2VyIHYxLjAuMCBXaW5kb3dzIHg2NCBGb3JtYWwgUmVsZWFzZTpcbjEuIExpdmUgM0Qgb3JiaXRpbmcgbWFpbiBtZW51LCBmdWxsIFNldHRpbmdzIGNlbnRlciAoZ3JhcGhpY3MsIGZ1bGxzY3JlZW4sIFZTeW5jLCBtYXN0ZXIvQkdNL1NGWCB2b2x1bWVzLCBzZW5zaXRpdml0eSwgY2FtZXJhIGRpc3RhbmNlLCBvcHRpb25hbCBzYW5kYm94IGdvZC1tb2RlKSwgcGx1cyB2aWN0b3J5IGFuZCBkZWZlYXQgZmxvd3MuXG4yLiAxMDAgb3JpZ2luYWwgYW5pbWUtc3R5bGUgc3VwZXJwb3dlcnMgd2l0aCAzMiBkZWRpY2F0ZWQgM0QgcGh5c2ljcyBlZmZlY3RzIGZvbGxvd2luZyByZWFsaXN0aWMgZ3Jhdml0eSBhbmQgdmlzdGEtZGlzdGFuY2UgZnJhbWluZy5cbjMuIDExMm0gOC10aWVyIGRlc3RydWN0aWJsZSBHcmFuZCBUb3dlciB3aXRoIGNoYWluIGNvbGxhcHNlLCA2NSBkZXN0cnVjdGlibGUgYnVpbGRpbmdzIHdpdGggcmVidWlsZCwgaW50ZXJhY3RpdmUgMkQgc2hhbGxvdy13YXRlciByaXZlciwgYW5kIGxpdmUgY2xvY2svd2VhdGhlciBzeW5jLlxuNC4gQ29uZmxpY3QtZnJlZSBYLWtleSBkb29yIGludGVyYWN0aW9uLCA4LXBsYXllciBMQU4vQmx1ZXRvb3RoIG11bHRpcGxheWVyLCBhbmQgMyBub24tcmVzcGF3bmluZyBCb3NzZXMuXG41LiBTdGFuZGFyZCBXaW5kb3dzIFNldHVwIHdpemFyZCBzdXBwb3J0aW5nIGN1c3RvbSBpbnN0YWxsIGRpcmVjdG9yeSwgc2hvcnRjdXRzLCB1cGdyYWRlIGRhdGEgcHJlc2VydmF0aW9uLCB1bmluc3RhbGwsIEhhb2tlIFRvb2xzIGxpbmssIGFuZCBFZDI1NTE5IHNpZ25lZCB1cGRhdGUgY2hlY2tzLiJ9LCJwYWdlVXJsIjoiaHR0cHM6Ly9oYW9rZS5vcmcvc29mdHdhcmUvMWRmNWNlMTBmY2QxNmY0Mi9yZWxlYXNlcy92Mi9XaW5kb3dzL3N0YWJsZS93aW4tdjEtMC0wLTEwMDAwIiwiYXJ0aWZhY3QiOnsiZGlzdHJpYnV0aW9uIjoiZGlyZWN0Iiwic2hhMjU2IjoiNWE5OTUxZTBiYTllNTU0YzA3YjAxNzU2OWExNmVlYWRlYjMzYjZlNzc3M2VhOWM4OWYxODYzYWRiOTZlYzViZCIsInNpemVCeXRlcyI6NzkyNTkwMDAsIm1pbk9TIjoiMTAuMCIsImFyY2hpdGVjdHVyZXMiOlsieDY0Il0sImFjdGlvblVybCI6Imh0dHBzOi8vaGFva2Uub3JnL2FwaS9jbGllbnQtdXBkYXRlcy92Mi9yZWxlYXNlcy8xZGY1Y2UxMGZjZDE2ZjQyL1dpbmRvd3Mvc3RhYmxlL3dpbi12MS0wLTAtMTAwMDAvZG93bmxvYWQifX19"
        private const val LIVE_HAOKE_OTHER_PRODUCT_SIG_B64 =
            "hNLK/GKYLnVfc7q6tkwkzHQfhyF0duho43d0pCOgQV+LEy6mSpl0qml3RXGWTwmLsLoaTumC5C4wo7w9aw3FBQ=="
        private val LIVE_HAOKE_OTHER_PRODUCT_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"${HaokeUpdateRuntime.PINNED_KEY_ID}\"," +
                "\"payload\":\"$LIVE_HAOKE_OTHER_PRODUCT_PAYLOAD_B64\"," +
                "\"signature\":\"$LIVE_HAOKE_OTHER_PRODUCT_SIG_B64\"}"
    }

    private fun fixtureConfig(channel: String) = Config(
        FIXTURE_SOFTWARE_ID,
        FIXTURE_APP_ID,
        channel,
        FIXTURE_CERT,
        mapOf(FIXTURE_KEY_ID to FIXTURE_PUBKEY_B64),
    )

    private fun fixtureDevice(versionCode: Long, api: String, abi: String) =
        Device(versionCode, api, abi)

    private fun hex(s: String): ByteArray =
        ByteArray(s.length / 2) { i -> s.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    private fun assertErrorCode(expectedCode: String, action: () -> Unit) {
        try {
            action()
            fail("Expected HaokeUpdateError($expectedCode)")
        } catch (err: HaokeUpdateError) {
            assertEquals(expectedCode, err.code)
        }
    }

    @Test
    fun ed25519Rfc8032VectorsAndTamperRejection() {
        val pk1 = hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
        val sig1 = hex(
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
                "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b"
        )
        assertTrue(Ed25519Verifier.verify(pk1, ByteArray(0), sig1))
        assertFalse(Ed25519Verifier.verify(pk1, byteArrayOf(0x01), sig1))

        val badSig = sig1.clone()
        badSig[0] = (badSig[0].toInt() xor 0x01).toByte()
        assertFalse(Ed25519Verifier.verify(pk1, ByteArray(0), badSig))

        val pk2 = hex("3d4017c3e843895a92b70aa74d1b7ebc9c982ccf2ec4968cc0cd55f12af4660c")
        val sig2 = hex(
            "92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da" +
                "085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00"
        )
        assertTrue(Ed25519Verifier.verify(pk2, byteArrayOf(0x72), sig2))

        val nonCanonical = sig1.clone()
        for (i in 32 until 64) nonCanonical[i] = 0xFF.toByte()
        assertFalse(Ed25519Verifier.verify(pk1, ByteArray(0), nonCanonical))
    }

    @Test
    fun liveHaokeProductionKeyInteroperabilityAndCrossProductRejection() {
        val livePubKey = HaokeUpdateValidator.decodeBase64Strict(
            HaokeUpdateRuntime.PINNED_PUBLIC_KEY_B64, 32, 32
        )
        val livePayloadBytes = HaokeUpdateValidator.decodeBase64Strict(
            LIVE_HAOKE_OTHER_PRODUCT_PAYLOAD_B64, -1, HaokeUpdateValidator.MAX_PAYLOAD_BYTES
        )
        val liveSigBytes = HaokeUpdateValidator.decodeBase64Strict(
            LIVE_HAOKE_OTHER_PRODUCT_SIG_B64, 64, 64
        )
        assertTrue(
            "Pinned haoke.org Ed25519 key must verify live server signature",
            Ed25519Verifier.verify(livePubKey, livePayloadBytes, liveSigBytes)
        )

        val silenceCfg = Config(
            SILENCE_SOFTWARE_ID,
            SILENCE_APP_ID,
            "stable",
            SILENCE_RELEASE_CERT,
            mapOf(HaokeUpdateRuntime.PINNED_KEY_ID to HaokeUpdateRuntime.PINNED_PUBLIC_KEY_B64),
        )
        assertEquals(
            "https://haoke.org/api/client-updates/v2/Android/me.lucky.silence/stable",
            HaokeUpdateValidator.updateFeedUrl(silenceCfg),
        )

        val dev = fixtureDevice(57, "36", "arm64-v8a")
        val liveNow = HaokeUpdateValidator.parseUtcIsoMillis("2026-12-11T04:00:00.000Z")
        assertErrorCode("IDENTITY_MISMATCH") {
            HaokeUpdateValidator.verifyEnvelope(
                LIVE_HAOKE_OTHER_PRODUCT_ENVELOPE, silenceCfg, dev, null, liveNow
            )
        }
    }

    @Test
    fun serverV2AndroidFixturesNonePublishedWithdrawnAndRollback() {
        val cfg = fixtureConfig("stable")
        val olderDev = fixtureDevice(5, "35", "arm64-v8a")

        val none = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_NONE_ENVELOPE, cfg, olderDev, null, FIXTURE_NOW
        )
        assertEquals(Availability.NONE, none.availability)
        assertEquals(0L, none.revision)
        assertNull(none.release)

        val pub = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_PUBLISHED_ENVELOPE, cfg, olderDev, none.checkpoint, FIXTURE_NOW
        )
        assertEquals(Availability.AVAILABLE, pub.availability)
        assertEquals(1L, pub.revision)
        assertNotNull(pub.release)
        assertEquals(10L, pub.release.versionCode)
        assertEquals("1.0", pub.release.versionName)
        assertEquals("隔离测试版本", pub.release.notesZh)
        assertEquals("Isolated test release", pub.release.notesEn)

        val cur = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_PUBLISHED_ENVELOPE, cfg, fixtureDevice(10, "35", "arm64-v8a"), null, FIXTURE_NOW
        )
        assertEquals(Availability.CURRENT, cur.availability)

        val lowApi = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_PUBLISHED_ENVELOPE, cfg, fixtureDevice(5, "21", "arm64-v8a"), null, FIXTURE_NOW
        )
        assertEquals(Availability.INCOMPATIBLE, lowApi.availability)
        val wrongAbi = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_PUBLISHED_ENVELOPE, cfg, fixtureDevice(5, "35", "x86"), null, FIXTURE_NOW
        )
        assertEquals(Availability.INCOMPATIBLE, wrongAbi.availability)

        val withdrawn = HaokeUpdateValidator.verifyEnvelope(
            ANDROID_WITHDRAWN_ENVELOPE, cfg, olderDev, pub.checkpoint, FIXTURE_NOW
        )
        assertEquals(Availability.WITHDRAWN, withdrawn.availability)
        assertEquals(2L, withdrawn.revision)
        assertNull(withdrawn.release)
        assertEquals(10L, withdrawn.checkpoint.maxVersionCode)

        assertErrorCode("REVISION_ROLLBACK") {
            HaokeUpdateValidator.verifyEnvelope(
                ANDROID_PUBLISHED_ENVELOPE, cfg, olderDev, withdrawn.checkpoint, FIXTURE_NOW
            )
        }
    }

    @Test
    fun rejectsWrongChannelCertPlatformExpiryAndTampering() {
        val dev = fixtureDevice(5, "35", "arm64-v8a")

        assertErrorCode("IDENTITY_MISMATCH") {
            HaokeUpdateValidator.verifyEnvelope(
                ANDROID_PUBLISHED_ENVELOPE, fixtureConfig("qa"), dev, null, FIXTURE_NOW
            )
        }

        val wrongCert = Config(
            FIXTURE_SOFTWARE_ID, FIXTURE_APP_ID, "stable",
            "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
            mapOf(FIXTURE_KEY_ID to FIXTURE_PUBKEY_B64),
        )
        assertErrorCode("IDENTITY_MISMATCH") {
            HaokeUpdateValidator.verifyEnvelope(
                ANDROID_PUBLISHED_ENVELOPE, wrongCert, dev, null, FIXTURE_NOW
            )
        }

        assertErrorCode("IDENTITY_MISMATCH") {
            HaokeUpdateValidator.verifyEnvelope(
                WINDOWS_NONE_ENVELOPE, fixtureConfig("stable"), dev, null, FIXTURE_NOW
            )
        }

        assertErrorCode("EXPIRED_OR_FUTURE") {
            HaokeUpdateValidator.verifyEnvelope(
                ANDROID_PUBLISHED_ENVELOPE, fixtureConfig("stable"), dev, null,
                FIXTURE_NOW + HaokeUpdateValidator.DAY_MS + 1000L
            )
        }

        assertErrorCode("EXPIRED_OR_FUTURE") {
            HaokeUpdateValidator.verifyEnvelope(
                ANDROID_PUBLISHED_ENVELOPE, fixtureConfig("stable"), dev, null,
                FIXTURE_NOW - HaokeUpdateValidator.CLOCK_SKEW_MS - 1000L
            )
        }

        val tampered = ANDROID_PUBLISHED_ENVELOPE.replace("vVmJDWX", "wVmJDWX")
        assertErrorCode("INVALID_SIGNATURE") {
            HaokeUpdateValidator.verifyEnvelope(
                tampered, fixtureConfig("stable"), dev, null, FIXTURE_NOW
            )
        }

        val unknownKey = ANDROID_PUBLISHED_ENVELOPE.replace(FIXTURE_KEY_ID, "untrusted-key")
        assertErrorCode("UNTRUSTED_KEY") {
            HaokeUpdateValidator.verifyEnvelope(
                unknownKey, fixtureConfig("stable"), dev, null, FIXTURE_NOW
            )
        }
    }

    @Test
    fun transportUrlHardening() {
        HaokeUpdateTransport.validateFeedUrl(
            "https://haoke.org/api/client-updates/v2/Android/me.lucky.silence/stable"
        )
        assertErrorCode("UNTRUSTED_URL") {
            HaokeUpdateTransport.validateFeedUrl(
                "http://haoke.org/api/client-updates/v2/Android/me.lucky.silence/stable"
            )
        }
        assertErrorCode("UNTRUSTED_URL") {
            HaokeUpdateTransport.validateFeedUrl(
                "https://evil.example/api/client-updates/v2/Android/me.lucky.silence/stable"
            )
        }
        assertErrorCode("UNTRUSTED_URL") {
            HaokeUpdateTransport.validateFeedUrl(
                "https://haoke.org/api/client-updates/v2/Android/me.lucky.silence/stable?foo=1"
            )
        }
        assertErrorCode("UNTRUSTED_URL") {
            HaokeUpdateTransport.validateFeedUrl(
                "https://haoke.org:8443/api/client-updates/v2/Android/me.lucky.silence/stable"
            )
        }
    }

    @Test
    fun clientLifecycleDebounceRetriesPresentLaterIgnoreAndMigration() {
        val store = MemoryStore()
        val clock = MutableClock(FIXTURE_NOW)
        val nextResponse = AtomicReference(ANDROID_PUBLISHED_ENVELOPE)
        val failNetwork = AtomicBoolean(false)
        val fetchCount = AtomicInteger(0)

        val fakeFetcher = HaokeUpdateTransport.Fetcher { _, _, _ ->
            fetchCount.incrementAndGet()
            if (failNetwork.get()) throw HaokeUpdateError("UNAVAILABLE")
            nextResponse.get()
        }

        val cfg = fixtureConfig("stable")
        val dev = fixtureDevice(5, "35", "arm64-v8a")

        failNetwork.set(true)
        val client = HaokeUpdateClient(cfg, dev, store, fakeFetcher, clock, 12_000)
        client.setLifecycle(true, true)
        val err1 = client.checkBlocking(false)
        assertEquals(ResultKind.SILENT_ERROR, err1.kind)
        assertEquals(60_000L, client.nextBoundedRetryDelayMs(err1, false))
        assertEquals(300_000L, client.nextBoundedRetryDelayMs(err1, false))
        assertEquals(-1L, client.nextBoundedRetryDelayMs(err1, false))

        failNetwork.set(false)
        clock.advance(10_000L)
        val throttled = client.checkBlocking(false)
        assertEquals(ResultKind.THROTTLED, throttled.kind)
        assertEquals(50_000L, throttled.retryAfterMs)

        val manualOk = client.checkBlocking(true)
        assertEquals(ResultKind.AVAILABLE, manualOk.kind)

        store.failWrites.set(true)
        val shown = AtomicBoolean(false)
        assertErrorCode("STORAGE_WRITE_FAILED") {
            client.present({ shown.set(true) }, true)
        }
        assertFalse(shown.get())
        store.failWrites.set(false)

        try {
            client.present({ throw IllegalStateException("UI boom") }, false)
            fail("Expected IllegalStateException")
        } catch (_: IllegalStateException) {
            // Rollback must restore unprompted state
        }
        assertTrue(client.present({ shown.set(true) }, false))
        assertTrue(shown.get())

        val openedUrl = AtomicReference<String>()
        client.openFromUserGesture({ openedUrl.set(it) }, false)
        assertEquals(
            "https://haoke.org/api/client-updates/v2/releases/v2-muuqbrwg-product/Android/stable/release-1/download",
            openedUrl.get(),
        )
        client.openFromUserGesture({ openedUrl.set(it) }, true)
        assertEquals(
            "https://haoke.org/software/v2-muuqbrwg-product/releases/v2/Android/stable/release-1",
            openedUrl.get(),
        )

        client.markDismissed()
        clock.advance(70_000L)
        val restarted = HaokeUpdateClient(cfg, dev, store, fakeFetcher, clock, 12_000)
        restarted.setLifecycle(true, true)
        assertEquals(ResultKind.SUPPRESSED, restarted.checkBlocking(false).kind)
        assertEquals(ResultKind.AVAILABLE, restarted.checkBlocking(true).kind)

        val snoozeStore = MemoryStore()
        val snoozeClock = MutableClock(FIXTURE_NOW)
        val sc = HaokeUpdateClient(cfg, dev, snoozeStore, fakeFetcher, snoozeClock, 12_000)
        sc.setLifecycle(true, true)
        assertEquals(ResultKind.AVAILABLE, sc.checkBlocking(false).kind)
        sc.later()
        snoozeClock.advance(HaokeUpdateValidator.DAY_MS - 10_000L)
        assertEquals(ResultKind.SUPPRESSED, sc.checkBlocking(false).kind)

        val ignStore = MemoryStore()
        val ignClock = MutableClock(FIXTURE_NOW)
        val ic = HaokeUpdateClient(cfg, dev, ignStore, fakeFetcher, ignClock, 12_000)
        ic.setLifecycle(true, true)
        assertEquals(ResultKind.AVAILABLE, ic.checkBlocking(false).kind)
        ic.ignore()
        ignClock.advance(120_000L)
        assertEquals(ResultKind.SUPPRESSED, ic.checkBlocking(false).kind)
        assertEquals(ResultKind.AVAILABLE, ic.checkBlocking(true).kind)

        nextResponse.set(ANDROID_WITHDRAWN_ENVELOPE)
        ignClock.advance(120_000L)
        assertEquals(ResultKind.WITHDRAWN, ic.checkBlocking(true).kind)
        assertErrorCode("NO_CURRENT_OFFER") {
            ic.openFromUserGesture({ openedUrl.set(it) }, false)
        }
    }

    private class MemoryStore : HaokeUpdateClient.Store {
        val data = HashMap<String, String>()
        val failWrites = AtomicBoolean(false)

        override fun load(scope: String): String? = data[scope]

        override fun save(scope: String, json: String) {
            if (failWrites.get()) throw HaokeUpdateError("STORAGE_WRITE_FAILED")
            data[scope] = json
        }
    }

    private class MutableClock(private var now: Long) : HaokeUpdateClient.Clock {
        fun advance(deltaMs: Long) {
            now += deltaMs
        }

        override fun nowMs(): Long = now
    }
}
