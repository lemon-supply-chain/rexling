package dev.lemon.rex

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForwardRouteDrawer(
    link: ForwardLink,
    server: ServerProfile,
    remembered: Boolean,
    onDismiss: () -> Unit,
    onRoute: (LinkRoute, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var rememberRoute by remember(link, server.id) { mutableStateOf(remembered) }
    val target = link.target
    val card = RoundedCornerShape(16.dp)
    DrawerSheet(onDismiss) { dismiss ->
        Surface(shape = BottomSheetDefaults.ExpandedShape, color = colors.surface) {
            Column(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            ) {
                DrawerHandle(dismiss)
                Column(
                    Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(tintOver(colors.surfaceVariant, colors.surface, .6f), card)
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ChromeSymbol(ChromeIcon.LINK, color = colors.onSurfaceVariant)
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                link.original,
                                fontFamily = MonoUi,
                                fontWeight = FontWeight.Bold,
                                style = SettingsType.row,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (link.scheme == "https")
                                Text(
                                    stringResource(R.string.forward_https_cert_warning),
                                    style = SettingsType.detail,
                                    color = colors.onSurfaceVariant,
                                )
                        }
                        ChromeButton(
                            ChromeIcon.COPY,
                            stringResource(R.string.a11y_copy_original_link),
                            modifier = Modifier.size(48.dp),
                        ) {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                    context.getString(R.string.terminal_link),
                                    link.original,
                                ),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    ForwardRouteRow(
                        stringResource(R.string.forward_via_server_format, server.label),
                        stringResource(R.string.forward_connect_to_format, target),
                        recommended = true,
                        icon = { ink -> ServerGlyph(server.icon, Modifier.size(22.dp), ink) },
                    ) {
                        onRoute(LinkRoute.FORWARD, rememberRoute)
                    }
                    ForwardRouteRow(
                        stringResource(R.string.forward_server_localhost),
                        stringResource(
                            R.string.forward_connect_localhost_format,
                            link.port,
                            server.label,
                        ),
                        icon = { ink -> ServerGlyph(ServerIcon.SERVER, Modifier.size(22.dp), ink) },
                    ) {
                        onRoute(LinkRoute.SERVER_LOCAL, rememberRoute)
                    }
                    ForwardRouteRow(
                        stringResource(R.string.forward_open_directly),
                        stringResource(R.string.forward_use_phone_network),
                        icon = { ink ->
                            ChromeSymbol(ChromeIcon.OPEN_EXTERNAL, Modifier.size(22.dp), ink)
                        },
                    ) {
                        onRoute(LinkRoute.BROWSER, rememberRoute)
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .toggleable(
                                rememberRoute,
                                role = Role.Checkbox,
                                onValueChange = { rememberRoute = it },
                            )
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(checked = rememberRoute, onCheckedChange = null)
                        Text(
                            stringResource(R.string.forward_remember_for_format, target),
                            style = SettingsType.body,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = dismiss,
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp)
                            .heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.cancel),
                        style = SettingsType.row,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ForwardRouteRow(
    title: String,
    detail: String,
    recommended: Boolean = false,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val recommendedBg = tintOver(colors.primaryContainer, colors.surface, .65f)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .then(if (recommended) Modifier.background(recommendedBg) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(42.dp)
                .background(
                    if (recommended) colors.primary
                    else tintOver(colors.surfaceVariant, colors.surface, .6f),
                    RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            icon(if (recommended) colors.onPrimary else colors.onSurface)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    title,
                    Modifier.align(Alignment.CenterVertically),
                    style = SettingsType.row,
                    fontWeight = FontWeight.SemiBold,
                )
                if (recommended)
                    Text(
                        stringResource(R.string.forward_recommended),
                        Modifier.align(Alignment.CenterVertically)
                            .background(
                                tintOver(colors.primary, recommendedBg, .12f),
                                RoundedCornerShape(50),
                            )
                            .padding(horizontal = 7.dp),
                        style = SettingsType.section,
                        color = colors.primary,
                    )
            }
            Text(detail, style = SettingsType.detail, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ForwardLinkUi(modifier: Modifier = Modifier, hazeState: HazeState? = null) {
    val context = LocalContext.current
    val message = PortForwards.linkNotice
    // A forward that finishes while the app is backgrounded must open once it returns.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by
        remember(lifecycleOwner) {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val openLinkDescription = stringResource(R.string.a11y_open_forwarded_link)
    val forwardingStatusDescription = stringResource(R.string.a11y_forwarding_status)
    val copyLinkDescription = stringResource(R.string.a11y_copy_forwarded_link)
    val dismissNoticeDescription = stringResource(R.string.a11y_dismiss_forwarding_notice)
    LaunchedEffect(message, resumed) {
        if (message?.autoOpen == true) {
            // Keep the request pending while backgrounded; clearing it here dropped the link.
            if (resumed) {
                PortForwards.openBrowser(context, message.url)
                if (PortForwards.linkNotice == message)
                    PortForwards.linkNotice = message.copy(autoOpen = false)
            }
        } else if (message != null && (message.url.isNotBlank() || message.error.isNotBlank())) {
            delay(10_000)
            if (PortForwards.linkNotice == message) PortForwards.linkNotice = null
        }
    }
    if (message != null) {
        val ready = message.url.isNotBlank() && message.error.isBlank()
        val record = PortForwards.items.firstOrNull { it.id == message.id }
        val ink = androidx.compose.ui.graphics.Color(0xff202a3c)
        val label =
            when {
                message.error.isNotBlank() -> stringResource(R.string.forwarding_failed)
                ready ->
                    stringResource(
                        R.string.forwarding_to,
                        record?.target ?: message.url.substringAfter("://").substringBefore('/'),
                    )
                PortForwards.conflict?.id == message.id ->
                    stringResource(R.string.choose_phone_port)
                else -> stringResource(R.string.starting_forward)
            }
        TransferNoticeSurface(
            modifier,
            hazeState,
            title = stringResource(R.string.port_forwarding),
        ) {
            Column {
                Row(
                    Modifier.padding(start = 8.dp, end = 2.dp).heightIn(min = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!ready && message.error.isBlank() && PortForwards.conflict == null)
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    else
                        ChromeSymbol(
                            ChromeIcon.RIGHT,
                            Modifier.size(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    Text(
                        label,
                        Modifier.weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(
                                enabled = ready,
                                role = Role.Button,
                                onClick = { PortForwards.openBrowser(context, message.url) },
                            )
                            .semantics {
                                contentDescription =
                                    if (ready) openLinkDescription else forwardingStatusDescription
                            },
                        style = UploadPillText,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ready)
                        IconButton(
                            onClick = {
                                (context.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as ClipboardManager)
                                    .setPrimaryClip(
                                        ClipData.newPlainText(
                                            context.getString(R.string.forwarded_link),
                                            message.url,
                                        ),
                                    )
                            },
                            modifier =
                                Modifier.size(32.dp).semantics {
                                    contentDescription = copyLinkDescription
                                },
                        ) {
                            ChromeSymbol(
                                ChromeIcon.COPY,
                                Modifier.size(13.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    IconButton(
                        onClick = { PortForwards.dismissLinkNotice() },
                        modifier =
                            Modifier.size(32.dp).semantics {
                                contentDescription = dismissNoticeDescription
                            },
                    ) {
                        ChromeSymbol(
                            ChromeIcon.CLOSE,
                            Modifier.size(13.dp),
                            color = TransferInkMuted,
                        )
                    }
                }
                if (message.error.isNotBlank())
                    Text(
                        message.error,
                        Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                        style = SettingsType.detail,
                        color = TransferInkSoft,
                    )
            }
        }
    }
    val conflict = PortForwards.conflict
    val target = PortForwards.items.firstOrNull { it.id == conflict?.id }
    if (conflict != null && target != null) {
        val owner = PortForwards.items.firstOrNull { it.id == conflict.owner }
        AlertDialog(
            onDismissRequest = { PortForwards.cancelConflict() },
            title = {
                Text(
                    stringResource(R.string.label_phone_port_unavailable, target.localPort),
                    style = SettingsType.title,
                )
            },
            text = {
                Text(
                    if (owner != null)
                        stringResource(R.string.label_port_owner_desc, owner.server, owner.target)
                    else stringResource(R.string.label_port_busy_desc),
                    style = SettingsType.body,
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { PortForwards.resolve(context, false) }) {
                        Text(stringResource(R.string.label_choose_another_port))
                    }
                    if (owner != null)
                        TextButton(onClick = { PortForwards.resolve(context, true) }) {
                            Text(stringResource(R.string.label_stop_other_forward))
                        }
                }
            },
            dismissButton = {
                TextButton(onClick = { PortForwards.cancelConflict() }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
