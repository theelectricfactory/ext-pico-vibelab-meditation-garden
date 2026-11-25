package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.resource.TextureResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async

private const val TAG = "LoadQueue"

/**
 * Reads the big files off the main thread, so the app can ask for what it will need first and carry on building the
 * scene while it is read. There are two lanes, each strictly one thing at a time and in the order it was asked for:
 * one for pictures and one for the garden model, which is by far the slowest thing to read (several seconds) and so
 * has a lane of its own, reading while the pictures are read beside it, instead of holding them up.
 *
 * A file that cannot be read comes back as null and is logged: the app skips it and carries on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class LoadQueue(private val scope: CoroutineScope) {
    /** Which lane a request goes in. */
    enum class Lane { PICTURES, MODEL }

    // A dispatcher that runs one coroutine at a time, in the order they were started: that is what makes a lane in order.
    private val pictures: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val model: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    /** Asks for [load] to run in the background, in [lane], after everything asked for before it in that lane. [label] names it in the warning if it fails. */
    fun <T : Any> request(label: String, lane: Lane = Lane.PICTURES, load: () -> T): Deferred<T?> =
        scope.async(if (lane == Lane.PICTURES) pictures else model) {
            try {
                load()
            } catch (e: Exception) {
                Log.w(TAG, "could not load $label: ${e.message}")
                null
            }
        }

    /** Asks for the texture at [path] in the assets. */
    fun texture(path: String): Deferred<TextureResource?> = request(path) { TextureResource.load(path) }
}
