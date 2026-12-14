package studio.gooofy.arclight.umbrella

import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.ServerSection

val MediaItem.idValue: String get() = id.value
val MediaItem.sourceIdValue: String get() = sourceId.value
val Library.idValue: String get() = id.value
val Library.sourceIdValue: String get() = sourceId.value
val ServerSection.sourceIdValue: String get() = sourceId.value
val MediaItem.listId: String get() = "${sourceId.value}/${id.value}"
