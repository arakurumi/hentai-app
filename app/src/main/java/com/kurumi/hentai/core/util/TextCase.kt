package com.kurumi.hentai.core.util

import java.util.Locale

/**
 * Title-cases each word while preserving existing capitals: "slice of life" becomes
 * "Slice Of Life", and "3D" stays "3D". Used for genre labels only; the stored value
 * sent to the catalogue keeps its original casing.
 */
fun String.toTitleCaseWords(): String = split(' ').joinToString(" ") { word ->
    word.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.ROOT) else char.toString()
    }
}
