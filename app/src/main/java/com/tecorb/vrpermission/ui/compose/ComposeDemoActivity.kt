package com.tecorb.vrpermission.ui.compose

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import com.tecorb.vrpermission.R
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.tecorb.vrpermission.strings.AppStrings
import com.tecorb.vrpermission.ui.common.StatusStyle
import io.github.vivekkumar9798.permission.compose.PermissionFlowState
import io.github.vivekkumar9798.permission.compose.PermissionPrompts
import io.github.vivekkumar9798.permission.compose.rememberMultiplePermissionsState
import io.github.vivekkumar9798.permission.compose.rememberPermissionState
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.ui.PermissionIcons
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import kotlinx.coroutines.delay

class ComposeDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { DemoTheme { ComposeDemo(onBack = onBackPressedDispatcher::onBackPressed) } }
    }
}

@Composable
private fun DemoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        android.os.Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeDemo(onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    val prompts = PermissionOptions(
        rationale = PermissionTexts(message = AppStrings.COMPOSE_CAMERA_RATIONALE),
        denied = PermissionTexts(),
        permanentlyDenied = PermissionTexts(),
        settingsRationale = PermissionTexts(),
    )
    val camera = rememberPermissionState(Permission.CAMERA, prompts) { message = AppStrings.composeCameraResult(label(it[Permission.CAMERA])) }
    val media = rememberMultiplePermissionsState(listOf(Permission.READ_MEDIA_VISUAL, Permission.NOTIFICATIONS), prompts) {
        message = AppStrings.composeMediaResult(label(it[Permission.READ_MEDIA_VISUAL]), label(it[Permission.NOTIFICATIONS]))
    }
    val location = rememberMultiplePermissionsState(listOf(Permission.LOCATION_FINE, Permission.LOCATION_BACKGROUND), prompts) {
        message = AppStrings.composeLocationResult(it.statuses.values.joinToString { s -> label(s) })
    }
    val overlay = rememberPermissionState(Permission.OVERLAY, PermissionOptions(settingsRationale = PermissionTexts()))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AppStrings.COMPOSE_TITLE) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = AppStrings.BACK)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(
                visible = message != null,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    AnimatedContent(message, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "message") {
                        Text(it.orEmpty(), Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            DemoCard(0, Permission.CAMERA, AppStrings.CARD_CAMERA, AppStrings.CARD_CAMERA_SUB, camera, AppStrings.REQUEST) { camera.launchRequest() }
            DemoCard(1, Permission.READ_MEDIA_VISUAL, AppStrings.CARD_MEDIA, AppStrings.CARD_MEDIA_SUB, media, AppStrings.REQUEST) { media.launchRequest() }
            DemoCard(2, Permission.LOCATION_FINE, AppStrings.CARD_LOCATION, AppStrings.CARD_LOCATION_SUB, location, AppStrings.REQUEST) { location.launchRequest() }
            DemoCard(3, Permission.OVERLAY, AppStrings.CARD_OVERLAY, AppStrings.CARD_OVERLAY_SUB, overlay, AppStrings.OPEN) { overlay.launchRequest() }
            Spacer(Modifier.size(24.dp))
        }
    }

    PermissionPrompts(camera)
    PermissionPrompts(media)
    PermissionPrompts(location)
    PermissionPrompts(overlay) { prompt, callback ->
        AlertDialog(
            onDismissRequest = callback::cancel,
            icon = { Icon(painterResource(PermissionIcons.iconFor(prompt)), contentDescription = null) },
            title = { Text(AppStrings.CUSTOM_PROMPT_TITLE) },
            text = {
                Text(
                    if (prompt is PermissionPrompt.SettingsRequired) AppStrings.OVERLAY_NEXT_SCREEN
                    else AppStrings.OVERLAY_STILL_OFF,
                )
            },
            confirmButton = { TextButton(onClick = callback::proceed) { Text(AppStrings.GO) } },
            dismissButton = { TextButton(onClick = callback::cancel) { Text(AppStrings.LATER) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoCard(
    index: Int,
    icon: Permission,
    title: String,
    subtitle: String,
    state: PermissionFlowState,
    action: String,
    onAction: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(70L * index)
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(300)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 4 },
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(),
            elevation = CardDefaults.elevatedCardElevation(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(PermissionIcons.iconFor(icon)),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FlowRow(
                    Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.statuses.forEach { (permission, status) -> StatusPill(permission.label(LocalContext.current), status) }
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAction, enabled = !state.allGranted) { Text(if (state.allGranted) AppStrings.ALL_SET else action) }
                    AnimatedVisibility(visible = state.requiresSettings, enter = scaleIn() + fadeIn(), exit = fadeOut()) {
                        FilledTonalButton(onClick = { state.openAppSettings() }) { Text(AppStrings.SETTINGS) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(name: String, status: PermissionStatus) {
    val target = statusColor(status)
    val color by animateColorAsState(target, tween(450), label = "pill")
    var bump by remember { mutableStateOf(false) }
    LaunchedEffect(status) {
        bump = true
        delay(120)
        bump = false
    }
    val scale by animateFloatAsState(if (bump) 1.08f else 1f, spring(dampingRatio = 0.4f), label = "bump")
    Surface(
        modifier = Modifier.scale(scale),
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            AppStrings.pill(name, label(status)),
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@Composable
private fun statusColor(status: PermissionStatus): Color = colorResource(StatusStyle.colorRes(status))

private fun label(status: PermissionStatus?): String = StatusStyle.label(status)
