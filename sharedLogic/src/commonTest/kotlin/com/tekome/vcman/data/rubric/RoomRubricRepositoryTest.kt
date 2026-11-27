package com.tekome.vcman.data.rubric

import com.tekome.vcman.data.SampleRubrics
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RoomRubricRepositoryTest {
    private val dispatcher = StandardTestDispatcher()
    private val openDatabases = mutableListOf<VcmanDatabase>()
    private val filePaths = mutableListOf<String>()

    @AfterTest
    fun tearDown() {
        openDatabases.forEach { it.close() }
        filePaths.forEach { deleteDatabaseFiles(it) }
    }

    private fun inMemoryRepository(): RubricRepository =
        RoomRubricRepository(inMemoryDatabaseBuilder().buildForTest(dispatcher).also { openDatabases += it })

    private fun openFile(path: String): Pair<VcmanDatabase, RubricRepository> {
        val database = fileDatabaseBuilder(path).buildForTest(dispatcher).also { openDatabases += it }
        return database to RoomRubricRepository(database)
    }

    private fun runRepositoryTest(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun saveThenGet_returnsTheWholeTree() =
        runRepositoryTest {
            val repository = inMemoryRepository()

            repository.save(sampleRubric)

            assertEquals(sampleRubric, repository.get(sampleRubric.id))
        }

    @Test
    fun observeAll_listsRubricsByUpdatedAtDescending() =
        runRepositoryTest {
            val repository = inMemoryRepository()
            val newer = sampleRubric.copy(id = "r2", sections = emptyList(), updatedAtEpochMillis = 9_000L)

            repository.save(sampleRubric)
            repository.save(newer)

            assertEquals(
                listOf("r2", "r1", SampleRubrics.cryptoBenchScore.id),
                repository.observeAll().first().map { it.id },
            )
        }

    @Test
    fun save_existingRubric_replacesFieldsSectionsAndQuestions() =
        runRepositoryTest {
            val repository = inMemoryRepository()
            repository.save(sampleRubric)
            val edited =
                sampleRubric.copy(
                    title = "Edited",
                    description = "New description",
                    sections =
                        listOf(
                            sampleRubric.sections[1].copy(name = "Renamed"),
                            RubricSection("s3", "Third", listOf(RubricQuestion("q9", "New", 2.5, "hint"))),
                        ),
                    updatedAtEpochMillis = 6_000L,
                )

            repository.save(edited)

            assertEquals(edited, repository.get("r1"))
            assertEquals(2, repository.observeAll().first().size)
        }

    @Test
    fun save_keepsSectionAndQuestionOrder() =
        runRepositoryTest {
            val repository = inMemoryRepository()
            val reordered =
                sampleRubric.copy(
                    sections =
                        sampleRubric.sections.reversed().map { section ->
                            section.copy(questions = section.questions.reversed())
                        },
                )

            repository.save(reordered)

            val loaded = repository.get("r1")!!
            assertEquals(listOf("s2", "s1"), loaded.sections.map { it.id })
            assertEquals(listOf("q2", "q1"), loaded.sections[1].questions.map { it.id })
        }

    @Test
    fun delete_removesRubricWithItsSectionsAndQuestions() =
        runRepositoryTest {
            val path = newTempDatabasePath().also { filePaths += it }
            val (database, repository) = openFile(path)
            repository.save(sampleRubric)

            repository.delete("r1")

            assertNull(repository.get("r1"))
            assertEquals(0L, database.count(SectionEntity.TABLE, SectionEntity.COL_RUBRIC_ID, "r1"))
            assertEquals(0L, database.count(QuestionEntity.TABLE, QuestionEntity.COL_SECTION_ID, "s1"))
            assertEquals(0L, database.count(QuestionEntity.TABLE, QuestionEntity.COL_SECTION_ID, "s2"))
        }

    @Test
    fun reopenFileDatabase_keepsSavedData() =
        runRepositoryTest {
            val path = newTempDatabasePath().also { filePaths += it }
            val (first, firstRepository) = openFile(path)
            firstRepository.save(sampleRubric)
            first.close()

            val (_, reopened) = openFile(path)

            assertEquals(sampleRubric, reopened.get("r1"))
        }

    @Test
    fun emptyDatabase_isSeededWithCryptoBenchScore() =
        runRepositoryTest {
            val repository = inMemoryRepository()

            val rubrics = repository.observeAll().first()

            assertEquals(1, rubrics.size)
            val seed = rubrics.single()
            assertEquals(SampleRubrics.cryptoBenchScore.copy(updatedAtEpochMillis = SEED_TIME), seed)
            assertEquals(listOf("V", "C", "M", "A", "N"), seed.sections.map { it.name.substringBefore(" ") })
            listOf(30.0, 29.0, 10.0, 10.0, 25.0).zip(seed.sections).forEach { (expected, section) ->
                assertEquals(expected, section.maxPoints, 1e-9, section.name)
            }
        }

    @Test
    fun reopenFileDatabase_doesNotSeedTwice() =
        runRepositoryTest {
            val path = newTempDatabasePath().also { filePaths += it }
            val (first, firstRepository) = openFile(path)
            firstRepository.observeAll().first()
            first.close()

            val (_, reopened) = openFile(path)

            assertEquals(listOf(SampleRubrics.cryptoBenchScore.id), reopened.observeAll().first().map { it.id })
        }

    @Test
    fun deletedSeed_isNotAddedAgainAfterReopening() =
        runRepositoryTest {
            val path = newTempDatabasePath().also { filePaths += it }
            val (first, firstRepository) = openFile(path)
            firstRepository.delete(SampleRubrics.cryptoBenchScore.id)
            first.close()

            val (_, reopened) = openFile(path)

            assertEquals(emptyList(), reopened.observeAll().first())
        }

    private companion object {
        val sampleRubric =
            Rubric(
                id = "r1",
                title = "Rubric",
                description = "Description",
                sections =
                    listOf(
                        RubricSection(
                            "s1",
                            "First",
                            listOf(RubricQuestion("q1", "One", 1.0, ""), RubricQuestion("q2", "Two", 0.5, "hint")),
                        ),
                        RubricSection("s2", "Second", listOf(RubricQuestion("q3", "Three", 2.0, ""))),
                    ),
                updatedAtEpochMillis = 5_000L,
            )
    }
}
