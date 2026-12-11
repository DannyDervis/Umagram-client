@file:JvmName("CusThemes")

package com.cusclient

import org.telegram.ui.ActionBar.Theme

// Встроенные темы Umagramm: файлы assets/*.attheme генерирует Tools/cus/gen_themes.py
private class CusTheme(val name: String, val title: String, val asset: String, val bg: Int, val inB: Int, val outB: Int)

private val CUS_THEMES = listOf(
    CusTheme("UmaWhite", "UmaWhite", "uma_white.attheme", 0xFFEEECF3.toInt(), 0xFFFFFFFF.toInt(), 0xFFD7F1B0.toInt()),
    CusTheme("UmaDark", "UmaDark", "uma_dark.attheme", 0xFF1C1714.toInt(), 0xFF2E2621.toInt(), 0xFF3E5A1C.toInt()),
    CusTheme("Classic White", "Классическая белая", "classic_white.attheme", 0xFFEFEFF2.toInt(), 0xFFFFFFFF.toInt(), 0xFFE4E4E8.toInt()),
    CusTheme("Classic Dark", "Классическая тёмная", "classic_dark.attheme", 0xFF141416.toInt(), 0xFF222225.toInt(), 0xFF3A3A3F.toInt()),
)

fun addBuiltinThemes(themes: ArrayList<Theme.ThemeInfo>, dict: HashMap<String, Theme.ThemeInfo>) {
    CUS_THEMES.forEachIndexed { i, t ->
        val info = Theme.ThemeInfo()
        info.name = t.name
        info.assetName = t.asset
        info.previewBackgroundColor = t.bg
        info.previewInColor = t.inB
        info.previewOutColor = t.outB
        info.sortIndex = -4 + i // впереди стандартных
        themes.add(info)
        dict[info.name] = info
    }
}

fun displayName(name: String?): String? = CUS_THEMES.firstOrNull { it.name == name }?.title

/** Активна ли сейчас одна из тем Umagramm (для «пилюль» и прочей отрисовки). */
fun isCusTheme(): Boolean = CUS_THEMES.any { it.name == Theme.getActiveTheme()?.name }
