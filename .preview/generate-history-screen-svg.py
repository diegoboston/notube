#!/usr/bin/env python3
"""
Emit .preview/history-screen.svg from HistoryScreen.kt layout constants.
1 SVG unit = 1 dp at 360dp-wide main history view (showPrivateOnly=false).
Icons: Material Icons Filled 24dp paths.
Colors: Theme.kt LightColors + Material 3 default light tokens.
"""

from __future__ import annotations

import math
from pathlib import Path

W = 360
OUT = Path(__file__).resolve().parent / "history-screen.svg"

# Theme.kt LightColors
PRIMARY = "#0F7A37"
ON_PRIMARY = "#FFFFFF"
SECONDARY = "#1DB954"
BACKGROUND = "#F6FCF7"
SURFACE = "#F6FCF7"
ERROR = "#B3261E"
ON_SURFACE = "#1C1B1F"
ON_SURFACE_VARIANT = "#49454F"
SURFACE_CONTAINER_LOW = "#F7F2FA"
SURFACE_VARIANT = "#E7E0EC"
OUTLINE = "#79747E"
OUTLINE_VARIANT = "#CAC4D0"
WATCHED_PROGRESS = "#CC0000"

# HistoryScreen.kt layout
TOP_BAR_H = 64
LIST_H_PAD = 8
LIST_V_PAD = 4
HISTORY_ROW_SPACING = 4
HISTORY_INDENT = 3
CARD_RADIUS = 12
FOLDER_ROW_PAD_H = 8
FOLDER_ROW_PAD_V = 6
FOLDER_ICON = 28
FOLDER_ROW_H = FOLDER_ROW_PAD_V * 2 + 40  # title + count column
FOLDER_ACTION = 32
VIDEO_CARD_PAD = 4
VIDEO_TITLE_ROW_H = 24
VIDEO_BODY_GAP = 4
THUMB_W = 120
THUMB_H = 68
THUMB_RADIUS = 8
WATCHED_BAR_H = 3
WATCHED_BAR_GAP = 2
VIDEO_COLLAPSED_H = VIDEO_CARD_PAD * 2 + VIDEO_TITLE_ROW_H
VIDEO_EXPANDED_H = (
    VIDEO_CARD_PAD * 2
    + VIDEO_TITLE_ROW_H
    + VIDEO_BODY_GAP
    + THUMB_H
    + WATCHED_BAR_GAP
    + WATCHED_BAR_H
)
NOW_PLAYING_BORDER = 2
ICON_BTN = 40  # visual size for action icons in video row

# strings.xml
APP_NAME = "NoTube"
FOLDER_ROOT = "Main"
FOLDER_TRIP = "Trip"
FOLDER_ROOT_COUNT = "2 videos"
FOLDER_TRIP_COUNT = "1 video"

# Sample content
VIDEO1_TITLE = "Rick Astley — Never Gonna Give You Up"
VIDEO2_TITLE = "Short clip saved for later"
VIDEO3_TITLE = "Holiday footage from the coast"
VIDEO1_META = "3:33  ·  12.4 MB"
VIDEO3_META = "8:02  ·  156.7 MB"
VIDEO1_WATCHED = 0.42
TRIP_ACCENT = "#64B5F6"
TRIP_ON_CARD = "#1A1A1A"  # FolderAccentColors.contentOn(0xFF64B5F6)

