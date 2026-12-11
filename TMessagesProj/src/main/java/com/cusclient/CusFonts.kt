package com.cusclient

import android.graphics.Typeface
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import java.io.File

/**
 * Шрифт приложения — список как на экране «Оформление» в макете.
 * 0 Telegram · 1 M PLUS Rounded · 2 Nunito · 3 Системный · 4 Roboto Condensed · 5 Serif · 6 Roboto Mono · 7 свой файл
 */
object CusFonts {
    const val TELEGRAM = 0
    const val ROUNDED = 1
    const val NUNITO = 2
    const val SYSTEM = 3
    const val CONDENSED = 4
    const val SERIF = 5
    const val MONO = 6
    const val CUSTOM = 7

    class Font(val id: Int, val name: String, val desc: String)

    @JvmField
    val RECOMMENDED = listOf(
        Font(TELEGRAM, "Telegram", "Стандартный шрифт Telegram (Roboto)"),
        Font(ROUNDED, "M PLUS Rounded", "Округлый и мягкий"),
        Font(NUNITO, "Nunito", "Мягкий и аккуратный"),
    )

    @JvmField
    val BASE = listOf(
        Font(SYSTEM, "Системный", "Шрифт телефона"),
        Font(CONDENSED, "Roboto Condensed", "Узкий"),
        Font(SERIF, "Serif", "С засечками"),
        Font(MONO, "Roboto Mono", "Моноширинный"),
    )

    @JvmStatic
    fun nameOf(id: Int): String = when (id) {
        CUSTOM -> customFontName.ifEmpty { "Свой шрифт" }
        else -> (RECOMMENDED + BASE).firstOrNull { it.id == id }?.name ?: "Telegram"
    }

    private val cache = HashMap<String, Typeface?>()

    private fun asset(path: String): Typeface? = cache.getOrPut("a:$path") {
        try { Typeface.createFromAsset(ApplicationLoader.applicationContext.assets, path) } catch (e: Exception) { null }
    }

    private fun assetOr(path: String, fallback: String): Typeface? = asset(path) ?: asset(fallback)

    /** Файл своего шрифта (копия в памяти приложения). */
    @JvmStatic
    fun customFile(): File = File(ApplicationLoader.applicationContext.filesDir, "cus_font")

    private fun custom(): Typeface? = cache.getOrPut("custom") {
        val f = customFile()
        if (!f.exists()) null else try { Typeface.createFromFile(f) } catch (e: Exception) { null }
    }

    /** Пара (обычный, жирный) для шрифта id. null — оставить шрифт Telegram. */
    @JvmStatic
    fun pair(id: Int): Pair<Typeface, Typeface>? {
        val r: Typeface?
        val b: Typeface?
        when (id) {
            ROUNDED -> { r = asset("fonts/cus_rounded_regular.ttf"); b = asset("fonts/cus_rounded_bold.ttf") }
            NUNITO -> { r = assetOr("fonts/cus_nunito_regular.ttf", "fonts/rregular.ttf"); b = asset("fonts/nunito_extrabold.ttf") }
            SYSTEM -> { r = sysDefault; b = Typeface.create(sysDefault, Typeface.BOLD) }
            CONDENSED -> { r = Typeface.create("sans-serif-condensed", Typeface.NORMAL); b = asset("fonts/rcondensedbold.ttf") }
            SERIF -> { r = Typeface.create(Typeface.SERIF, Typeface.NORMAL); b = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
            MONO -> { r = asset("fonts/rmono.ttf"); b = Typeface.create(asset("fonts/rmono.ttf"), Typeface.BOLD) }
            CUSTOM -> { r = custom(); b = r?.let { Typeface.create(it, Typeface.BOLD) } }
            else -> return null
        }
        if (r == null) return null
        return r to (b ?: r)
    }

    /** Системный шрифт до подмены Typeface.DEFAULT. */
    private val sysDefault: Typeface = Typeface.DEFAULT

    /** Подмена для AndroidUtilities.getTypeface/bold. null — оставить как есть. */
    @JvmStatic
    fun override(assetPath: String?): Typeface? {
        if (assetPath == null) return null
        val p = pair(appFont) ?: return null
        return when (assetPath) {
            AndroidUtilities.TYPEFACE_ROBOTO_REGULAR -> p.first
            AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM,
            AndroidUtilities.TYPEFACE_ROBOTO_EXTRA_BOLD,
            AndroidUtilities.TYPEFACE_ROBOTO_CONDENSED_BOLD -> p.second
            else -> null
        }
    }

    /** Обычный текст (TextView без своего шрифта) идёт через Typeface.DEFAULT — подменяем его при старте. */
    @JvmStatic
    fun applyDefault() {
        if (appFont == TELEGRAM || appFont == SYSTEM) return
        val (r, b) = pair(appFont) ?: return
        try {
            for ((field, tf) in listOf("DEFAULT" to r, "SANS_SERIF" to r, "DEFAULT_BOLD" to b)) {
                val f = Typeface::class.java.getDeclaredField(field)
                f.isAccessible = true
                f.set(null, tf)
            }
        } catch (e: Throwable) {
            // на части прошивок поле нельзя заменить — тогда меняются только заголовки и жирный текст
        }
    }

    /** Шрифт для строки списка / предпросмотра (без учёта текущего выбора). */
    @JvmStatic
    fun preview(id: Int, bold: Boolean): Typeface {
        if (id == TELEGRAM) return (if (bold) asset("fonts/rmedium.ttf") else asset("fonts/rregular.ttf")) ?: sysDefault
        val p = pair(id) ?: return sysDefault
        return if (bold) p.second else p.first
    }

    @JvmStatic
    fun dropCustomCache() { cache.remove("custom") }
}
