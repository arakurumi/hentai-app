package com.kurumi.hentai.domain.model

/** A browsable genre supplied by the active source. */
data class Category(
    val id: String,
    val name: String,
    val count: Int = 0,
)
