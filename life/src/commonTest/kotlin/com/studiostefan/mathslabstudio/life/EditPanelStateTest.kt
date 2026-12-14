package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.edit.EditPanelState
import com.studiostefan.mathslabstudio.life.edit.EditTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditPanelStateTest {
    @Test fun openingStartsWithNoSelectionAndTappingSameToolTogglesItOff() {
        val open = EditPanelState().togglePanel()
        assertEquals(null, open.selectedTool)
        val selected = open.select(EditTool.Pencil)
        assertEquals(EditTool.Pencil, selected.selectedTool)
        assertEquals(null, selected.select(EditTool.Pencil).selectedTool)
        assertEquals(EditTool.Eraser, selected.select(EditTool.Eraser).selectedTool)
    }

    @Test fun onlyAnActiveToolInPauseUsesEditing() {
        assertFalse(EditPanelState().usesToolWhilePaused(false))
        assertFalse(EditPanelState(expanded = true).usesToolWhilePaused(false))
        val pencil = EditPanelState().togglePanel().select(EditTool.Pencil)
        assertTrue(pencil.usesToolWhilePaused(false))
        assertFalse(pencil.usesToolWhilePaused(true))
        assertEquals(null, pencil.togglePanel().selectedTool)
    }
}
