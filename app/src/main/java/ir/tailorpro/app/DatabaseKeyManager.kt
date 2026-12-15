package ir.tailorpro.app

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/**
 * Stores only an AES-GCM wrapped SQLCipher passphrase in app preferences.
 * The wrapping key remains non-exportable in Android Keystore.
 */
internal object DatabaseKeyManager {
    private const val KEY_ALIAS = "tailorpro.database.wrap.v1"
    private const val PREFS_NAME = "tailorpro_database_security"
    private const val PREF_WRAPPED_KEY = "wrapped_sqlcipher_passphrase"
    private const val SECURE_DATABASE_NAME = "tailorpro_secure.db"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    fun getOrCreatePassphrase(context: Context): ByteArray {
        System.loadLibrary("sqlcipher")

        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrapped = preferences.getString(PREF_WRAPPED_KEY, null)
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        if (wrapped != null) {
            val wrappingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw IllegalStateException(
                    "کلید امن دیتابیس در Android Keystore پیدا نشد؛ برای جلوگیری از حذف اطلاعات، دیتابیس باز نشد."
                )
            val payload = Base64.decode(wrapped, Base64.NO_WRAP)
            require(payload.size > GCM_IV_LENGTH) { "اطلاعات کلید دیتابیس معتبر نیست." }
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(ciphertext)
        }

        check(!context.getDatabasePath(SECURE_DATABASE_NAME).exists()) {
            "کلید رمزگشایی دیتابیس موجود نیست؛ فایل رمزگذاری‌شده حفظ شد و بازنویسی نمی‌شود."
        }

        // An interrupted first-time setup may leave an unused alias without a wrapped key.
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        val wrappingKey = generator.generateKey()
        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
        val encrypted = cipher.doFinal(passphrase)
        val storedPayload = cipher.iv + encrypted
        val saved = preferences.edit()
            .putString(PREF_WRAPPED_KEY, Base64.encodeToString(storedPayload, Base64.NO_WRAP))
            .commit()
        check(saved) { "ذخیره امن کلید دیتابیس انجام نشد." }
        return passphrase
    }
}
