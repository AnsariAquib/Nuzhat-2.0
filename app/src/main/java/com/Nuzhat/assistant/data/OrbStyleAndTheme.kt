package com.Nuzhat.assistant.data

/** Visual style of the 3D orb (the Canvas fallback renderer). */
enum class NovaOrbStyle(val displayName: String) {
    NOVA("Nova"),
    AURORA("Aurora"),
    PLASMA("Plasma"),
    GLASS("Glass"),
    ENERGY("Energy"),
    MINIMAL("Minimal"),
    ARCHER("Archer");

    companion object {
        fun fromStorage(raw: String?): NovaOrbStyle =
            entries.firstOrNull { it.name == raw } ?: NOVA
    }
}

/** App theme mode. */
enum class ThemeMode {
    DARK, LIGHT, SYSTEM;

    companion object {
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}
