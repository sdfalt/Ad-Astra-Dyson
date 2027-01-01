"""Generate the M1 GUI panel textures (176x166) for machines, hatches and controllers.

Every panel is drawn from the same dark-navy tech style as the machine casings:
bevelled frame, recessed slot wells, energy bar / fluid gauge / progress bar frames.
The layout constants here mirror com.adastra.dyson.menu.GuiLayout.
"""
from PIL import Image, ImageDraw
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "ad_astra_dyson", "textures", "gui")
DOCS = os.path.join(ROOT, "docs")

W, H = 176, 166
# Minecraft GUI textures are sampled as 256x256; the panel sits in the top-left 176x166.
TEX_W, TEX_H = 256, 256

BG = (35, 43, 56, 255)
BG_EDGE = (17, 22, 30, 255)
BORDER_D = (10, 14, 20, 255)
BORDER_L = (66, 84, 106, 255)
INNER_LINE = (30, 38, 50, 255)
SLOT_BG = (19, 26, 36, 255)
SLOT_IN = (15, 21, 30, 255)
ACCENT = (47, 199, 232, 255)
TITLE_LINE = (42, 58, 76, 255)


def new_panel():
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, W - 1, H - 1], fill=BG, outline=BORDER_D)
    d.line([1, 1, W - 2, 1], fill=BORDER_L)
    d.line([1, 1, 1, H - 2], fill=BORDER_L)
    d.line([1, H - 2, W - 2, H - 2], fill=BG_EDGE)
    d.line([W - 2, 1, W - 2, H - 2], fill=BG_EDGE)
    d.rectangle([3, 3, W - 4, H - 4], outline=INNER_LINE)
    # Title separator with a short cyan accent tab.
    d.line([6, 16, W - 7, 16], fill=TITLE_LINE)
    d.line([6, 17, 34, 17], fill=ACCENT)
    # Subtle darker inventory section.
    d.rectangle([4, 78, W - 5, H - 5], fill=(31, 38, 50, 255))
    d.line([4, 78, W - 5, 78], fill=TITLE_LINE)
    return img, d


def draw_slot(d, x, y):
    """18x18 slot well; the item icon area is the inner 16x16 at (x+1, y+1)."""
    d.rectangle([x, y, x + 17, y + 17], fill=SLOT_BG)
    d.line([x, y, x + 17, y], fill=BORDER_D)
    d.line([x, y, x, y + 17], fill=BORDER_D)
    d.line([x + 17, y + 1, x + 17, y + 17], fill=BORDER_L)
    d.line([x + 1, y + 17, x + 17, y + 17], fill=BORDER_L)
    d.rectangle([x + 1, y + 1, x + 16, y + 16], fill=SLOT_IN)
    # tiny corner rivets
    for (px, py) in ((x + 2, y + 2), (x + 15, y + 2), (x + 2, y + 15), (x + 15, y + 15)):
        d.point((px, py), fill=(40, 52, 68, 255))


def draw_frame(d, x, y, w, h):
    """Recessed bar / gauge frame. Interior fill area is inset by 1 px."""
    d.rectangle([x, y, x + w - 1, y + h - 1], fill=SLOT_IN, outline=BORDER_D)
    d.line([x + 1, y + 1, x + w - 2, y + 1], fill=(8, 11, 16, 255))
    d.line([x + 1, y + 1, x + 1, y + h - 2], fill=(8, 11, 16, 255))
    d.line([x + 1, y + h - 1, x + w - 1, y + h - 1], fill=BORDER_L)
    d.line([x + w - 1, y + 1, x + w - 1, y + h - 1], fill=BORDER_L)


def slot_grid(x0, y0, cols, rows):
    return [(x0 + c * 18, y0 + r * 18) for r in range(rows) for c in range(cols)]