ICONS = {
    "add": "M19,13 L13,13 L13,19 L11,19 L11,13 L5,13 L5,11 L11,11 L11,5 L13,5 L13,11 L19,11 Z",
    "settings": (
        "M19.43,12.98 C19.47,12.66 19.5,12.34 19.5,12 C19.5,11.66 19.47,11.34 19.43,11.02 "
        "L21.54,9.37 C21.73,9.22 21.78,8.95 21.66,8.73 L19.66,5.27 C19.54,5.05 19.27,4.97 "
        "19.05,5.05 L16.56,6.05 C16.04,5.65 15.48,5.32 14.87,5.07 L14.49,2.42 C14.46,2.18 "
        "14.25,2 14,2 L10,2 C9.75,2 9.54,2.18 9.51,2.42 L9.13,5.07 C8.52,5.32 7.96,5.65 "
        "7.44,6.05 L4.95,5.05 C4.73,4.97 4.46,5.05 4.34,5.27 L2.34,8.73 C2.21,8.95 2.27,9.22 "
        "2.46,9.37 L4.57,11.02 C4.53,11.34 4.5,11.66 4.5,12 C4.5,12.34 4.53,12.66 4.57,12.98 "
        "L2.46,14.63 C2.27,14.78 2.21,15.05 2.34,15.27 L4.34,18.73 C4.46,18.95 4.73,19.03 "
        "4.95,18.95 L7.44,17.95 C7.96,18.35 8.52,18.68 9.13,18.93 L9.51,21.58 C9.54,21.82 "
        "9.75,22 10,22 L14,22 C14.25,22 14.46,21.82 14.49,21.58 L14.87,18.93 C15.48,18.68 "
        "16.04,18.35 16.56,17.95 L19.05,18.95 C19.27,19.03 19.54,18.95 19.66,18.73 L21.66,15.27 "
        "C21.78,15.05 21.73,14.78 21.54,14.63 L19.43,12.98 Z M12,15.5 C10.07,15.5 8.5,13.93 "
        "8.5,12 C8.5,10.07 10.07,8.5 12,8.5 C13.93,8.5 15.5,10.07 15.5,12 C15.5,13.93 13.93,15.5 "
        "12,15.5 Z"
    ),
    "skip_previous": "M6,6 L8,6 L8,18 L6,18 Z M9.5,12 L18,18 L18,6 Z",
    "stop": "M6,6 L18,6 L18,18 L6,18 Z",
    "skip_next": "M6,18 L14.5,12 L6,6 Z M16,6 L18,6 L18,18 L16,18 Z",
    "folder": (
        "M10,4 L4,4 C2.89,4 2.01,4.89 2.01,6 L2,18 C2,19.11 2.89,20 4,20 L20,20 C21.11,20 "
        "22,19.11 22,18 L22,8 C22,6.89 21.11,6 20,6 L12,6 L10,4 Z"
    ),
    "edit": "M3,17.25 L3,21 L6.75,21 L17.81,9.94 L14.06,6.19 Z M20.71,7.04 C21.1,6.65 21.1,6.02 20.71,5.63 L18.37,3.29 C17.98,2.9 17.35,2.9 16.96,3.29 L15.13,5.12 L18.88,8.87 Z",
    "shuffle": (
        "M10.59,9.17 L5.41,4 L4,5.41 L9.17,10.58 L10.59,9.17 Z M14.5,4 L16.54,6.04 L4,18.58 L5.41,20 "
        "L18.54,6.87 L20.59,8.92 L22,7.5 L16.5,2 L14.5,4 Z M12.58,14.59 L11.17,16 L14.5,19.33 L18,19.33 "
        "L19.67,18 L13.5,11.83 L12.58,14.59 Z M20,14 L18.58,15.41 L20,16.83 L17.67,19.16 L14.5,19.16 "
        "L11.83,21.83 L20,21.83 L22,19.83 L20,17.83 L22,15.83 L20,14 Z"
    ),
    "delete": "M6,19 C6,20.1 6.9,21 8,21 L16,21 C17.1,21 18,20.1 18,19 L18,7 L6,7 Z M19,4 L15.5,4 L14.5,3 L9.5,3 L8.5,4 L5,4 L5,6 L19,6 Z",
    "expand_less": "M12,8 L6,14 L7.41,15.41 L12,10.83 L16.59,15.41 L18,14 Z",
    "expand_more": "M16.59,8.59 L12,13.17 L7.41,8.59 L6,10 L12,16 L18,10 Z",
    "unfold_less": (
        "M12,5.83 L15.17,9 L16.58,7.59 L12,3 L7.41,7.59 L8.83,9 L12,5.83 Z "
        "M12,18.17 L8.83,15 L7.41,16.41 L12,21 L16.59,16.41 L15.17,15 L12,18.17 Z"
    ),
    "unfold_more": (
        "M12,18.17 L8.83,15 L7.41,16.41 L12,21 L16.59,16.41 L15.17,15 L12,18.17 Z "
        "M12,5.83 L15.17,9 L16.58,7.59 L12,3 L7.41,7.59 L8.83,9 L12,5.83 Z"
    ),
    "play_arrow": "M8,5 L8,19 L19,12 Z",
    "pause": "M6,19 L10,19 L10,5 L6,5 Z M14,19 L18,19 L18,5 L14,5 Z",
    "movie_creation": (
        "M18,4 L16,4 L15,2 L9,2 L8,4 L6,4 C4.9,4 4.01,4.9 4.01,6 L4,18 C4,19.1 4.9,20 6,20 "
        "L18,20 C19.1,20 20,19.1 20,18 L20,6 C20,4.9 19.1,4 18,4 Z M12,17 C9.24,17 7,14.76 "
        "7,12 C7,9.24 9.24,7 12,7 C14.76,7 17,9.24 17,12 C17,14.76 14.76,17 12,17 Z"
    ),
}


