# Copyright (c) 2026 GRNET
# Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
# Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
# except in compliance with the Licence.
# You may obtain a copy of the Licence at:
# https://joinup.ec.europa.eu/software/page/eupl
# Unless required by applicable law or agreed to in writing, software distributed under
# the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
# ANY KIND, either express or implied. See the Licence for the specific language
# governing permissions and limitations under the Licence.
"""GRNET Wallet Lab's art (ADR-0009): one set of shapes, written as our flavour's four vector
drawables and its colour file. The shapes follow the maintainer's art of 2026-12-18, without
its stars. The header's lettering (Roboto's outlines) is read from the header file as it is and
written back unchanged.

Usage, from the repository's root:
  python3 -I grnetlab/art/make_logo.py                    write the files
  python3 -I grnetlab/art/make_logo.py --check            exit 1 and name each file that differs
                                                          from what the shapes give (edited by hand?)
  python3 -I grnetlab/art/make_logo.py --preview FILE.html  also write an HTML page that draws the
                                                          same paths: the launcher's masks and its
                                                          66 dp safe circle, the themed icon, the
                                                          splash and header logos, light and dark
"""
from __future__ import annotations

import html
import pathlib
import re
import sys
from dataclasses import dataclass

NAVY = "#0A2E5C"
BLUE = "#0D5EAF"
CYAN = "#1B8CE5"
WHITE = "#FFFFFF"

RES = pathlib.Path("app/src/grnetlab/res")
HEADER_FILE = RES / "drawable/ic_logo_icon_and_text.xml"


@dataclass(frozen=True)
class Path:
    """One path: its data, fill, stroke and stroke width, and an optional fill type."""
    d: str
    fill: str | None = None
    stroke: str | None = None
    width: float = 0
    fill_type: str | None = None


@dataclass(frozen=True)
class Rotated:
    """Shapes rotated by degrees around a pivot, as Android's <group> and SVG's rotate()."""
    degrees: float
    pivot_x: float
    pivot_y: float
    shapes: tuple[Path, ...]


Shape = Path | Rotated


@dataclass(frozen=True)
class Placement:
    """Scale, then translate: how a symbol drawn in the 108 x 108 canvas sits in a file."""
    scale: float
    x: float
    y: float


def rounded_rect(x: float, y: float, w: float, h: float, r: float) -> str:
    return (f"M{x + r:g},{y:g}H{x + w - r:g}A{r:g},{r:g} 0 0 1 {x + w:g},{y + r:g}V{y + h - r:g}"
            f"A{r:g},{r:g} 0 0 1 {x + w - r:g},{y + h:g}H{x + r:g}A{r:g},{r:g} 0 0 1 {x:g},{y + h - r:g}"
            f"V{y + r:g}A{r:g},{r:g} 0 0 1 {x + r:g},{y:g}Z")


def circle(cx: float, cy: float, r: float) -> str:
    return f"M{cx - r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx + r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx - r:g},{cy:g}Z"


FLASK = "M51,47H57V53L64,69A3,3 0 0 1 61.3,73H46.7A3,3 0 0 1 44,69L51,53Z"
LIQUID = "M47.8,62.5L60.2,62.5L62.6,68.5A1.6,1.6 0 0 1 61.1,70.8H46.9A1.6,1.6 0 0 1 45.4,68.5Z"
FLASK_LIP = "M49,47L59,47"
NODE_LINES = "M74,36L80,33M74,36L79,42M80,33L79,42"
NODES = (circle(74, 36, 2.2), circle(80, 33, 2), circle(79, 42, 2))

# The launcher's placement keeps every shape, strokes included, within the 66 dp safe circle
# (radius 33 around 54,54; the farthest reaches 32.5). The splash and header centre the symbol's
# box (x 27.9..82.2, y 23.4..74.1 in the canvas) in their own canvas.
LAUNCHER = Placement(0.98, -0.4, 3.98)
BOX_CENTRE = (55.05, 48.75)


def centred(scale: float, cx: float, cy: float) -> Placement:
    return Placement(scale, round(cx - BOX_CENTRE[0] * scale, 2), round(cy - BOX_CENTRE[1] * scale, 2))


