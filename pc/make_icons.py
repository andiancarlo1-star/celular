import os

from PIL import Image, ImageDraw, ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
SEGOE_BOLD = r"C:\Windows\Fonts\segoeuib.ttf"
SEGOE_SEMI = r"C:\Windows\Fonts\seguisb.ttf"

W, H = 364, 182
SCALE = 2
WW, HH = W * SCALE, H * SCALE


def font(path, size):
    return ImageFont.truetype(path, size)


def vert_gradient(img, top, bottom):
    d = ImageDraw.Draw(img)
    n = HH
    for y in range(n):
        t = y / n
        col = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        d.line([(0, y), (WW, y)], fill=col)


def battery(d, x, y, w, h, outline, fill=None, width=8):
    """Bateria horizontal con tapita a la derecha."""
    d.rounded_rectangle([x, y, x + w, y + h], radius=h // 3, outline=outline, width=width)
    d.rounded_rectangle([x + w - 6, y + (h // 3), x + w + 12, y + h - (h // 3)],
                        radius=6, fill=outline)
    if fill is not None:
        inset = width + 4
        d.rounded_rectangle([x + inset, y + inset, x + w - inset, y + h - inset],
                            radius=12, fill=fill)


def render_full():
    img = Image.new("RGB", (WW, HH), (0, 0, 0))
    vert_gradient(img, (34, 197, 94), (5, 105, 50))
    d = ImageDraw.Draw(img)

    bx, by, bw, bh = 60, 110, 300, 165
    battery(d, bx, by, bw, bh, (255, 255, 255), fill=(255, 255, 255))

    f1 = font(SEGOE_BOLD, 170)
    f2 = font(SEGOE_BOLD, 84)
    d.text((420, 66), "100", font=f1, fill=(255, 255, 255))
    d.text((628, 96), "%", font=f2, fill=(235, 255, 242))

    fs = font(SEGOE_SEMI, 46)
    d.text((60, 40), "CARGA COMPLETA", font=fs, fill=(225, 255, 235))

    img = img.resize((W, H), Image.LANCZOS)
    img.save(os.path.join(OUT, "chargelink_hero_full.png"), "PNG")
    print("OK hero full")


def render_charging():
    img = Image.new("RGB", (WW, HH), (0, 0, 0))
    vert_gradient(img, (56, 189, 248), (29, 78, 216))
    d = ImageDraw.Draw(img)

    pts = [
        (330, 36), (128, 192), (256, 192), (196, HH - 38), (400, 176), (284, 176),
    ]
    d.polygon(pts, fill=(255, 255, 255))

    f1 = font(SEGOE_BOLD, 96)
    f2 = font(SEGOE_SEMI, 42)
    d.text((540, 60), "CARGANDO", font=f1, fill=(255, 255, 255))
    d.text((544, 232), "Tu celular se está cargando", font=f2, fill=(226, 240, 255))

    img = img.resize((W, H), Image.LANCZOS)
    img.save(os.path.join(OUT, "chargelink_hero_charging.png"), "PNG")
    print("OK hero charging")


def make_icon(top, bot, name, sizes=None):
    S = 256
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, S - 1, S - 1], radius=56, fill=255)

    grad = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(S):
        t = y / S
        col = tuple(int(top[i] + (bot[i] - top[i]) * t) for i in range(3)) + (255,)
        gd.line([(0, y), (S, y)], fill=col)

    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste(grad, (0, 0), mask)
    d = ImageDraw.Draw(img)

    battery(d, 56, 64, 144, 96, (255, 255, 255, 255), fill=(255, 255, 255, 255), width=10)

    png = os.path.join(OUT, name + ".png")
    img.save(png, "PNG")
    print(f"OK {name}.png")
    if sizes:
        img.resize((128, 128), Image.LANCZOS).save(
            os.path.join(OUT, name + ".ico"),
            sizes=[(16, 16), (32, 32), (48, 48), (64, 64), (128, 128)],
        )
        print(f"OK {name}.ico")


if __name__ == "__main__":
    render_full()
    render_charging()
    make_icon((34, 197, 94), (22, 163, 74), "chargelink_icon", sizes=True)
    make_icon((56, 189, 248), (29, 78, 216), "chargelink_icon_blue")