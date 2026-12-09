package com.example.cometmusic.viewmodel.test

import android.app.Application
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.cometmusic.data.SharedData
import com.example.cometmusic.model.Song
import com.example.cometmusic.ui.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@UnstableApi
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlayerViewModelSearchTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: PlayerViewModel

    private val songs = listOf(
        song(0, "Blue Star"),
        song(1, "Lost Stars - Live"),
        song(2, "Moonlight Sonata")
    )

    @Before
    fun setUp() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        viewModel = PlayerViewModel(
            application,
            mock(SharedData::class.java),
            mainDispatcherRule.testDispatcher
        )
    }

    @Test
    fun blankSearchReturnsAllSongs() = runTest(mainDispatcherRule.testDispatcher) {
        startFilteredSongsCollection()

        viewModel.setSongs(songs)
        advanceUntilIdle()

        assertEquals(songs, viewModel.filteredSongsFlow.value)
    }

    @Test
    fun searchQueryIsDebouncedBeforeFilteringSongs() = runTest(mainDispatcherRule.testDispatcher) {
        startFilteredSongsCollection()
        viewModel.setSongs(songs)
        advanceUntilIdle()

        viewModel.setSearchQuery("blue")
        advanceTimeBy(199)
        runCurrent()

        assertEquals(songs, viewModel.filteredSongsFlow.value)

        advanceTimeBy(1)
        advanceUntilIdle()

        assertEquals(listOf(songs[0]), viewModel.filteredSongsFlow.value)
    }

    @Test
    fun clearingSearchQueryRestoresAllSongsImmediately() = runTest(mainDispatcherRule.testDispatcher) {
        startFilteredSongsCollection()
        viewModel.setSongs(songs)
        advanceUntilIdle()

        viewModel.setSearchQuery("blue")
        advanceTimeBy(200)
        advanceUntilIdle()

        viewModel.setSearchQuery("")
        advanceUntilIdle()

        assertEquals(songs, viewModel.filteredSongsFlow.value)
    }

    private fun TestScope.startFilteredSongsCollection() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredSongsFlow.collect()
        }
    }

    private fun song(position: Int, title: String): Song =
        Song(
            playlistPosition = position,
            id = position.toLong(),
            title = title,
            uri = Uri.parse("content://songs/$position")
        )
}
