package com.keystore.app.security

import android.content.Context
import android.os.Build
import android.os.Debug
import android.provider.Settings
import java.io.File

/**
 * Detects device states that weaken the guarantees a secrets vault relies on:
 * Developer Options, USB (ADB) debugging, and obvious signs of root. When any of
 * these are on, an attacker with physical access has far easier paths to the
 * app's data, so the app refuses to unlock until they're turned off.
 *
 * None of these checks are bulletproof (root especially is an arms race), and
 * bootloader/OEM-unlock state can't be read reliably from an app — this is a
 * speed bump against casual tampering, not a defeat for a determined attacker.
 */
object SecurityGate {

    data class Status(
        val developerOptions: Boolean,
        val usbDebugging: Boolean,
        val rooted: Boolean,
        val debuggerAttached: Boolean,
    ) {
        val isCompromised: Boolean
            get() = developerOptions || usbDebugging || rooted || debuggerAttached

        fun reasons(): List<String> = buildList {
            if (developerOptions) add("Developer Options is enabled")
            if (usbDebugging) add("USB debugging (ADB) is enabled")
            if (rooted) add("This device looks rooted")
            if (debuggerAttached) add("A debugger is attached")
        }
    }

    fun check(context: Context): Status {
        val resolver = context.contentResolver
        val dev = Settings.Global.getInt(resolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        val adb = Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) == 1
        val debugger = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        return Status(
            developerOptions = dev,
            usbDebugging = adb,
            rooted = isRooted(),
            debuggerAttached = debugger,
        )
    }

    private val suPaths = arrayOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
        "/system/app/Superuser.apk", "/system/xbin/daemonsu",
        "/data/local/xbin/su", "/data/local/bin/su", "/data/local/su",
        "/vendor/bin/su", "/system/sd/xbin/su",
    )

    private fun isRooted(): Boolean {
        // Test-keys build (common on custom/rooted ROMs).
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) return true
        // Any su binary present.
        return suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }
}