def icon(
    x: float,
    y: float,
    name: str,
    size: float,
    fill: str,
    cx: float | None = None,
    cy: float | None = None,
) -> str:
    s = size / 24
    tx = (cx if cx is not None else x) - 12 * s
    ty = (cy if cy is not None else y) - 12 * s
    return (
        f'<g transform="translate({tx:.2f},{ty:.2f}) scale({s:.4f})">'
        f'<path fill="{fill}" d="{ICONS[name]}"/></g>'
    )


def rounded_rect_path(
    x: float,
    y: float,
    w: float,
    h: float,
    tl: float,
    tr: float,
    br: float,
    bl: float,
) -> str:
    return (
        f"M{x + tl},{y} H{x + w - tr} Q{x + w},{y} {x + w},{y + tr} V{y + h - br} "
        f"Q{x + w},{y + h} {x + w - br},{y + h} H{x + bl},{y + h} Q{x},{y + h} {x},{y + h - bl} "
        f"V{y + tl} Q{x},{y} {x + tl},{y} Z"
    )


def card(
    x: float,
    y: float,
    w: float,
    h: float,
    fill: str,
    *,
    tl: float = CARD_RADIUS,
    tr: float = CARD_RADIUS,
    br: float = CARD_RADIUS,
    bl: float = CARD_RADIUS,
    stroke: str | None = None,
    stroke_w: float = 0,
) -> str:
    d = rounded_rect_path(x, y, w, h, tl, tr, br, bl)
    stroke_attr = ""
    if stroke:
        stroke_attr = f' stroke="{stroke}" stroke-width="{stroke_w}"'
    return f'<path fill="{fill}" d="{d}"{stroke_attr}/>'


def rounded_video_card(x: float, y: float, w: float, h: float, fill: str) -> str:
    return (
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" '
        f'rx="{CARD_RADIUS}" ry="{CARD_RADIUS}" fill="{fill}"/>'
    )


def now_playing_border(x: float, y: float, w: float, h: float) -> str:
    """Green ring on the card outline (same rx as the card; painted above neighbours)."""
    return (
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" '
        f'rx="{CARD_RADIUS}" ry="{CARD_RADIUS}" fill="none" stroke="{PRIMARY}" '
        f'stroke-width="{NOW_PLAYING_BORDER}" stroke-linejoin="round"/>'
    )


def folder_row(
    y: float,
    name: str,
    count: str,
    *,
    accent: str | None = None,
    on_card: str = ON_SURFACE,
    on_variant: str = ON_SURFACE_VARIANT,
    expanded_with_videos: bool = False,
    show_edit: bool = False,
    show_shuffle: bool = False,
    show_song_bulk_collapse: bool = False,
    song_bulk_collapse_all: bool = True,
) -> list[str]:
    x = LIST_H_PAD
    w = W - 2 * LIST_H_PAD
    h = FOLDER_ROW_H
    fill = accent or SURFACE_CONTAINER_LOW
    if expanded_with_videos:
        shape = card(x, y, w, h, fill, bl=0)
    else:
        shape = card(x, y, w, h, fill)
    cy = y + h / 2
    text_x = x + FOLDER_ROW_PAD_H + FOLDER_ICON + 8
    parts = [f"  {shape}"]
    icon_fill = on_card if accent else PRIMARY
    parts.append(
        icon(
            x + FOLDER_ROW_PAD_H,
            y + FOLDER_ROW_PAD_V,
            "folder",
            FOLDER_ICON,
            icon_fill,
            cx=x + FOLDER_ROW_PAD_H + FOLDER_ICON / 2,
            cy=cy,
        )
    )
    parts.append(
        f'  <text x="{text_x}" y="{y + 22}" font-family="Roboto, system-ui, sans-serif" '
        f'font-size="16" font-weight="600" fill="{on_card}">{name}</text>'
    )
    count_opacity = ' fill-opacity="0.75"' if accent else ""
    parts.append(
        f'  <text x="{text_x}" y="{y + 38}" font-family="Roboto, system-ui, sans-serif" '
        f'font-size="12" fill="{on_variant}"{count_opacity}>{count}</text>'
    )
    action_right = x + w - FOLDER_ROW_PAD_H
    # Left-to-right in HistoryScreen.kt: shuffle, edit, bulk, swatch, chevron.
    actions: list[str] = []
    if show_shuffle:
        actions.append("shuffle")
    if show_edit:
        actions.append("edit")
    if show_song_bulk_collapse:
        actions.append("bulk")
    actions.extend(["swatch", "chevron"])
    slot = action_right
    placed: list[tuple[str, float]] = []
    for action in reversed(actions):
        slot -= FOLDER_ACTION / 2
        placed.append((action, slot + FOLDER_ACTION / 2))
        slot -= FOLDER_ACTION / 2
    for action, cx in placed:
        if action == "chevron":
            parts.append(icon(0, 0, "expand_less", 24, on_card, cx=cx, cy=cy))
        elif action == "swatch":
            if accent:
                parts.append(
                    f'  <circle cx="{cx:.1f}" cy="{cy:.1f}" r="12" fill="{accent}" '
                    f'stroke="{on_card}" stroke-width="1.5" stroke-opacity="0.55"/>'
                )
            else:
                parts.append(
                    f'  <circle cx="{cx:.1f}" cy="{cy:.1f}" r="12" fill="none" '
                    f'stroke="{OUTLINE}" stroke-width="2"/>'
                )
        elif action == "bulk":
            bulk_name = "unfold_less" if song_bulk_collapse_all else "unfold_more"
            parts.append(icon(0, 0, bulk_name, 20, on_card, cx=cx, cy=cy))
        elif action == "edit":
            parts.append(icon(0, 0, "edit", 20, on_card, cx=cx, cy=cy))
        elif action == "shuffle":
            parts.append(icon(0, 0, "shuffle", 20, on_card, cx=cx, cy=cy))
    return parts


