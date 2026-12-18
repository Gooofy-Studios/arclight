package studio.gooofy.arclight.umbrella

import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.presentation.DetailState
import studio.gooofy.arclight.features.library.presentation.PersonHit
import studio.gooofy.arclight.features.library.presentation.ServerSection

val MediaItem.idValue: String get() = id.value
val MediaItem.sourceIdValue: String get() = sourceId.value
val Library.idValue: String get() = id.value
val Person.idValue: String get() = id.value
val Library.sourceIdValue: String get() = sourceId.value
val ServerSection.sourceIdValue: String get() = sourceId.value
val PersonHit.sourceIdValue: String get() = sourceId.value
val MediaItem.listId: String get() = "${sourceId.value}/${id.value}"
val DetailState.seasonIdValue: String? get() = seasonId?.value
val VersionOption.idValue: String get() = id.value
val TrackSelection.versionIdValue: String get() = versionId.value
val MediaItem.folderTarget: BrowseTarget get() = BrowseTarget.folder(this)
