"""Draw the static comparison sheet from the same example geometry as the prototype."""

import html
import json
import sys
from pathlib import Path


source, destination = map(Path, sys.argv[1:])
room = json.loads(source.read_text())
scale = 1000 / 30
text_color = "#1e312a"
fine = "#52665b"
drawing = []


def add(markup):
    drawing.append(markup)


def txt(x, y, value, size=3.0, weight=400, anchor="start", color=text_color):
    add(
        f'<text x="{x:.3f}" y="{y:.3f}" font-size="{size}" font-weight="{weight}" '
        f'text-anchor="{anchor}" fill="{color}">{html.escape(value)}</text>'
    )


def line(x1, y1, x2, y2, color=fine, width=0.25, attributes=""):
    add(
        f'<line x1="{x1:.3f}" y1="{y1:.3f}" x2="{x2:.3f}" y2="{y2:.3f}" '
        f'stroke="{color}" stroke-width="{width}" {attributes}/>'
    )


def rect(x, y, w, h, fill, stroke="none", width=0.25):
    add(
        f'<rect x="{x:.3f}" y="{y:.3f}" width="{w:.3f}" height="{h:.3f}" '
        f'fill="{fill}" stroke="{stroke}" stroke-width="{width}"/>'
    )


def dot(x, y, fill="#2b624e", radius=0.85):
    add(f'<circle cx="{x:.3f}" cy="{y:.3f}" r="{radius}" fill="{fill}"/>')


def sx(x):
    return 16 + x * scale


def sy(y):
    return 163 - y * scale


def plan_rect(bounds, fill, stroke="none"):
    _, _, x, y, xx, yy = bounds
    rect(sx(x), sy(yy), (xx - x) * scale, (yy - y) * scale, fill, stroke)


def horizontal_dimension(x1, x2, y, value):
    a, b = sx(x1), sx(x2)
    line(a, y, b, y)
    for x in (a, b):
        line(x, y - 1.6, x, y + 1.6)
    txt((a + b) / 2, y - 1.4, value, 2.8, 500, "middle")


add('<svg xmlns="http://www.w3.org/2000/svg" width="180mm" height="268mm" viewBox="0 0 180 268" role="img" aria-labelledby="title desc">')
add('<title id="title">Enough Room dimensioned floor plan</title>')
add('<desc id="desc">Synthetic dining room at 1 to 30 scale, with a doorway, fixed pivot, dining table, movable sideboard, and two wheelchair cutouts.</desc>')
add('<g font-family="Arial, sans-serif">')
rect(0, 0, 180, 268, "#ffffff")
txt(8, 12.0, "ENOUGH ROOM", 6.1, 700)
txt(8, 18.0, "Dining room floor plan · Synthetic example · Scale 1:30", 3.25)
txt(8, 24.0, "Print at actual size and check the scale bar with a ruler.", 2.85, color=fine)
line(8, 28, 172, 28)

width, depth = room["width"], room["depth"]
origin_y = sy(0)
plan_rect(["floor", "", 0, 0, width, depth], "#f5f7f2")
for i in range(1, int(width * 2) + 1):
    line(sx(i / 2), sy(0), sx(i / 2), sy(depth), "#cbd7cc", .17)
for i in range(1, int(depth * 2) + 1):
    line(sx(0), sy(i / 2), sx(width), sy(i / 2), "#cbd7cc", .17)

for r in room["fixtures"]:
    if r[0] == "table":
        plan_rect(r, "#e7d9c9", "#9f8063")
        mid = sx((r[2] + r[4]) / 2)
        txt(mid, sy(2.04), "Dining table", 3.15, 700, "middle")
        txt(mid, sy(1.90), f"{(r[4] - r[2]) * 100:.0f} × {(r[5] - r[3]) * 100:.0f} cm", 2.85, anchor="middle")
    else:
        plan_rect(r, "#818d84")

horizontal_dimension(0, width, 33.9, f"{width * 100:.0f} cm")
y1, y2 = sy(depth), sy(0)
line(8, y1, 8, y2)
for y in (y1, y2):
    line(6.5, y, 9.5, y)
m = (y1 + y2) / 2
add(f'<g transform="rotate(-90 5.5 {m:.3f})">')
txt(5.5, m, f"{depth * 100:.0f} cm", 2.8, 500, "middle")
add("</g>")
jambs = {r[0]: r for r in room["fixtures"]}
left, right = jambs["left-jamb"][4], jambs["right-jamb"][2]
horizontal_dimension(left, right, origin_y + 8, f"{(right - left) * 100:.0f} cm opening")

