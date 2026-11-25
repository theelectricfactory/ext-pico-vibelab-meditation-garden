package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.LightOrbs
import com.pico.theelectricfactory.vibelab.meditation.Sparks
import com.pico.theelectricfactory.vibelab.meditation.Startup
import kotlinx.coroutines.delay

/** The radius of a spark of size 1, in meters. A single soft-coloured dot, with no halo, to keep it cheap. */
private const val SPARK_RADIUS_M = 0.02f

/** The clock the sparks share; it lives on the root entity [SparkSystem] looks for. */
class SparkCloudComponent(val sparks: MutableList<Entity>) : Component() {
    var seconds = 0f
    var lit = -1

    override fun clone(): Component = this
}

/** One spark: which it is. */
class SparkComponent(val index: Int) : Component() {
    override fun clone(): Component = SparkComponent(index)
}

/**
 * Moves every spark once per frame. They stay off until the gong of the third phase, then all rise at
 * once from the garden and settle all round the user. What they do is [Sparks]; this only applies it.
 */
class SparkSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val clouds = context.scene.queryEntity(EntityQueryCondition.hasComponent(SparkCloudComponent::class.java))
        val age = ImpactSignal.reading.phase3AgeSec
        // They come in a few at a time over the whole third phase, not all at once.
        val spread = Sparks.spreadS(ImpactSignal.reading.phase3LengthSec)
        for (root in clouds) {
            val cloud = root.components[SparkCloudComponent::class.java] ?: continue
            cloud.seconds += context.deltaTime

            var lit = 0
            for (spark in cloud.sparks) {
                val index = spark.components[SparkComponent::class.java]?.index ?: continue
                if (!Sparks.left(index, age, spread)) {
                    if (spark.enabled) spark.enabled = false
                    continue
                }
                val p = Sparks.position(index, cloud.seconds, age, spread)
                spark.components[TransformComponent::class.java]?.position = Vector3(p.x, p.y, p.z)
                spark.components[OpacityControllerComponent::class.java]?.opacity =
                    Sparks.fadeIn(index, age, spread) * Sparks.twinkle(index, cloud.seconds)
                if (!spark.enabled) spark.enabled = true
                lit++
            }
            if (lit != cloud.lit) {
                cloud.lit = lit
            }
        }
    }
}

/**
 * The little lights of the last phase. [build] makes the empty root, to be added to the scene; [populate] then makes the
 * sparks in small batches, letting a frame go by between them, so that making two hundred entities never stalls the
 * scene. They do the rest by themselves.
 */
class SparkCloud {
    var root: Entity? = null
        private set

    private var material: UnlitMaterial? = null
    private var mesh: MeshResource? = null

    /** Makes the root, empty and with the gold of the last phase ready; call [populate] once it is in the scene. */
    fun build(): Entity {
        val gold = LightOrbs.LOOKS.last()
        material = UnlitMaterial.create(BlendingMode.ADD).apply {
            setDepthWrite(false)
            setBaseColor(Color4(gold.red, gold.green, gold.blue, 1f))
        }
        mesh = MeshResource.createSphere(SPARK_RADIUS_M)
        val built = Entity().apply {
            setName("light_sparks")
            components.set(SparkCloudComponent(mutableListOf()))
        }
        root = built
        return built
    }

    /** Makes the [Sparks.COUNT] sparks, all switched off, [Startup.BATCH] at a time. */
    suspend fun populate() {
        val root = root ?: return
        val material = material ?: return
        val mesh = mesh ?: return
        val sparks = root.components[SparkCloudComponent::class.java]?.sparks ?: return
        for (index in sparks.size until Sparks.COUNT) {
            val spark = ModelEntity(mesh, material).apply {
                setName("spark_$index")
                components[TransformComponent::class.java]?.setScaleVector(Vector3(Sparks.size(index)))
                components.set(OpacityControllerComponent(0f))
                components.set(SparkComponent(index))
                enabled = false
            }
            root.addChild(spark)
            sparks += spark
            if ((index + 1) % Startup.BATCH == 0) delay(Startup.BATCH_PAUSE_MS)
        }
    }
}
