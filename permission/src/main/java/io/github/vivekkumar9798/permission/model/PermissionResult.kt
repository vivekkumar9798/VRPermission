package io.github.vivekkumar9798.permission.model

public class PermissionResult(
    public val statuses: Map<Permission, PermissionStatus>,
    public val tag: String? = null,
) {
    public val permissions: List<Permission> get() = statuses.keys.toList()

    public val allGranted: Boolean get() = statuses.values.all { it.isGranted }

    public val allUsable: Boolean get() = statuses.values.all { it.isUsable }

    public val granted: List<Permission> get() = filter { it.isGranted }

    public val limited: List<Permission> get() = filter { it is PermissionStatus.Limited }

    public val denied: List<Permission> get() = filter { !it.isUsable }

    public val requiresSettings: List<Permission> get() = filter { it.requiresSettings }

    public val permanentlyDenied: List<Permission> get() = filter { it === PermissionStatus.PermanentlyDenied }

    public val unavailable: List<Permission> get() = filter { it is PermissionStatus.Unavailable }

    public operator fun get(permission: Permission): PermissionStatus? = statuses[permission]

    public fun isGranted(permission: Permission): Boolean = statuses[permission]?.isGranted == true

    private fun filter(predicate: (PermissionStatus) -> Boolean) = statuses.filterValues(predicate).keys.toList()

    override fun toString(): String = "PermissionResult(tag=$tag, statuses=$statuses)"
    override fun equals(other: Any?): Boolean = other is PermissionResult && other.statuses == statuses && other.tag == tag
    override fun hashCode(): Int = 31 * statuses.hashCode() + (tag?.hashCode() ?: 0)
}
