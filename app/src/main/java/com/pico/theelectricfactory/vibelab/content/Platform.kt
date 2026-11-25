package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EnvironmentLightingSettingsComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.SortAsUIElementComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.theelectricfactory.vibelab.meditation.GardenLight

/** The garden — platform, flowers, lily pads and candles — modelled in Blender and exported as glTF, at the size it was modelled. */
internal const val PLATFORM_ASSET = "asset://model/MeditationGarden_v12.glb"

/**
 * How big the model is shown, against the size it was modelled at: 1, so exactly as modelled. The
 * petals' flight is written against it (they are children of the model), so if it is ever not 1 the
 * model's root has to be scaled to match.
 */
internal const val PLATFORM_SCALE = 1f

/** How far the model is turned about the vertical, in degrees, so the garden faces the user as intended. */
internal const val PLATFORM_YAW_DEG = -135f

/**
 * The node names the Blender model gives us. Kotlin looks scene nodes up by these names with
 * `findEntity`, so **renaming a node in Blender breaks the code that uses it**.
 *
 * The model is one static node with everything that does not move (platform, pads, flower bases,
 * candle holders), the candle flames, and the petals of the flowers as nodes of their own.
 */
internal object PlatformNodes {
    const val STATIC = "Garden_Static"

    /** The material of the ground under the whole garden: a disc painted on a square (see `stopSoftEdgesCuttingOut`). */
    const val GROUND_MATERIAL = "M_Basis"

    const val CANDLE_FLAMES = "Candle_Flames"

    /** Every petal of every flower, rising or not: they sway where they are. */
    val ALL_PETALS = listOf(
        "Flower_Pink_01_Petal_A", "Flower_Pink_01_Petal_B", "Flower_Pink_02_Petal_A", "Flower_Pink_02_Petal_B",
        "Flower_Pink_03_Petal_A", "Flower_Pink_03_Petal_B",
        "Flower_Yellow_Petal_A", "Flower_Yellow_Petal_B", "Flower_Yellow_02_Petal_A", "Flower_Yellow_02_Petal_B",
        "Flower_Yellow_03_Petal_A", "Flower_Yellow_03_Petal_B", "Flower_Yellow_04_Petal_A", "Flower_Yellow_04_Petal_B",
    )

    /**
     * The petals that lift off and rise — all fourteen, two of each of the seven flowers — in the order they leave: one
     * of each flower first, so the sky fills evenly all round. They are the nodes the flowers are made of, so they are
     * cloned, never moved.
     */
    val PETALS_IN_LAUNCH_ORDER = listOf(
        "Flower_Pink_01_Petal_A", "Flower_Yellow_03_Petal_A", "Flower_Pink_02_Petal_A", "Flower_Yellow_Petal_A",
        "Flower_Pink_03_Petal_A", "Flower_Yellow_04_Petal_A", "Flower_Yellow_02_Petal_A",
        "Flower_Pink_01_Petal_B", "Flower_Yellow_03_Petal_B", "Flower_Pink_02_Petal_B", "Flower_Yellow_Petal_B",
        "Flower_Pink_03_Petal_B", "Flower_Yellow_04_Petal_B", "Flower_Yellow_02_Petal_B",
    )
}

/**
 * Makes [this] and everything under it ignore the environment's image-based light, so the only light
 * they get is the one we place ([createGardenLight]). The SDK says a scale of 0 disables environment
 * IBL; the component is set per model entity, so it goes on every node of the tree.
 */
internal fun Entity.ignoreEnvironmentLight() {
    components.set(EnvironmentLightingSettingsComponent(0f))
    getChildren().forEach { it.ignoreEnvironmentLight() }
}

/** Colour of the light at the start: the tone of the first phase. [GardenLightSystem] changes it as the skies do. */
private val LIGHT_COLOR = GardenLight.tint(0f, 0f).let { Color4(it[0], it[1], it[2], 1f) }

/**
 * Brightness of the light, in lux (the SDK's unit for directional lights). It was 450, which left the 3D things a little
 * dull; the fill and the light from below are shares of it, so they rise with it.
 */
private const val LIGHT_LUX = 600f

/** Pitch: how far down the light points (-90 is straight down). Yaw: which side it leans from. */
private const val LIGHT_PITCH_DEG = -80f
private const val LIGHT_YAW_DEG = 0f

/**
 * One directional light, almost straight above and faint, with **no cast shadows**: the shadow of a
 * single light is a hard line, and the ambient occlusion baked into the model's texture already gives
 * the contact shading. Its only job is a little top-to-bottom gradient on the forms. Only the
 * direction matters, not the position.
 */
internal fun createGardenLight(): Entity =
    Entity().apply {
        setName("garden_light")
        components.set(DirectionalLightComponent(LIGHT_COLOR, LIGHT_LUX, castsShadowEnabled = false))
        components.set(GardenLightComponent())
        components[TransformComponent::class.java]?.setQuaternion(EulerAngles(LIGHT_PITCH_DEG, LIGHT_YAW_DEG, 0f).toQuat())
    }

