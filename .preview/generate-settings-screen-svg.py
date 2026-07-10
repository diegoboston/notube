#!/usr/bin/env python3
"""
Emit .preview/settings-screen.svg from SettingsScreen.kt layout constants.
1 SVG unit = 1 dp at 360dp-wide settings view.
Colors: Theme.kt LightColors + Material 3 default light tokens.
Storage breakdown sample: public folders only (unlisted off).
"""

from __future__ import annotations

import math
from pathlib import Path

W = 360
OUT = Path(__file__).resolve().parent / "settings-screen.svg"

# Theme.kt LightColors
PRIMARY = "#0F7A37"
ON_PRIMARY = "#FFFFFF"
BACKGROUND = "#F6FCF7"
SURFACE = "#F6FCF7"
ON_SURFACE = "#1C1B1F"
ON_SURFACE_VARIANT = "#49454F"
SURFACE_CONTAINER_LOW = "#F7F2FA"
OUTLINE = "#79747E"
OUTLINE_VARIANT = "#CAC4D0"
SECONDARY_CONTAINER = "#E8DEF8"
ON_SECONDARY_CONTAINER = "#1D192B"

# Public folders only — preview assumes unlisted is off (no combined private wedge).
STORAGE_SLICES = [
    ("Main", 420_000_000, "#64B5F6"),
    ("Trip", 280_000_000, "#E57373"),
]

TOP_BAR_H = 64
PAD = 16
SECTION_GAP = 16
TITLE_MEDIUM = 16
BODY_SMALL = 12
BODY_LARGE = 16
LABEL_SMALL = 11
CARD_RADIUS = 12
SWITCH_W = 52
SWITCH_H = 32
SWITCH_KNOB = 24
BUTTON_H = 40
SLIDER_TRACK_H = 4
SLIDER_THUMB = 20
DROPDOWN_H = 56
PIE_SIZE = 160
STEPPER_PILL_W = 36
STEPPER_PILL_H = 28
STEPPER_PILL_GAP = 4

