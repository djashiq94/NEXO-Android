package com.nexo.community

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class NexoAppwriteCookieStorageTest {
    @Test
    fun cookieJsonIsEncryptedOnDiskAndReadableThroughSdkPreferences() {
        withPreferences { backing, name, alias ->
            val encrypted = securePreferences(backing, name, alias)
            val uri = "https://cloud.appwrite.io/v1"
            val cookieJson = """[{"name":"a_session_test","value":"session-secret"}]"""

            assertTrue(encrypted.edit().putString(uri, cookieJson).commit())

            val rawValue = backing.getString(uri, null)
            assertNotEquals(cookieJson, rawValue)
            assertTrue(rawValue.orEmpty().startsWith("nexo-aesgcm-v1:"))
            assertEquals(cookieJson, encrypted.getString(uri, null))
            assertEquals(cookieJson, encrypted.all[uri])
        }
    }

    @Test
    fun migratesLegacyPlaintextCookieValuesBeforeReturningThem() {
        withPreferences { backing, name, alias ->
            val uri = "https://cloud.appwrite.io/v1"
            val legacyCookieJson = """[{"name":"a_session_old","value":"legacy-secret"}]"""
            assertTrue(backing.edit().putString(uri, legacyCookieJson).commit())

            val encrypted = securePreferences(backing, name, alias)
            assertEquals(legacyCookieJson, encrypted.getString(uri, null))

            val stored = backing.getString(uri, null)
            assertNotEquals(legacyCookieJson, stored)
            assertTrue(stored.orEmpty().startsWith("nexo-aesgcm-v1:"))
        }
    }

    @Test
    fun ciphertextCannotBeMovedToAnotherCookieKey() {
        withPreferences { backing, name, alias ->
            val encrypted = securePreferences(backing, name, alias)
            val originalKey = "https://cloud.appwrite.io/v1"
            val copiedKey = "https://example.invalid/v1"
            encrypted.edit().putString(originalKey, "cookie-value").commit()
            val ciphertext = backing.getString(originalKey, null)
            backing.edit().putString(copiedKey, ciphertext).commit()

            var rejected = false
            try {
                encrypted.getString(copiedKey, null)
            } catch (_: Exception) {
                rejected = true
            }
            assertTrue("Ciphertext copied to another key must fail authentication.", rejected)
        }
    }

    @Test
    fun clearAndRemoveOperateOnEncryptedValues() {
        withPreferences { backing, name, alias ->
            val encrypted = securePreferences(backing, name, alias)
            encrypted.edit()
                .putString("one", "first")
                .putString("two", "second")
                .commit()
            encrypted.edit().remove("one").commit()

            assertEquals(null, encrypted.getString("one", null))
            assertEquals("second", encrypted.getString("two", null))
            encrypted.edit().clear().commit()
            assertTrue(backing.all.isEmpty())
        }
    }

    private fun withPreferences(
        block: (android.content.SharedPreferences, String, String) -> Unit
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "nexo_appwrite_cookie_test_" + UUID.randomUUID().toString()
        val alias = "com.nexo.community.test.cookie." + UUID.randomUUID().toString().replace("-", "")
        val backing = context.getSharedPreferences(name, android.content.Context.MODE_PRIVATE)
        try {
            block(backing, name, alias)
        } finally {
            backing.edit().clear().commit()
            NexoKeystoreCrypto.deleteKey(alias)
        }
    }

    private fun securePreferences(
        backing: android.content.SharedPreferences,
        name: String,
        alias: String
    ) = NexoAppwriteEncryptedSharedPreferences(
        delegate = backing,
        preferenceFileName = name,
        keyAlias = alias
    )
}
