package com.pico.theelectricfactory.vibelab.meditation

/**
 * The numbers behind how the app loads and shows its things, as plain data. The order
 * itself — the first sky, its clouds, the balls of light, the garden, then the menu, then the later phases — is that of
 * `StartupRunner`, which describes it.
 */
object Startup {
    /** How long a layer takes to fade in when it joins the scene, in milliseconds. */
    const val LAYER_FADE_MS = 2_500L

    /** The pause between one layer and the next, so they arrive one by one and the user can take each in. */
    const val STAGGER_MS = 700L

    /**
     * How many of something big (the little lights) are made in one go before the app lets a frame go by, so that
     * building them never makes the scene stutter.
     */
    const val BATCH = 20

    /** How long to wait between batches, in milliseconds. */
    const val BATCH_PAUSE_MS = 40L

    /**
     * The longest the tip waits for the scene to be complete before the menu is shown anyway, in milliseconds: a safety
     * net, so that something that fails to load can never keep the user from starting.
     */
    const val READY_TIMEOUT_MS = 30_000L

    /** The longest to wait for the garden to switch on before the clips are started anyway, in milliseconds. */
    const val GARDEN_WAIT_MS = 3_000L

    /**
     * Splits the pieces of a phase into groups that share a picture, in the order the pictures first appear, so each
     * group can be built and faded in on its own as its picture is ready.
     */
    fun groups(props: List<SkyProp>): List<List<SkyProp>> =
        props.groupBy { it.sprite }.values.toList()
}
