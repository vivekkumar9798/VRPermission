package io.github.vivekkumar9798.permission.model

class PermissionResult(
    val statuses: Map<Permission, PermissionStatus>,
    val tag: String? = null,
) {
    val permissions: List<Permission> get() = statuses.keys.toList()

    val allGranted: Boolean get() = statuses.values.all { it.isGranted }

    val allUsable: Boolean get() = statuses.values.all { it.isUsable }

    val granted: List<Permission> get() = filter { it.isGranted }

    val limited: List<Permission> get() = filter { it is PermissionStatus.Limited }

    val denied: List<Permission> get() = filter { !it.isUsable }

    val requiresSettings: List<Permission> get() = filter { it.requiresSettings }

    val permanentlyDenied: List<Permission> get() = filter { it === PermissionStatus.PermanentlyDenied }

    val unavailable: List<Permission> get() = filter { it is PermissionStatus.Unavailable }

    operator fun get(permission: Permission): PermissionStatus? = statuses[permission]

    fun isGranted(permission: Permission): Boolean = statuses[permission]?.isGranted == true

    private fun filter(predicate: (PermissionStatus) -> Boolean) = statuses.filterValues(predicate).keys.toList()

    override fun toString(): String = "PermissionResult(tag=$tag, statuses=$statuses)"
    override fun equals(other: Any?) = other is PermissionResult && other.statuses == statuses && other.tag == tag
    override fun hashCode() = 31 * statuses.hashCode() + (tag?.hashCode() ?: 0)
}
