package com.librarium.app.feature.bookedit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.librarium.app.design.theme.LibrariumTheme
import com.librarium.app.domain.model.WorkType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "ru-rRU")
class WorkTypeSelectorTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `selector opens and changes the selected work type`() {
        var selected by mutableStateOf(WorkType.NOVEL)
        compose.setContent {
            LibrariumTheme {
                WorkTypeSelector(selected = selected, onSelected = { selected = it })
            }
        }

        compose.onNodeWithText("Роман").assertExists()
        compose.onNodeWithText("Роман").performClick()
        compose.onNodeWithText("Эссе").assertExists()
        compose.onNodeWithText("Эссе").performClick()
        compose.runOnIdle { assertEquals(WorkType.ESSAY, selected) }
    }
}
