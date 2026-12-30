package studio.gooofy.arclight.features.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import studio.gooofy.arclight.features.library.data.DefaultPickedArtwork
import studio.gooofy.arclight.features.library.data.DefaultUnifiedLibraryRepository
import studio.gooofy.arclight.features.library.data.ServerTitles
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.library.presentation.artworkServerOptions

class PickedArtworkTest {
    private val home = testSession("home", "Home")
    private val office = testSession("office", "Office")
    private val sources = TestSources(home, office)
    private val store = InMemoryPreferenceStore()
    private val settings = DefaultUnifiedLibraryRepository(store)
    private val repository = DefaultLibraryRepository(sources.access, sources.sessionStore, pickedArtwork = DefaultPickedArtwork(settings, sources.access, sources.sessionStore))
    private val homeCopy = movie("a", home.sourceId).copy(posterUrl = "${home.baseUrl}/old")
    private val officeCopy = movie("b", office.sourceId).copy(posterUrl = "${office.baseUrl}/old")
    private val poster = ArtworkOption("new", "new-small", "TMDB")

    init {
        sources.connector.items += mapOf(homeCopy.id to homeCopy, officeCopy.id to officeCopy)
        sources.connector.catalog[home.sourceId] = listOf(homeCopy)
        sources.connector.catalog[office.sourceId] = listOf(officeCopy)
        sources.connector.artworkOptions = mapOf(ArtworkKind.Poster to listOf(poster))
    }

    @Test
    fun everyManagedServerIsTickedAndSaved() = runViewModelTest {
        val viewModel = picker(home, office)
        assertEquals(listOf("Home" to true, "Office" to true), viewModel.state.value.artworkPicker!!.servers.map { it.name to it.isSelected })

        apply(viewModel)

        assertEquals(setOf(homeCopy.id, officeCopy.id), sources.connector.artworkChanges.map { it.first }.toSet())
        assertTrue(settings.settings.value.artworkPicks.isEmpty())
        viewModel.clear()
    }

    @Test
    fun anUntickedServerKeepsItsImageButArclightShowsThePick() = runViewModelTest {
        val viewModel = picker(home, office)
        viewModel.onAction(ItemMenuAction.ToggleArtworkServer(office.sourceId))

        apply(viewModel)

        assertEquals(listOf(homeCopy.id), sources.connector.artworkChanges.map { it.first })
        assertEquals("${home.baseUrl}/new", repository.item(office.sourceId, officeCopy.id).posterUrl)
        assertEquals("${home.baseUrl}/new", repository.item(home.sourceId, homeCopy.id).posterUrl)
        assertEquals(settings.settings.value, DefaultUnifiedLibraryRepository(store).settings.value)
        viewModel.clear()
    }

    @Test
    fun aServerManagedByTheOtherCopyIsOffered() = runViewModelTest {
        val viewModel = picker(office)
        val picker = viewModel.state.value.artworkPicker!!
        assertEquals(listOf("Office"), picker.servers.map { it.name })
        assertEquals("Everyone who uses Office will see the change.", picker.note)
        assertTrue(ItemMenuEntry.ChangeArtwork in viewModel.state.value.menu(homeCopy.copy(copies = listOf(officeCopy)), row = null).entries)

        apply(viewModel)

        assertEquals("${office.baseUrl}/new", repository.item(home.sourceId, homeCopy.id).posterUrl)
        viewModel.clear()
    }

    @Test
    fun nothingIsSavedWithEveryServerUnticked() = runViewModelTest {
        val viewModel = picker(home, office)
        listOf(home, office).forEach { viewModel.onAction(ItemMenuAction.ToggleArtworkServer(it.sourceId)) }

        apply(viewModel)

        assertTrue(sources.connector.artworkChanges.isEmpty())
        viewModel.clear()
    }

    @Test
    fun aServerThatFailsIsNamedAndArclightStillShowsThePick() = runViewModelTest {
        val viewModel = picker(home, office)
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable

        apply(viewModel)
        sources.connector.failingSources.clear()

        assertEquals("Poster changed, but not on Office", viewModel.state.value.notice?.text)
        assertNull(viewModel.state.value.artworkPicker)
        assertEquals("${home.baseUrl}/new", repository.item(office.sourceId, officeCopy.id).posterUrl)
        viewModel.clear()
    }

