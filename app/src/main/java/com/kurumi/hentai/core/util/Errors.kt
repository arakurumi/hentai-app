package com.kurumi.hentai.core.util

import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Maps technical failures to short, human readable messages for the UI. */
fun Throwable.userMessage(): String = when (this) {
    is UnknownHostException, is ConnectException -> "No connection. Check your network and try again."
    is SocketTimeoutException -> "The connection timed out. Please try again."
    is HttpException -> when (code()) {
        401, 403 -> "This content is not available."
        404 -> "We could not find that video."
        in 500..599 -> "The server is unavailable right now."
        else -> "The server rejected the request (${code()})."
    }
    is IOException -> "Network error. Check your connection and try again."
    else -> "Something went wrong. Please try again."
}
