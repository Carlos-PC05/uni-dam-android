package com.example.aplicacion.data.cash

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.aplicacion.data.investment.PendingInvestmentStore
import com.example.aplicacion.model.Investment
import com.example.aplicacion.model.InvestmentType
import com.example.aplicacion.model.Valuation
import com.example.aplicacion.model.InitialBalance
import com.example.aplicacion.model.Movement
import com.example.aplicacion.model.MovementCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Conserva un cambio de efectivo hasta confirmar su resultado remoto. */
data class PendingCashChange(val id: String, val cents: Long, val original: InitialBalance?)

/** Guarda por cuenta los envíos pendientes de movimientos y de efectivo. */
interface PendingCashStore {
    suspend fun load(uid: String): Movement?
    suspend fun save(uid: String, movement: Movement)
    suspend fun clear(uid: String)
    suspend fun loadChange(uid: String): PendingCashChange?
    suspend fun saveChange(uid: String, change: PendingCashChange)
    suspend fun clearChange(uid: String)
}

@Singleton
class FilePendingCashStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : PendingCashStore, PendingInvestmentStore {
    private val key: SecretKey by lazy {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(
                    KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build())
                generateKey()
            }
    }

    override suspend fun load(uid: String): Movement? =
        read(uid, "movement")?.let { data ->
            Movement(
                data.getString("id"),
                data.getLong("centimos"),
                LocalDate.ofEpochDay(data.getLong("dia")),
                MovementCategory.valueOf(data.getString("categoria")),
                data.getString("nota"),
            )
        }

    override suspend fun save(uid: String, movement: Movement) = write(uid, "movement", JSONObject()
        .put("id", movement.id)
        .put("centimos", movement.cents)
        .put("dia", movement.date.toEpochDay())
        .put("categoria", movement.category.name)
        .put("nota", movement.note))

    override suspend fun clear(uid: String) = delete(uid, "movement")

    override suspend fun loadChange(uid: String): PendingCashChange? =
        read(uid, "cash-change")?.let { data ->
            val original = data.optJSONObject("original")?.let {
                InitialBalance(
                    it.getLong("centimos"), LocalDate.ofEpochDay(it.getLong("dia")),
                    if (it.has("revision")) it.getString("revision") else null,
                )
            }
            PendingCashChange(data.getString("id"), data.getLong("centimos"), original)
        }

    override suspend fun saveChange(uid: String, change: PendingCashChange) {
        val data = JSONObject().put("id", change.id).put("centimos", change.cents)
        change.original?.let {
            data.put("original", JSONObject().put("centimos", it.cents)
                .put("dia", it.date.toEpochDay()).put("revision", it.revision))
        }
        write(uid, "cash-change", data)
    }

    override suspend fun clearChange(uid: String) = delete(uid, "cash-change")

    override suspend fun loadInvestment(uid: String): Investment? =
        read(uid, "investment")?.let { data ->
            Investment(
                id = data.getString("id"),
                name = data.getString("nombre"),
                type = InvestmentType.valueOf(data.getString("tipo")),
                ticker = data.optString("ticker").ifEmpty { null },
                purchase = data.getJSONObject("compra").toValuation(),
                current = data.optJSONObject("actual")?.toValuation(),
            )
        }

    override suspend fun saveInvestment(uid: String, investment: Investment) =
        write(uid, "investment", JSONObject()
            .put("id", investment.id)
            .put("nombre", investment.name)
            .put("tipo", investment.type.name)
            .put("ticker", investment.ticker)
            .put("compra", investment.purchase.toJson())
            .put("actual", investment.current?.toJson()))

    override suspend fun clearInvestment(uid: String) = delete(uid, "investment")

    private fun Valuation.toJson() = JSONObject()
        .put("dia", date.toEpochDay())
        .put("centimos", cents)

    private fun JSONObject.toValuation() = Valuation(
        LocalDate.ofEpochDay(getLong("dia")),
        getLong("centimos"),
    )

    private suspend fun read(uid: String, kind: String): JSONObject? = withContext(Dispatchers.IO) {
        val file = file(uid, kind)
        val bytes = try {
            synchronized(fileLock) { file.readFully() }
        } catch (error: FileNotFoundException) {
            if (file.baseFile.exists()) throw error
            return@withContext null
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = bytes.copyOfRange(0, IV_SIZE)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(associatedData(uid, kind))
        JSONObject(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString())
    }

    private suspend fun write(uid: String, kind: String, data: JSONObject) = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(associatedData(uid, kind))
        check(cipher.iv.size == IV_SIZE)
        val encrypted = cipher.iv + cipher.doFinal(data.toString().encodeToByteArray())

        val file = file(uid, kind)
        synchronized(fileLock) {
            val stream = file.startWrite()
            try {
                stream.write(encrypted)
                stream.fd.sync()
            } catch (error: Exception) {
                file.failWrite(stream)
                throw error
            }
            file.finishWrite(stream)
            check(file.readFully().contentEquals(encrypted))
        }
    }

    private suspend fun delete(uid: String, kind: String) = withContext(Dispatchers.IO) {
        val file = file(uid, kind)
        synchronized(fileLock) {
            file.delete()
            check(!file.baseFile.exists())
        }
    }

    private fun file(uid: String, kind: String) =
        AtomicFile(File(context.noBackupFilesDir, "pending-$kind-${Uri.encode(uid)}"))

    // Conserva la autenticación de archivos de movimientos creados por versiones anteriores.
    private fun associatedData(uid: String, kind: String) =
        (if (kind == "movement") uid else "$kind:$uid").encodeToByteArray()

    private companion object {
        const val KEY_ALIAS = "pending-movement"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        val fileLock = Any()
    }
}
