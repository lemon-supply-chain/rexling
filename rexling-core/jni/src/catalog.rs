//! Passive cross-session window and terminal catalog plus program metadata extraction.
//!
//! This module is a pure leaf over `rex_core` so both `engine` and `activity` can consume its
//! program metadata helpers without cyclic dependencies.

use anyhow::Result;
use rex_core::{
    control::{Control, RpcError, Trace},
    transport::Endpoint,
};
use serde_json::{Value, json};
use std::{future::Future, pin::Pin, time::Duration};

pub(crate) type SummaryTask = Pin<Box<dyn Future<Output = Result<Value>>>>;

/// Executable identifiers and a display directory cross JNI; never command arguments or user IDs.
pub(crate) fn program_candidates(process: &Value, status: &Value, terminal: &Value) -> Value {
    let foreground = &process["foreground"];
    let mut names: Vec<String> = Vec::new();
    let mut add = |value: &Value| {
        if let Some(name) = value.as_str().filter(|s| !s.is_empty()) {
            let name: String = name.chars().take(512).collect();
            if !names.contains(&name) {
                names.push(name);
            }
        }
    };
    if foreground["pid"].is_number() && foreground["name"].is_string() {
        for record in status["records"].as_array().into_iter().flatten() {
            // Never label a new foreground program using an old status record.
            if record["owner"]["pid"] == foreground["pid"]
                && record["owner"]["name"] == foreground["name"]
            {
                add(&record["effective_app"]);
                add(&record["app"]);
            }
        }
    } else if foreground.is_null()
        && terminal["owner"].is_null()
        && terminal["title"]
            .as_str()
            .is_some_and(|title| title.starts_with("π - "))
        && status["records"]
            .as_array()
            .into_iter()
            .flatten()
            .any(|record| {
                record["owner"].is_null()
                    && record["id"].as_str().is_none_or(str::is_empty)
                    && record["app"] == "pi"
            })
    {
        // Some Rex hosts report only the login wrapper. Pi's own title corroborates
        // its ownerless status without taking precedence over an identified process.
        add(&json!("pi"));
    }
    let source = if foreground.is_object() {
        foreground
    } else {
        &process["child"]
    };
    for key in ["script", "argv0", "invoked_path", "path", "name"] {
        add(&source[key]);
    }
    json!(names)
}

pub(crate) fn missing_terminal(error: &anyhow::Error) -> bool {
    error
        .downcast_ref::<RpcError>()
        .is_some_and(|e| matches!(e.code.as_str(), "not_found" | "session_not_found"))
}

pub(crate) fn program_title(process: &Value, status: &Value, terminal: &Value) -> String {
    let foreground = &process["foreground"];
    let owned = |record: &Value| {
        foreground["pid"].is_number()
            && foreground["name"].is_string()
            && record["owner"]["pid"] == foreground["pid"]
            && record["owner"]["name"] == foreground["name"]
    };
    let title = owned(terminal)
        .then(|| terminal["title"].as_str().filter(|t| !t.trim().is_empty()))
        .flatten()
        .or_else(|| {
            status["records"]
                .as_array()
                .into_iter()
                .flatten()
                .filter(|r| r["id"].as_str().is_none_or(str::is_empty) && owned(r))
                .find_map(|r| r["title"].as_str().filter(|t| !t.trim().is_empty()))
        })
        .unwrap_or("");
    sanitize_text(title, 256)
}

pub(crate) fn program_directory(process: &Value) -> String {
    let source = if process["foreground"].is_object() {
        &process["foreground"]
    } else {
        &process["child"]
    };
    let cwd = source["cwd"].as_str().unwrap_or("");
    let home = process["home"].as_str().unwrap_or("").trim_end_matches('/');
    let display = if !home.is_empty() && cwd == home {
        "~".to_owned()
    } else if !home.is_empty()
        && let Some(relative) = cwd.strip_prefix(&format!("{home}/"))
    {
        format!("~/{relative}")
    } else {
        cwd.to_owned()
    };
    sanitize_text(&display, 1024)
}

fn sanitize_text(value: &str, max_chars: usize) -> String {
    value
        .chars()
        .filter(|c| !c.is_control())
        .take(max_chars)
        .collect()
}

fn extract_session_topology(
    session_id: &str,
    view: &Value,
    windows_out: &mut Vec<Value>,
    items_out: &mut Vec<Value>,
) {
    for (window_index, window) in view["windows"].as_array().into_iter().flatten().enumerate() {
        let window_id = window["window_id"].as_str().unwrap_or("");
        let window_label = window["label"].as_str().unwrap_or("Window");
        if !window_id.is_empty() {
            windows_out.push(json!({
                "session": session_id,
                "window": window_id,
                "label": sanitize_text(window_label, 256),
                "index": window_index,
            }));
        }
        for block in window["layers"]
            .as_array()
            .into_iter()
            .flatten()
            .flat_map(|layer| layer["blocks"].as_array().into_iter().flatten())
        {
            if block["creator_name"] != "com.superlogical.terminal" {
                continue;
            }
            if let Some(block_id) = block["block_id"].as_str().filter(|s| !s.is_empty()) {
                items_out.push(json!({
                    "session": session_id,
                    "window": window_id,
                    "windowLabel": sanitize_text(window_label, 256),
                    "windowIndex": window_index,
                    "block": block_id,
                    "label": block["label"],
                }));
            }
        }
    }
}

