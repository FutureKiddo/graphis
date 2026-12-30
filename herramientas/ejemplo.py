"""La biblioteca de ejemplo de las capturas de Graphis (tienda y web): apuntes de clase escritos a mano.

    pip install Hershey-Fonts
    python herramientas/ejemplo.py <salida>/ejemplo.json

La letra es la Hershey «scripts» (de dominio público; el paquete de Python es MIT), con un poco de temblor
para que parezca escrita a mano. Luego: adb push ejemplo.json /sdcard/Android/data/com.nocheconfy.graphis/files/
y abre Graphis con --es prueba ejemplo (solo se pone si la biblioteca está vacía).
"""
from __future__ import annotations

import json
import math
import random
import sys
import unicodedata

from HersheyFonts import HersheyFonts

PLUMA, LAPIZ, PINCEL, CALIGRAFIA, ROTULADOR, SUBRAYADOR = 0, 1, 2, 3, 4, 5
LAPIZ_APARATO = 3
NEGRO = 0xFF1D1D1F
AZUL = 0xFF2F5BD3
ROJO = 0xFFB5452F
VERDE = 0xFF3F7D4E
AMARILLO = 0xFFE0A93B
GRIS = 0xFF4A4A4F
ANCHO, ALTO = 1131, 1600          # hoja vertical
H_ANCHO, H_ALTO = 1600, 1131      # hoja horizontal

rnd = random.Random(7)
_fuentes: dict[str, HersheyFonts] = {}


def fuente(nombre: str) -> HersheyFonts:
    if nombre not in _fuentes:
        f = HersheyFonts()
        f.load_default_font(nombre)
        f.normalize_rendering(100)
        _fuentes[nombre] = f
    return _fuentes[nombre]


