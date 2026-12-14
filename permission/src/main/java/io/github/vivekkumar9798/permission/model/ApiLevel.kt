package io.github.vivekkumar9798.permission.model

public data class ApiLevel(val device: Int, val target: Int) {
    val effective: Int get() = minOf(device, target)

    public fun atLeast(level: Int): Boolean = effective >= level

    public companion object {
        public const val M: Int = 23

        public const val O: Int = 26

        public const val P: Int = 28

        public const val Q: Int = 29

        public const val R: Int = 30

        public const val S: Int = 31

        public const val TIRAMISU: Int = 33

        public const val UPSIDE_DOWN_CAKE: Int = 34

        public const val VANILLA_ICE_CREAM: Int = 35

        public const val BAKLAVA: Int = 36

        public const val API_37: Int = 37
    }
}