def video_row(
    y: float,
    title: str,
    *,
    collapsed: bool = False,
    now_playing: bool = False,
    is_playing: bool = False,
    indent_color: str | None = None,
    meta: str | None = None,
    watched: float = 0.0,
    border_overlays: list[tuple[float, float, float, float]] | None = None,
) -> list[str]:
    x = LIST_H_PAD
    card_w = W - 2 * LIST_H_PAD
    indent_w = HISTORY_INDENT if indent_color else 0
    inner_x = x + indent_w
    inner_w = card_w - indent_w
    h = VIDEO_COLLAPSED_H if collapsed else VIDEO_EXPANDED_H
    parts: list[str] = []
    if indent_color:
        parts.append(
            f'  <rect x="{x}" y="{y}" width="{indent_w}" height="{h}" fill="{indent_color}"/>'
        )
    parts.append(f"  {rounded_video_card(inner_x, y, inner_w, h, SURFACE_CONTAINER_LOW)}")
    if now_playing and border_overlays is not None:
        border_overlays.append((inner_x, y, inner_w, h))
    pad = VIDEO_CARD_PAD
    title_y = y + pad + 16
    chevron_cx = inner_x + inner_w - pad - 12
    parts.append(
        f'  <text x="{inner_x + pad}" y="{title_y}" font-family="Roboto, system-ui, sans-serif" '
        f'font-size="16" font-weight="600" fill="{ON_SURFACE}">'
        f'{title if not collapsed else title[:34] + "…"}</text>'
    )
    chevron_name = "expand_more" if collapsed else "expand_less"
    parts.append(icon(0, 0, chevron_name, 24, ON_SURFACE, cx=chevron_cx, cy=y + pad + 12))
    if collapsed:
        return parts

    body_y = y + pad + VIDEO_TITLE_ROW_H + VIDEO_BODY_GAP
    thumb_x = inner_x + pad
    parts.append(
        f'  <rect x="{thumb_x}" y="{body_y}" width="{THUMB_W}" height="{THUMB_H}" '
        f'rx="{THUMB_RADIUS}" fill="#D8D8D8"/>'
    )
    parts.append(
        icon(
            thumb_x + THUMB_W / 2,
            body_y + THUMB_H / 2,
            "movie_creation",
            32,
            ON_SURFACE_VARIANT,
            cx=thumb_x + THUMB_W / 2,
            cy=body_y + THUMB_H / 2,
        )
    )
    bar_y = body_y + THUMB_H + WATCHED_BAR_GAP
    parts.append(
        f'  <rect x="{thumb_x}" y="{bar_y}" width="{THUMB_W}" height="{WATCHED_BAR_H}" '
        f'rx="2" fill="{SURFACE_VARIANT}"/>'
    )
    if watched > 0:
        parts.append(
            f'  <rect x="{thumb_x}" y="{bar_y}" width="{THUMB_W * watched:.1f}" '
            f'height="{WATCHED_BAR_H}" rx="2" fill="{WATCHED_PROGRESS}"/>'
        )
    meta_x = thumb_x + THUMB_W + 8
    meta_y = body_y + 14
    parts.append(
        f'  <text x="{meta_x}" y="{meta_y}" font-family="Roboto, system-ui, sans-serif" '
        f'font-size="14" font-weight="500" fill="{ON_SURFACE}">{meta or ""}</text>'
    )
    actions_y = body_y + 36
    action_names: list[tuple[str, str]] = []
    if now_playing:
        action_names.append(("pause" if is_playing else "play_arrow", ON_SURFACE))
    else:
        action_names.append(("play_arrow", ON_SURFACE))
    action_names.extend(
        [
            ("edit", ON_SURFACE),
            ("delete", ERROR),
        ]
    )
    action_x = inner_x + inner_w - pad - ICON_BTN / 2
    for name, tint in reversed(action_names):
        parts.append(icon(0, 0, name, 20, tint, cx=action_x, cy=actions_y))
        action_x -= ICON_BTN
    return parts


