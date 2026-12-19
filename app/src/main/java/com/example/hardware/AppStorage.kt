package com.example.hardware

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File
import kotlin.io.OnErrorAction

/**
 * Where AetherV keeps the emulator's data (BIOS, memory cards, save states, core resources).
 *
 * With "all files access" granted the data lives in a normal, user-visible folder
 * (/storage/emulated/0/AetherV) so saves and BIOS files can simply be dropped in with any file
 * manager. Without it the app falls back to its private folder under Android/data, which recent
 * Android versions hide from file managers.
 */
object AppStorage {
    private const val PUBLIC_DIR = "AetherV"

    /** Root the native core was initialised with in this process (it cannot change until restart). */
    @Volatile
    var activeRoot: File? = null

    fun publicRoot(): File = File(Environment.getExternalStorageDirectory(), PUBLIC_DIR)

    fun privateRoot(context: Context): File = context.getExternalFilesDir(null) ?: context.filesDir

    fun hasPublicAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }

    /** The folder AetherV wants to use right now. */
    fun dataRoot(context: Context): File {
        if (hasPublicAccess(context)) {
            val dir = publicRoot()
            if ((dir.isDirectory || dir.mkdirs()) && dir.canWrite()) return dir
        }
        return privateRoot(context)
    }

    /** The folder actually in use: what the core was started with, or what it would start with. */
    fun currentRoot(context: Context): File = activeRoot ?: dataRoot(context)

    fun isPublic(root: File): Boolean = root.absolutePath == publicRoot().absolutePath

    /** True when access was granted after the core started, so the new folder needs an app restart. */
    fun needsRestart(context: Context): Boolean {
        val active = activeRoot ?: return false
        return active.absolutePath != dataRoot(context).absolutePath
    }

    /** Drop folder for save data (BESLES-... folders, .psu files); merged into the folder memory card at launch. */
    fun savesDir(context: Context): File = File(currentRoot(context), "saves")

    /** Creates the sub-folders users are expected to drop files into. */
    fun ensureLayout(context: Context): File {
        val root = dataRoot(context)
        listOf("bios", "memcards", "sstates", "saves").forEach { File(root, it).mkdirs() }
        return root
    }

    /** First use of the public folder: bring over cards/states created while it was private. */
    fun migrateFromPrivate(context: Context) {
        val target = dataRoot(context)
        if (!isPublic(target)) return
        val source = privateRoot(context)
        for (name in listOf("memcards", "sstates")) {
            val from = File(source, name)
            if (from.isDirectory) {
                runCatching {
                    from.copyRecursively(File(target, name), overwrite = false) { _, _ -> OnErrorAction.SKIP }
                }
            }
        }
    }
}
