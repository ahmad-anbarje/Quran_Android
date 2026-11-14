package com.readqurantoday.quran

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

private val workers = Executors.newCachedThreadPool()
private val main = Handler(Looper.getMainLooper())

/** Runs [work] off the main thread, then hands what it made to [done] on the main thread. */
fun <T> offMain(work: () -> T, done: (T) -> Unit) = workers.execute {
    val made = work()
    main.post { done(made) }
}
