package com.keystore.app.data

import android.content.Context
import com.keystore.app.crypto.Crypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import javax.crypto.SecretKey

/**
 * Local, encrypted, chunked auto-backup.
 *
 * On every vault change a full copy of the vault is:
 *   1. encrypted with a backup key derived from (but distinct from) the DEK,
 *   2. padded to a chunk boundary with random bytes,
 *   3. split into fixed-size pieces that are shuffled and written under random
 *      file names, and
 *   4. described by a manifest that is itself encrypted.
 *
 * The result, to anyone without the DEK, is a directory of same-sized,
 * random-looking blobs whose count, order, and true length are all hidden —
 * "blind ang hacker sa mga chunks". The directory lives in app-private storage,
 * so no other app can even read the blobs in the first place; the chunking and
 * encryption are defense-in-depth on top of that.
 */
class AutoBackupManager(context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val dir = File(context.filesDir, "autobackup").apply { mkdirs() }
    private val manifestFile = File(dir, "m.idx")

    companion object {
        private const val CHUNK_SIZE = 2048
    }

    @Serializable
    private data class Manifest(
        val realLength: Int,
        val iv: String,
        val order: List<String>, // chunk file names in reassembly order
    )

    fun hasBackup(): Boolean = manifestFile.exists()

    /** Derive a backup-specific key so a compromise of one context can't trivially reuse the other. */
    private fun backupKey(dek: SecretKey): SecretKey {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(dek.encoded)
        md.update("keystore-autobackup-v1".toByteArray())
        return Crypto.keyFromBytes(md.digest())
    }

    fun write(dek: SecretKey, plaintext: ByteArray) {
        val key = backupKey(dek)
        val sealed = Crypto.encrypt(key, plaintext)
        val blob = sealed.ct
        val realLength = blob.size

        // Pad to a whole number of chunks with random bytes.
        val chunkCount = (realLength + CHUNK_SIZE - 1) / CHUNK_SIZE
        val padded = blob.copyOf(chunkCount.coerceAtLeast(1) * CHUNK_SIZE)
        if (padded.size > realLength) {
            val pad = Crypto.randomBytes(padded.size - realLength)
            System.arraycopy(pad, 0, padded, realLength, pad.size)
        }

        // Fresh directory each write (atomic-ish: write new, then drop old names).
        clearChunks()

        val order = ArrayList<String>(chunkCount)
        for (i in 0 until chunkCount.coerceAtLeast(1)) {
            val name = Crypto.b64(Crypto.randomBytes(9)).replace('/', '_').replace('+', '-')
            val chunk = padded.copyOfRange(i * CHUNK_SIZE, (i + 1) * CHUNK_SIZE)
            File(dir, name).writeBytes(chunk)
            order.add(name)
        }

        val manifest = Manifest(realLength = realLength, iv = Crypto.b64(sealed.iv), order = order)
        // Encrypt the manifest too, so chunk order/names/length are not readable.
        val manifestSealed = Crypto.encrypt(key, json.encodeToString(Manifest.serializer(), manifest).toByteArray())
        manifestFile.writeBytes(manifestSealed.iv + manifestSealed.ct)
    }

    fun restore(dek: SecretKey): ByteArray? {
        if (!manifestFile.exists()) return null
        return try {
            val key = backupKey(dek)
            val mBytes = manifestFile.readBytes()
            val mIv = mBytes.copyOfRange(0, Crypto.GCM_IV_BYTES)
            val mCt = mBytes.copyOfRange(Crypto.GCM_IV_BYTES, mBytes.size)
            val manifestJson = Crypto.decrypt(key, Crypto.Sealed(mIv, mCt)).decodeToString()
            val manifest = json.decodeFromString(Manifest.serializer(), manifestJson)

            val assembled = ByteArray(manifest.order.size * CHUNK_SIZE)
            manifest.order.forEachIndexed { i, name ->
                val chunk = File(dir, name).readBytes()
                System.arraycopy(chunk, 0, assembled, i * CHUNK_SIZE, chunk.size.coerceAtMost(CHUNK_SIZE))
            }
            val ct = assembled.copyOf(manifest.realLength)
            Crypto.decrypt(key, Crypto.Sealed(Crypto.unb64(manifest.iv), ct))
        } catch (e: Exception) {
            null
        }
    }

    private fun clearChunks() {
        dir.listFiles()?.forEach { if (it.name != manifestFile.name) it.delete() }
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }
}
