package com.keystore.app.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * The category an entry belongs to. This is the "unsa ni na key" grouping the
 * user asked for — every entry is filed under one of these.
 */
enum class EntryCategory(val label: String) {
    ACCOUNT("Account"),
    PASSWORD("Password"),
    TWO_FACTOR("2FA / Authenticator"),
    RECOVERY_KEY("Recovery Keys"),
    SECURE_NOTE("Secure Note"),
    CARD("Card / PIN"),
    WIFI("Wi-Fi"),
    OTHER("Other");
}

/**
 * The kind of a single field inside an entry. Drives the icon, keyboard,
 * masking behaviour, and (for TOTP) live code generation.
 */
enum class FieldType {
    TEXT,
    USERNAME,
    EMAIL,
    PASSWORD,
    PIN,
    URL,
    PHONE,
    TOTP,        // value is a Base32 2FA secret
    RECOVERY,    // one recovery / backup code
    NOTE;

    /** Whether the value should be masked by default in the UI. */
    val secret: Boolean
        get() = this == PASSWORD || this == PIN || this == TOTP || this == RECOVERY
}

@Serializable
data class CustomField(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val value: String,
    val type: FieldType = FieldType.TEXT,
    // TOTP-only parameters (parsed from an otpauth:// URI). Ignored otherwise.
    val period: Int = 30,
    val digits: Int = 6,
    val algorithm: String = "SHA1",
)

@Serializable
data class VaultEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: EntryCategory = EntryCategory.ACCOUNT,
    val fields: List<CustomField> = emptyList(),
    val notes: String = "",
    val favorite: Boolean = false,
    // Website / domain — used to pick a logo and shown on the card.
    val website: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    /** First TOTP secret in this entry, if any (used to render a live code). */
    fun totpField(): CustomField? = fields.firstOrNull { it.type == FieldType.TOTP }

    fun hasTotp(): Boolean = totpField() != null

    /** Best "who is this for" line for the card: email/username if present. */
    fun accountLine(): String? = fields.firstOrNull {
        it.type == FieldType.EMAIL || it.type == FieldType.USERNAME
    }?.value
}

/**
 * The whole decrypted vault. Serialized to JSON and then AES-256-GCM encrypted
 * with the DEK before it ever touches disk.
 */
@Serializable
data class Vault(
    val schemaVersion: Int = 1,
    val entries: List<VaultEntry> = emptyList(),
) {
    fun upsert(entry: VaultEntry): Vault {
        val idx = entries.indexOfFirst { it.id == entry.id }
        return if (idx >= 0) {
            copy(entries = entries.toMutableList().also { it[idx] = entry })
        } else {
            copy(entries = entries + entry)
        }
    }

    fun delete(id: String): Vault = copy(entries = entries.filterNot { it.id == id })
}
