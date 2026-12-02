package com.studiostefan.mathslabstudio.life.edit

data class EditPanelState(val expanded: Boolean = false, val selectedTool: EditTool? = null) {
    fun togglePanel() = if (expanded) copy(expanded = false, selectedTool = null) else copy(expanded = true, selectedTool = null)
    fun closeForPlayback() = copy(expanded = false, selectedTool = null)
    fun select(tool: EditTool) = if (!expanded) this else copy(selectedTool = if (selectedTool == tool) null else tool)
    fun usesToolWhilePaused(isRunning: Boolean, pixelsPerCell: Double) = expanded && selectedTool != null && !isRunning && pixelsPerCell >= MIN_EDIT_ZOOM
    companion object { const val MIN_EDIT_ZOOM = 8.0 }
}
