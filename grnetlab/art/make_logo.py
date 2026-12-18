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
drawables and, with --preview, as an HTML page that draws the same paths (light and dark, the
launcher's masks, the safe zone, the themed icon). The shapes follow the maintainer's art of
2026-12-18, without its stars. The header's lettering (Roboto's outlines) is read from the
header file as it is and written back unchanged.

Usage: python3 -I grnetlab/art/make_logo.py [--preview FILE.html]   (from the repository's root)
"""
import html
import pathlib
import re
import sys

NAVY, BLUE, CYAN, WHITE = "#0A2E5C", "#0D5EAF", "#1B8CE5", "#FFFFFF"

def rrect(x, y, w, h, r):
    return (f"M{x+r:g},{y:g}H{x+w-r:g}A{r:g},{r:g} 0 0 1 {x+w:g},{y+r:g}V{y+h-r:g}"
            f"A{r:g},{r:g} 0 0 1 {x+w-r:g},{y+h:g}H{x+r:g}A{r:g},{r:g} 0 0 1 {x:g},{y+h-r:g}"
            f"V{y+r:g}A{r:g},{r:g} 0 0 1 {x+r:g},{y:g}Z")

def circle(cx, cy, r):
    return f"M{cx-r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx+r:g},{cy:g}A{r:g},{r:g} 0 1 0 {cx-r:g},{cy:g}Z"

FLASK = "M51,47H57V53L64,69A3,3 0 0 1 61.3,73H46.7A3,3 0 0 1 44,69L51,53Z"
LIQUID = "M47.8,62.5L60.2,62.5L62.6,68.5A1.6,1.6 0 0 1 61.1,70.8H46.9A1.6,1.6 0 0 1 45.4,68.5Z"
NODE_LINES = "M74,36L80,33M74,36L79,42M80,33L79,42"

# A shape: (path, fill, stroke, stroke width, extra) ; groups: ("group", rotation, px, py, [shapes])
def symbol(edge, node_line):
    """The symbol in the 108 x 108 canvas of the art. edge: the stroke that separates shapes;
    node_line: the colour of the node cluster's lines (they sit on the background)."""
    return [
        ("group", -10, 33, 30, [(rrect(33, 30, 38, 22, 3), CYAN, None, 0)]),
        ("group", -4, 35, 33, [(rrect(35, 33, 38, 22, 3), BLUE, edge, 1.5)]),
        (rrect(29, 40, 46, 33, 6), BLUE, edge, 2.2),
        (rrect(61, 51, 16, 11, 3.5), CYAN, edge, 2),
        (circle(67.5, 56.5, 2.2), WHITE, None, 0),
        (FLASK, WHITE, NAVY, 1.8),
        (LIQUID, CYAN, None, 0),
        ("M49,47L59,47", None, NAVY, 2.2),
        (circle(52.5, 66.4, 1.8), WHITE, None, 0),
        (circle(56.6, 64.6, 1.3), WHITE, None, 0),
        (NODE_LINES, None, node_line, 1.4),
        (circle(74, 36, 2.2), CYAN, None, 0),
        (circle(80, 33, 2), CYAN, None, 0),
        (circle(79, 42, 2), CYAN, None, 0),
    ]

def monochrome():
    """One tint, for Android 13+ themed icons: outlines and solid parts; the clasp's dot is a
    hole (even-odd), so every part shows in the tint."""
    k = WHITE
    return [
        ("M33,39L63,31A2.5,2.5 0 0 1 66,33L67,39", None, k, 2.2),
        (rrect(29, 40, 46, 33, 6), None, k, 2.4),
        (rrect(61, 51, 16, 11, 3.5) + circle(67.5, 56.5, 2), k, None, 0, "evenOdd"),
        (FLASK, None, k, 2),
        (LIQUID, k, None, 0),
        ("M49,47L59,47", None, k, 2.2),
        (NODE_LINES, None, k, 1.4),
        (circle(74, 36, 2.2), k, None, 0),
        (circle(80, 33, 2), k, None, 0),
        (circle(79, 42, 2), k, None, 0),
    ]

def vd_shape(shape, indent):
    p = " " * indent
    if shape[0] == "group":
        _, rot, px, py, inner = shape
        body = "".join(vd_shape(s, indent + 4) for s in inner)
        return (f'{p}<group android:rotation="{rot}" android:pivotX="{px}" android:pivotY="{py}">\n'
                f'{body}{p}</group>\n')
    d, fill, stroke, width = shape[:4]
    attrs = []
    if fill: attrs.append(f'android:fillColor="{fill}"')
    if len(shape) > 4: attrs.append(f'android:fillType="{shape[4]}"')
    if stroke:
        attrs += [f'android:strokeColor="{stroke}"', f'android:strokeWidth="{width:g}"',
                  'android:strokeLineJoin="round"', 'android:strokeLineCap="round"']
    a = f"\n{p}    ".join(attrs)
    return f'{p}<path\n{p}    {a}\n{p}    android:pathData="{d}" />\n'

def vd_group(shapes, scale, tx, ty, indent=4):
    p = " " * indent
    body = "".join(vd_shape(s, indent + 4) for s in shapes)
    return (f'{p}<group android:scaleX="{scale:g}" android:scaleY="{scale:g}" '
            f'android:translateX="{tx:g}" android:translateY="{ty:g}">\n{body}{p}</group>\n')

HEADER = """<?xml version="1.0" encoding="utf-8"?>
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

def vector(comment, w, h, body, name=None):
    n = ' android:name="grnetlab_logo"' if name else ""
    return (HEADER + comment + f'\n<vector xmlns:android="http://schemas.android.com/apk/res/android"{n}\n'
            f'    android:width="{w}dp"\n    android:height="{h}dp"\n'
            f'    android:viewportWidth="{w}"\n    android:viewportHeight="{h}">\n{body}</vector>\n')

# Placement: the symbol's box in the art's canvas is about x 27.9..82.2, y 23.4..74.1.
BOX_CX, BOX_CY = 55.05, 48.75
def place(scale, cx, cy):
    return scale, round(cx - BOX_CX * scale, 2), round(cy - BOX_CY * scale, 2)

def svg_shape(shape, theme_text=None):
    if shape[0] == "group":
        _, rot, px, py, inner = shape
        return f'<g transform="rotate({rot} {px} {py})">' + "".join(svg_shape(s) for s in inner) + "</g>"
    d, fill, stroke, width = shape[:4]
    rule = ' fill-rule="evenodd"' if len(shape) > 4 else ""
    s = f' stroke="{stroke}" stroke-width="{width:g}" stroke-linejoin="round" stroke-linecap="round"' if stroke else ""
    return f'<path d="{d}" fill="{fill or "none"}"{rule}{s}/>'

def svg_group(shapes, scale, tx, ty):
    return f'<g transform="translate({tx} {ty}) scale({scale})">' + "".join(svg_shape(s) for s in shapes) + "</g>"

def main(argv):
    if argv and argv[0] in ("-h", "--help"):
        print(__doc__)
        return 0
    preview = argv[1] if len(argv) == 2 and argv[0] == "--preview" else None
    if argv and not preview:
        print(__doc__, file=sys.stderr)
        return 2
    res = pathlib.Path("app/src/grnetlab/res")
    header = res / "drawable/ic_logo_icon_and_text.xml"
    if not header.is_file():
        print(f"{header} not found: run from the repository's root", file=sys.stderr)
        return 2
    text = re.findall(r'android:fillColor="\?colorOnSurface"\s+android:pathData="([^"]+)"', header.read_text())
    if len(text) != 2:
        print(f"{header}: expected the two lines of lettering, found {len(text)}", file=sys.stderr)
        return 1
    launcher = symbol(edge=WHITE, node_line=WHITE)
    logo = symbol(edge=WHITE, node_line=CYAN)
    files = {}
    files["drawable/grnetlab_ic_launcher_foreground.xml"] = vector(
        "<!-- Our launcher icon's foreground: a wallet holding a lab flask, with network nodes\n"
        "     (generated by grnetlab/art/make_logo.py; change the shapes there). -->",
        108, 108, vd_group(launcher, *(1, 0, 1)))
    files["drawable/grnetlab_ic_launcher_monochrome.xml"] = vector(
        "<!-- One-tint layer for Android 13+ themed icons: the symbol in outlines and solid parts\n"
        "     (generated, as the foreground). -->",
        108, 108, vd_group(monochrome(), *(1, 0, 1)))
    s_scale, s_tx, s_ty = place(1.9, 80, 80)
    files["drawable/ic_logo_icon.xml"] = vector(
        "<!-- grnetlab: replaces upstream's resource of this name in our flavour (the splash): the\n"
        "     symbol of our launcher icon (generated, as the foreground); its root name lets the\n"
        "     app's resource test know it is ours. -->",
        160, 160, vd_group(logo, s_scale, s_tx, s_ty), name=True)
    h_scale, h_tx, h_ty = place(0.9, 26, 26)
    text_xml = "".join(f'    <path\n        android:fillColor="?colorOnSurface"\n        android:pathData="{d}" />\n'
                       for d in text)
    files["drawable/ic_logo_icon_and_text.xml"] = vector(
        "<!-- grnetlab: replaces upstream's resource of this name in our flavour (the headers): the\n"
        "     symbol (generated, as the foreground) and the name in Roboto's outlines, in\n"
        "     ?colorOnSurface so it follows dark mode. -->",
        161, 52, vd_group(logo, h_scale, h_tx, h_ty) + text_xml, name=True)
    for path, content in files.items():
        (res / path).write_text(content)
        print(f"wrote {res / path}")
    if not preview:
        return 0
    # Preview: the same paths as SVG.
    def svg(w, h, inner, size, bg="none", clip=None):
        c = f' style="background:{bg};{clip or ""}"'
        return f'<svg width="{size*w/max(w,h):g}" height="{size*h/max(w,h):g}" viewBox="0 0 {w} {h}"{c}>{inner}</svg>'
    fg = svg_group(launcher, 1, 0, 1)
    mono = svg_group(monochrome(), 1, 0, 1).replace(WHITE, "currentColor")
    def text_svg(color): return "".join(f'<path d="{d}" fill="{color}"/>' for d in text)
    cards = []
    cards.append(("Launcher icon, circle mask (192 px)", svg(108, 108, f'<rect width="108" height="108" fill="{NAVY}"/>' + fg, 192, clip="border-radius:50%")))
    cards.append(("Launcher icon, rounded square mask", svg(108, 108, f'<rect width="108" height="108" fill="{NAVY}"/>' + fg, 192, clip="border-radius:22%")))
    cards.append(("Launcher icon at home-screen size (48 px)", svg(108, 108, f'<rect width="108" height="108" fill="{NAVY}"/>' + fg, 48, clip="border-radius:50%")))
    cards.append(("Themed icon, Android 13+ (one tint)", f'<span style="color:#1d3557">' + svg(108, 108, f'<rect width="108" height="108" fill="#cfe3f7"/>' + mono, 192, clip="border-radius:50%") + "</span>"))
    cards.append(("Full canvas: the dashed square is the 66 dp safe zone", svg(108, 108, f'<rect width="108" height="108" fill="{NAVY}"/>' + fg + '<rect x="21" y="21" width="66" height="66" fill="none" stroke="#F5C400" stroke-dasharray="2 2" stroke-width="0.6"/>', 192)))
    for bg, label in (("#FFFFFF", "light"), ("#141218", "dark")):
        cards.append((f"Splash logo, {label}", svg(160, 160, svg_group(logo, s_scale, s_tx, s_ty), 160, bg=bg)))
    for bg, color, label in (("#FFFFFF", "#1D1B20", "light"), ("#141218", "#E6E0E9", "dark")):
        cards.append((f"Header logo, {label} (3x)", svg(161, 52, svg_group(logo, h_scale, h_tx, h_ty) + text_svg(color), 483, bg=bg)))
    body = "".join(f'<figure>{c}<figcaption>{html.escape(t)}</figcaption></figure>' for t, c in cards)
    pathlib.Path(preview).write_text(PAGE.replace("{{BODY}}", body))
    print(f"wrote {preview}")
    return 0

PAGE = """<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>GRNET Wallet Lab: icon and logos preview</title>
<style>body{font-family:system-ui,sans-serif;margin:24px;background:#f3f4f6;color:#1f2933}
h1{font-size:20px}p{max-width:60em}main{display:flex;flex-wrap:wrap;gap:20px}
figure{margin:0;padding:12px;background:#e5e7eb;border-radius:8px;display:flex;flex-direction:column;align-items:center;gap:8px}
figcaption{font-size:13px}</style></head><body>
<h1>GRNET Wallet Lab: icon and logos, preview</h1>
<p>The same shapes the app draws, from the maintainer's art (2026-12-18) without the stars. Masks are
approximate: each phone maker uses its own shape.</p><main>{{BODY}}</main></body></html>"""

if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
