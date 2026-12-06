package com.mybot.igreply

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The app's secrets at rest.
 *
 * The rules, the AI keys and the bridge token used to sit in the preferences file as plain
 * text. Now each one is stored as AES-GCM ciphertext, and the AES key lives in the Android
 * Keystore: it is generated on the phone, never leaves it, and cannot be read back, not
 * even by this app. A stored secret carries a "v1:" prefix, so a value without the prefix
 * is old plain text and gets encrypted once on the next start.
 *
 * If the Keystore is unusable (an emulator with no secure hardware, a backup restored onto
 * another phone) nothing breaks: a write falls back to plain text and a read hands back
 * whatever is stored, so the bot keeps replying on a device where the Keystore refuses.
 */
object Sec {

    private const val ALIAS = "replix_secrets_v1"
    private const val MARK = "v1:"

    /** The values that must not sit in the preferences file as plain text. */
    val KEYS = listOf("rules2", "openaiKey", "geminiKey", "bridgeToken")

    private val plain = HashMap<String, String>()   // key -> the last value we decrypted
    private val seen = HashMap<String, String>()    // key -> the ciphertext it came from

    private fun ks(): KeyStore? = try {
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    } catch (t: Throwable) {
        null
    }

    private fun key(c: Context): SecretKey? {
        return try {
            val store = ks() ?: return null
            val there = (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (there != null) {
                there
            } else {
                val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                gen.init(
                    KeyGenParameterSpec.Builder(
                        ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setUserAuthenticationRequired(false)
                        .build()
                )
                gen.generateKey()
            }
        } catch (t: Throwable) {
            Crash.note(c, "sec", t)
            null
        }
    }

    private fun enc(c: Context, text: String): String? {
        val k = key(c) ?: return null
        return try {
            val iv = ByteArray(12)
            SecureRandom().nextBytes(iv)
            val ci = Cipher.getInstance("AES/GCM/NoPadding")
            ci.init(Cipher.ENCRYPT_MODE, k, GCMParameterSpec(128, iv))
            val body = ci.doFinal(text.toByteArray(Charsets.UTF_8))
            MARK + b64(iv) + ":" + b64(body)
        } catch (t: Throwable) {
            Crash.note(c, "sec", t)
            null
        }
    }

    private fun dec(c: Context, stored: String): String? {
        if (!stored.startsWith(MARK)) return null
        val k = key(c) ?: return null
        return try {
            val cut = stored.substring(MARK.length).split(":")
            if (cut.size != 2) return null
            val ci = Cipher.getInstance("AES/GCM/NoPadding")
            ci.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, unb64(cut[0])))
            String(ci.doFinal(unb64(cut[1])), Charsets.UTF_8)
        } catch (t: Throwable) {
            Crash.note(c, "sec", t)
            null
        }
    }

    /** Read a secret. Values written before this existed come back as they are. */
    fun read(c: Context, k: String, def: String): String {
        val stored = Store.getS(c, k, "")
        if (stored.isEmpty()) return def
        if (!stored.startsWith(MARK)) return stored
        synchronized(plain) {
            if (seen[k] == stored) plain[k]?.let { return it }
        }
        val text = dec(c, stored) ?: return def
        synchronized(plain) {
            seen[k] = stored
            plain[k] = text
        }
        return text
    }

    /** Write a secret as ciphertext, or as plain text if the Keystore is not usable. */
    fun write(c: Context, k: String, v: String) {
        val sealed = enc(c, v)
        if (sealed == null) {
            Store.setS(c, k, v)
            synchronized(plain) { seen.remove(k); plain[k] = v }
            return
        }
        Store.setS(c, k, sealed)
        synchronized(plain) {
            seen[k] = sealed
            plain[k] = v
        }
    }

    /** Encrypt what is still plain text. Safe to run on every start: it skips what it sealed. */
    fun migrate(c: Context) {
        for (k in KEYS) {
            val stored = Store.getS(c, k, "")
            if (stored.isEmpty() || stored.startsWith(MARK)) continue
            write(c, k, stored)
        }
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
}