SPLASH = centred(1.9, 80, 80)
HEADER = centred(0.9, 26, 26)


def symbol(edge: str, node_line: str) -> tuple[Shape, ...]:
    """The symbol in colour. edge: the stroke between shapes; node_line: the colour of the node
    cluster's lines, which sit on the background."""
    return (
        Rotated(-10, 33, 30, (Path(rounded_rect(33, 30, 38, 22, 3), fill=CYAN),)),
        Rotated(-4, 35, 33, (Path(rounded_rect(35, 33, 38, 22, 3), fill=BLUE, stroke=edge, width=1.5),)),
        Path(rounded_rect(29, 40, 46, 33, 6), fill=BLUE, stroke=edge, width=2.2),
        Path(rounded_rect(61, 51, 16, 11, 3.5), fill=CYAN, stroke=edge, width=2),
        Path(circle(67.5, 56.5, 2.2), fill=WHITE),
        Path(FLASK, fill=WHITE, stroke=NAVY, width=1.8),
        Path(LIQUID, fill=CYAN),
        Path(FLASK_LIP, stroke=NAVY, width=2.2),
        Path(circle(52.5, 66.4, 1.8), fill=WHITE),
        Path(circle(56.6, 64.6, 1.3), fill=WHITE),
        Path(NODE_LINES, stroke=node_line, width=1.4),
        *(Path(node, fill=CYAN) for node in NODES),
    )


def monochrome() -> tuple[Shape, ...]:
    """One tint, for Android 13+ themed icons, which keep only the alpha: outlines and solid
    parts; the clasp's dot is a hole (even-odd)."""
    return (
        Path("M33,39L63,31A2.5,2.5 0 0 1 66,33L67,39", stroke=WHITE, width=2.2),
        Path(rounded_rect(29, 40, 46, 33, 6), stroke=WHITE, width=2.4),
        Path(rounded_rect(61, 51, 16, 11, 3.5) + circle(67.5, 56.5, 2), fill=WHITE, fill_type="evenOdd"),
        Path(FLASK, stroke=WHITE, width=2),
        Path(LIQUID, fill=WHITE),
        Path(FLASK_LIP, stroke=WHITE, width=2.2),
        Path(NODE_LINES, stroke=WHITE, width=1.4),
        *(Path(node, fill=WHITE) for node in NODES),
    )


def vector_shape(shape: Shape, indent: int) -> str:
    pad = " " * indent
    if isinstance(shape, Rotated):
        inner = "".join(vector_shape(s, indent + 4) for s in shape.shapes)
        return (f'{pad}<group android:rotation="{shape.degrees:g}" android:pivotX="{shape.pivot_x:g}" '
                f'android:pivotY="{shape.pivot_y:g}">\n{inner}{pad}</group>\n')
    attrs = []
    if shape.fill:
        attrs.append(f'android:fillColor="{shape.fill}"')
    if shape.fill_type:
        attrs.append(f'android:fillType="{shape.fill_type}"')
    if shape.stroke:
        attrs += [f'android:strokeColor="{shape.stroke}"', f'android:strokeWidth="{shape.width:g}"',
                  'android:strokeLineJoin="round"', 'android:strokeLineCap="round"']
    lines = "".join(f"{pad}    {a}\n" for a in attrs)
    return f'{pad}<path\n{lines}{pad}    android:pathData="{shape.d}" />\n'


def vector_group(shapes: tuple[Shape, ...], at: Placement) -> str:
    inner = "".join(vector_shape(s, 8) for s in shapes)
    return (f'    <group android:scaleX="{at.scale:g}" android:scaleY="{at.scale:g}" '
            f'android:translateX="{at.x:g}" android:translateY="{at.y:g}">\n{inner}    </group>\n')


LICENCE = """<?xml version="1.0" encoding="utf-8"?>
<!--
  ~ Copyright (c) 2026 GRNET
  ~
  ~ Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
  ~ Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
  ~ except in compliance with the Licence.
  ~
  ~ You may obtain a copy of the Licence at:
  ~ https://joinup.ec.europa.eu/software/page/eupl
  ~
  ~ Unless required by applicable law or agreed to in writing, software distributed under
  ~ the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
  ~ ANY KIND, either express or implied. See the Licence for the specific language
  ~ governing permissions and limitations under the Licence.
  -->

"""
GENERATED = "generated by grnetlab/art/make_logo.py; change the shapes there and run it"


