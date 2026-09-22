#!/usr/bin/env python3
"""
Emit .preview/player-screen-windowed.svg from PlayerScreen.kt layout constants.
1 SVG unit = 1 dp at 360dp-wide windowed mode (isFullscreen=false).
Icons: Material Icons Filled 24dp paths (same vectors as androidx.compose.material.icons.filled.*).
Colors: Theme.kt LightColors + Material 3 default light tokens for unspecified slots.
"""

from __future__ import annotations

import math
from pathlib import Path

W = 360  # preview widthDp
OUT = Path(__file__).resolve().parent / "player-screen-windowed.svg"

# Theme.kt LightColors
PRIMARY = "#0F7A37"
ON_PRIMARY = "#FFFFFF"
SECONDARY = "#1DB954"
BACKGROUND = "#F6FCF7"
SURFACE = "#F6FCF7"
ERROR = "#B3261E"
ON_SURFACE = "#1C1B1F"
ON_SURFACE_VARIANT = "#49454F"
# Material 3 light defaults (only primary/secondary/background/surface overridden in app)
SURFACE_CONTAINER_HIGH = "#ECE6F0"
SECONDARY_CONTAINER = "#E8DEF8"
ON_SECONDARY_CONTAINER = "#1D192B"
OUTLINE_VARIANT = "#CAC4D0"

# Layout (PlayerScreen.kt windowed branch)
TOP_BAR_H = 64
VIDEO_ASPECT = 16 / 9
SPACER_AFTER_VIDEO = 16
SEEK_H_PADDING = 16
SPACER_AFTER_SEEK = 12
TRANSPORT_BTN = 56
TRANSPORT_PLAY = 72
TRANSPORT_GAP = 12
PLAY_ICON = 36
SPACER_AFTER_TRANSPORT = 8
BOOKMARK_TOOLBAR_H = 40
BOOKMARK_TOOLBAR_GAP = 8
BOOKMARK_ROW_H = 32
BOOKMARK_ROW_GAP = 8
SPACER_AFTER_BOOKMARKS = 8
TOOLS_CARD_H_PAD = 12  # PlayerToolsSection Card.padding(horizontal = 12.dp)
TOOLS_CARD_INNER_H = 6
TOOLS_CARD_INNER_V = 4
TOOLS_ROW_GAP = 4  # Spacer between SpeedPlayerSection and TransposePlayerSection
CONTROL_ROW_H = 32  # PlayerStepperRow row height (pill 28dp + alignment)
PLAYER_CONTROL_LABEL_W = 72  # PlayerControlLabelWidth
PLAYER_CONTROL_VALUE_W = 60  # PlayerControlValueWidth (icon + 100%)
STEPPER_PILL_W = 36
STEPPER_PILL_H = 28
STEPPER_PILL_GAP = 4
PLAYER_CONTROL_VALUE_ICON = 14  # PlayerControlValueIconSize
PIANO_EMBED_TOP_PAD = 4  # CollapsiblePlayerSection embedded padding top
PIANO_ROW_H = 28  # collapsed header row
PIANO_VOL_DEFAULT_PCT = "35%"
DRAG_BAR_H = 28  # PlayerDragBar.barHeight
SPACER_BEFORE_THUMB_BTN = 16
SPACER_BEFORE_FOOTER = 12
FOOTER_H_PAD = 16
FULLSCREEN_BTN_PAD = 8
DRAG_TRACK_H = 4  # PlayerDragTrackHeight
DRAG_THUMB_D = 14

POSITION_MS = 201_000  # 3:21
DURATION_MS = 754_000  # 12:34
SEMITONES = 2
PLAYBACK_SPEED = 1.0  # 100%

# strings.xml speed_label, transpose_label, piano_keyboard_label
SPEED_LABEL = "Speed"
TRANSPOSE_LABEL = "Transpose"
PIANO_LABEL = "Piano"

TITLE = "Long video title that truncates in the top bar"
FILE_PATH = "/storage/emulated/0/Movies/NoTube/example.mp4"
SOURCE_LABEL = "youtube.com/watch?v=dQw4w9WgXcQ"

