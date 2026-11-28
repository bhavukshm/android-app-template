package com.example.template.core.network

import kotlinx.coroutines.CancellationException

/**
 * UiState: a tiny sealed hierarchy describing an async operation as seen by the UI.
 *
 * Legacy mapping: replaces the "isLoading boolean + nullable data + nullable error" trio you used to
 * push through LiveData. A `when (state)` over a sealed type is exhaustive, so the compiler forces
 * you to handle every case.
 *
 * Self-contained: depends only on kotlinx.coroutines (for CancellationException).
 */
sealed interface UiState<out T> {
    /** Nothing requested yet (e.g. form not submitted). */
    data object Idle : UiState<Nothing>

    /** Request in flight; show a spinner. */
    data object Loading : UiState<Nothing>

    /** Request succeeded with [data]. */
    data class Success<T>(val data: T) : UiState<T>

    /** Request failed; [message] is user-presentable, [cause] is kept for logging. */
    data class Error(val message: String, val cause: Throwable? = null) : UiState<Nothing>
}

/** Converts a Kotlin [Result] (what ApiClient returns) into a [UiState] for the screen. */
fun <T> Result<T>.toUiState(): UiState<T> = fold(
    onSuccess = { UiState.Success(it) },
    onFailure = { UiState.Error(it.message ?: it::class.simpleName ?: "Unknown error", it) },
)

/** Maps the success payload while leaving Idle/Loading/Error untouched. */
inline fun <T, R> UiState<T>.map(transform: (T) -> R): UiState<R> = when (this) {
    is UiState.Success -> UiState.Success(transform(data))
    is UiState.Error -> this
    UiState.Idle -> UiState.Idle
    UiState.Loading -> UiState.Loading
}

/**
 * Like the stdlib `runCatching`, but re-throws [CancellationException].
 *
 * Why: swallowing cancellation breaks structured concurrency (a cancelled ViewModel scope would keep
 * running). Always prefer this over `runCatching` around suspend calls.
 */
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}
