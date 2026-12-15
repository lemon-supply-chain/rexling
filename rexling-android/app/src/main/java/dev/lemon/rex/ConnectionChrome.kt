package dev.lemon.rex

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun phaseLabel(phase: String): String =
    stringResource(
        when (phase) {
            "connected" -> R.string.status_connected
            "connecting" -> R.string.status_connecting
            "reconnecting" -> R.string.status_reconnecting
            "paused" -> R.string.status_paused
            "error" -> R.string.status_failed
            "local_network_permission" -> R.string.status_local_network_required
            "preview" -> R.string.status_preview
            else -> R.string.status_disconnected
        },
    )

@Composable
internal fun connectionNoticeText(
    phase: String,
    network: Boolean?,
    configError: String? = null,
): String? =
    when {
        phase == "local_network_permission" ->
            stringResource(R.string.connection_allow_local_network)
        phase !in listOf("connecting", "reconnecting", "error") -> null
        configError != null -> configError
        network == false -> stringResource(R.string.waiting_network_input_paused)
        phase == "connecting" -> stringResource(R.string.connecting)
        else -> stringResource(R.string.reconnecting_input_paused)
    }

@Composable
internal fun ConnectionNotice(
    phase: String,
    network: Boolean?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    configError: String? = null,
) {
    connectionNoticeText(phase, network, configError)?.let { message ->
        Row(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (network != false && (phase == "connecting" || phase == "reconnecting")) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
            }
            Text(
                message,
                Modifier.weight(1f),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val permissionRequired = phase == "local_network_permission"
            TextButton(
                onClick = onRetry,
                enabled = permissionRequired || network != false,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text(
                    stringResource(
                        if (permissionRequired) R.string.allow_access else R.string.retry_now,
                    ),
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
internal fun OtherOwnerNotice(
    block: String,
    otherOwner: Boolean,
    ready: Boolean,
    dimensions: Pair<Int, Int>?,
    onTake: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    onVisibleChange: (Boolean) -> Unit = {},
) {
    var visible by remember(block) { mutableStateOf(false) }
    LaunchedEffect(block, otherOwner, ready) {
        visible = false
        if (otherOwner && ready) {
            delay(350)
            visible = true
        }
    }
    val showing = visible && otherOwner && ready
    val notify by rememberUpdatedState(onVisibleChange)
    val localHaze = remember { dev.chrisbanes.haze.HazeState() }
    LaunchedEffect(showing) { notify(showing) }
    DisposableEffect(Unit) { onDispose { notify(false) } }
    if (showing)
        Row(
            modifier
                .paneFrost(hazeState ?: localHaze, RoundedCornerShape(18.dp), edge = false)
                .padding(start = 11.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                stringResource(R.string.sized_by_another_client) +
                    (dimensions?.let { " · ${it.first}×${it.second}" } ?: ""),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.take_over),
                Modifier.clickable(onClick = onTake).padding(vertical = 9.dp),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
}

@Composable
internal fun OwnershipMenuItem(controlled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    TerminalMenuItem(
        stringResource(if (controlled) R.string.release_control else R.string.take_control),
        ChromeIcon.POINTER,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun ReadyNotice(
    epoch: Long,
    controlled: Boolean,
    ready: Boolean,
    modifier: Modifier = Modifier,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    onVisibleChange: (Boolean) -> Unit = {},
) {
    var shown by remember { mutableLongStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(epoch, controlled, ready) {
        if (epoch > shown && controlled && ready) {
            shown = epoch
            visible = true
            try {
                delay(1400)
            } finally {
                visible = false
            }
        }
    }
    val notify by rememberUpdatedState(onVisibleChange)
    val localHaze = remember { dev.chrisbanes.haze.HazeState() }
    LaunchedEffect(visible) { notify(visible) }
    DisposableEffect(Unit) { onDispose { notify(false) } }
    if (visible)
        Text(
            stringResource(R.string.ready_to_type),
            modifier
                .paneFrost(
                    hazeState ?: localHaze,
                    RoundedCornerShape(12.dp),
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    edge = false,
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
}
