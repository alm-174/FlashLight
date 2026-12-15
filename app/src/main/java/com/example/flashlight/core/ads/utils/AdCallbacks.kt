package com.example.flashlight.core.ads.utils

import java.util.concurrent.atomic.AtomicBoolean

internal fun once(block: () -> Unit): () -> Unit {
    val called = AtomicBoolean(false)
    return {
        if (called.compareAndSet(false, true)) {
            block()
        }
    }
}

internal fun <T> onceWithValue(block: (T) -> Unit): (T) -> Unit {
    val called = AtomicBoolean(false)
    return { value ->
        if (called.compareAndSet(false, true)) block(value)
    }
}