# Material icon paths (24×24 viewBox)
ICONS = {
    "arrow_back": "M20,11 L7.83,11 L13.42,5.41 L12,4 L4,12 L12,20 L13.41,18.59 L7.83,13 L20,13 Z",
    "videocam": "M17,10.5 L17,7 C17,6.45 16.55,6 16,6 L4,6 C3.45,6 3,6.45 3,7 L3,17 C3,17.55 3.45,18 4,18 L16,18 C16.55,18 17,17.55 17,17 L17,13.5 L21,17.5 L21,6.5 Z",
    "delete": "M6,19 C6,20.1 6.9,21 8,21 L16,21 C17.1,21 18,20.1 18,19 L18,7 L6,7 Z M19,4 L15.5,4 L14.5,3 L9.5,3 L8.5,4 L5,4 L5,6 L19,6 Z",
    "fullscreen": "M7,14 L5,14 L5,19 L10,19 L10,17 L7,17 Z M5,10 L7,10 L7,7 L10,7 L10,5 L5,5 Z M17,17 L14,17 L14,19 L19,19 L19,14 L17,14 Z M14,5 L14,7 L17,7 L17,10 L19,10 L19,5 Z",
    "skip_previous": "M6,6 L8,6 L8,18 L6,18 Z M9.5,12 L18,18 L18,6 Z",
    "skip_next": "M6,18 L14.5,12 L6,6 Z M16,6 L18,6 L18,18 L16,18 Z",
    "play_arrow": "M8,5 L8,19 L19,12 Z",
    "remove": "M19,13 L5,13 L5,11 L19,11 Z",
    "add": "M19,13 L13,13 L13,19 L11,19 L11,13 L5,13 L5,11 L11,11 L11,5 L13,5 L13,11 L19,11 Z",
    "refresh": "M17.65,6.35 C16.2,4.9 14.21,4 12,4 C7.58,4 4.01,7.58 4.01,12 C4.01,16.42 7.58,20 12,20 C15.73,20 18.84,17.45 19.73,14 L17.65,14 C16.83,16.33 14.61,18 12,18 C8.69,18 6,15.31 6,12 C6,8.69 8.69,6 12,6 C13.66,6 15.14,6.69 16.22,7.78 L13,11 L20,11 L20,4 Z",
    "expand_more": "M16.59,8.59 L12,13.17 L7.41,8.59 L6,10 L12,16 L18,10 Z",
    "volume_up": "M3,9 L3,15 L7,15 L7,19 L11,19 L11,15 L15,15 L15,9 L11,9 L11,5 L7,5 L7,9 Z M16.5,12 C16.5,10.23 15.48,8.71 14,7.97 L14,16.02 C15.48,15.29 16.5,13.77 16.5,12 Z M14,3.23 L14,5.29 C17.89,6.15 21,9.71 21,14 C21,18.29 17.89,21.85 14,22.71 L14,24.77 C19.01,23.86 23,19.28 23,14 C23,8.72 19.01,4.14 14,3.23 Z",
    "bookmark": "M17,3 L7,3 C5.9,3 5,3.9 5,5 L5,21 L12,18 L19,21 L19,5 C19,3.9 18.1,3 17,3 Z",
    "start": "M14.59,7.41 L18.17,11 L6,11 L6,13 L18.17,13 L14.59,16.59 L16,18 L22,12 L16,6 Z M2,6 L2,18 L4,18 L4,6 Z",
    "edit": "M3,17.25 L3,21 L6.75,21 L17.81,9.94 L14.06,6.19 Z M20.71,7.04 C21.1,6.65 21.1,6.02 20.71,5.63 L18.37,3.29 C17.98,2.9 17.35,2.9 16.96,3.29 L15.13,5.12 L18.88,8.87 Z",
}


def tools_card_height() -> float:
    return (
        2 * TOOLS_CARD_INNER_V
        + CONTROL_ROW_H
        + TOOLS_ROW_GAP
        + CONTROL_ROW_H
        + PIANO_EMBED_TOP_PAD
        + PIANO_ROW_H
    )


def y_stack() -> dict[str, float]:
    y = 0.0
    o: dict[str, float] = {}
    o["top_bar"] = y
    y += TOP_BAR_H
    o["video"] = y
    video_h = W / VIDEO_ASPECT
    o["video_h"] = video_h
    y += video_h
    y += SPACER_AFTER_VIDEO
    o["seek"] = y
    y += DRAG_BAR_H + 20  # PlayerSeekBar drag bar + labelSmall row
    y += SPACER_AFTER_SEEK
    o["transport"] = y
    y += TRANSPORT_PLAY
    y += SPACER_AFTER_TRANSPORT
    o["bookmark_toolbar"] = y
    y += BOOKMARK_TOOLBAR_H
    y += BOOKMARK_ROW_GAP
    o["bookmark_row"] = y
    y += BOOKMARK_ROW_H
    y += SPACER_AFTER_BOOKMARKS
    o["tools_card"] = y
    o["tools_card_h"] = tools_card_height()
    y += o["tools_card_h"]
    y += SPACER_BEFORE_THUMB_BTN
    o["footer"] = y
    y += 48
    o["total_h"] = math.ceil(y)
    return o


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


