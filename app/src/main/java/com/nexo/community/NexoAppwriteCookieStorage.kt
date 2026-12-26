package com.nexo.community

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * Supplies Appwrite SDK 32.0.0 with an encrypted view of its cookie preferences.
 *
 * The SDK's SharedPreferencesCookieStore uses only string values (URI -> cookie JSON).
 * This wrapper also encodes primitive SharedPreferences values defensively so a future
 * SDK change cannot silently persist new value types in plaintext.
 */
internal class NexoAppwriteCookieContext(
    base: Context
) : ContextWrapper(base) {
    private val encryptedCookiePreferences: SharedPreferences by lazy(
        LazyThreadSafetyMode.SYNCHRONIZED
    ) {
        NexoAppwriteEncryptedSharedPreferences(
            delegate = base.getSharedPreferences(COOKIE_PREFERENCES_NAME, Context.MODE_PRIVATE),
            preferenceFileName = COOKIE_PREFERENCES_NAME,
            keyAlias = COOKIE_KEY_ALIAS
        )
    }

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        if (name == COOKIE_PREFERENCES_NAME) {
            encryptedCookiePreferences
        } else {
            super.getSharedPreferences(name, mode)
        }

    private companion object {
        const val COOKIE_PREFERENCES_NAME = "myCookie"
        const val COOKIE_KEY_ALIAS = "com.nexo.community.appwrite.cookies.v1"
    }
}

/**
 * Encrypted SharedPreferences facade for the Appwrite cookie store.
 *
 * Values are encrypted with AES-GCM using a non-exportable Android Keystore key.
 * The preference key/file name is authenticated as AAD, preventing ciphertext from
 * being moved to another cookie entry and accepted as valid.
 *
 * Existing plaintext string entries (from an earlier SDK/client) are migrated
 * synchronously before they are returned. Decryption or Keystore failures fail closed.
 */
