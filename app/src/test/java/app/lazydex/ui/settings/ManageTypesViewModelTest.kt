package app.lazydex.ui.settings

import app.lazydex.domain.model.MediaItem
import app.lazydex.domain.model.MediaType
import app.lazydex.domain.model.StatusFilter
import app.lazydex.domain.model.TypeConfig
import app.lazydex.domain.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ManageTypesViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeManageTypesRepository : MediaRepository {
        var failNextTypesFlow: Throwable? = null
        var typesFlowFactory: (() -> Flow<List<TypeConfig>>)? = null
        val typesFlow = MutableSharedFlow<List<TypeConfig>>(replay = 1)
        val countsFlow = MutableSharedFlow<Map<String, Int>>(replay = 1)

        var createError: Throwable? = null
        var toggleHiddenError: Throwable? = null
        var reorderError: Throwable? = null
        var deleteCalled = false

        override fun observeAll(): Flow<List<MediaItem>> = flowOf(emptyList())
        override fun observeByType(mediaType: MediaType): Flow<List<MediaItem>> = flowOf(emptyList())
        override fun observeFiltered(mediaType: MediaType?, statusFilter: StatusFilter): Flow<List<MediaItem>> = flowOf(emptyList())
        override fun observeById(id: String): Flow<MediaItem?> = flowOf(null)
        override fun observeCount(): Flow<Int> = flowOf(0)
        override fun observeTypeCounts(): Flow<Map<MediaType, Int>> = flowOf(emptyMap())
        override fun observeStatusCounts(mediaType: MediaType?): Flow<Map<StatusFilter, Int>> = flowOf(emptyMap())
        override fun observeDistinctGenres(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())
        override fun observeDistinctTags(mediaType: MediaType?): Flow<List<String>> = flowOf(emptyList())

        override fun observeTopLevelTypes(): Flow<List<TypeConfig>> {
            val error = failNextTypesFlow
            if (error != null) {
                failNextTypesFlow = null
                return flow { throw error }
            }
            return typesFlowFactory?.invoke() ?: typesFlow
        }

        override fun observeRawTypeCounts(): Flow<Map<String, Int>> = countsFlow

        override suspend fun createCustomType(name: String, unitName: String, actionVerb: String, icon: String): TypeConfig {
            createError?.let { throw it }
            return TypeConfig(id = "CUSTOM", name = name, unitName = unitName, actionVerb = actionVerb, icon = icon)
        }

        override suspend fun setTypeHidden(id: String, hidden: Boolean) {
            toggleHiddenError?.let { throw it }
        }

        override suspend fun reorderTypes(orderedIds: List<String>) {
            reorderError?.let { throw it }
        }

        override suspend fun deleteCustomType(id: String) {
            deleteCalled = true
        }

        override suspend fun getById(id: String): MediaItem? = null
        override suspend fun getAll(): List<MediaItem> = emptyList()
        override suspend fun add(item: MediaItem): MediaItem = item
        override suspend fun update(item: MediaItem) {}
        override suspend fun delete(id: String) {}
        override suspend fun replaceAll(items: List<MediaItem>) {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_isLoadingUntilUpstreamEmits() = runTest {
        val repo = FakeManageTypesRepository()
        val viewModel = ManageTypesViewModel(repo)
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)

        val novel = TypeConfig(id = "NOVEL", name = "Novel", isBuiltIn = true)
        repo.typesFlow.emit(listOf(novel))
        repo.countsFlow.emit(mapOf("NOVEL" to 3))

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf(novel), viewModel.uiState.value.types)
        assertEquals(3, viewModel.uiState.value.itemCounts["NOVEL"])
        collectJob.cancel()
    }

    @Test
    fun upstreamFailure_emitsError_andRetryRecovers() = runTest {
        val repo = FakeManageTypesRepository()
        repo.failNextTypesFlow = IllegalStateException("DB corrupted")
        val viewModel = ManageTypesViewModel(repo)
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("DB corrupted", viewModel.uiState.value.errorMessage)

        viewModel.retry()
        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)

        val anime = TypeConfig(id = "ANIME", name = "Anime", isBuiltIn = true)
        repo.typesFlow.emit(listOf(anime))
        repo.countsFlow.emit(mapOf("ANIME" to 1))

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(listOf(anime), viewModel.uiState.value.types)
        collectJob.cancel()
    }

    @Test
    fun reorderFailure_incrementsRevisionAndSetsMessage() = runTest {
        val repo = FakeManageTypesRepository()
        repo.reorderError = IllegalStateException("Write failed")
        val viewModel = ManageTypesViewModel(repo)
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }

        assertEquals(0, viewModel.uiState.value.reorderRevision)
        viewModel.reorderTypes(listOf("MANGA", "NOVEL"))

        assertEquals(1, viewModel.uiState.value.reorderRevision)
        assertEquals("Write failed", viewModel.uiState.value.message)
        viewModel.clearMessage()
        assertNull(viewModel.uiState.value.message)
        collectJob.cancel()
    }

    @Test
    fun deleteBuiltIn_isBlockedWithoutCallingRepository() = runTest {
        val repo = FakeManageTypesRepository()
        val viewModel = ManageTypesViewModel(repo)
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }

        viewModel.deleteCustomType(TypeConfig(id = "NOVEL", name = "Novel", isBuiltIn = true))

        assertFalse(repo.deleteCalled)
        assertEquals("Built-in types cannot be deleted", viewModel.uiState.value.message)
        collectJob.cancel()
    }

    @Test
    fun toggleHiddenFailure_andCreateFailure_surfaceSnackbarMessages() = runTest {
        val repo = FakeManageTypesRepository()
        repo.toggleHiddenError = IllegalStateException("At least one type must be visible")
        repo.createError = IllegalStateException("Duplicate type name")
        val viewModel = ManageTypesViewModel(repo)
        val collectJob = launch(testDispatcher) { viewModel.uiState.collect {} }

        viewModel.toggleHidden(TypeConfig(id = "NOVEL", name = "Novel", isBuiltIn = true))
        assertEquals("At least one type must be visible", viewModel.uiState.value.message)

        viewModel.createType("Novel", "Chapter", "Read", "book")
        assertEquals("Duplicate type name", viewModel.uiState.value.message)
        collectJob.cancel()
    }
}