def slider(x: float, y: float, w: float, value: float, track_h: float = 4) -> str:
    thumb_r = 10
    active = value * w
    cx = x + active
    cy = y + track_h / 2
    return f"""  <rect x="{x}" y="{y}" width="{w}" height="{track_h}" rx="2" fill="{OUTLINE_VARIANT}"/>
  <rect x="{x}" y="{y}" width="{active:.1f}" height="{track_h}" rx="2" fill="{PRIMARY}"/>
  <circle cx="{cx:.1f}" cy="{cy:.1f}" r="{thumb_r}" fill="{PRIMARY}"/>"""


def card(x: float, y: float, w: float, h: float) -> str:
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="{SURFACE_CONTAINER_HIGH}"/>'


def position_drag_bar(x: float, y: float, w: float, fraction: float) -> str:
    """PlayerDragBar: track + thumb at fraction along the width."""
    track_y = y + (DRAG_BAR_H - DRAG_TRACK_H) / 2
    thumb_cy = y + DRAG_BAR_H / 2
    thumb_r = DRAG_THUMB_D / 2
    cx = x + fraction * w
    cx = max(x + thumb_r, min(x + w - thumb_r, cx))
    alpha_track = "#1C1B1F40"
    thumb_fill = ON_SURFACE + "B3"
    return f"""  <rect x="{x}" y="{track_y}" width="{w}" height="{DRAG_TRACK_H}" rx="2" fill="{alpha_track}"/>
  <circle cx="{cx:.1f}" cy="{thumb_cy:.1f}" r="{thumb_r}" fill="{thumb_fill}"/>"""


def stepper_pill(cx: float, cy: float, icon_name: str) -> list[str]:
    """Pill-shaped + / − button (PlayerStepperPillButton)."""
    x = cx - STEPPER_PILL_W / 2
    y = cy - STEPPER_PILL_H / 2
    return [
        f'  <rect x="{x:.1f}" y="{y:.1f}" width="{STEPPER_PILL_W}" height="{STEPPER_PILL_H}" '
        f'rx="{STEPPER_PILL_H / 2}" fill="{SECONDARY_CONTAINER}"/>',
        icon(0, 0, icon_name, 18, ON_SECONDARY_CONTAINER, cx=cx, cy=cy),
    ]


def stepper_row(
    label: str,
    value_text: str,
    y: float,
    inner_x: float,
    card_right: float,
    trailing_icon: str | None = "refresh",
) -> list[str]:
    """LABEL  VALUE  −  +  [trailing]."""
    ty_mid = y + CONTROL_ROW_H / 2
    val_x = inner_x + PLAYER_CONTROL_LABEL_W
    minus_cx = val_x + PLAYER_CONTROL_VALUE_W + STEPPER_PILL_W / 2 + STEPPER_PILL_GAP
    plus_cx = minus_cx + STEPPER_PILL_W + STEPPER_PILL_GAP
    parts = [
        f'  <text x="{inner_x}" y="{y + 20}" font-size="14" fill="{ON_SURFACE}">{label}</text>',
        f'  <text x="{val_x}" y="{y + 20}" font-size="14" font-weight="600" fill="{PRIMARY}">'
        f"{value_text}</text>",
    ]
    parts.extend(stepper_pill(minus_cx, ty_mid, "remove"))
    parts.extend(stepper_pill(plus_cx, ty_mid, "add"))
    if trailing_icon:
        reset_cx = card_right - 16
        parts.append(icon(0, 0, trailing_icon, 18, ON_SURFACE, cx=reset_cx, cy=ty_mid))
    return parts


