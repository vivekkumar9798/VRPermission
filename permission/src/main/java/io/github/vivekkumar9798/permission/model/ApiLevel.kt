package io.github.vivekkumar9798.permission.model

data class ApiLevel(val device: Int, val target: Int) {
    val effective: Int get() = minOf(device, target)

    fun atLeast(level: Int): Boolean = effective >= level

    companion object {
        const val M = 23

        const val O = 26

        const val P = 28

        const val Q = 29

        const val R = 30

        const val S = 31

        const val TIRAMISU = 33

        const val UPSIDE_DOWN_CAKE = 34

        const val VANILLA_ICE_CREAM = 35

        const val BAKLAVA = 36

        const val API_37 = 37
    }
}
