package studio.gooofy.arclight.core.model

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable @JvmInline value class SourceId(val value: String)
@Serializable @JvmInline value class LibraryId(val value: String)
@Serializable @JvmInline value class ItemId(val value: String)
@Serializable @JvmInline value class VersionId(val value: String)
