package com.onyxplayer.data

enum class UiStyle(
    val storageKey: String,
    val title: String,
    val description: String
) {
    Standard("standard", "Стандартный", "Классический дизайн Onyx Player"),
    Tiling("tiling", "Modern Tiling WM", "Hyprland / Wayland · waybar · TUI");

    companion object {
        fun fromKey(key: String?): UiStyle = entries.firstOrNull { it.storageKey == key } ?: Standard
    }
}