ICONS = {
    "arrow_back": "M20,11 L7.83,11 L13.42,5.41 L12,4 L4,12 L12,20 L13.41,18.59 L7.83,13 L20,13 Z",
    "info": (
        "M11,18 L13,18 L13,16 L11,16 Z M12,2 C6.48,2 2,6.48 2,12 C2,17.52 6.48,22 12,22 "
        "C17.52,22 22,17.52 22,12 C22,6.48 17.52,2 12,2 Z M12,20 C7.59,20 4,16.41 4,12 "
        "C4,7.59 7.59,4 12,4 C16.41,4 20,7.59 20,12 C20,16.41 16.41,20 12,20 Z "
        "M11,10 L11,15 L13,15 L13,10 L11,10 Z"
    ),
    "system_update": (
        "M12,4 L12,1 L8,5 L12,9 L12,6 C15.31,6 18,8.69 18,12 C18,13.01 17.75,13.97 17.3,14.8 "
        "L18.76,16.26 C19.54,15.03 20,13.57 20,12 C20,7.58 16.42,4 12,4 Z M12,18 C8.69,18 6,15.31 "
        "6,12 C6,10.99 6.25,10.03 6.7,9.2 L5.24,7.74 C4.46,8.97 4,10.43 4,12 C4,16.42 7.58,20 12,20 "
        "L12,23 L16,19 L12,15 L12,18 Z"
    ),
    "remove": "M19,13 L5,13 L5,11 L19,11 Z",
    "add": "M19,13 L13,13 L13,19 L11,19 L11,13 L5,13 L5,11 L11,11 L11,5 L13,5 L13,11 L19,11 Z",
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


def text(x: float, y: float, content: str, size: float, fill: str, weight: str = "normal", anchor: str = "start") -> str:
    esc = content.replace("&", "&amp;").replace("<", "&lt;")
    return (
        f'<text x="{x:.1f}" y="{y:.1f}" text-anchor="{anchor}" font-family="Roboto,sans-serif" '
        f'font-size="{size}" fill="{fill}" font-weight="{weight}">{esc}</text>'
    )


def card(x: float, y: float, w: float, h: float, fill: str = SURFACE_CONTAINER_LOW) -> str:
    return (
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" '
        f'rx="{CARD_RADIUS}" ry="{CARD_RADIUS}" fill="{fill}"/>'
    )


def slider(x: float, y: float, w: float, pos: float = 0.55) -> str:
    active_w = w * pos
    thumb_x = x + active_w
    return "\n".join([
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{SLIDER_TRACK_H}" '
        f'rx="2" fill="{OUTLINE_VARIANT}"/>',
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{active_w:.1f}" height="{SLIDER_TRACK_H}" '
        f'rx="2" fill="{PRIMARY}"/>',
        f'<circle cx="{thumb_x:.1f}" cy="{y + SLIDER_TRACK_H / 2:.1f}" r="{SLIDER_THUMB / 2:.1f}" fill="{PRIMARY}"/>',
    ])


def switch_control(x: float, y: float, on: bool = True) -> str:
    track = PRIMARY if on else OUTLINE_VARIANT
    knob_x = x + SWITCH_W - SWITCH_KNOB / 2 - 4 if on else x + SWITCH_KNOB / 2 + 4
    return "\n".join([
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{SWITCH_W:.1f}" height="{SWITCH_H:.1f}" '
        f'rx="{SWITCH_H / 2:.1f}" fill="{track}"/>',
        f'<circle cx="{knob_x:.1f}" cy="{y + SWITCH_H / 2:.1f}" r="{SWITCH_KNOB / 2:.1f}" fill="{ON_PRIMARY}"/>',
    ])


def stepper_pill(cx: float, cy: float, icon_name: str) -> list[str]:
    x = cx - STEPPER_PILL_W / 2
    y = cy - STEPPER_PILL_H / 2
    return [
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{STEPPER_PILL_W}" height="{STEPPER_PILL_H}" '
        f'rx="{STEPPER_PILL_H / 2}" fill="{SECONDARY_CONTAINER}"/>',
        icon(0, 0, icon_name, 18, ON_SECONDARY_CONTAINER, cx=cx, cy=cy),
    ]


def outlined_field(x: float, y: float, w: float, h: float, label: str, value: str) -> str:
    inner = PAD
    return "\n".join([
        card(x, y, w, h, fill=SURFACE),
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" '
        f'rx="{CARD_RADIUS}" ry="{CARD_RADIUS}" fill="none" stroke="{OUTLINE}" stroke-width="1"/>',
        text(x + inner, y + 18, label, 11, PRIMARY),
        text(x + inner, y + 38, value, BODY_LARGE, ON_SURFACE),
        text(x + w - inner - 8, y + h / 2 + 5, "▾", 14, ON_SURFACE_VARIANT),
    ])


def button(x: float, y: float, w: float, label: str, *, with_icon: bool = False) -> str:
    label_x = x + (52 if with_icon else w / 2)
    parts = [
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{BUTTON_H:.1f}" '
        f'rx="20" fill="{PRIMARY}"/>',
    ]
    if with_icon:
        parts.append(icon(x + 24, y + BUTTON_H / 2, "system_update", 18, ON_PRIMARY))
    parts.append(
        text(label_x, y + BUTTON_H / 2 + 5, label, BODY_LARGE, ON_PRIMARY, "500",
             "middle" if not with_icon else "start")
    )
    return "\n".join(parts)


def body_copy(x: float, y: float, w: float, h: float, copy: str) -> str:
    return (
        f'<foreignObject x="{x}" y="{y}" width="{w}" height="{h}">'
        f'<div xmlns="http://www.w3.org/1999/xhtml" '
        f'style="font-family:Roboto,sans-serif;font-size:{BODY_SMALL}px;color:{ON_SURFACE_VARIANT};'
        f'line-height:1.35;">{copy}</div></foreignObject>'
    )


def labelled_stat(y: float, label: str, value: str) -> str:
    return "\n".join([
        text(PAD + 16, y, label, BODY_LARGE, ON_SURFACE),
        text(W - PAD - 16, y, value, BODY_LARGE, ON_SURFACE, "600", "end"),
    ])


def divider(y: float) -> str:
    return f'<line x1="{PAD}" y1="{y:.1f}" x2="{W - PAD}" y2="{y:.1f}" stroke="{OUTLINE_VARIANT}" stroke-width="1"/>'


def switch_row(y: float, title: str, on: bool, *, compact: bool = False) -> tuple[float, str]:
    row_h = 32 if compact else 40
    parts = [
        text(PAD, y + 22, title, BODY_LARGE, ON_SURFACE),
        switch_control(W - PAD - SWITCH_W, y + (0 if compact else 4), on),
    ]
    return row_h, "\n".join(parts)


def section_header(y: float, title: str, *, with_info: bool = False, size: float = TITLE_MEDIUM) -> str:
    parts = [text(PAD, y + 14, title, size, ON_SURFACE, "600")]
    if with_info:
        icon_x = PAD + len(title) * size * 0.52 + 6
        parts.append(icon(icon_x, y + 14, "info", 18, ON_SURFACE_VARIANT))
    return "\n".join(parts)


def format_bytes(num: int) -> str:
    units = ["B", "KB", "MB", "GB", "TB"]
    value = float(num)
    unit = 0
    while value >= 1024 and unit < len(units) - 1:
        value /= 1024
        unit += 1
    return f"{value:.1f} {units[unit]}"


def pie_wedge(cx: float, cy: float, r: float, start_deg: float, sweep_deg: float, fill: str) -> str:
    if sweep_deg <= 0:
        return ""
    start_rad = math.radians(start_deg)
    end_rad = math.radians(start_deg + sweep_deg)
    x1 = cx + r * math.cos(start_rad)
    y1 = cy + r * math.sin(start_rad)
    x2 = cx + r * math.cos(end_rad)
    y2 = cy + r * math.sin(end_rad)
    large = 1 if sweep_deg > 180 else 0
    return (
        f'<path fill="{fill}" d="M {cx:.1f} {cy:.1f} L {x1:.1f} {y1:.1f} '
        f'A {r:.1f} {r:.1f} 0 {large} 1 {x2:.1f} {y2:.1f} Z"/>'
    )


def storage_breakdown_chart(cx: float, cy: float) -> list[str]:
    total = sum(s[1] for s in STORAGE_SLICES)
    parts: list[str] = []
    start = -90.0
    for _label, bytes_, color in STORAGE_SLICES:
        sweep = bytes_ / total * 360.0
        parts.append(pie_wedge(cx, cy, PIE_SIZE / 2, start, sweep, color))
        start += sweep
    return parts


def storage_legend(y: float) -> list[str]:
    total = sum(s[1] for s in STORAGE_SLICES)
    parts: list[str] = []
    row_y = y
    for label, bytes_, color in STORAGE_SLICES:
        pct = bytes_ / total * 100
        parts.append(f'<circle cx="{PAD + 22:.1f}" cy="{row_y + 6:.1f}" r="6" fill="{color}"/>')
        parts.append(text(PAD + 38, row_y + 10, label, BODY_SMALL, ON_SURFACE))
        parts.append(
            text(W - PAD - 16, row_y + 10, f"{format_bytes(bytes_)} ({pct:.0f}%)",
                 BODY_SMALL, ON_SURFACE, "600", "end")
        )
        row_y += 24
    return parts


def main() -> None:
    y = TOP_BAR_H
    parts: list[str] = []
    content_w = W - PAD * 2

    def finish() -> None:
        total_h = int(y + PAD)
        svg_head = [
            f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{total_h}" viewBox="0 0 {W} {total_h}">',
            "  <!-- Generated by .preview/generate-settings-screen-svg.py -->",
            f'<rect width="{W}" height="{total_h}" fill="{BACKGROUND}"/>',
            f'<rect width="{W}" height="{TOP_BAR_H}" fill="{SURFACE}"/>',
            icon(28, TOP_BAR_H / 2, "arrow_back", 24, ON_SURFACE),
            text(W / 2, TOP_BAR_H / 2 + 6, "Settings", 22, ON_SURFACE, "500", "middle"),
        ]
        OUT.write_text("\n".join(svg_head + parts) + "\n</svg>\n", encoding="utf-8")
        print(f"Wrote {OUT} ({total_h}px tall)")

    y = TOP_BAR_H + PAD

    parts.append(text(PAD, y + 14, "UI settings", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 24
    parts.append(text(PAD, y + 12, "App icon", BODY_LARGE, ON_SURFACE))
    y += 20
    icon_gap = 12
    icon_w = (content_w - 2 * icon_gap) / 3
    icon_h = icon_w
    for i, fill in enumerate(["#FFFFFF", "#C8B8A8", "#A8C8E8"]):
        ix = PAD + i * (icon_w + icon_gap)
        border = PRIMARY if i == 1 else OUTLINE_VARIANT
        border_w = 3 if i == 1 else 1
        parts.append(
            f'<rect x="{ix}" y="{y}" width="{icon_w}" height="{icon_h}" rx="16" '
            f'fill="{fill}" stroke="{border}" stroke-width="{border_w}"/>'
        )
        if i == 0:
            parts.append(
                f'<rect x="{ix + icon_w * 0.22}" y="{y + icon_h * 0.22}" '
                f'width="{icon_w * 0.56}" height="{icon_h * 0.56}" rx="8" fill="#40DB73"/>'
            )
            parts.append(
                f'<polygon points="{ix + icon_w * 0.38},{y + icon_h * 0.28} '
                f'{ix + icon_w * 0.38},{y + icon_h * 0.72} {ix + icon_w * 0.62},{y + icon_h * 0.5}" fill="#FFFFFF"/>'
            )
    y += icon_h + 12
    parts.append(text(PAD, y + 14, "Skip duration", BODY_LARGE, ON_SURFACE))
    row_mid_y = y + 16
    plus_cx = W - PAD - STEPPER_PILL_W / 2
    minus_cx = plus_cx - STEPPER_PILL_W - STEPPER_PILL_GAP
    trailing_x = minus_cx - STEPPER_PILL_W / 2 - 8
    parts.append(text(trailing_x - 22, y + 14, "sec", BODY_LARGE, ON_SURFACE_VARIANT))
    parts.append(text(trailing_x - 36, y + 14, "5", BODY_LARGE, ON_SURFACE, "600"))
    parts.extend(stepper_pill(minus_cx, row_mid_y, "remove"))
    parts.extend(stepper_pill(plus_cx, row_mid_y, "add"))
    y += 32
    rh, row = switch_row(y, "Expand/collapse all songs", True, compact=True)
    parts.append(row)
    y += rh
    rh, row = switch_row(y, "Shuffle button", True, compact=True)
    parts.append(row)
    y += rh + SECTION_GAP

    parts.append(section_header(y, "Maximum resolution", with_info=True))
    y += 28
    parts.append(outlined_field(PAD, y, content_w, DROPDOWN_H, "Cap best-quality video at", "1080p (recommended for phones)"))
    y += DROPDOWN_H + SECTION_GAP

    parts.append(section_header(y, "Library maintenance", with_info=True))
    y += 28
    btn_w = (content_w - 12) / 2
    parts.append(button(PAD, y, btn_w, "Fix library titles"))
    parts.append(button(PAD + btn_w + 12, y, btn_w, "Import recent downloads"))
    y += BUTTON_H + SECTION_GAP

    parts.append(text(PAD, y + 14, "Storage", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 24
    parts.append(section_header(y, "Cache size limit", with_info=True, size=BODY_LARGE))
    y += 24
    parts.append(slider(PAD, y, content_w, 0.42))
    y += 24
    parts.append(text(PAD, y + 10, "100 MB", LABEL_SMALL, ON_SURFACE_VARIANT))
    parts.append(text(W / 2, y + 10, "5 GB", TITLE_MEDIUM, PRIMARY, "700"))
    parts.append(text(W - PAD - 28, y + 10, "20 GB", LABEL_SMALL, ON_SURFACE_VARIANT))
    y += SECTION_GAP

    storage_card_h = 392
    parts.append(card(PAD, y, content_w, storage_card_h))
    parts.append(text(PAD + 16, y + 28, "Storage usage", TITLE_MEDIUM, ON_SURFACE, "600"))
    parts.append(labelled_stat(y + 52, "Downloaded videos", "1.2 GB"))
    parts.append(labelled_stat(y + 74, "Configured limit", "5 GB"))
    parts.append(labelled_stat(y + 96, "Free on this volume", "42.8 GB"))
    parts.append(
        f'<rect x="{PAD + 16}" y="{y + 116}" width="{content_w - 64}" height="4" rx="2" fill="{OUTLINE_VARIANT}"/>'
    )
    parts.append(
        f'<rect x="{PAD + 16}" y="{y + 116}" width="{(content_w - 64) * 0.24:.1f}" height="4" rx="2" fill="{PRIMARY}"/>'
    )
    parts.append(text(W - PAD - 24, y + 128, "▴", 16, ON_SURFACE_VARIANT))
    parts.append(text(PAD + 16, y + 144, "24% of cache limit", LABEL_SMALL, ON_SURFACE_VARIANT))
    pie_cx = W / 2
    pie_cy = y + 144 + 12 + PIE_SIZE / 2
    parts.extend(storage_breakdown_chart(pie_cx, pie_cy))
    parts.extend(storage_legend(y + 144 + 12 + PIE_SIZE + 12))
    y += storage_card_h + SECTION_GAP

    parts.append(divider(y))
    y += SECTION_GAP

    parts.append(text(PAD, y + 14, "About", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 24
    about_h = 292
    parts.append(card(PAD, y, content_w, about_h))
    inner_y = y + 16
    parts.append(labelled_stat(inner_y + 14, "App", "NoTube 1.0"))
    parts.append(labelled_stat(inner_y + 36, "Build", "#42"))
    parts.append(labelled_stat(inner_y + 58, "yt-dlp", "2025.06.25"))
    inner_y += 80
    parts.append(body_copy(
        PAD + 16, inner_y, content_w - 32, 34,
        "yt-dlp self-updates on every app launch. Use the button below to force-pull the freshest nightly.",
    ))
    inner_y += 42
    parts.append(button(PAD + 16, inner_y, content_w - 32, "Update yt-dlp (nightly)", with_icon=True))
    inner_y += BUTTON_H + 16
    parts.append(body_copy(
        PAD + 16, inner_y, content_w - 32, 48,
        "Pulls the latest signed APK from GitHub Releases. Your downloads and library are kept.",
    ))
    inner_y += 56
    parts.append(button(PAD + 16, inner_y, content_w - 32, "Update app", with_icon=True))
    y += about_h

    finish()


if __name__ == "__main__":
    main()