internal class NexoAppwriteEncryptedSharedPreferences(
    private val delegate: SharedPreferences,
    private val preferenceFileName: String,
    private val keyAlias: String
) : SharedPreferences by delegate {

    init {
        migrateLegacyValues()
    }

    override fun getAll(): MutableMap<String, *> = synchronized(lock) {
        val decoded = mutableMapOf<String, Any>()
        val editor = delegate.edit()
        var migrated = false

        delegate.all.forEach { (key, rawValue) ->
            val value = rawValue ?: return@forEach
            if (value is String && rawValue.startsWith(ENCRYPTED_PREFIX)) {
                decoded[key] = decryptValue(key, value)
            } else {
                decoded[key] = value
                editor.putString(key, encryptValue(key, value))
                migrated = true
            }
        }

        if (migrated) {
            check(editor.commit()) { "Could not securely migrate Appwrite cookie preferences." }
        }

        decoded
    }

    override fun getString(name: String?, defValue: String?): String? {
        val value = readValue(name) ?: return defValue
        return value as? String
            ?: throw ClassCastException("Appwrite cookie preference is not a String.")
    }

    override fun getStringSet(
        name: String?,
        defValues: MutableSet<String>?
    ): MutableSet<String>? {
        val value = readValue(name) ?: return defValues?.toMutableSet()
        val set = value as? Set<*>
            ?: throw ClassCastException("Appwrite cookie preference is not a String set.")
        return set.filterIsInstance<String>().toMutableSet()
    }

    override fun getInt(name: String?, defValue: Int): Int =
        (readValue(name) as? Int) ?: if (contains(name)) {
            throw ClassCastException("Appwrite cookie preference is not an Int.")
        } else {
            defValue
        }

    override fun getLong(name: String?, defValue: Long): Long =
        (readValue(name) as? Long) ?: if (contains(name)) {
            throw ClassCastException("Appwrite cookie preference is not a Long.")
        } else {
            defValue
        }

    override fun getFloat(name: String?, defValue: Float): Float =
        (readValue(name) as? Float) ?: if (contains(name)) {
            throw ClassCastException("Appwrite cookie preference is not a Float.")
        } else {
            defValue
        }

    override fun getBoolean(name: String?, defValue: Boolean): Boolean =
        (readValue(name) as? Boolean) ?: if (contains(name)) {
            throw ClassCastException("Appwrite cookie preference is not a Boolean.")
        } else {
            defValue
        }

    override fun edit(): SharedPreferences.Editor =
        EncryptedEditor(delegate.edit(), ::encryptValue)

    private fun migrateLegacyValues() = synchronized(lock) {
        val legacyValues = delegate.all.filterValues {
            it !is String || !it.startsWith(ENCRYPTED_PREFIX)
        }
        if (legacyValues.isEmpty()) return@synchronized

        val editor = delegate.edit()
        legacyValues.forEach { (key, value) ->
            val nonNullValue = value ?: return@forEach
            editor.putString(key, encryptValue(key, nonNullValue))
        }
        check(editor.commit()) { "Could not securely migrate Appwrite cookie preferences." }
    }

    private fun readValue(name: String?): Any? {
        val key = requireNotNull(name) { "Preference key must not be null." }
        return synchronized(lock) {
            val rawValue = delegate.all[key] ?: return@synchronized null
            if (rawValue is String && rawValue.startsWith(ENCRYPTED_PREFIX)) {
                decryptValue(key, rawValue)
            } else {
                val encrypted = encryptValue(key, rawValue)
                check(delegate.edit().putString(key, encrypted).commit()) {
                    "Could not securely migrate Appwrite cookie preference."
                }
                rawValue
            }
        }
    }

    private fun encryptValue(key: String, value: Any): String {
        val typedPayload = when (value) {
            is String -> TYPE_STRING + TYPE_SEPARATOR + value
            is Int -> TYPE_INT + TYPE_SEPARATOR + value.toString()
            is Long -> TYPE_LONG + TYPE_SEPARATOR + value.toString()
            is Float -> TYPE_FLOAT + TYPE_SEPARATOR + value.toString()
            is Boolean -> TYPE_BOOLEAN + TYPE_SEPARATOR + value.toString()
            is Set<*> -> {
                val strings = value.map {
                    it as? String
                        ?: throw IllegalArgumentException("Only String sets are supported.")
                }
                TYPE_STRING_SET + TYPE_SEPARATOR + JSONArray(strings).toString()
            }
            else -> throw IllegalArgumentException(
                "Unsupported Appwrite cookie preference type: " + value.javaClass.name
            )
        }
        val encrypted = NexoKeystoreCrypto.encrypt(
            alias = keyAlias,
            plainText = typedPayload,
            associatedData = associatedData(key)
        )
        return ENCRYPTED_PREFIX + encrypted
    }

    private fun decryptValue(key: String, storedValue: String): Any {
        val encrypted = storedValue.removePrefix(ENCRYPTED_PREFIX)
        val typedPayload = NexoKeystoreCrypto.decrypt(
            alias = keyAlias,
            encodedPayload = encrypted,
            associatedData = associatedData(key)
        )
        val separator = typedPayload.indexOf(TYPE_SEPARATOR)
        require(separator > 0) { "Encrypted Appwrite cookie preference has an invalid type header." }
        val type = typedPayload.substring(0, separator)
        val value = typedPayload.substring(separator + TYPE_SEPARATOR.length)

        return when (type) {
            TYPE_STRING -> value
            TYPE_INT -> value.toInt()
            TYPE_LONG -> value.toLong()
            TYPE_FLOAT -> value.toFloat()
            TYPE_BOOLEAN -> value.toBooleanStrict()
            TYPE_STRING_SET -> {
                val json = JSONArray(value)
                buildSet {
                    for (index in 0 until json.length()) {
                        add(json.getString(index))
                    }
                }
            }
            else -> throw IllegalStateException("Unknown encrypted Appwrite preference type.")
        }
    }

    private fun associatedData(key: String): String =
        preferenceFileName + ":" + key

    private class EncryptedEditor(
        private val delegate: SharedPreferences.Editor,
        private val encrypt: (String, Any) -> String
    ) : SharedPreferences.Editor by delegate {

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            if (value == null) {
                delegate.remove(actualKey)
            } else {
                delegate.putString(actualKey, encrypt(actualKey, value))
            }
            return this
        }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?
        ): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            if (values == null) {
                delegate.remove(actualKey)
            } else {
                delegate.putString(actualKey, encrypt(actualKey, values.toSet()))
            }
            return this
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            delegate.putString(actualKey, encrypt(actualKey, value))
            return this
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            delegate.putString(actualKey, encrypt(actualKey, value))
            return this
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            delegate.putString(actualKey, encrypt(actualKey, value))
            return this
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
            val actualKey = requireNotNull(key) { "Preference key must not be null." }
            delegate.putString(actualKey, encrypt(actualKey, value))
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            delegate.remove(requireNotNull(key) { "Preference key must not be null." })
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            delegate.clear()
            return this
        }

        override fun commit(): Boolean = delegate.commit()

        override fun apply() = delegate.apply()
    }

    private companion object {
        const val ENCRYPTED_PREFIX = "nexo-aesgcm-v1:"
        const val TYPE_SEPARATOR = "\u0000"
        const val TYPE_STRING = "s"
        const val TYPE_INT = "i"
        const val TYPE_LONG = "l"
        const val TYPE_FLOAT = "f"
        const val TYPE_BOOLEAN = "b"
        const val TYPE_STRING_SET = "ss"
        val lock = Any()
    }
}
