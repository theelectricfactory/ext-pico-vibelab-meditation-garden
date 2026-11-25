package com.pico.theelectricfactory.vibelab.platform

import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * The whole activity. [SpatialLaunchActivity] hosts the Stage described by the
 * `pico.spatial.stage.*` meta-data in the manifest and the `DefaultStage` in `Main.kt`. PICO OS routes
 * controller/hand ray hits into the hosted view hierarchy as ordinary Android pointer events, so
 * tapping panels needs no extra input plumbing.
 */
class LaunchActivity : SpatialLaunchActivity()
