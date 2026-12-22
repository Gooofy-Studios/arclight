package studio.gooofy.arclight.features.profiles

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.common.ProFeature
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.profiles.data.DefaultProfileRepository
import studio.gooofy.arclight.features.profiles.presentation.EditProfileAction
import studio.gooofy.arclight.features.profiles.presentation.EditProfileEffect
import studio.gooofy.arclight.features.profiles.presentation.EditProfileViewModel
import studio.gooofy.arclight.features.profiles.presentation.PinAction
import studio.gooofy.arclight.features.profiles.presentation.PinEffect
import studio.gooofy.arclight.features.profiles.presentation.PinViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesAction
import studio.gooofy.arclight.features.profiles.presentation.ProfilesEffect
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfilesTest {
    private val home = testSession(id = "home", baseUrl = "http://home.local").copy(userId = "u1", username = "ahmed", password = "secret", serverId = "henna")
    private val sources = TestSources(home).apply {
        connector.publicUsers[home.baseUrl] = listOf(ServerUser("u1", "ahmed", hasPassword = true), ServerUser("u2", "kids", hasPassword = false))
        connector.passwords["ahmed"] = "secret"
    }
    private val repository = DefaultProfileRepository(sources.profiles, sources.sessionStore, sources.activeProfile, sources.connectors, sources.secrets) { id, pin -> "$id:$pin" }
    private val pro = TestPro(true)

    @Test
    fun thePickerShowsAtLaunchOnceThereAreProfiles() = runViewModelTest {
        sources.profiles.save(Profile("sam", "Sam"))
        val viewModel = profiles()

        assertTrue(viewModel.state.value.showsPicker)
        viewModel.onAction(ProfilesAction.Choose("sam"))
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.showsPicker)
        assertEquals("sam", viewModel.state.value.active?.id)
        viewModel.clear()
    }

    @Test
    fun addingAProfileLaterDoesNotOpenThePicker() = runViewModelTest {
        val viewModel = profiles()

        sources.profiles.save(Profile("sam", "Sam"))
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.showsPicker)
        assertTrue(viewModel.state.value.hasProfiles)
        viewModel.clear()
    }

    @Test
    fun withoutProTheMainProfileIsUsed() = runViewModelTest {
        sources.profiles.save(Profile("sam", "Sam"))
        sources.activeProfile.select("sam")
        pro.isPro.value = false

        val viewModel = profiles()

        assertEquals(MAIN_PROFILE_ID, sources.profiles.active.id)
        assertFalse(viewModel.state.value.showsPicker)
        assertEquals(2, sources.profiles.profiles.value.size)
        viewModel.clear()
    }

    @Test
    fun aLockedProfileNeedsItsPin() = runViewModelTest {
        sources.profiles.save(Profile("sam", "Sam", pinHash = repository.pinHash("sam", "1234")))
        val viewModel = profiles()
        val pin = PinViewModel("sam", repository)

        viewModel.onAction(ProfilesAction.Choose("sam"))
        assertEquals(ProfilesEffect.AskPin("sam"), viewModel.effects.first())

        enter(pin, "1111")
        assertTrue(pin.state.value.isWrong)
        enter(pin, "1234")
        assertEquals(PinEffect.Unlocked, pin.effects.first())
        viewModel.clear()
        pin.clear()
    }

    @Test
    fun theServerPasswordRemovesAForgottenPin() = runViewModelTest {
        sources.profiles.save(Profile.Main.copy(pinHash = repository.pinHash(MAIN_PROFILE_ID, "1234")))
        val pin = PinViewModel(MAIN_PROFILE_ID, repository)
        testScheduler.advanceUntilIdle()
        assertTrue(pin.state.value.canReset)

        pin.onAction(PinAction.Forgot)
        pin.onAction(PinAction.PasswordChanged("wrong"))
        pin.onAction(PinAction.SubmitPassword)
        testScheduler.advanceUntilIdle()
        assertTrue(pin.state.value.isPasswordWrong)

        pin.onAction(PinAction.PasswordChanged("secret"))
        pin.onAction(PinAction.SubmitPassword)

        assertEquals(PinEffect.Unlocked, pin.effects.first())
        assertNull(sources.profiles.active.pinHash)
        pin.clear()
    }

    @Test
    fun aServerUserWithoutAPasswordCannotResetThePin() = runViewModelTest {
        sources.profiles.save(Profile("kids", "Kids", pinHash = repository.pinHash("kids", "1234")))
        sources.sessionStore.save(home.copy(sourceId = SourceId("kids-home"), userId = "u2", username = "kids", password = "", profileId = "kids"))

        val pin = PinViewModel("kids", repository)
        testScheduler.advanceUntilIdle()

        assertFalse(pin.state.value.canReset)
        pin.clear()
    }

    @Test
    fun aNewKidProfileSignsInAsItsOwnServerUser() = runViewModelTest {
        val edit = EditProfileViewModel(null, repository)
        edit.onAction(EditProfileAction.NameChanged("Kids"))
        edit.onAction(EditProfileAction.SetKid(true))
        edit.onAction(EditProfileAction.ChooseRating(ContentRating.G))

        edit.onAction(EditProfileAction.OpenServer("henna"))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("ahmed", "kids"), edit.state.value.link?.users?.map { it.name })
        edit.onAction(EditProfileAction.ChooseUser(ServerUser("u2", "kids", hasPassword = false)))
        testScheduler.advanceUntilIdle()
        assertEquals("kids", edit.state.value.servers.single().user)

        edit.onAction(EditProfileAction.Save)
        assertEquals(EditProfileEffect.Finished, edit.effects.first())

        val kids = sources.profiles.profiles.value.single { !it.isMain }
        assertEquals("${sources.sessionStore.deviceId}-${kids.id}", sources.connector.authRequests.last().deviceId)
        sources.activeProfile.select(kids.id)
        val session = sources.sessionStore.sessions.value.single()
        assertEquals("u2", session.userId)
        assertEquals(ContentRating.G, session.maxRating)
        edit.clear()
    }

    @Test
    fun deletingAProfileSignsItOut() = runViewModelTest {
        sources.profiles.save(Profile("sam", "Sam"))
        sources.sessionStore.save(home.copy(profileId = "sam"))
        val edit = EditProfileViewModel("sam", repository)

        edit.onAction(EditProfileAction.Delete)

        assertEquals(listOf(MAIN_PROFILE_ID), sources.profiles.profiles.value.map { it.id })
        assertTrue(sources.sessionStore.allSessions.none { it.profileId == "sam" })
        edit.clear()
    }

    @Test
    fun theMainProfileCannotBeDeleted() = runViewModelTest {
        val edit = EditProfileViewModel(MAIN_PROFILE_ID, repository)

        assertFalse(edit.state.value.canDelete)
        edit.clear()
    }

    private fun TestScope.profiles() = ProfilesViewModel(repository, pro).also { testScheduler.advanceUntilIdle() }

    private fun TestScope.enter(pin: PinViewModel, digits: String) {
        digits.forEach { pin.onAction(PinAction.Digit(it.digitToInt())) }
        testScheduler.advanceUntilIdle()
    }

    private class TestPro(pro: Boolean) : ProAccess {
        override val isPro = MutableStateFlow(pro)

        override fun allows(feature: ProFeature): Boolean = isPro.value
    }
}