class Hoja:
    def __init__(self) -> None:
        self.trazos: list[dict] = []

    def trazo(self, puntos, h=PLUMA, c=NEGRO, g=4.0, temblor=0.5, presion=(0.55, 0.85)):
        """Un trazo de lápiz: con un poco de temblor, el tiempo y la presión que cambia por el camino."""
        if len(puntos) < 2:
            return
        fase = rnd.random() * 6.28
        out, t = [], 0
        prev = None
        for i, (x, y) in enumerate(puntos):
            if prev is not None:
                d = math.dist(prev, (x, y))
                t += max(4, int(d * 2.2))
            prev = (x, y)
            p0, p1 = presion
            pr = p0 + (p1 - p0) * (0.5 + 0.5 * math.sin(fase + i * 0.35))
            out.append([round(x + rnd.uniform(-temblor, temblor), 2), round(y + rnd.uniform(-temblor, temblor), 2), t, round(pr, 3)])
        self.trazos.append(dict(h=h, c=c, g=g, a=LAPIZ_APARATO, p=out))

    # ——— letra ———
    def texto(self, s: str, x: float, y: float, alto: float = 34, c=NEGRO, g=3.2, h=PLUMA, nombre="scripts") -> float:
        """Escribe [s] con la línea de abajo en [y] (la raya del papel) y devuelve dónde acaba. [alto]: de arriba de
        las mayúsculas a abajo del todo. La letra Hershey no trae tildes, ñ, ¿, ¡, ², α, · ni →: se dibujan aparte."""
        f = fuente(nombre)
        glifos, ro = f.all_glyphs, f.render_options
        k = alto / (ro["bottom_line"] - ro["cap_line"])
        cursor = x
        for ch in s:
            if ch in "²³":
                cursor = self.texto("2" if ch == "²" else "3", cursor + alto * 0.02, y - alto * 0.4, alto * 0.62, c, g * 0.85, h, nombre)
                continue
            if ch == "α":
                cursor = self.texto("a", cursor, y, alto, c, g, h, "greeks")
                continue
            if ch == "·":
                self.circulo(cursor + alto * 0.16, y - alto * 0.27, max(1.5, alto * 0.03), h=h, c=c, g=g * 1.3)
                cursor += alto * 0.34
                continue
            if ch == "→":
                self.flecha((cursor + alto * 0.12, y - alto * 0.27), (cursor + alto * 0.9, y - alto * 0.27), punta=alto * 0.22, h=h, c=c, g=g)
                cursor += alto * 1.05
                continue
            base = {"¿": "?", "¡": "!", "º": "o", "ª": "a", "−": "-"}.get(ch) or "".join(
                b for b in unicodedata.normalize("NFD", ch) if unicodedata.category(b) != "Mn")
            gl = glifos.get(base) or glifos.get(" ")
            letra = [[(cursor + (gx - gl.left_offset) * k, y + (gy - ro["base_line"]) * k) for gx, gy in st] for st in gl.strokes]
            if letra and ch in "¿¡":
                # al revés, girando sobre su centro (y bajando la mitad, que cuelga por debajo de la raya)
                xs = [p[0] for st in letra for p in st]
                ys = [p[1] for st in letra for p in st]
                cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2 + alto * 0.12
                letra = [[(2 * cx - px, 2 * cy - py) for px, py in st] for st in letra]
            for st in letra:
                self.trazo(_densa(st, 3.0), h=h, c=c, g=g, temblor=0.35)
            if letra and ch != base and ch not in "¿¡ºª−":
                xs = [p[0] for st in letra for p in st]
                ys = [p[1] for st in letra for p in st]
                cx, arriba, e = (min(xs) + max(xs)) / 2 + alto * 0.04, min(ys), alto / 34
                if ch in "ñÑ":
                    pts = [(cx - 9 * e + i * 3 * e, arriba - 8 * e - 3.5 * e * math.sin(i * 1.05)) for i in range(7)]
                elif ch in "üÜ":
                    pts = []
                    for dx in (-5, 5):
                        self.circulo(cx + dx * e, arriba - 8 * e, 1.6 * e, h=h, c=c, g=g)
                else:
                    pts = [(cx - 3 * e, arriba - 5 * e), (cx + 6 * e, arriba - 15 * e)]
                if pts:
                    self.trazo(_densa(pts, 2.0), h=h, c=c, g=g * 0.9, temblor=0.3)
            cursor += gl.char_width * k
        return cursor

    # ——— dibujo ———
    def linea(self, a, b, **k):
        self.trazo(_densa([a, b], 6.0, combar=k.pop("combar", 0.6)), **k)

    def flecha(self, a, b, punta=16, **k):
        self.linea(a, b, **k)
        ang = math.atan2(b[1] - a[1], b[0] - a[0])
        for s in (-1, 1):
            q = (b[0] - punta * math.cos(ang + s * 0.45), b[1] - punta * math.sin(ang + s * 0.45))
            self.linea(q, b, **k)

    def rect(self, x0, y0, x1, y1, **k):
        self.trazo(_densa([(x0, y0), (x1, y0 + 1), (x1 - 1, y1), (x0 + 1, y1 - 1), (x0 + 3, y0 + 2)], 6.0), **k)

    def curva(self, fx, x0, x1, paso=4.0, **k):
        pts = []
        x = x0
        while x <= x1:
            pts.append((x, fx(x)))
            x += paso
        self.trazo(pts, **k)

    def circulo(self, cx, cy, r, desde=0.0, hasta=2 * math.pi, **k):
        n = max(10, int(r * abs(hasta - desde) / 4))
        self.trazo([(cx + r * math.cos(desde + (hasta - desde) * i / n), cy + r * math.sin(desde + (hasta - desde) * i / n)) for i in range(n + 1)], **k)

    def subraya(self, x0, x1, y, c=AMARILLO, g=26):
        self.trazo(_densa([(x0, y), (x1, y + 2)], 8.0), h=SUBRAYADOR, c=c, g=g, temblor=0.3)

    def tic(self, x, y, c=VERDE):
        self.trazo(_densa([(x, y), (x + 9, y + 11), (x + 26, y - 16)], 3.0), h=ROTULADOR, c=c, g=4.5)


def _densa(pts, paso, combar=0.0):
    """Mete puntos intermedios para que el trazo tenga presión y tiempo por el camino (y una línea a mano se curve un poco)."""
    out = [pts[0]]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        d = math.dist((x0, y0), (x1, y1))
        n = max(1, int(d / paso))
        nx, ny = (-(y1 - y0) / d, (x1 - x0) / d) if d else (0, 0)
        for k in range(1, n + 1):
            f = k / n
            arco = math.sin(f * math.pi) * combar * (d / 100)
            out.append((x0 + (x1 - x0) * f + nx * arco, y0 + (y1 - y0) * f + ny * arco))
    return out


