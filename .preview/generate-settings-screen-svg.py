#!/usr/bin/env python3
"""
Emit .preview/settings-screen.svg from SettingsScreen.kt layout constants.
1 SVG unit = 1 dp at 360dp-wide settings view.
Colors: Theme.kt LightColors + Material 3 default light tokens.
"""

from __future__ import annotations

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
SURFACE_VARIANT = "#E7E0EC"
OUTLINE = "#79747E"
OUTLINE_VARIANT = "#CAC4D0"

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

ICONS = {
    "arrow_back": "M20,11 L7.83,11 L13.42,5.41 L12,4 L4,12 L12,20 L13.41,18.59 L7.83,13 L20,13 Z",
    "system_update": (
        "M12,4 L12,1 L8,5 L12,9 L12,6 C15.31,6 18,8.69 18,12 C18,13.01 17.75,13.97 17.3,14.8 "
        "L18.76,16.26 C19.54,15.03 20,13.57 20,12 C20,7.58 16.42,4 12,4 Z M12,18 C8.69,18 6,15.31 "
        "6,12 C6,10.99 6.25,10.03 6.7,9.2 L5.24,7.74 C4.46,8.97 4,10.43 4,12 C4,16.42 7.58,20 12,20 "
        "L12,23 L16,19 L12,15 L12,18 Z"
    ),
}


def icon(x: float, y: float, name: str, size: float, fill: str) -> str:
    s = size / 24
    tx = x - 12 * s
    ty = y - 12 * s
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
    parts = [
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{SLIDER_TRACK_H}" '
        f'rx="2" fill="{OUTLINE_VARIANT}"/>',
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{active_w:.1f}" height="{SLIDER_TRACK_H}" '
        f'rx="2" fill="{PRIMARY}"/>',
        f'<circle cx="{thumb_x:.1f}" cy="{y + SLIDER_TRACK_H / 2:.1f}" r="{SLIDER_THUMB / 2:.1f}" fill="{PRIMARY}"/>',
    ]
    return "\n".join(parts)


def switch_control(x: float, y: float, on: bool = True) -> str:
    track = PRIMARY if on else OUTLINE_VARIANT
    knob_x = x + SWITCH_W - SWITCH_KNOB / 2 - 4 if on else x + SWITCH_KNOB / 2 + 4
    return "\n".join([
        f'<rect x="{x:.1f}" y="{y:.1f}" width="{SWITCH_W:.1f}" height="{SWITCH_H:.1f}" '
        f'rx="{SWITCH_H / 2:.1f}" fill="{track}"/>',
        f'<circle cx="{knob_x:.1f}" cy="{y + SWITCH_H / 2:.1f}" r="{SWITCH_KNOB / 2:.1f}" fill="{ON_PRIMARY}"/>',
    ])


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
    parts.append(text(label_x, y + BUTTON_H / 2 + 5, label, BODY_LARGE, ON_PRIMARY, "500", "middle" if not with_icon else "start"))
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


def switch_row(y: float, title: str, on: bool) -> tuple[float, str]:
    row_h = 40
    parts = [
        text(PAD, y + 24, title, BODY_LARGE, ON_SURFACE),
        switch_control(W - PAD - SWITCH_W, y + 4, on),
    ]
    return row_h, "\n".join(parts)


