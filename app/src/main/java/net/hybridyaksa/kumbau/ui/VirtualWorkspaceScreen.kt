package net.hybridyaksa.kumbau.ui

import androidx.compose.runtime.Composable

/** Clone-only workspace. Android Guest mode has been removed. */
enum class WorkspaceMode { CLONE }

@Composable
fun VirtualWorkspaceScreen(
    mode: WorkspaceMode,
    onModeChange: (WorkspaceMode) -> Unit,
    cloneContent: @Composable () -> Unit,
) {
    cloneContent()
}