def vector(comment: str, size: tuple[int, int], body: str, named: bool = False) -> str:
    name = ' android:name="grnetlab_logo"' if named else ""
    w, h = size
    return (f"{LICENCE}{comment}\n"
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{name}\n'
            f'    android:width="{w}dp"\n    android:height="{h}dp"\n'
            f'    android:viewportWidth="{w}"\n    android:viewportHeight="{h}">\n{body}</vector>\n')


def lettering_paths(header: str) -> list[str]:
    return re.findall(r'android:fillColor="\?colorOnSurface"\s+android:pathData="([^"]+)"', header)


def files(lettering: list[str]) -> dict[pathlib.Path, str]:
    """Every file the shapes give, by its path in the repository."""
    launcher = symbol(edge=WHITE, node_line=WHITE)
    logo = symbol(edge=WHITE, node_line=CYAN)
    text = "".join(f'    <path\n        android:fillColor="?colorOnSurface"\n        android:pathData="{d}" />\n'
                   for d in lettering)
    return {
        RES / "values/grnetlab_colors.xml": (
            f"{LICENCE}<!-- Our colours ({GENERATED}); every name starts with grnetlab_, so none\n"
            "     replaces one of upstream's. -->\n<resources>\n"
            f'    <color name="grnetlab_ic_launcher_background">{NAVY}</color>\n</resources>\n'),
        RES / "drawable/grnetlab_ic_launcher_foreground.xml": vector(
            "<!-- Our launcher icon's foreground: a wallet holding a lab flask, with network nodes,\n"
            f"     within the 66 dp safe circle ({GENERATED}). -->",
            (108, 108), vector_group(launcher, LAUNCHER)),
        RES / "drawable/grnetlab_ic_launcher_monochrome.xml": vector(
            "<!-- One-tint layer for Android 13+ themed icons: the symbol in outlines and solid parts\n"
            f"     ({GENERATED}). -->",
            (108, 108), vector_group(monochrome(), LAUNCHER)),
        RES / "drawable/ic_logo_icon.xml": vector(
            "<!-- grnetlab: replaces upstream's resource of this name in our flavour (the splash): the\n"
            f"     symbol of our launcher icon ({GENERATED}); its root name lets the app's resource\n"
            "     test know it is ours. -->",
            (160, 160), vector_group(logo, SPLASH), named=True),
        HEADER_FILE: vector(
            "<!-- grnetlab: replaces upstream's resource of this name in our flavour (the headers): the\n"
            f"     symbol ({GENERATED}) and the name in Roboto's outlines, in ?colorOnSurface so it\n"
            "     follows dark mode. -->",
            (161, 52), vector_group(logo, HEADER) + text, named=True),
    }


def svg_shape(shape: Shape) -> str:
    if isinstance(shape, Rotated):
        inner = "".join(svg_shape(s) for s in shape.shapes)
        return f'<g transform="rotate({shape.degrees:g} {shape.pivot_x:g} {shape.pivot_y:g})">{inner}</g>'
    rule = ' fill-rule="evenodd"' if shape.fill_type == "evenOdd" else ""
    stroke = ""
    if shape.stroke:
        stroke = (f' stroke="{shape.stroke}" stroke-width="{shape.width:g}" '
                  'stroke-linejoin="round" stroke-linecap="round"')
    return f'<path d="{shape.d}" fill="{shape.fill or "none"}"{rule}{stroke}/>'


def svg_group(shapes: tuple[Shape, ...], at: Placement) -> str:
    inner = "".join(svg_shape(s) for s in shapes)
    return f'<g transform="translate({at.x:g} {at.y:g}) scale({at.scale:g})">{inner}</g>'


def svg(size: tuple[int, int], inner: str, pixels: int, style: str = "") -> str:
    w, h = size
    scale = pixels / max(w, h)
    return (f'<svg width="{w * scale:g}" height="{h * scale:g}" viewBox="0 0 {w} {h}" '
            f'style="{style}">{inner}</svg>')


