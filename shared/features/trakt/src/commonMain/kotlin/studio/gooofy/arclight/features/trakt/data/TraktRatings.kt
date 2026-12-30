package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transform
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.player.OnlineRatings
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.features.trakt.domain.RatedTitle
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class TraktRatings(
    private val api: TraktApi,
    private val app: TraktApp,
    private val store: TraktRatingsStore,
    private val isOn: Flow<Boolean>,
    private val now: () -> Instant = Clock.System::now,
) : OnlineRatings {
    override fun ratings(item: MediaItem, series: MediaItem?): Flow<TitleRatings> =
        isOn.distinctUntilChanged().transform { on ->
            val title = ratedTitle(item, series)
            when {
                !on || !app.isAvailable -> emit(TitleRatings())
                title != null -> {
                    emit(store[title]?.toTitleRatings() ?: TitleRatings(isLoading = true))
                    emit(lookUp(title))
                }
                else -> emit(TitleRatings(isLoading = item.awaitsSeries(series)))
            }
        }.distinctUntilChanged()

    private suspend fun lookUp(title: RatedTitle): TitleRatings {
        val saved = store[title]
        if (saved != null && saved.isFresh) return saved.toTitleRatings()
        return try {
            api.ratings(title).also { store.save(title, it, now()) }
        } catch (_: TraktException) {
            saved?.toTitleRatings() ?: TitleRatings()
        }
    }

    private val SavedRatings.isFresh: Boolean get() = now() - at in Duration.ZERO..MAX_AGE

    private fun MediaItem.awaitsSeries(series: MediaItem?): Boolean =
        type == MediaItemType.Episode && series == null && details.seriesId != null

    private fun ratedTitle(item: MediaItem, series: MediaItem?): RatedTitle? = when (item.type) {
        MediaItemType.Movie -> item.imdbId?.let(RatedTitle::Movie)
        MediaItemType.Series -> item.imdbId?.let(RatedTitle::Show)
        MediaItemType.Episode -> episode(series?.imdbId, item.seasonNumber, item.episodeNumber)
        else -> null
    }

    private fun episode(showImdbId: String?, season: Int?, number: Int?): RatedTitle? =
        if (showImdbId == null || season == null || number == null) null else RatedTitle.Episode(showImdbId, season, number)

    private val MediaItem.imdbId: String? get() = providerIds["imdb"]

    private companion object {
        val MAX_AGE = 1.days
    }
}