_, _, x, y, xx, yy = room["sideboard"]
cx, cy = (x + xx) / 2, (y + yy) / 2
sideboard_width, sideboard_depth = xx - x, yy - y
sideboard_dimensions = f"{sideboard_width * 100:.0f} × {sideboard_depth * 100:.0f} cm"
dx, dy = room["railDx"], room["railDy"]
end_x, end_y = sx(cx + dx), sy(cy + dy)
route_color = "#2b624e"
rail_color = "#805335"
plan_rect(room["sideboard"], "#e9c49d", "#946541")
txt(sx(cx), sy(y) + 4.1, "Sideboard", 3.1, 700, "middle")
txt(sx(cx), sy(y) + 8.2, sideboard_dimensions, 2.8, anchor="middle")
line(sx(cx), sy(cy), end_x, end_y, rail_color, 0.45, 'stroke-dasharray="1.4 1.0"')
dot(sx(cx), sy(cy), rail_color, .55)
dot(end_x, end_y, rail_color)
txt(end_x + 3, end_y - 1, f'{room["railCm"]} cm guide', 2.8, 500, color=rail_color)
txt(end_x + 3, end_y + 3.2, "toward back wall", 2.65, color=rail_color)

start, pivot, _, goal = room["route"]
path = [start, pivot, goal]
for a, b in zip(path, path[1:]):
    line(sx(a[0]), sy(a[1]), sx(b[0]), sy(b[1]), route_color, .45, 'stroke-dasharray="1.5 1.0"')
for p in path:
    dot(sx(p[0]), sy(p[1]))
txt(sx(start[0]) + 3, sy(start[1]) + 1, "Start", 2.9, 700, color=route_color)
txt(sx(pivot[0]) - 3, sy(pivot[1]) + 1, "Turn right 90°", 2.9, 700, "end", route_color)
txt(sx(goal[0]), sy(goal[1]) + 5, "Stop", 2.9, 700, "middle", route_color)
txt(sx(0) + 2, sy(0) - 2, "Origin", 2.5, color=fine)
dot(sx(0), sy(0), fine, .55)

scalebar_x, scalebar_y = 131, 170
for n in (0, .5, 1):
    x = scalebar_x + n * scale
    line(x, scalebar_y - .9, x, scalebar_y + .9)
    txt(x, scalebar_y + 4.5, f"{n:g} m" if n == 1 else f"{n:g}", 2.65, anchor="middle")
line(scalebar_x, scalebar_y, scalebar_x + scale, scalebar_y)

line(8, 189, 172, 189)
txt(8, 197, "Cutouts", 4.15, 700)
txt(8, 203, "Align the chair pivot with the dashed route and the cabinet dot with its guide.", 2.95)
txt(8, 209, "The narrow end of the chair shows the footrest and points forward.", 2.95, color=fine)

for chair, origin_x in zip(room["chairs"], (34, 90)):
    txt(origin_x, 218, chair["label"], 3.2, 700, "middle")
    txt(origin_x, 223, f'{chair["width"]} × {chair["length"]} cm', 2.85, anchor="middle")
    origin = 251
    _, _, a, rear, b, front = chair["parts"][0]
    _, _, c, _, d, toe = chair["parts"][1]
    outline = [(a, rear), (b, rear), (b, front), (d, front), (d, toe), (c, toe), (c, front), (a, front)]
    points = " ".join(f"{origin_x + x * scale:.3f},{origin - y * scale:.3f}" for x, y in outline)
    add(f'<polygon points="{points}" fill="#e8f2e8" stroke="{route_color}" stroke-width="0.4"/>')
    line(origin_x + c * scale, origin - front * scale, origin_x + d * scale, origin - front * scale,
         route_color, .25, 'stroke-dasharray="1.0 0.7"')
    dot(origin_x, origin, route_color)

cabinet_x, cabinet_y = 146, 250
cabinet_width, cabinet_depth = sideboard_width * scale, sideboard_depth * scale
txt(cabinet_x, 218, "Sideboard", 3.2, 700, "middle")
txt(cabinet_x, 223, sideboard_dimensions, 2.85, anchor="middle")
rect(cabinet_x - cabinet_width / 2, cabinet_y - cabinet_depth / 2,
     cabinet_width, cabinet_depth, "#e9c49d", rail_color, .40)
dot(cabinet_x, cabinet_y, rail_color)

add("</g>")
add("</svg>")
destination.write_text("\n".join(drawing) + "\n")
