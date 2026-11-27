package com.tekome.vcman.di

import androidx.lifecycle.ViewModel
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.tekome.vcman.data.ConnectionTester
import com.tekome.vcman.data.FirecrawlKeyTester
import com.tekome.vcman.data.KoogScoreAnalysisService
import com.tekome.vcman.data.LlmConnectionTester
import com.tekome.vcman.data.ScoreAnalysisService
import com.tekome.vcman.data.WebSearchKeyTester
import com.tekome.vcman.data.rubric.RoomRubricRepository
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.data.rubric.RubricSeedCallback
import com.tekome.vcman.data.rubric.VcmanDatabase
import com.tekome.vcman.domain.IdGenerator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.reflect.KClass
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

interface AppGraph : ViewModelGraph {
    @Provides
    private fun provideConnectionTester(): ConnectionTester = LlmConnectionTester()

    @Provides
    private fun provideWebSearchKeyTester(): WebSearchKeyTester = FirecrawlKeyTester()

    @Provides
    private fun provideScoreAnalysisService(): ScoreAnalysisService = KoogScoreAnalysisService()

    @Provides
    @IoDispatcher
    private fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @OptIn(ExperimentalTime::class)
    @Provides
    private fun provideClock(): Clock = Clock.System

    @Provides
    private fun provideIdGenerator(): IdGenerator = IdGenerator.Random

    @OptIn(ExperimentalTime::class)
    @Provides
    @SingleIn(AppScope::class)
    private fun provideVcmanDatabase(
        builder: RoomDatabase.Builder<VcmanDatabase>,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        clock: Clock,
    ): VcmanDatabase =
        builder
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(dispatcher)
            .addCallback(RubricSeedCallback { clock.now().toEpochMilliseconds() })
            .build()

    @Provides
    @SingleIn(AppScope::class)
    private fun provideRubricRepository(database: VcmanDatabase): RubricRepository = RoomRubricRepository(database)
}

@Inject
@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
internal class AppViewModelFactory(
    override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel>,
    override val assistedFactoryProviders: Map<KClass<out ViewModel>, () -> ViewModelAssistedFactory>,
) : MetroViewModelFactory()
