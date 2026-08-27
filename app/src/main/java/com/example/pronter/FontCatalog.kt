package com.example.pronter

import android.graphics.Typeface

/**
 * Lista de fuentes disponibles para el teleprompter, compartida entre
 * la pantalla de ajustes (MainActivity) y la pantalla del teleprompter.
 */
object FontCatalog {
    val names = arrayOf(
        "Sans Serif",
        "Serif",
        "Monoespaciada",
        "Sans Serif Condensada",
        "Sans Serif Negra"
    )

    private val typefaces = arrayOf(
        Typeface.SANS_SERIF,
        Typeface.SERIF,
        Typeface.MONOSPACE,
        Typeface.create("sans-serif-condensed", Typeface.NORMAL),
        Typeface.create("sans-serif-black", Typeface.NORMAL)
    )

    fun get(index: Int): Typeface = typefaces.getOrElse(index) { Typeface.DEFAULT }
}