def preview(lettering: list[str]) -> str:
    foreground = svg_group(symbol(edge=WHITE, node_line=WHITE), LAUNCHER)
    tinted = svg_group(monochrome(), LAUNCHER).replace(WHITE, "currentColor")
    background = f'<rect width="108" height="108" fill="{NAVY}"/>'
    safe_circle = ('<circle cx="54" cy="54" r="33" fill="none" stroke="#F5C400" '
                   'stroke-dasharray="2 2" stroke-width="0.6"/>')
    logo = symbol(edge=WHITE, node_line=CYAN)

    def lettering_in(colour: str) -> str:
        return "".join(f'<path d="{d}" fill="{colour}"/>' for d in lettering)

    cards = [
        ("Launcher icon, circle mask (192 px)",
         svg((108, 108), background + foreground, 192, "border-radius:50%")),
        ("Launcher icon, rounded square mask",
         svg((108, 108), background + foreground, 192, "border-radius:22%")),
        ("Launcher icon at home-screen size (48 px)",
         svg((108, 108), background + foreground, 48, "border-radius:50%")),
        ("Themed icon, Android 13+ (one tint)",
         '<span style="color:#1d3557">'
         + svg((108, 108), '<rect width="108" height="108" fill="#cfe3f7"/>' + tinted, 192, "border-radius:50%")
         + "</span>"),
        ("Full canvas: the dashed circle is the 66 dp safe zone",
         svg((108, 108), background + foreground + safe_circle, 192)),
    ]
    for colour, label in ((WHITE, "light"), ("#141218", "dark")):
        cards.append((f"Splash logo, {label}", svg((160, 160), svg_group(logo, SPLASH), 160, f"background:{colour}")))
    for colour, text, label in ((WHITE, "#1D1B20", "light"), ("#141218", "#E6E0E9", "dark")):
        cards.append((f"Header logo, {label} (3x)",
                      svg((161, 52), svg_group(logo, HEADER) + lettering_in(text), 483, f"background:{colour}")))
    body = "".join(f"<figure>{c}<figcaption>{html.escape(t)}</figcaption></figure>" for t, c in cards)
    return PAGE.replace("{{BODY}}", body)


PAGE = """<!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
<title>GRNET Wallet Lab: icon and logos preview</title>
<style>body{font-family:system-ui,sans-serif;margin:24px;background:#f3f4f6;color:#1f2933}
h1{font-size:20px}p{max-width:60em}main{display:flex;flex-wrap:wrap;gap:20px}
figure{margin:0;padding:12px;background:#e5e7eb;border-radius:8px;display:flex;flex-direction:column;
align-items:center;gap:8px}figcaption{font-size:13px}</style></head><body>
<h1>GRNET Wallet Lab: icon and logos, preview</h1>
<p>The same shapes the app draws, from the maintainer's art (2026-12-18) without the stars. Masks are
approximate: each phone maker uses its own shape.</p><main>{{BODY}}</main></body></html>
"""


def main(argv: list[str]) -> int:
    if argv[:1] in (["-h"], ["--help"]):
        print(__doc__)
        return 0
    check = argv == ["--check"]
    preview_file = argv[1] if len(argv) == 2 and argv[0] == "--preview" else None
    if argv and not check and not preview_file:
        print(__doc__, file=sys.stderr)
        return 2
    if not HEADER_FILE.is_file():
        print(f"{HEADER_FILE} not found: run from the repository's root", file=sys.stderr)
        return 2
    lettering = lettering_paths(HEADER_FILE.read_text())
    if len(lettering) != 2:
        print(f"{HEADER_FILE}: expected the two lines of lettering, found {len(lettering)}", file=sys.stderr)
        return 1
    wanted = files(lettering)
    if check:
        differ = [p for p, text in wanted.items() if not p.is_file() or p.read_text() != text]
        for p in differ:
            print(f"FAIL  {p} differs from what grnetlab/art/make_logo.py gives")
        if not differ:
            print(f"PASS  {len(wanted)} files are what grnetlab/art/make_logo.py gives")
        return 1 if differ else 0
    for p, text in wanted.items():
        p.write_text(text)
        print(f"wrote {p}")
    if preview_file:
        pathlib.Path(preview_file).write_text(preview(lettering))
        print(f"wrote {preview_file}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
