package app.lazydex.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine as stdlibCombine

private data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

fun <T1, T2, T3, T4, T5, T6, R> combine(
    f1: Flow<T1>,
    f2: Flow<T2>,
    f3: Flow<T3>,
    f4: Flow<T4>,
    f5: Flow<T5>,
    f6: Flow<T6>,
    transform: suspend (T1, T2, T3, T4, T5, T6) -> R
): Flow<R> = stdlibCombine(
    stdlibCombine(f1, f2, f3, f4, f5, ::Quint),
    f6
) { q, t6 -> transform(q.first, q.second, q.third, q.fourth, q.fifth, t6) }

fun <T1, T2, T3, T4, T5, T6, T7, R> combine(
    f1: Flow<T1>,
    f2: Flow<T2>,
    f3: Flow<T3>,
    f4: Flow<T4>,
    f5: Flow<T5>,
    f6: Flow<T6>,
    f7: Flow<T7>,
    transform: suspend (T1, T2, T3, T4, T5, T6, T7) -> R
): Flow<R> = stdlibCombine(
    stdlibCombine(f1, f2, f3, f4, f5, ::Quint),
    stdlibCombine(f6, f7, ::Pair)
) { q, p -> transform(q.first, q.second, q.third, q.fourth, q.fifth, p.first, p.second) }

fun <T1, T2, T3, T4, T5, T6, T7, T8, T9, R> combine(
    f1: Flow<T1>,
    f2: Flow<T2>,
    f3: Flow<T3>,
    f4: Flow<T4>,
    f5: Flow<T5>,
    f6: Flow<T6>,
    f7: Flow<T7>,
    f8: Flow<T8>,
    f9: Flow<T9>,
    transform: suspend (T1, T2, T3, T4, T5, T6, T7, T8, T9) -> R
): Flow<R> = stdlibCombine(
    stdlibCombine(f1, f2, f3, f4, f5, ::Quint),
    stdlibCombine(f6, f7, f8, f9, ::Quad)
) { q5, q4 ->
    transform(
        q5.first, q5.second, q5.third, q5.fourth, q5.fifth,
        q4.first, q4.second, q4.third, q4.fourth
    )
}
