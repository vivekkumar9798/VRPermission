package io.github.vivekkumar9798.permission.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal object ManifestDeclarations {
    @Volatile
    private var cache: Pair<String, Set<String>>? = null

    fun isDeclared(context: Context, manifestPermission: String): Boolean = manifestPermission in declared(context)

    fun declared(context: Context): Set<String> {
        val pkg = context.packageName
        cache?.let { (cachedPkg, permissions) -> if (cachedPkg == pkg) return permissions }
        val permissions = try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }
            info.requestedPermissions?.toSet().orEmpty()
        } catch (e: PackageManager.NameNotFoundException) {
            emptySet()
        }
        cache = pkg to permissions
        return permissions
    }

    internal fun resetForTests() {
        cache = null
    }
}