    @Test
    fun savingToAServerLaterReplacesItsEarlierPick() = runViewModelTest {
        repository.setArtwork(listOf(homeCopy, officeCopy), setOf(home.sourceId), ArtworkKind.Poster, poster)
        repository.setArtwork(listOf(homeCopy, officeCopy), setOf(office.sourceId), ArtworkKind.Poster, poster.copy(url = "newer"))

        assertEquals("${office.baseUrl}/newer", repository.item(office.sourceId, officeCopy.id).posterUrl)
        assertEquals("${office.baseUrl}/newer", repository.item(home.sourceId, homeCopy.id).posterUrl)
    }

    @Test
    fun episodesShowTheirShowsPick() = runViewModelTest {
        val shows = listOf(show("show-a", home.sourceId), show("show-b", office.sourceId))
        val episode = testItem("e", sourceId = office.sourceId, type = MediaItemType.Episode, details = MediaDetails(seriesId = ItemId("show-b")))
        sources.connector.items += (shows + episode).associateBy { it.id }

        repository.setArtwork(shows, setOf(home.sourceId), ArtworkKind.Poster, poster)

        val shown = repository.item(office.sourceId, episode.id)
        assertEquals("${home.baseUrl}/new" to episode.posterUrl, shown.seriesPosterUrl to shown.posterUrl)
    }

    @Test
    fun continueWatchingShowsTheLandscapePick() = runViewModelTest {
        val shows = listOf(show("show-a", home.sourceId), show("show-b", office.sourceId))
        val episode = testItem("e", sourceId = office.sourceId, type = MediaItemType.Episode, details = MediaDetails(seriesId = ItemId("show-b"))).copy(thumbUrl = "still")
        sources.connector.items += (shows + episode + homeCopy + officeCopy).associateBy { it.id }

        repository.setArtwork(shows, setOf(home.sourceId), ArtworkKind.Landscape, poster)
        repository.setArtwork(listOf(homeCopy, officeCopy), setOf(home.sourceId), ArtworkKind.Landscape, poster)

        assertEquals("${home.baseUrl}/new", repository.item(office.sourceId, episode.id).wideArtUrl)
        assertEquals("${home.baseUrl}/new", repository.item(office.sourceId, officeCopy.id).wideArtUrl)
    }

    @Test
    fun serversShowTheirOwnImagesWhenTitlesAreNotMergedOrThePickIsGone() = runViewModelTest {
        repository.setArtwork(listOf(homeCopy, officeCopy), setOf(home.sourceId), ArtworkKind.Poster, poster)

        settings.setMergesTitles(false)
        assertEquals(officeCopy.posterUrl, repository.item(office.sourceId, officeCopy.id).posterUrl)
        settings.setMergesTitles(true)
        repository.removeServer(home.sourceId)
        assertEquals(officeCopy.posterUrl, repository.item(office.sourceId, officeCopy.id).posterUrl)
    }

    @Test
    fun theChosenServersImagesAreShownForTitlesOnOtherServers() = runViewModelTest {
        val repository = repository(backgroundScope)
        sources.connector.titles[office.sourceId] = listOf(officeCopy)
        settings.setArtworkServer(office.sourceId.value)

        assertEquals(officeCopy.posterUrl, repository.item(home.sourceId, homeCopy.id).posterUrl)
        settings.setArtworkServer(null)
        assertEquals(homeCopy.posterUrl, repository.item(home.sourceId, homeCopy.id).posterUrl)
    }

    @Test
    fun episodesUseTheShowsImagesFromTheChosenServer() = runViewModelTest {
        val repository = repository(backgroundScope)
        val episode = testItem("e", sourceId = home.sourceId, type = MediaItemType.Episode, details = MediaDetails(seriesId = ItemId("show-a"))).copy(posterUrl = "still")
        sources.connector.items[episode.id] = episode
        sources.connector.titles += mapOf(home.sourceId to listOf(show("show-a", home.sourceId)), office.sourceId to listOf(show("show-b", office.sourceId).copy(posterUrl = "office")))
        settings.setArtworkServer(office.sourceId.value)

        val shown = repository.item(home.sourceId, episode.id)
        assertEquals("office" to "still", shown.seriesPosterUrl to shown.posterUrl)
    }