def main() -> None:
    pos = y_stack()
    H = int(pos["total_h"])
    card_w = W - 2 * TOOLS_CARD_H_PAD
    card_x = TOOLS_CARD_H_PAD
    inner_x = card_x + TOOLS_CARD_INNER_H
    video_h = pos["video_h"]
    tools_y = pos["tools_card"]
    tools_h = pos["tools_card_h"]

    transport_w = 4 * TRANSPORT_BTN + TRANSPORT_PLAY + 4 * TRANSPORT_GAP
    transport_x = (W - transport_w) / 2
    seek_w = W - 2 * SEEK_H_PADDING
    seek_val = POSITION_MS / DURATION_MS
    card_right = card_x + card_w - TOOLS_CARD_INNER_H

    row_y = tools_y + TOOLS_CARD_INNER_V
    transpose_y = row_y + CONTROL_ROW_H + TOOLS_ROW_GAP
    piano_y = transpose_y + CONTROL_ROW_H + PIANO_EMBED_TOP_PAD
    speed_pct = f"{int(PLAYBACK_SPEED * 100)}%"
    transpose_text = f"+{SEMITONES}" if SEMITONES > 0 else str(SEMITONES)

    parts: list[str] = [
        f"""<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">
  <!--
    Generated by .preview/generate-player-screen-svg.py
    Source: PlayerScreen.kt PlayerToolsSection (single fused card, piano collapsed)
    Theme: ui/theme/Theme.kt LightColors, dynamicColor=false
  -->
  <rect width="100%" height="100%" fill="{BACKGROUND}"/>""",
        f'  <rect x="0" y="0" width="{W}" height="{TOP_BAR_H}" fill="{SURFACE}"/>',
        icon(20, 32, "arrow_back", 24, ON_SURFACE, cx=28, cy=32),
        f'  <text x="56" y="38" font-family="Roboto, system-ui, sans-serif" font-size="22" font-weight="600" fill="{ON_SURFACE}">{TITLE[:28]}…</text>',
        icon(W - 116, 32, "videocam", 24, ON_SURFACE, cx=W - 100, cy=32),
        icon(W - 72, 32, "edit", 24, ON_SURFACE, cx=W - 56, cy=32),
        icon(W - 28, 32, "delete", 24, ERROR, cx=W - 28, cy=32),
        f'  <rect x="0" y="{pos["video"]}" width="{W}" height="{video_h:.1f}" fill="#000000"/>',
        f'  <text x="{W/2}" y="{pos["video"] + video_h/2 + 5}" text-anchor="middle" font-family="Roboto, sans-serif" font-size="12" fill="#666">[ ExoPlayer / PlayerView ]</text>',
        icon(
            W - FULLSCREEN_BTN_PAD - 12,
            pos["video"] + FULLSCREEN_BTN_PAD + 12,
            "fullscreen",
            24,
            "#FFFFFF",
            cx=W - FULLSCREEN_BTN_PAD - 12,
            cy=pos["video"] + FULLSCREEN_BTN_PAD + 12,
        ),
        position_drag_bar(SEEK_H_PADDING, pos["seek"], seek_w, seek_val),
        f'  <text x="{SEEK_H_PADDING}" y="{pos["seek"] + DRAG_BAR_H + 14}" font-size="11" fill="{ON_SURFACE}">3:21</text>',
        f'  <text x="{W - SEEK_H_PADDING}" y="{pos["seek"] + DRAG_BAR_H + 14}" text-anchor="end" font-size="11" fill="{ON_SURFACE}">12:34</text>',
    ]

    tx = transport_x
    transport_items: list[tuple[str | None, int, str | None]] = [
        ("skip_previous", TRANSPORT_BTN, None),
        (None, TRANSPORT_BTN, "-5s"),
        ("play_arrow", TRANSPORT_PLAY, None),
        (None, TRANSPORT_BTN, "+5s"),
        ("skip_next", TRANSPORT_BTN, None),
    ]
    for name, sz, label in transport_items:
        cx = tx + sz / 2
        cy = pos["transport"] + sz / 2
        parts.append(f'  <circle cx="{cx}" cy="{cy}" r="{sz/2}" fill="{SECONDARY_CONTAINER}"/>')
        if name == "play_arrow":
            parts.append(icon(0, 0, name, PLAY_ICON, ON_SECONDARY_CONTAINER, cx=cx, cy=cy))
        elif name:
            parts.append(icon(0, 0, name, 24, ON_SECONDARY_CONTAINER, cx=cx, cy=cy))
        elif label:
            parts.append(
                f'  <text x="{cx}" y="{cy + 4}" text-anchor="middle" font-size="12" '
                f'font-weight="500" fill="{ON_SECONDARY_CONTAINER}">{label}</text>'
            )
        tx += sz + TRANSPORT_GAP

    # Bookmarks toolbar: add bookmark + set start + update thumbnail
    bt_y = pos["bookmark_toolbar"]
    bt_x = FOOTER_H_PAD
    bookmark_btn_cx = bt_x + 20
    bookmark_btn_cy = bt_y + BOOKMARK_TOOLBAR_H / 2
    parts.append(
        f'  <circle cx="{bookmark_btn_cx}" cy="{bookmark_btn_cy}" r="20" fill="{SECONDARY_CONTAINER}"/>'
    )
    parts.append(icon(0, 0, "bookmark", 24, ON_SECONDARY_CONTAINER, cx=bookmark_btn_cx, cy=bookmark_btn_cy))
    start_btn_cx = bt_x + 40 + BOOKMARK_TOOLBAR_GAP + 20
    parts.append(
        f'  <circle cx="{start_btn_cx}" cy="{bookmark_btn_cy}" r="20" fill="{SECONDARY_CONTAINER}"/>'
    )
    parts.append(icon(0, 0, "start", 24, ON_SECONDARY_CONTAINER, cx=start_btn_cx, cy=bookmark_btn_cy))
    thumb_x = bt_x + 40 + BOOKMARK_TOOLBAR_GAP + 40 + BOOKMARK_TOOLBAR_GAP
    thumb_w = W - FOOTER_H_PAD - thumb_x
    parts.append(
        f'  <rect x="{thumb_x}" y="{bt_y}" width="{thumb_w}" height="{BOOKMARK_TOOLBAR_H}" rx="20" '
        f'fill="none" stroke="{PRIMARY}" stroke-width="1"/>'
    )
    parts.append(
        f'  <text x="{thumb_x + thumb_w / 2}" y="{bt_y + 25}" text-anchor="middle" font-size="14" '
        f'font-weight="500" fill="{PRIMARY}">Update thumbnail</text>'
    )

    br_y = pos["bookmark_row"]
    br_cy = br_y + BOOKMARK_ROW_H / 2
    parts.append(
        f'  <text x="{FOOTER_H_PAD}" y="{br_y + 18}" font-size="12" font-weight="500" fill="{PRIMARY}">0:45</text>'
    )
    parts.append(
        f'  <text x="{FOOTER_H_PAD + 52}" y="{br_y + 18}" font-size="14" fill="{ON_SURFACE}">Bookmark 1</text>'
    )
    parts.append(icon(W - 72, 0, "edit", 20, ON_SURFACE_VARIANT, cx=W - 72, cy=br_cy))
    parts.append(icon(W - 36, 0, "delete", 20, ERROR, cx=W - 36, cy=br_cy))

    # Fused PlayerToolsSection card
    parts.append(card(card_x, tools_y, card_w, tools_h))

    parts.extend(
        stepper_row(SPEED_LABEL, speed_pct, row_y, inner_x, card_right)
    )
    parts.extend(
        stepper_row(
            TRANSPOSE_LABEL,
            transpose_text,
            transpose_y,
            inner_x,
            card_right,
        )
    )

    # Piano (collapsed): same stepper layout + expand chevron
    piano_cy = piano_y + PIANO_ROW_H / 2
    val_x = inner_x + PLAYER_CONTROL_LABEL_W
    minus_cx = val_x + PLAYER_CONTROL_VALUE_W + STEPPER_PILL_W / 2 + STEPPER_PILL_GAP
    plus_cx = minus_cx + STEPPER_PILL_W + STEPPER_PILL_GAP
    parts.append(
        f'  <text x="{inner_x}" y="{piano_y + 18}" font-size="14" fill="{ON_SURFACE}">{PIANO_LABEL}</text>'
    )
    vol_icon_cx = val_x + PLAYER_CONTROL_VALUE_ICON / 2
    parts.append(icon(0, 0, "volume_up", PLAYER_CONTROL_VALUE_ICON, PRIMARY, cx=vol_icon_cx, cy=piano_cy))
    pct_x = val_x + PLAYER_CONTROL_VALUE_ICON + 2
    parts.append(
        f'  <text x="{pct_x}" y="{piano_y + 18}" font-size="14" font-weight="600" fill="{PRIMARY}">'
        f"{PIANO_VOL_DEFAULT_PCT}</text>"
    )
    parts.extend(stepper_pill(minus_cx, piano_cy, "remove"))
    parts.extend(stepper_pill(plus_cx, piano_cy, "add"))
    parts.append(
        icon(
            0,
            0,
            "expand_more",
            22,
            ON_SURFACE,
            cx=card_x + card_w - TOOLS_CARD_INNER_H - 11,
            cy=piano_cy,
        )
    )

    fy = pos["footer"]
    parts.append(
        f'  <text x="{FOOTER_H_PAD}" y="{fy + 12}" font-size="11" fill="{ON_SURFACE_VARIANT}">'
        f"Stored at {FILE_PATH}</text>"
    )
    parts.append(
        f'  <text x="{FOOTER_H_PAD}" y="{fy + 28}" font-size="11" fill="{ON_SURFACE_VARIANT}">Source </text>'
    )
    parts.append(
        f'  <text x="{FOOTER_H_PAD + 38}" y="{fy + 28}" font-size="11" fill="{PRIMARY}">{SOURCE_LABEL}</text>'
    )

    parts.append("</svg>")
    OUT.write_text("\n".join(parts) + "\n", encoding="utf-8")
    print(f"Wrote {OUT} ({W}×{H})")


if __name__ == "__main__":
    main()