# ——————————————————————————————————— las notas
# El subrayador va antes que la letra: así queda debajo, como en el papel.
def newton() -> list[list[dict]]:
    p = Hoja()
    p.subraya(64, 470, 138, g=30)
    p.texto("Leyes de Newton", 70, 150, alto=58, g=4.2)
    p.texto("Tema 4 · Dinámica", 770, 110, alto=26, c=GRIS, g=2.6)
    p.texto("1. Inercia: si F = 0, la velocidad no cambia", 80, 240, alto=34)
    x = p.texto("2. Fuerza:", 80, 320, alto=34)
    p.rect(x + 18, 268, x + 262, 340, h=ROTULADOR, c=ROJO, g=4)
    x = p.texto("F = m · a", x + 40, 320, alto=40, c=AZUL, g=3.8)
    p.texto("(en N = kg · m/s²)", x + 60, 320, alto=26, c=GRIS, g=2.6)
    p.texto("3. Acción y reacción: iguales y opuestas", 80, 400, alto=34)
    # el plano inclinado, con el bloque y sus fuerzas
    a, b, c = (160, 980), (820, 980), (160, 620)
    p.linea(a, b, g=3.6, combar=0.2)
    p.linea(a, c, g=3.6, combar=0.2)
    p.linea(c, b, g=3.6, combar=0.3)
    ang = math.atan2(980 - 620, 820 - 160)
    ux, uy = math.cos(ang), math.sin(ang)
    nx, ny = uy, -ux
    cx, cy = 160 + 330 * ux, 620 + 330 * uy
    esq = [(cx - 60 * ux, cy - 60 * uy), (cx + 60 * ux, cy + 60 * uy)]
    esq += [(esq[1][0] + 110 * nx, esq[1][1] + 110 * ny), (esq[0][0] + 110 * nx, esq[0][1] + 110 * ny)]
    p.trazo(_densa(esq + [esq[0]], 5.0), h=SUBRAYADOR, c=0xFF8FB4FF, g=40)
    p.trazo(_densa(esq + [esq[0]], 5.0), g=3.6)
    mx, my = cx + 55 * nx, cy + 55 * ny
    p.flecha((mx, my), (mx, my + 230), c=ROJO, g=4)
    p.texto("P", mx + 14, my + 230, alto=36, c=ROJO)
    p.flecha((mx, my), (mx + 190 * nx, my + 190 * ny), c=AZUL, g=4)
    p.texto("N", mx + 190 * nx - 44, my + 190 * ny + 8, alto=36, c=AZUL)
    p.flecha((mx, my), (mx - 200 * ux, my - 200 * uy), c=VERDE, g=4)
    p.texto("Fr", mx - 200 * ux - 70, my - 200 * uy + 4, alto=34, c=VERDE)
    p.circulo(820, 980, 120, math.pi, math.pi + ang, g=3)
    p.texto("α", 640, 960, alto=34)
    p.subraya(110, 600, 1118, g=28)
    p.texto("P · sen α − Fr = m · a", 120, 1130, alto=38)
    x = p.texto("Sin rozamiento:", 120, 1230, alto=32)
    p.texto("a = g · sen α", x + 30, 1230, alto=36, c=AZUL)
    x = p.texto("¡Ojo! N = P · cos α, no P", 120, 1330, alto=32, c=ROJO)
    p.tic(x + 20, 1318, c=ROJO)
    return [p.trazos]