    @Test
    fun ownImagesStayWhenTheChosenServerFailsOrLacksTheTitle() = runViewModelTest {
        val repository = repository(backgroundScope)
        settings.setArtworkServer(office.sourceId.value)
        assertEquals(homeCopy.posterUrl, repository.item(home.sourceId, homeCopy.id).posterUrl)

        val afterFailure = repository(backgroundScope)
        sources.connector.titles[office.sourceId] = listOf(officeCopy)
        sources.connector.failingSources[office.sourceId] = AppError.Unreachable
        assertEquals(homeCopy.posterUrl, afterFailure.item(home.sourceId, homeCopy.id).posterUrl)
    }

    @Test
    fun screensRefreshWhenTheChosenServerComesBack() = runViewModelTest {
        val repository = repository(backgroundScope)
        settings.setArtworkServer(office.sourceId.value)
        var refreshes = 0
        backgroundScope.launch { repository.artworkServerChanges.collect { refreshes++ } }
        testScheduler.runCurrent()

        listOf(home, office).forEach { server ->
            sources.connector.failingSources[server.sourceId] = AppError.Unreachable
            assertFailsWith<AppException> { repository.libraries(server.sourceId) }
            sources.connector.failingSources.clear()
            repository.libraries(server.sourceId)
        }
        testScheduler.runCurrent()

        assertEquals(1, refreshes)
    }

    @Test
    fun aPickStillWinsOverTheChosenServersImage() = runViewModelTest {
        val repository = repository(backgroundScope)
        sources.connector.titles[office.sourceId] = listOf(officeCopy)
        settings.setArtworkServer(office.sourceId.value)

        repository.setArtwork(listOf(homeCopy, officeCopy), setOf(home.sourceId), ArtworkKind.Poster, poster)

        assertEquals("${home.baseUrl}/new", repository.item(home.sourceId, homeCopy.id).posterUrl)
        assertEquals("${home.baseUrl}/new", repository.item(office.sourceId, officeCopy.id).posterUrl)
    }

    @Test
    fun theArtworkServerIsOfferedOnlyWithSeveralMergedServers() {
        val servers = listOf(home, office).map { ServerSection(it.sourceId, it.name, it.kind) }
        val chosen = UnifiedLibrary(artworkServer = office.sourceId.value)

        assertEquals(listOf("Automatic" to false, "Home" to false, "Office" to true), chosen.artworkServerOptions(servers).map { it.name to it.isSelected })
        assertTrue(chosen.copy(artworkServer = "gone").artworkServerOptions(servers).first().isSelected)
        assertTrue(chosen.artworkServerOptions(servers.take(1)).isEmpty())
        assertTrue(chosen.copy(mergesTitles = false).artworkServerOptions(servers).isEmpty())
    }

    private fun repository(scope: CoroutineScope) = DefaultLibraryRepository(
        sources.access,
        sources.sessionStore,
        pickedArtwork = DefaultPickedArtwork(settings, sources.access, sources.sessionStore, ServerTitles(sources.access, sources.sessionStore, scope)),
    )

    private fun TestScope.picker(vararg managed: SourceSession): ItemMenuViewModel {
        sources.connector.artworkEditors += managed.map { it.sourceId }
        val viewModel = ItemMenuViewModel(repository, DefaultHomeLayoutRepository(InMemoryPreferenceStore()), Unified(repository, settings).finder)
        testScheduler.runCurrent()
        viewModel.onAction(ItemMenuAction.Select(viewModel.state.value.menu(homeCopy, row = null), ItemMenuEntry.ChangeArtwork))
        testScheduler.runCurrent()
        return viewModel
    }

    private fun TestScope.apply(viewModel: ItemMenuViewModel) {
        viewModel.onAction(ItemMenuAction.SelectArtwork(poster))
        viewModel.onAction(ItemMenuAction.ApplyArtwork)
        testScheduler.runCurrent()
    }
}
