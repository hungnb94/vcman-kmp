package com.tekome.vcman.di

import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.room3.RoomDatabase
import com.tekome.vcman.data.FakeSettingsRepository
import com.tekome.vcman.data.SettingsRepository
import com.tekome.vcman.data.rubric.RoomRubricRepository
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.data.rubric.VcmanDatabase
import com.tekome.vcman.data.rubric.inMemoryDatabaseBuilder
import com.tekome.vcman.presentation.RubricEditorUiState
import com.tekome.vcman.presentation.RubricEditorViewModel
import com.tekome.vcman.presentation.RubricListViewModel
import com.tekome.vcman.presentation.ScoreAnalysisViewModel
import com.tekome.vcman.presentation.SettingsViewModel
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame

@DependencyGraph(AppScope::class)
internal interface TestAppGraph : AppGraph {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSettingsRepository(): SettingsRepository = FakeSettingsRepository()

    @Provides
    fun provideRubricDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase> = inMemoryDatabaseBuilder()

    val rubricRepository: RubricRepository
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppGraphTest {
    private val graph = createGraph<TestAppGraph>()

    // Holds ViewModel init work so the editor stays in Loading while the test inspects it.
    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun viewModelProviders_coverEveryScreenViewModel() {
        val expected: Set<KClass<*>> = setOf(ScoreAnalysisViewModel::class, SettingsViewModel::class, RubricListViewModel::class)

        assertEquals(expected, graph.viewModelProviders.keys)
    }

    @Test
    fun assistedFactoryProviders_coverEveryAssistedViewModel() {
        val expected: Set<KClass<*>> = setOf(RubricEditorViewModel::class)

        assertEquals(expected, graph.assistedFactoryProviders.keys)
    }

    @Test
    fun factory_createsEveryAssistedViewModelFromEmptyExtras() {
        graph.assistedFactoryProviders.keys.forEach { type ->
            val viewModel = graph.metroViewModelFactory.create(type, CreationExtras.Empty)

            assertEquals(type, viewModel::class)
        }
    }

    @Test
    fun factory_passesRubricIdExtraToEditor() {
        val extras = MutableCreationExtras().apply { set(RubricEditorViewModel.RubricIdKey, "missing-id") }

        val newRubric = graph.metroViewModelFactory.create(RubricEditorViewModel::class, CreationExtras.Empty)
        val existing = graph.metroViewModelFactory.create(RubricEditorViewModel::class, extras)

        assertEquals(true, assertIs<RubricEditorUiState.Editing>(newRubric.uiState.value).isNew)
        assertIs<RubricEditorUiState.Loading>(existing.uiState.value)
    }

    @Test
    fun factory_createsEveryRegisteredViewModel() {
        graph.viewModelProviders.keys.forEach { type ->
            val viewModel = graph.metroViewModelFactory.create(type, CreationExtras.Empty)

            assertEquals(type, viewModel::class)
        }
    }

    @Test
    fun graph_providesSingleRubricRepository() {
        val repository = graph.rubricRepository

        assertIs<RoomRubricRepository>(repository)
        assertSame(repository, graph.rubricRepository)
    }

    @Test
    fun factory_isSingleton() {
        assertSame(graph.metroViewModelFactory, graph.metroViewModelFactory)
    }

    @Test
    fun factory_createsNewInstanceEachTime() {
        val first = graph.metroViewModelFactory.create(SettingsViewModel::class, CreationExtras.Empty)
        val second = graph.metroViewModelFactory.create(SettingsViewModel::class, CreationExtras.Empty)

        assertNotSame(first, second)
    }
}
