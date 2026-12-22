package pl.charlie.repertuar.ui

enum class ThemePreference(val storageValue: String, val label: String, val tag: String) {
    System("system", "Systemowy", "theme-system"),
    Light("light", "Jasny", "theme-light"),
    Dark("dark", "Ciemny (OLED)", "theme-dark");

    companion object {
        fun fromStorage(value: String?): ThemePreference =
            entries.firstOrNull { it.storageValue == value } ?: System
    }
}