def derivadas() -> list[list[dict]]:
    p = Hoja()
    p.texto("Derivadas", 80, 160, alto=60, g=4.2)
    p.texto("f(x) = x²", 90, 260, alto=38, c=AZUL)
    p.rect(70, 290, 330, 360, h=ROTULADOR, c=VERDE, g=3.6)
    p.texto("f'(x) = 2x", 90, 340, alto=38, c=AZUL)
    ox, oy, k = 560, 900, 70.0
    p.flecha((ox - 360, oy), (ox + 420, oy), g=3)
    p.flecha((ox, oy + 120), (ox, oy - 520), g=3)
    p.texto("x", ox + 400, oy + 40, alto=30)
    p.texto("y", ox - 40, oy - 500, alto=30)
    p.curva(lambda x: oy - ((x - ox) / k) ** 2 * k, ox - 190, ox + 190, g=4.2, c=AZUL)
    tx = ox + k
    p.linea((tx - 220, oy - k + 2 * 220), (tx + 230, oy - k - 2 * 230), c=ROJO, g=3.8, combar=0.1)
    p.circulo(tx, oy - k, 7, g=5, c=ROJO)
    p.texto("tangente en x = 1", tx + 110, oy - k - 300, alto=28, c=ROJO)
    p.texto("La derivada es la pendiente:", 90, 1120, alto=34)
    p.subraya(130, 470, 1188, g=28)
    p.texto("m = f'(1) = 2", 140, 1200, alto=40, c=ROJO, g=3.8)
    p.texto("Recta tangente: y − 1 = 2(x − 1)", 140, 1290, alto=34)
    return [p.trazos]


def revolucion() -> list[list[dict]]:
    p = Hoja()
    p.subraya(74, 640, 138, c=0xFFF28B6B, g=28)
    p.texto("Revolución Francesa", 80, 150, alto=54, g=4.2)
    y = 420
    p.flecha((90, y), (1060, y), g=3.6, combar=0.15)
    for i, (x, ano, que, c) in enumerate([(160, "1789", "Toma de la Bastilla", ROJO), (480, "1792", "Primera República", AZUL), (820, "1799", "Golpe de Napoleón", VERDE)]):
        p.linea((x, y - 20), (x, y + 20), g=4, c=c)
        p.texto(ano, x - 40, y - 40, alto=36, c=c, g=3.6)
        p.texto(que, x - 60, y + 70 + (i % 2) * 50, alto=26, g=2.8)
    p.texto("Causas", 80, 680, alto=40, g=3.6)
    for i, t in enumerate(["Crisis económica y hambre", "Las ideas de la Ilustración", "Los Estados Generales"]):
        p.texto("- " + t, 110, 770 + i * 80, alto=32)
    p.rect(64, 1030, 940, 1100, h=ROTULADOR, c=AZUL, g=3.2)
    p.texto("Lema: libertad, igualdad, fraternidad", 80, 1080, alto=32, c=AZUL)
    return [p.trazos]


def enlaces() -> list[list[dict]]:
    p = Hoja()
    p.texto("Enlace químico", 80, 150, alto=56, g=4.2)
    p.texto("Iónico: un metal y un no metal", 80, 260, alto=32)
    p.texto("Na⁺ + Cl⁻ → NaCl".replace("⁺", "+").replace("⁻", "-"), 140, 340, alto=40, c=AZUL)
    p.texto("Covalente: se comparten electrones", 80, 460, alto=32)
    cx, cy = 540, 680
    p.texto("H", cx - 210, cy + 18, alto=56, g=4.2)
    p.texto("O", cx - 20, cy + 18, alto=56, g=4.2)
    p.texto("H", cx + 170, cy + 18, alto=56, g=4.2)
    p.linea((cx - 150, cy), (cx - 40, cy), g=4)
    p.linea((cx + 50, cy), (cx + 160, cy), g=4)
    for dx, dy in [(-10, -70), (25, -70), (-10, 50), (25, 50)]:
        p.circulo(cx + dx, cy + dy, 6, g=6, c=ROJO)
    p.texto("agua: dos pares libres", cx - 170, cy + 160, alto=28, c=ROJO)
    p.subraya(74, 560, 968, c=0xFFB5CF8E, g=26)
    p.texto("Metálico: un mar de electrones", 80, 980, alto=32)
    return [p.trazos]