def main() -> None:
    y = TOP_BAR_H
    parts: list[str] = []
    content_w = W - PAD * 2

    def finish() -> None:
        total_h = int(y + PAD)
        svg_head = [
            f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{total_h}" viewBox="0 0 {W} {total_h}">',
            f'<rect width="{W}" height="{total_h}" fill="{BACKGROUND}"/>',
            f'<rect width="{W}" height="{TOP_BAR_H}" fill="{SURFACE}"/>',
            icon(28, TOP_BAR_H / 2, "arrow_back", 24, ON_SURFACE),
            text(W / 2, TOP_BAR_H / 2 + 6, "Settings", 22, ON_SURFACE, "500", "middle"),
        ]
        OUT.write_text("\n".join(svg_head + parts) + "\n</svg>\n", encoding="utf-8")
        print(f"Wrote {OUT} ({total_h}px tall)")

    y = TOP_BAR_H + PAD

    # Cache size limit (abbreviated)
    parts.append(text(PAD, y + 14, "Cache size limit", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 22
    parts.append(
        f'<foreignObject x="{PAD}" y="{y}" width="{content_w}" height="34">'
        f'<div xmlns="http://www.w3.org/1999/xhtml" '
        f'style="font-family:Roboto,sans-serif;font-size:{BODY_SMALL}px;color:{ON_SURFACE_VARIANT};'
        f'line-height:1.35;">Soft warning threshold. Downloaded videos are never deleted automatically.</div></foreignObject>'
    )
    y += 40
    parts.append(slider(PAD, y, content_w, 0.42))
    y += 24
    parts.append(text(PAD, y + 10, "100 MB", LABEL_SMALL, ON_SURFACE_VARIANT))
    parts.append(text(W / 2, y + 10, "5 GB", TITLE_MEDIUM, PRIMARY, "700"))
    parts.append(text(W - PAD - 28, y + 10, "20 GB", LABEL_SMALL, ON_SURFACE_VARIANT))
    y += SECTION_GAP + 8

    # Max resolution
    parts.append(text(PAD, y + 14, "Maximum resolution", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 22
    parts.append(
        f'<foreignObject x="{PAD}" y="{y}" width="{content_w}" height="48">'
        f'<div xmlns="http://www.w3.org/1999/xhtml" '
        f'style="font-family:Roboto,sans-serif;font-size:{BODY_SMALL}px;color:{ON_SURFACE_VARIANT};'
        f'line-height:1.35;">Caps the video track when you choose Best quality in the download dialog.</div></foreignObject>'
    )
    y += 52
    parts.append(outlined_field(PAD, y, content_w, DROPDOWN_H, "Cap best-quality video at", "1080p (recommended for phones)"))
    y += DROPDOWN_H + SECTION_GAP

    # Skip duration
    parts.append(text(PAD, y + 14, "Skip duration", BODY_LARGE, ON_SURFACE))
    parts.append(text(W - PAD - 88, y + 14, "5", BODY_LARGE, ON_SURFACE, "600"))
    parts.append(text(W - PAD - 68, y + 14, "sec", BODY_LARGE, ON_SURFACE_VARIANT))
    parts.append(text(W - PAD - 44, y + 14, "−", 18, ON_SURFACE_VARIANT))
    parts.append(text(W - PAD - 20, y + 14, "+", 18, ON_SURFACE_VARIANT))
    y += 28
    parts.append(body_copy(
        PAD, y, content_w, 34,
        "Timeline skip at 1\u00d7 playback speed. Scales with the current speed percentage.",
    ))
    y += 40 + SECTION_GAP

    # History list section (new)
    parts.append(text(PAD, y + 14, "History list", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 28
    rh, row = switch_row(y, "Expand/collapse all songs", True)
    parts.append(row)
    y += rh
    rh, row = switch_row(y, "Shuffle button", True)
    parts.append(row)
    y += rh + SECTION_GAP

    # Storage card (abbreviated)
    parts.append(card(PAD, y, content_w, 148))
    parts.append(text(PAD + 16, y + 28, "Storage usage", TITLE_MEDIUM, ON_SURFACE, "600"))
    parts.append(text(PAD + 16, y + 52, "Downloaded videos", BODY_LARGE, ON_SURFACE))
    parts.append(text(W - PAD - 16 - 48, y + 52, "1.2 GB", BODY_LARGE, ON_SURFACE, "600"))
    parts.append(text(PAD + 16, y + 74, "Configured limit", BODY_LARGE, ON_SURFACE))
    parts.append(text(W - PAD - 16 - 32, y + 74, "5 GB", BODY_LARGE, ON_SURFACE, "600"))
    parts.append(text(PAD + 16, y + 96, "Free on this volume", BODY_LARGE, ON_SURFACE))
    parts.append(text(W - PAD - 16 - 56, y + 96, "42.8 GB", BODY_LARGE, ON_SURFACE, "600"))
    parts.append(
        f'<rect x="{PAD + 16}" y="{y + 116}" width="{content_w - 64}" height="4" rx="2" fill="{OUTLINE_VARIANT}"/>'
    )
    parts.append(
        f'<rect x="{PAD + 16}" y="{y + 116}" width="{(content_w - 64) * 0.24:.1f}" height="4" rx="2" fill="{PRIMARY}"/>'
    )
    parts.append(text(W - PAD - 24, y + 132, "▾", 16, ON_SURFACE_VARIANT))
    y += 148 + SECTION_GAP

    parts.append(divider(y))
    y += SECTION_GAP

    # Cleanup titles
    parts.append(text(PAD, y + 14, "Cleanup titles", TITLE_MEDIUM, ON_SURFACE, "600"))
    y += 22
    parts.append(body_copy(
        PAD, y, content_w, 48,
        "Remove the folder name when it is a prefix of the title (e.g. folder and title both start with the same name).",
    ))
    y += 52
    parts.append(button(PAD, y, content_w, "Preview changes"))
    y += BUTTON_H + SECTION_GAP

    parts.append(divider(y))
    y += SECTION_GAP

    # About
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