/// Passively reads all sessions, windows, and terminal pane metadata without opening streams
/// or claiming pane ownership.
pub(crate) fn scan(endpoint: Endpoint) -> SummaryTask {
    Box::pin(async move {
        use tokio::time::{Instant, timeout, timeout_at};

        let (mut control, sessions) = timeout(Duration::from_secs(5), async {
            let mut control = Control::connect(endpoint, None, Trace::default()).await?;
            control
                .call(
                    "client.set_label",
                    json!({"label":"rex-android-pane-catalog"}),
                )
                .await?;
            let sessions = control
                .call("session.attach_all", json!({"event_scope":"session"}))
                .await?["sessions"]
                .clone();
            Ok::<_, anyhow::Error>((control, sessions))
        })
        .await??;

        let mut windows = Vec::new();
        let mut items = Vec::new();
        let mut partial = false;
        let mut timed_out = false;
        let topology_deadline = Instant::now() + Duration::from_secs(7);
        for session in sessions.as_array().into_iter().flatten() {
            let Some(id) = session["session_id"].as_str() else {
                continue;
            };
            match timeout_at(
                topology_deadline,
                control.call("session.view", json!({"session_id":id})),
            )
            .await
            {
                Ok(Ok(view)) => extract_session_topology(id, &view, &mut windows, &mut items),
                Ok(Err(_)) => partial = true,
                Err(_) => {
                    partial = true;
                    timed_out = true;
                    break;
                }
            }
        }
        if !timed_out {
            let metadata_deadline = Instant::now() + Duration::from_secs(6);
            for item in &mut items {
                let session = item["session"].as_str().unwrap_or_default();
                let block = item["block"].as_str().unwrap_or_default();
                let result = timeout_at(metadata_deadline, async {
                    let process = control
                        .terminal(session, block, "process", json!({}))
                        .await?;
                    let title = control
                        .terminal(session, block, "title", json!({}))
                        .await
                        .unwrap_or(Value::Null);
                    Ok::<_, anyhow::Error>((process, title))
                })
                .await;
                match result {
                    Ok(Ok((process, title))) => {
                        item["programs"] = program_candidates(&process, &Value::Null, &title);
                        item["directory"] = json!(program_directory(&process));
                        item["title"] = json!(program_title(&process, &Value::Null, &title));
                    }
                    Ok(Err(error)) if missing_terminal(&error) => (),
                    Ok(Err(_)) => partial = true,
                    Err(_) => {
                        partial = true;
                        break;
                    }
                }
            }
        }
        let _ = timeout(Duration::from_secs(1), control.close()).await;
        Ok(json!({
            "windows": windows,
            "items": items,
            "partial": partial,
        }))
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn topology_preserves_window_order_empty_tabs_and_filters_non_terminals() {
        let view = json!({
            "windows": [
                {
                    "window_id": "win-1",
                    "label": "Agent",
                    "layers": [
                        {
                            "kind": "tiled",
                            "blocks": [
                                {"block_id": "b-1", "label": "claude", "creator_name": "com.superlogical.terminal"},
                                {"block_id": "b-web", "label": "docs", "creator_name": "com.superlogical.browser"},
                                {"block_id": "b-2", "label": "nvim", "creator_name": "com.superlogical.terminal"}
                            ]
                        }
                    ]
                },
                {
                    "window_id": "win-empty",
                    "label": "Empty Tab",
                    "layers": []
                }
            ]
        });

        let mut windows = Vec::new();
        let mut items = Vec::new();
        extract_session_topology("sess-a", &view, &mut windows, &mut items);

        assert_eq!(windows.len(), 2);
        assert_eq!(windows[0]["window"], "win-1");
        assert_eq!(windows[0]["label"], "Agent");
        assert_eq!(windows[0]["index"], 0);
        assert_eq!(windows[1]["window"], "win-empty");
        assert_eq!(windows[1]["index"], 1);

        assert_eq!(items.len(), 2);
        assert_eq!(items[0]["session"], "sess-a");
        assert_eq!(items[0]["window"], "win-1");
        assert_eq!(items[0]["windowLabel"], "Agent");
        assert_eq!(items[0]["windowIndex"], 0);
        assert_eq!(items[0]["block"], "b-1");
        assert_eq!(items[1]["block"], "b-2");
    }
}
