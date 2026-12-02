package com.kurumi.hentai.core.util

import java.util.Locale

fun String.toTitleCaseWords(): String = split(' ').joinToString(" ") { word ->
    word.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.ROOT) else char.toString()
    }
}
