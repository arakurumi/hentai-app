package com.kurumi.hentai.ui.components

import androidx.compose.ui.unit.dp

/**
 * Spacing shared by the library tabs (Search, Favorites, History) so the three pages line up
 * even though they hold different content.
 */
object LibraryLayout {

    /** Side inset for page headers, the search field and every grid. */
    val ScreenInset = 16.dp

    /** Top inset before a page header. */
    val HeaderTop = 16.dp

    /** Gap between the header block and the content below it. */
    val HeaderGap = 16.dp

    /** Gap between grid columns. */
    val ColumnGap = 12.dp

    /** Gap between grid rows. */
    val RowGap = 16.dp

    /** Bottom scroll inset so the last row clears the navigation bar. */
    val BottomInset = 24.dp
}
