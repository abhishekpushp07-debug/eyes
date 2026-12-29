package kotlinx.serialization

import kotlin.reflect.KClass

// Compile-only fixture signatures. No serialization code is generated or exercised.
@Target(AnnotationTarget.FILE)
annotation class UseSerializers(vararg val serializerClasses: KClass<*>)
annotation class Serializable(val with: KClass<*> = Unit::class)
