package com.tekome.vcman.presentation

/** Every edit the rubric editor screen can ask for, so the screen does not depend on the ViewModel class. */
interface RubricEditorActions {
    fun setTitle(title: String)

    fun setDescription(description: String)

    fun addSection(name: String)

    fun renameSection(
        sectionId: String,
        name: String,
    )

    fun deleteSection(sectionId: String)

    fun moveSection(
        sectionId: String,
        direction: MoveDirection,
    )

    fun addQuestion(
        sectionId: String,
        text: String,
        weightText: String,
        guidance: String,
    )

    fun editQuestion(
        questionId: String,
        text: String,
        weightText: String,
        guidance: String,
    )

    fun deleteQuestion(questionId: String)

    fun moveQuestion(
        sectionId: String,
        questionId: String,
        direction: MoveDirection,
    )

    fun save()
}