def boceto() -> list[list[dict]]:
    p = Hoja()
    # el lago y el sol con el pincel, debajo de todo
    for i in range(5):
        yy = 900 + i * 34
        p.linea((200 + i * 40, yy), (1400 - i * 60, yy + 6), h=PINCEL, c=0xFF6FA8DC, g=12 - i, combar=0.2)
    p.circulo(1220, 270, 90, h=PINCEL, c=AMARILLO, g=16)
    for k in range(8):
        a = k * math.pi / 4
        p.linea((1220 + 120 * math.cos(a), 270 + 120 * math.sin(a)), (1220 + 170 * math.cos(a), 270 + 170 * math.sin(a)), h=PINCEL, c=AMARILLO, g=10)
    # las montañas a lápiz, con su sombra
    sierra = [(60, 820), (300, 430), (430, 600), (640, 300), (900, 700), (1060, 520), (1300, 760), (1540, 560)]
    p.trazo(_densa(sierra, 5.0, combar=0.4), h=LAPIZ, c=GRIS, g=5)
    for i in range(16):
        x = 520 + i * 14
        p.linea((x, 420 + i * 18), (x + 70, 600 + i * 10), h=LAPIZ, c=0xFF8A8A90, g=3, combar=0.2)
    for i in range(10):
        x = 960 + i * 16
        p.linea((x, 560 + i * 12), (x + 50, 700 + i * 6), h=LAPIZ, c=0xFF8A8A90, g=3, combar=0.2)
    for x, y, e in [(360, 230, 1.0), (450, 190, 0.8), (520, 250, 0.7)]:
        p.trazo(_densa([(x - 30 * e, y), (x, y + 12 * e), (x + 30 * e, y)], 3, combar=-2), g=3)
    p.texto("La sierra desde el insti", 80, 1070, alto=34, c=GRIS, g=2.8)
    return [p.trazos]


def finde() -> list[list[dict]]:
    p = Hoja()
    p.texto("Para el finde", 80, 160, alto=56, g=4.2)
    for i, (t, hecho) in enumerate([("Ejercicios de mates, del 1 al 8", True), ("Resumen de Historia", True), ("El informe del laboratorio", False), ("Entrenar el sábado", False), ("Repasar a Newton", False)]):
        y = 300 + i * 120
        p.rect(90, y - 40, 136, y + 6, g=3.2)
        p.texto(t, 170, y, alto=34)
        if hecho:
            p.tic(96, y - 14)
    p.subraya(84, 700, 948, g=28)
    p.texto("¡Examen de Física el martes!", 90, 960, alto=36, c=ROJO)
    return [p.trazos]


def main() -> None:
    salida = sys.argv[1] if len(sys.argv) > 1 else "ejemplo.json"
    carpetas = [
        dict(id="fisica", nombre="Física", color=0xFF8FB4FF, tipo="asignatura"),
        dict(id="mates", nombre="Matemáticas", color=0xFFB5CF8E, tipo="asignatura"),
        dict(id="historia", nombre="Historia", color=0xFFF2A97F, tipo="asignatura"),
        dict(id="quimica", nombre="Química", color=0xFFCDB4F5, tipo="asignatura"),
        dict(id="bocetos", nombre="Bocetos", color=0xFFE9C46A, tipo="personal"),
        dict(id="ideas", nombre="Ideas", color=0xFF6FD3D3, tipo="personal"),
    ]
    notas = [
        dict(id="newton", titulo="Leyes de Newton", carpeta="fisica", favorita=True, hace=12, fondo="rayas", paginas=newton()),
        dict(id="derivadas", titulo="Derivadas", carpeta="mates", hace=95, fondo="cuadros", paginas=derivadas()),
        dict(id="revolucion", titulo="Revolución Francesa", carpeta="historia", hace=60 * 20, fondo="rayas", paginas=revolucion()),
        dict(id="enlaces", titulo="Enlace químico", carpeta="quimica", hace=60 * 26, fondo="puntos", paginas=enlaces()),
        dict(id="sierra", titulo="La sierra", carpeta="bocetos", favorita=True, hace=60 * 50, fondo="liso", horizontal=True, paginas=boceto()),
        dict(id="finde", titulo="Para el finde", carpeta="ideas", hace=60 * 70, fondo="rayas", paginas=finde()),
    ]
    with open(salida, "w", encoding="utf-8") as f:
        json.dump(dict(carpetas=carpetas, notas=notas), f, ensure_ascii=False, separators=(",", ":"))
    print(salida, sum(len(pg) for n in notas for pg in n["paginas"]), "trazos")


if __name__ == "__main__":
    main()