/**
 * The soft, even light on top of [createGardenLight]: a ring of weak directional lights leaning in from every side,
 * none casting shadows (the SDK has no ambient light). Together they add [GardenLight.FILL_SHARE] to what the main
 * light gives a surface that faces up, and fill the forms from the sides so they are lit evenly rather than from one direction.
 */
internal fun createGardenFillLight(): Entity {
    val lux = GardenLight.fillLux(LIGHT_LUX, LIGHT_PITCH_DEG)
    return Entity().apply {
        setName("garden_fill_light")
        for (index in 0 until GardenLight.FILL_COUNT) {
            addChild(
                Entity().apply {
                    setName("garden_fill_light_$index")
                    components.set(DirectionalLightComponent(LIGHT_COLOR, lux, castsShadowEnabled = false))
                    components.set(GardenLightComponent())
                    components[TransformComponent::class.java]
                        ?.setQuaternion(EulerAngles(GardenLight.FILL_PITCH_DEG, GardenLight.fillYawDeg(index), 0f).toQuat())
                },
            )
        }
    }
}

/**
 * The light from below: one weak directional light pointing almost straight up, casting no shadows, so the faces that
 * look down are lit a little instead of black. It takes the tone of the phase like the others ([GardenLightComponent]).
 */
internal fun createGardenUnderLight(): Entity =
    Entity().apply {
        setName("garden_under_light")
        components.set(DirectionalLightComponent(LIGHT_COLOR, GardenLight.underLux(LIGHT_LUX), castsShadowEnabled = false))
        components.set(GardenLightComponent())
        components[TransformComponent::class.java]?.setQuaternion(EulerAngles(GardenLight.UNDER_PITCH_DEG, 0f, 0f).toQuat())
    }

/** Reads the garden model from the assets. Slow, so it is asked of the [LoadQueue], which runs it off the main thread. */
internal fun readPlatformModel(): Entity = Entity.load(PLATFORM_ASSET)

/**
 * Sets up the garden model [platform] once it has been read (on the main thread, as the SDK asks).
 */
internal fun preparePlatform(platform: Entity): Entity {
    platform.setName("garden_platform")
    platform.ignoreEnvironmentLight()
    stopSoftEdgesCuttingOut(platform)
    startFlameFlicker(platform)
    platform.components[TransformComponent::class.java]?.setQuaternion(EulerAngles(0f, PLATFORM_YAW_DEG, 0f).toQuat())
    return platform
}

/**
 * The soft shadows and glows under the pads, stones and mat (`M_Shadows`, `M_Glows`) and the ground under the whole garden (`M_Basis`) are blended squares lying flat on
 * the garden, overlapping one another. Exported from Blender they write depth like any surface, so the first one drawn
 * hides the ones drawn after it under its own invisible corners: hard straight edges and pale squares (diamonds, with the
 * garden turned) where shadows meet. A see-through surface must not write depth; it still tests it, so the opaque garden
 * still hides it. Done for every blended material in the model, whatever it is called.
 *
 * Two things keep the panel of the script from cutting the floor (its see-through rectangle hides whatever see-through
 * thing is drawn after it, which would cut the floor off round the text):
 * - The ground itself ([PlatformNodes.GROUND_MATERIAL]) is made a solid cut-out: opaque where its disc is, nothing
 *   outside, writing depth. Solid things are drawn before anything see-through, the panel included.
 * - An entity that keeps see-through materials (the shadows and glows) is sorted with the panel and the skies
 *   ([SortAsUIElementComponent]), a little further back than it is ([FLOOR_SORT_BIAS_M]), so it is always drawn
 *   before the panel, which hangs 1 m in front of the eyes.
 */
private fun stopSoftEdgesCuttingOut(entity: Entity) {
    var seeThrough = false
    entity.components[ModelComponent::class.java]?.materials?.forEach { material ->
        if (material !is PhysicallyBasedMaterial) return@forEach
        if (material.getName() == PlatformNodes.GROUND_MATERIAL) {
            material.setBlendingMode(BlendingMode.MASKED)
            material.setOpacityThreshold(GROUND_OPACITY_THRESHOLD)
            material.setDepthWrite(true)
        } else if (material.getBlendingMode() in SEE_THROUGH) {
            seeThrough = true
            if (material.getDepthWrite()) {
                material.setDepthWrite(false)
            }
        }
    }
    if (seeThrough) {
        entity.components.set(SortAsUIElementComponent(FLOOR_SORT_BIAS_M))
    }
    entity.getChildren().forEach { stopSoftEdgesCuttingOut(it) }
}

/**
 * Where the ground's picture is cut: its disc is opaque inside (alpha 1 over 72 % of the square), clear outside (25 %),
 * with only a thin soft rim between, so a half-way cut keeps the outline.
 */
private const val GROUND_OPACITY_THRESHOLD = 0.5f

/**
 * How much further back the floor's see-through decals are sorted than they are, in meters (negative: further). The
 * floor under a seated user is little more than 1 m from the eyes, about as far as the panel; this keeps it behind.
 */
private const val FLOOR_SORT_BIAS_M = -2f

private val SEE_THROUGH = setOf(BlendingMode.TRANSPARENT, BlendingMode.FADE, BlendingMode.ADD)
