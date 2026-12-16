package studio.gooofy.arclight.features.profiles.presentation

import studio.gooofy.arclight.core.model.Profile

data class ProfileTile(
    val id: String,
    val name: String,
    val initial: String,
    val avatar: Int,
    val detail: String?,
    val hasPin: Boolean,
    val isKid: Boolean,
)

val Profile.tile: ProfileTile
    get() = ProfileTile(id, name, name.initial, avatar, ratingLimit?.let { "Up to ${it.label}" }, hasPin, isKid)

internal val String.initial: String
    get() = trim().take(1).uppercase()