# Code-drawn controller widgets (not part of these textures; coordinates live in GuiLayout.java):
#   - channel label, edit box (50, 59, 36x12) and apply button (88, 59, 24x12) on the launch pad
#     and station receiver screens;
#   - launch condition mode button (116, 59, 56x12) on the launch pad screen;
#   - status / energy / progress / fuel text lines drawn at runtime (28, 18 / 29 / 40 / 63);
#   - the launch matrix and station receiver reuse the progress bar frame (28, 52, 76x6) as a
#     rocket-fuel / cargo-fuel bar, and the launch pad draws its countdown there;
#   - the side information box (GuiLayout.INFO_PANEL_WIDTH = 128 px, ControllerInfoPanel) is drawn
#     outside the 176x166 panel and reported to JEI as a GUI exclusion area (ControllerScreen.infoPanelArea).
# Moving any of these requires updating GuiLayout.java (and ControllerScreen / ControllerInfoContent
# for the text rows); the panel textures themselves only carry frames, slots and gauges.
# name -> (slots, energy, progress, tanks)
SPECS = {
    # ---- single-block machines -------------------------------------------------------
    "machine_frame_cutting_machine": ([(48, 35), (100, 35)], (12, 18, 10, 48), (70, 41, 24, 6), []),
    "machine_lava_furnace": ([(40, 35)], (12, 18, 10, 48), (62, 41, 24, 6), [(100, 18, 14, 48)]),
    "machine_fluid_transposer": ([(52, 35), (104, 35)], (12, 18, 10, 48), (74, 41, 24, 6), [(28, 18, 14, 48)]),
    "machine_electrolyzer": ([(28, 35)], (12, 18, 10, 48), (70, 41, 24, 6),
                             [(52, 18, 12, 48), (100, 18, 12, 48), (118, 18, 12, 48)]),
    # ---- interface hatches ------------------------------------------------------------
    "hatch_items": (slot_grid(8, 18, 9, 3), None, None, []),
    "hatch_energy": ([], (80, 18, 16, 48), None, []),
    "hatch_fluid_in": ([], None, None, [(80, 18, 16, 48)]),
    "hatch_fluid_out": ([], None, None, [(80, 18, 16, 48)]),
    # ---- controllers -------------------------------------------------------------------
    "controller": ([], (12, 18, 10, 48), (28, 52, 76, 6), []),
    "controller_fuel_tower": ([], (12, 18, 10, 48), (28, 52, 76, 6),
                              [(118, 18, 12, 48), (134, 18, 12, 48), (150, 18, 12, 48)]),
    "controller_payload": ([(152, 20)], (12, 18, 10, 48), (28, 52, 76, 6), []),
}


def build(name, spec):
    slots, energy, progress, tanks = spec
    img, d = new_panel()
    for (x, y) in slots:
        draw_slot(d, x, y)
    for rect in [energy, progress] + list(tanks):
        if rect is not None:
            draw_frame(d, *rect)
    return img


def preview(images):
    scale = 2
    cols = 4
    pad = 10
    rows = (len(images) + cols - 1) // cols
    pw, ph = W * scale, H * scale
    sheet = Image.new("RGBA", (cols * pw + (cols + 1) * pad, rows * ph + (rows + 1) * pad), (16, 20, 26, 255))
    for i, (name, img) in enumerate(images):
        r, c = divmod(i, cols)
        big = img.crop((0, 0, W, H)).resize((pw, ph), Image.NEAREST)
        sheet.alpha_composite(big, (pad + c * (pw + pad), pad + r * (ph + pad)))
    os.makedirs(DOCS, exist_ok=True)
    sheet.save(os.path.join(DOCS, "M1_gui_preview.png"))


def main():
    os.makedirs(OUT, exist_ok=True)
    images = []
    for name, spec in SPECS.items():
        img = build(name, spec)
        img.save(os.path.join(OUT, name + ".png"))
        images.append((name, img))
    preview(images)
    print("GUI textures generated:", len(images))


if __name__ == "__main__":
    main()
