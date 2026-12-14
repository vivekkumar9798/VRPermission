package io.github.vivekkumar9798.permission.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.vivekkumar9798.permission.ui.PermissionIcons
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptCallback
import io.github.vivekkumar9798.permission.ui.PromptDefaults
import kotlinx.coroutines.delay

@Composable
public fun PermissionPrompts(
    state: PermissionFlowState,
    content: @Composable (prompt: PermissionPrompt, callback: PromptCallback) -> Unit = { prompt, callback ->
        DefaultPermissionPrompt(prompt, callback)
    },
) {
    val prompt = state.prompt ?: return
    val callback = state.promptCallback ?: return
    content(prompt, callback)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun DefaultPermissionPrompt(prompt: PermissionPrompt, callback: PromptCallback) {
    val context = LocalContext.current
    val positive = PromptDefaults.positive(context, prompt)
    val settings = PromptDefaults.settings(context, prompt)
    val negative = PromptDefaults.negative(context, prompt)
    val visible = remember(prompt) { MutableTransitionState(false).apply { targetState = true } }
    var answered by remember(prompt) { mutableStateOf<(() -> Unit)?>(null) }

    fun answer(action: () -> Unit) {
        if (answered != null) return
        answered = action
        visible.targetState = false
    }

    LaunchedEffect(visible.currentState, visible.isIdle) {
        val action = answered
        if (action != null && visible.isIdle && !visible.currentState) action()
    }

    Dialog(
        onDismissRequest = { answer(callback::cancel) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.86f),
            exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.94f),
        ) {
            Surface(
                modifier = Modifier.padding(24.dp).widthIn(max = 420.dp),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PromptIcon(PermissionIcons.iconFor(prompt))
                    Staggered(index = 0) {
                        Text(
                            PromptDefaults.title(context, prompt).toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 20.dp),
                        )
                    }
                    Staggered(index = 1) {
                        Text(
                            PromptDefaults.message(context, prompt).toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (prompt.permissions.size > 1) {
                        Staggered(index = 2) {
                            FlowRow(
                                modifier = Modifier.padding(top = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                prompt.permissions.forEach { permission ->
                                    AssistChip(
                                        onClick = {},
                                        enabled = false,
                                        label = { Text(permission.label(context)) },
                                        leadingIcon = {
                                            Icon(
                                                painterResource(PermissionIcons.iconFor(permission)),
                                                contentDescription = null,
                                                modifier = Modifier.size(AssistChipDefaults.IconSize),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.padding(top = 20.dp))
                    if (positive != null) {
                        Staggered(index = 3) {
                            PressableButton(
                                text = positive.toString(),
                                primary = true,
                                onClick = { answer { PromptDefaults.onPositive(prompt, callback) } },
                            )
                        }
                    }
                    if (settings != null) {
                        Staggered(index = 4) {
                            PressableButton(text = settings.toString(), primary = false, onClick = { answer(callback::openSettings) })
                        }
                    }
                    Staggered(index = 5) {
                        TextButton(
                            onClick = { answer(callback::cancel) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(negative.toString()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptIcon(icon: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (shown) 1f else 0.4f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
        label = "iconScale",
    )
    Box(
        modifier = Modifier
            .size(80.dp)
            .scale(scale)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun Staggered(index: Int, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) {
        delay(90L + index * 45L)
        state.targetState = true
    }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(260)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 3 },
    ) { content() }
}

@Composable
private fun PressableButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 8.dp).scale(scale)
    if (primary) {
        Button(onClick = onClick, interactionSource = interaction, modifier = modifier) { Text(text) }
    } else {
        FilledTonalButton(onClick = onClick, interactionSource = interaction, modifier = modifier) { Text(text) }
    }
}
