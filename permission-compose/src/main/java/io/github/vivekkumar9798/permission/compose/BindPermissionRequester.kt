package io.github.vivekkumar9798.permission.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.vivekkumar9798.permission.core.PermissionRequester
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptCallback

/**
 * Runs the requests a ViewModel makes with [PermissionRequester], one at a time, and shows their
 * prompts. Put it once in the screen whose ViewModel owns the requester:
 *
 * ```
 * @Composable
 * fun ScanScreen(viewModel: ScanViewModel) {
 *     BindPermissionRequester(viewModel.permissions)
 *     val statuses by viewModel.permissions.statuses.collectAsState()
 *     ...
 * }
 * ```
 *
 * A request survives rotation: the flow is restored and its result still reaches the ViewModel.
 *
 * @param prompt draws the library's prompts. Defaults to [DefaultPermissionPrompt].
 */
@Composable
public fun BindPermissionRequester(
    requester: PermissionRequester,
    prompt: @Composable (prompt: PermissionPrompt, callback: PromptCallback) -> Unit = { p, callback ->
        DefaultPermissionPrompt(p, callback)
    },
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { requester.refresh() }
    val pending by requester.pending.collectAsState()
    val next = pending.firstOrNull() ?: return
    // Leaving this key (the ViewModel cancelled the request) disposes the state, which cancels its flow.
    key(next.id) {
        val state = rememberPermissionFlowState(next.request.permissions, next.request.options) { next.complete(it) }
        LaunchedEffect(Unit) {
            // After a rotation the request is already claimed, and the restored state resumes it.
            if (next.claim()) state.launchRequest(next.request.options, next.request.tag)
        }
        PermissionPrompts(state, prompt)
    }
}
