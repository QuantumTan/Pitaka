package com.pitaka.app.domain.calculator

import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs [block] and wraps the result in [Result], rethrowing [CancellationException]
 * so structured coroutine cancellation is never swallowed.
 */
inline fun <R> suspendRunCatching(block: () -> R): Result<R> {
    return try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}