def y_stack() -> dict[str, float]:
    y = TOP_BAR_H + LIST_V_PAD
    o: dict[str, float] = {}
    o["root_folder"] = y
    y += FOLDER_ROW_H
    o["video1"] = y
    y += VIDEO_EXPANDED_H
    o["video2"] = y
    y += VIDEO_COLLAPSED_H
    y += HISTORY_ROW_SPACING
    o["trip_folder"] = y
    y += FOLDER_ROW_H
    o["video3"] = y
    y += VIDEO_EXPANDED_H
    y += LIST_V_PAD
    o["total_h"] = math.ceil(y)
    return o


def top_bar() -> list[str]:
    parts = [f'  <rect x="0" y="0" width="{W}" height="{TOP_BAR_H}" fill="{SURFACE}"/>']
    parts.append(
        f'  <text x="16" y="40" font-family="Roboto, system-ui, sans-serif" font-size="22" '
        f'font-weight="400" fill="{ON_SURFACE}">{APP_NAME}</text>'
    )
    # TopAppBar actions render left-to-right: +, prev, stop, next, settings (rightmost).
    actions = ["add", "skip_previous", "stop", "skip_next", "settings"]
    cx = W - 24 - (len(actions) - 1) * 48
    for name in actions:
        parts.append(icon(0, 0, name, 24, ON_SURFACE, cx=cx, cy=32))
        cx += 48
    return parts


def main() -> None:
    pos = y_stack()
    h = int(pos["total_h"])
    parts: list[str] = [
        f"""<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">
  <!--
    Generated by .preview/generate-history-screen-svg.py
    Source: HistoryScreen.kt (main list, Root + folder blocks, expanded/collapsed cards)
    Theme: ui/theme/Theme.kt LightColors, dynamicColor=false
  -->
  <rect width="100%" height="100%" fill="{BACKGROUND}"/>""",
    ]
    parts.extend(top_bar())
    parts.extend(
        folder_row(
            pos["root_folder"],
            FOLDER_ROOT,
            FOLDER_ROOT_COUNT,
            expanded_with_videos=True,
            show_shuffle=True,
            show_edit=False,
            show_song_bulk_collapse=True,
            song_bulk_collapse_all=True,
        )
    )
    border_overlays: list[tuple[float, float, float, float]] = []
    parts.extend(
        video_row(
            pos["video1"],
            VIDEO1_TITLE,
            now_playing=True,
            is_playing=True,
            meta=VIDEO1_META,
            watched=VIDEO1_WATCHED,
            border_overlays=border_overlays,
        )
    )
    parts.extend(
        video_row(
            pos["video2"],
            VIDEO2_TITLE,
            collapsed=True,
        )
    )
    parts.extend(
        folder_row(
            pos["trip_folder"],
            FOLDER_TRIP,
            FOLDER_TRIP_COUNT,
            accent=TRIP_ACCENT,
            on_card=TRIP_ON_CARD,
            on_variant=TRIP_ON_CARD,
            expanded_with_videos=True,
            show_edit=True,
            show_song_bulk_collapse=True,
            song_bulk_collapse_all=True,
        )
    )
    parts.extend(
        video_row(
            pos["video3"],
            VIDEO3_TITLE,
            indent_color=TRIP_ACCENT,
            meta=VIDEO3_META,
            watched=0.12,
        )
    )
    for bx, by, bw, bh in border_overlays:
        parts.append(f"  {now_playing_border(bx, by, bw, bh)}")
    parts.append("</svg>")
    OUT.write_text("\n".join(parts) + "\n", encoding="utf-8")
    print(f"Wrote {OUT} ({W}×{h})")


if __name__ == "__main__":
    main()
