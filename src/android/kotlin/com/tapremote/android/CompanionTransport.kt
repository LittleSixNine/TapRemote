package com.tapremote.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.jrs8205.appletvremote.protocol.crypto.Ed25519KeyPair
import com.jrs8205.appletvremote.protocol.pairing.ControllerIdentity
import com.jrs8205.appletvremote.protocol.pairing.Credentials
import java.io.*
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CompanionTransport(context: Context) : CompanionLink(DeviceKeys(context)) { internal val app=context.applicationContext }

internal class DeviceKeys(context: Context, private val details:Boolean=false) : PairStore {
    private val prefs = context.getSharedPreferences(if(details)"airplay" else "paired", Context.MODE_PRIVATE)
    private fun key(create: Boolean): SecretKey {
        val alias = if(details)"remote.airplay.v1" else "remote.pair.v1"
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create)
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return generator.generateKey()
    }

    override fun save(name: String, credentials: Credentials) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(true))
        cipher.updateAAD(name.toByteArray())
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(credentials.controller.pairingId)
            out.writeUTF(credentials.controller.displayName)
            out.write(credentials.controller.signingKey.seed)
            out.write(credentials.accessoryPublicKey)
            out.write(credentials.accessoryId)
        }
        val plain = bytes.toByteArray()
        val encrypted = try { cipher.doFinal(plain) } finally { plain.fill(0) }
        check(cipher.iv.size == 12)
        check(prefs.edit().putString(name, Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)).commit())
    }

    override fun load(name: String): Credentials? {
        val raw = Base64.decode(prefs.getString(name, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, raw, 0, 12))
        cipher.updateAAD(name.toByteArray())
        val plain = cipher.doFinal(raw, 12, raw.size - 12)
        return try {
            DataInputStream(plain.inputStream()).use { input ->
                val id = input.readUTF()
                val label = input.readUTF()
                val seed = ByteArray(32).also(input::readFully)
                val publicKey = ByteArray(32).also(input::readFully)
                Credentials(ControllerIdentity(id, Ed25519KeyPair(seed), label), input.readBytes(), publicKey)
            }
        } finally { plain.fill(0) }
    }

    fun forget(name: String) = prefs.edit().remove(name).commit()
}
