package dev.lemon.rex

import org.json.JSONObject

data class PaneCatalogWindow(
    val session: String,
    val window: String,
    val label: String,
    val index: Int = 0,
)

data class PaneCatalogEntry(
    val session: String,
    val block: String,
    val label: String,
    val program: ProgramIdentity,
    val title: String,
    val directory: String,
    val window: String = "",
    val windowLabel: String = "",
    val windowIndex: Int = 0,
)

data class PaneCatalogSnapshot(
    val items: List<PaneCatalogEntry>,
    val partial: Boolean,
    val error: Boolean,
    val windows: List<PaneCatalogWindow> = emptyList(),
) {
    companion object {
        internal fun parse(value: JSONObject): PaneCatalogSnapshot {
            fun JSONObject.display(key: String, max: Int) =
                optString(key)
                    .filterNot {
                        it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt()
                    }
                    .take(max)
            val windows =
                value
                    .optJSONArray("windows")
                    .objects { it as? JSONObject }
                    .mapNotNull { win ->
                        val session = win?.optString("session").orEmpty()
                        val window = win?.optString("window").orEmpty()
                        if (win == null || session.isBlank() || window.isBlank())
                            return@mapNotNull null
                        PaneCatalogWindow(
                            session = session,
                            window = window,
                            label = win.display("label", 256),
                            index = win.optInt("index", 0),
                        )
                    }
            val items =
                value
                    .optJSONArray("items")
                    .objects { it as? JSONObject }
                    .mapNotNull { pane ->
                        val session = pane?.optString("session").orEmpty()
                        val block = pane?.optString("block").orEmpty()
                        if (pane == null || session.isBlank() || block.isBlank())
                            return@mapNotNull null
                        PaneCatalogEntry(
                            session = session,
                            block = block,
                            label = pane.display("label", 256),
                            program =
                                ProgramIdentity.resolve(
                                    pane.optJSONArray("programs").objects { it as String },
                                ),
                            title = pane.display("title", 256),
                            directory = pane.display("directory", 1024),
                            window = pane.display("window", 256),
                            windowLabel = pane.display("windowLabel", 256),
                            windowIndex = pane.optInt("windowIndex", 0),
                        )
                    }
            return PaneCatalogSnapshot(
                items = items,
                partial = value.optBoolean("partial"),
                error = value.optBoolean("error"),
                windows = windows,
            )
        }
    }
}

internal data class PaneCatalogTarget(
    val server: ServerProfile,
    val session: SessionItem,
    val pane: PaneCatalogEntry,
    val activity: ActivityState?,
) {
    val key = sessionKey(server.id, session.id).let { "${it.length}:$it${pane.block}" }
    val title: String
        get() = pane.program.paneTitle(pane.label, pane.title)
}

internal data class PaneCatalogSource(
    val server: ServerProfile,
    val panes: List<PaneCatalogTarget>,
    val loading: Boolean,
    val incomplete: Boolean,
)

internal object PaneCatalog {
    fun collect(server: ServerProfile, state: AppState): PaneCatalogSource {
        val sessions = state.sessions.associateBy { it.id }
        val snapshot = state.paneCatalog
        val cached =
            snapshot
                ?.items
                .orEmpty()
                .filter { it.session == state.selectedSession }
                .associateBy { it.block }
        val live =
            state.windows.flatMapIndexed { windowIndex, window ->
                window.blocks.map { block ->
                    val fallback = cached[block.id]
                    PaneCatalogEntry(
                        session = state.selectedSession,
                        block = block.id,
                        label = block.label,
                        program =
                            state.programs[block.id]?.takeUnless { it.pending }
                                ?: fallback?.program
                                ?: ProgramIdentity.Terminal,
                        title =
                            state.titles[block.id].orEmpty().ifBlank { fallback?.title.orEmpty() },
                        directory =
                            state.directories[block.id].orEmpty().ifBlank {
                                fallback?.directory.orEmpty()
                            },
                        window = window.id,
                        windowLabel = window.label,
                        windowIndex = windowIndex,
                    )
                }
            }
        val entries =
            snapshot?.items.orEmpty().filterNot { it.session == state.selectedSession } + live
        val activity = state.activity.groupBy { it.session to it.block }
        val panes =
            entries
                .distinctBy { it.session to it.block }
                .mapNotNull { entry ->
                    val session = sessions[entry.session] ?: return@mapNotNull null
                    val status =
                        activity[entry.session to entry.block]?.minByOrNull { it.state.priority }
                    val working =
                        entry.session == state.selectedSession && entry.block in state.workingBlocks
                    val indicator =
                        if (
                            working &&
                                (status?.state?.priority ?: Int.MAX_VALUE) >=
                                    ActivityState.WORKING.priority
                        )
                            ActivityState.WORKING
                        else status?.state
                    val pane =
                        if (status != null)
                            entry.copy(
                                program =
                                    if (entry.program == ProgramIdentity.Terminal) status.program
                                    else entry.program,
                                title = entry.title.ifBlank { status.title },
                            )
                        else entry
                    PaneCatalogTarget(server, session, pane, indicator)
                }
                .groupBy { it.session.id }
        return PaneCatalogSource(
            server,
            state.sessions.flatMap { panes[it.id].orEmpty() },
            snapshot == null || state.paneCatalogLoading,
            snapshot?.partial == true || snapshot?.error == true,
        )
    }

    fun matches(target: PaneCatalogTarget, query: String): Boolean =
        listOf(target.title, target.pane.directory, target.session.label, target.server.label).any {
            it.contains(query, ignoreCase = true)
        }
}
