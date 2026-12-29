#!/usr/bin/env python3
"""Desenha todas as texturas do TerraCore.

Uso, a partir da raiz do projeto (veja tools/requirements.txt):

    python tools/generate_assets.py                    grava os PNG em src/main/resources
    python tools/generate_assets.py --check            só confere se os arquivos estão atualizados
    python tools/generate_assets.py --sheet folha.png  grava também uma folha de contato ampliada

Regras do estilo:

* Toda cor sai de uma rampa de RAMPS, do tom 0 (contorno) ao 4 (brilho). É o que mantém o conjunto coerente.
* A luz vem de cima e da esquerda.
* Blocos e armaduras são materiais procedurais: tijolo, tábua, chapa, pano, pelo. Sprites pequenos são grades de
  caracteres, em que cada letra aponta para um tom de uma rampa.
* O acaso de cada textura nasce do nome dela, então rodar de novo não muda nada.
"""

from __future__ import annotations

import argparse
import json
import math
import sys
import zlib
from pathlib import Path
from random import Random
from typing import Callable

try:
    from PIL import Image
except ModuleNotFoundError:
    sys.exit("O Pillow não está instalado. Rode: python -m pip install -r tools/requirements.txt")

ROOT = Path(__file__).resolve().parent.parent
TEXTURES = ROOT / "src/main/resources/assets/terracore/textures"

Color = tuple[int, int, int, int]
CLEAR: Color = (0, 0, 0, 0)

RAMPS: dict[str, tuple[str, str, str, str, str]] = {
    # Metais e pedra
    "iron": ("2a2e33", "4a5058", "6c747d", "99a1a9", "d3d9de"),
    "suit": ("23272e", "3c434c", "555e69", "707a86", "a4afba"),
    "copper": ("5a2a16", "8a4424", "b5592f", "d98c5f", "f5c39f"),
    "stone": ("34343a", "55555b", "747479", "97979a", "c0c0c0"),
    "grit": ("6d6b66", "8b8983", "a5a39c", "bfbdb5", "dad8d0"),
    "charcoal": ("17181b", "2a2c30", "43464b", "5f6369", "8a8f95"),
    "brick": ("5c2a20", "7c3b2e", "984a3b", "ae5e4c", "c98570"),
    "mortar": ("4d4440", "6e625b", "8d8078", "a89b91", "c4b8ad"),
    # Madeira, terra e couro
    "wood": ("3b2411", "5e3f20", "82592f", "a5763f", "c99f60"),
    "darkwood": ("22150a", "38240f", "4f3419", "6a4825", "8a6535"),
    "soil": ("22150c", "3b2515", "563a20", "745331", "9a7748"),
    "leather": ("3a2112", "5f3a1d", "87552b", "a97440", "d3a56a"),
    # Tecidos e pelos
    "fur": ("4a2a14", "6d4424", "8c5c34", "a9774a", "cda06e"),
    "fleece": ("9b8f7a", "bfb49c", "dcd2bb", "f0e9d8", "fffaf0"),
    "linen": ("86733f", "ae9a62", "cfbd8a", "e4d7b0", "f7efd6"),
    "canvas": ("6e5f36", "97854f", "bba76f", "d3c290", "eadfb8"),
    "paper": ("a58c5b", "cdb988", "e7d9b0", "f5edd0", "fffdf0"),
    # Plantas
    "leaf": ("1f4a22", "2f6a2c", "4a8c3a", "72b452", "a9dc7c"),
    "herb": ("4c4a20", "6e6a35", "938d4c", "b5ad68", "d6cf92"),
    "bramble": ("35201a", "56392a", "7a5b34", "96744a", "b8966a"),
    "berry": ("6d0c24", "a01a40", "d63a5e", "f3718a", "ffc6d0"),
    "gold": ("8f5a10", "c97a1c", "eda52f", "ffcf62", "fff0b0"),
    "petal": ("7a4fa0", "a77ccf", "cba6ea", "e6d3fa", "fbf5ff"),
    "blossom": ("8e3560", "c65a8a", "ec8fb4", "fbc0d6", "fff0f6"),
    "maple": ("6e240c", "a83c12", "d9621c", "f2963a", "ffd07a"),
    "mold": ("39331d", "5a5030", "7c6f3a", "9aa04e", "c2cc7e"),
    # Líquidos, gelo, vidro e fogo
    "water": ("0f2a48", "1f5596", "2b78cc", "3f97ea", "c4e6ff"),
    "ice": ("4f83b8", "82b4e2", "aed6f6", "d6edfd", "ffffff"),
    "glass": ("4c6f85", "7ea5bb", "b2d0df", "e0eff6", "ffffff"),
    "oil": ("5e4310", "8a6617", "b58a22", "dcb347", "f9e59a"),
    "fire": ("8f230c", "d8461a", "f58a1f", "ffc440", "fff5bd"),
    "ember": ("1b0f0c", "4a1a0e", "9c3212", "e56a1c", "ffb23e"),
    # Corpo e efeitos
    "blood": ("6d0c14", "a31621", "d8323c", "f56a6a", "ffc0c0"),
    "bone": ("8f8468", "b8ab8a", "d8cdb4", "f3ecd6", "fffdf2"),
    "salt": ("8f8d98", "b4b1b8", "d3d0d4", "eae8ea", "ffffff"),
    "frost": ("16305c", "2b508e", "3d6fb4", "6fa8d8", "dff1ff"),
    "sick": ("2f4640", "5d7f73", "8fb7a8", "b4d6c8", "e2f5ec"),
    "bile": ("39431a", "667427", "8fa043", "c2d272", "e6f0a8"),
    "smoke": ("2e2e30", "4c4c4f", "6b6b6e", "9a9a9c", "cfcfd0"),
    "charge": ("3d2a68", "6b4fa0", "9a80d0", "cdb8ff", "ffffff"),
    "screen": ("10201f", "1f3b38", "2f7d6c", "4fd0ac", "c8fff0"),
}


def rgb(ramp: str, tone: float) -> Color:
    """Cor de um tom da rampa. Tons quebrados são misturas, em passos de meio tom."""
    tone = min(4.0, max(0.0, round(tone * 2) / 2))
    low = int(tone)
    high = min(4, low + 1)
    first, second = (bytes.fromhex(RAMPS[ramp][index]) for index in (low, high))
    part = tone - low
    red, green, blue = (round(a + (b - a) * part) for a, b in zip(first, second))
    return red, green, blue, 255


class Texture:
    """Uma imagem com as ferramentas de desenho. O gerador de números depende só do nome."""

    def __init__(self, name: str, width: int = 16, height: int = 16) -> None:
        self.name = name
        self.image = Image.new("RGBA", (width, height), CLEAR)
        self.pixels = self.image.load()
        self.random = Random(zlib.crc32(name.encode()))

    @property
    def width(self) -> int:
        return self.image.width

    @property
    def height(self) -> int:
        return self.image.height

    def put(self, x: int, y: int, ramp: str, tone: float) -> None:
        if 0 <= x < self.width and 0 <= y < self.height:
            self.pixels[x, y] = rgb(ramp, tone)

    def opaque(self, x: int, y: int) -> bool:
        return 0 <= x < self.width and 0 <= y < self.height and self.pixels[x, y][3] > 0

    def clear(self, x0: int, y0: int, x1: int, y1: int) -> None:
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.pixels[x, y] = CLEAR

    def fill(self, x0: int, y0: int, x1: int, y1: int, ramp: str, tone: float | Callable[[int, int], float]) -> None:
        """Pinta de (x0, y0) até antes de (x1, y1)."""
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, ramp, tone(x, y) if callable(tone) else tone)

    def noise(self, amount: float) -> float:
        return self.random.uniform(-amount, amount)

    def patches(self, cell: int) -> Callable[[int, int], float]:
        """Ruído suave de -1 a 1 que se repete nas bordas, para manchas maiores que um pixel."""
        columns, rows = max(1, self.width // cell), max(1, self.height // cell)
        lattice = [[self.random.uniform(-1, 1) for _ in range(columns)] for _ in range(rows)]

        def sample(x: int, y: int) -> float:
            fx, fy = x / cell, y / cell
            ix, iy = math.floor(fx), math.floor(fy)
            sx, sy = (part * part * (3 - 2 * part) for part in (fx - ix, fy - iy))
            top = lattice[iy % rows][ix % columns] * (1 - sx) + lattice[iy % rows][(ix + 1) % columns] * sx
            bottom = lattice[(iy + 1) % rows][ix % columns] * (1 - sx) + lattice[(iy + 1) % rows][(ix + 1) % columns] * sx
            return top * (1 - sy) + bottom * sy

        return sample

    # Materiais

    def bricks(self, x0: int, y0: int, x1: int, y1: int, ramp: str = "brick", mortar: tuple[str, float] = ("mortar", 1.5),
               width: int = 8, height: int = 4) -> None:
        tones: dict[tuple[int, int], float] = {}
        for y in range(y0, y1):
            row = y // height
            for x in range(x0, x1):
                shifted = (x + (width // 2 if row % 2 else 0)) % self.width
                column = shifted // width
                if y % height == height - 1 or shifted % width == width - 1:
                    self.put(x, y, mortar[0], mortar[1] + self.noise(0.4))
                    continue
                tone = tones.setdefault((row, column), 2 + self.noise(0.6))
                light = 0.6 if y % height == 0 else -0.5 if y % height == height - 2 else 0
                self.put(x, y, ramp, tone + light + self.noise(0.35))

    def planks(self, x0: int, y0: int, x1: int, y1: int, ramp: str = "wood", size: int = 4, vertical: bool = True, tone: float = 2.4) -> None:
        streaks: dict[tuple[int, int], float] = {}
        tones: dict[int, float] = {}
        for y in range(y0, y1):
            for x in range(x0, x1):
                across, along = (x, y) if vertical else (y, x)
                board, inner = divmod(across, size)
                if inner == size - 1:
                    self.put(x, y, ramp, 0.5 + self.noise(0.3))
                    continue
                base = tones.setdefault(board, tone + self.noise(0.4))
                streak = streaks.setdefault((across, along // 5), self.noise(0.6))
                self.put(x, y, ramp, base + streak + (0.5 if inner == 0 else 0) + self.noise(0.2))

    def metal(self, x0: int, y0: int, x1: int, y1: int, ramp: str = "iron", tone: float = 2.0) -> None:
        """Chapa escovada, com a borda chanfrada."""
        cloud = self.patches(8)
        span = max(1, y1 - y0 - 1)
        for y in range(y0, y1):
            for x in range(x0, x1):
                light = 0.4 - 0.8 * (y - y0) / span
                if y == y0 or x == x0:
                    light += 0.9
                elif y == y1 - 1 or x == x1 - 1:
                    light -= 0.9
                self.put(x, y, ramp, tone + light + cloud(x, y) * 0.4 + self.noise(0.2))

    def cobble(self, x0: int, y0: int, x1: int, y1: int, ramp: str = "stone", stones: int = 9) -> None:
        """Pedras irregulares, pelo ponto mais próximo, repetindo nas bordas."""
        centers = [(self.random.uniform(0, self.width), self.random.uniform(0, self.height), self.noise(0.7)) for _ in range(stones)]
        for y in range(y0, y1):
            for x in range(x0, x1):
                near = sorted((math.hypot(self._wrap(x - cx, self.width), self._wrap(y - cy, self.height)), tone,
                               self._wrap(x - cx, self.width) + self._wrap(y - cy, self.height)) for cx, cy, tone in centers)
                if near[1][0] - near[0][0] < 0.9:
                    self.put(x, y, ramp, 0.5 + self.noise(0.3))
                else:
                    self.put(x, y, ramp, 2.2 + near[0][1] - near[0][2] * 0.18 + self.noise(0.3))

    @staticmethod
    def _wrap(delta: float, size: int) -> float:
        return (delta + size / 2) % size - size / 2

    def cloth(self, x0: int, y0: int, x1: int, y1: int, ramp: str, tone: float = 2.6, fold: float = 0.0) -> None:
        """Trama fina; fold desenha pregas verticais."""
        cloud = self.patches(4)
        for y in range(y0, y1):
            for x in range(x0, x1):
                weave = 0.25 if (x + y) % 2 else -0.15
                self.put(x, y, ramp, tone + weave + cloud(x, y) * 0.4 + fold * math.sin(x * math.pi / 4) + self.noise(0.15))

    def hair(self, x0: int, y0: int, x1: int, y1: int, ramp: str = "fur", tone: float = 2.2) -> None:
        """Pelo: tufos curtos que descem."""
        tufts: dict[tuple[int, int], float] = {}
        for y in range(y0, y1):
            for x in range(x0, x1):
                key = x, (y + x * 2) // 3
                tuft = tufts.setdefault(key, self.noise(0.9))
                self.put(x, y, ramp, tone + tuft - 0.3 * ((y + x * 2) % 3 - 1))

    # Detalhes

    def frame(self, x0: int, y0: int, x1: int, y1: int, ramp: str, tone: float = 2.0) -> None:
        """Moldura de um pixel, clara em cima e à esquerda."""
        for x in range(x0, x1):
            self.put(x, y0, ramp, tone + 0.9 + self.noise(0.2))
            self.put(x, y1 - 1, ramp, tone - 0.9 + self.noise(0.2))
        for y in range(y0 + 1, y1 - 1):
            self.put(x0, y, ramp, tone + 0.5 + self.noise(0.2))
            self.put(x1 - 1, y, ramp, tone - 0.5 + self.noise(0.2))

    def band(self, y: int, ramp: str, x0: int = 0, x1: int | None = None, rivets: int = 0) -> None:
        """Cinta horizontal de dois pixels, com rebites opcionais."""
        end = self.width if x1 is None else x1
        for x in range(x0, end):
            self.put(x, y, ramp, 3 + self.noise(0.3))
            self.put(x, y + 1, ramp, 1.5 + self.noise(0.3))
            if rivets and (x - x0) % rivets == rivets // 2:
                self.put(x, y, ramp, 4)

    def rivet(self, x: int, y: int, ramp: str = "iron") -> None:
        self.put(x, y, ramp, 4)
        self.put(x + 1, y + 1, ramp, 0.5)

    def disc(self, cx: float, cy: float, radius: float, ramp: str, tone: float = 2.4, bulge: float = 0.35) -> None:
        """Círculo com volume: mais claro no alto, à esquerda."""
        for y in range(self.height):
            for x in range(self.width):
                dx, dy = x - cx, y - cy
                if math.hypot(dx, dy) <= radius:
                    self.put(x, y, ramp, tone - (dx + dy) * bulge)

    def outline(self, ramp: str, tone: float = 0) -> None:
        """Contorna o que já foi desenhado, por fora."""
        edge = [(x, y) for y in range(self.height) for x in range(self.width)
                if not self.opaque(x, y) and any(self.opaque(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
        for x, y in edge:
            self.put(x, y, ramp, tone)

    def flames(self, x0: int, y0: int, x1: int, y1: int) -> None:
        """Labaredas que sobem do chão de uma boca de forno, com o fundo escuro atrás."""
        height = y1 - y0
        tongues = [self.random.uniform(0.45, 1.0) if (x - x0) % 2 == 0 else self.random.uniform(0.2, 0.6) for x in range(x0, x1)]
        for x in range(x0, x1):
            top = tongues[x - x0] * height
            for y in range(y0, y1):
                rise = y1 - 1 - y
                if rise < top:
                    self.put(x, y, "fire", 4 - 3.6 * rise / max(1.0, top) + self.noise(0.3))
                else:
                    self.put(x, y, "ember", 0.4 + self.noise(0.4))

    def coals(self, x0: int, y0: int, x1: int, y1: int, heat: float) -> None:
        """Carvão: preto quando heat é 0 e em brasa viva quando é 1."""
        cloud = self.patches(4)
        for y in range(y0, y1):
            for x in range(x0, x1):
                glow = cloud(x, y) + self.noise(0.55)
                if heat > 0 and glow > 0.5 - heat:
                    self.put(x, y, "ember" if glow < 0.45 else "fire", 2.4 + glow * 1.6 * heat)
                else:
                    self.put(x, y, "charcoal", 0.9 + glow * 1.1)

    def grid(self, key: str, rows: str, dx: int = 0, dy: int = 0) -> None:
        """Desenha uma grade. key liga letras a tons ("a=leaf0 b=leaf2"); pontos são transparentes."""
        tones = {}
        for entry in key.split():
            letter, tone = entry.split("=")
            tones[letter] = rgb(tone[:-1], int(tone[-1]))
        for y, row in enumerate(rows.split()):
            for x, letter in enumerate(row):
                if letter != "." and 0 <= x + dx < self.width and 0 <= y + dy < self.height:
                    self.pixels[x + dx, y + dy] = tones[letter]

    def fade(self, x: int, y: int, alpha: int) -> None:
        red, green, blue, _ = self.pixels[x, y]
        self.pixels[x, y] = red, green, blue, alpha


Painter = Callable[[Texture], None]
JOBS: dict[str, tuple[int, int, Painter]] = {}
METADATA: dict[str, dict] = {}


def texture(name: str, width: int = 16, height: int = 16) -> Callable[[Painter], Painter]:
    """Registra a função que pinta uma textura."""

    def register(painter: Painter) -> Painter:
        if name in JOBS:
            raise ValueError(f"textura repetida: {name}")
        JOBS[name] = width, height, painter
        return painter

    return register


def sprite(name: str, key: str, rows: str, size: int = 16) -> None:
    lines = rows.split()
    if len(lines) != size or any(len(line) != size for line in lines):
        raise ValueError(f"{name}: a grade deve ter {size}x{size}, e tem {[len(line) for line in lines]}")
    texture(name, size, size)(lambda t: t.grid(key, rows))


# ---------------------------------------------------------------------------------------------------------------------
# Blocos
# ---------------------------------------------------------------------------------------------------------------------

def block(name: str, height: int = 16) -> Callable[[Painter], Painter]:
    return texture("block/" + name, 16, height)


def arch(t: Texture, x0: int, y0: int, x1: int, y1: int, ramp: str, tone: float) -> None:
    """Batente claro em volta de uma boca, com os cantos de cima arredondados."""
    t.fill(x0 - 1, y0 - 1, x1 + 1, y1, ramp, lambda x, y: tone + (0.6 if y == y0 - 1 else 0) + (-0.5 if x == x1 else 0) + t.noise(0.3))
    t.fill(x0, y0, x1, y1, "ember", lambda x, y: 0.3 + t.noise(0.3))


def oven_front(mouth: Callable[[Texture], None]) -> Painter:
    def paint(t: Texture) -> None:
        t.bricks(0, 0, 16, 16)
        arch(t, 4, 6, 12, 14, "brick", 3)
        mouth(t)
        for x in (4, 11):
            t.put(x, 6, "brick", 2.5)
        t.fill(3, 14, 13, 15, "stone", lambda x, y: 2.6 + t.noise(0.4))

    return paint


def oven_soot(t: Texture) -> None:
    t.fill(5, 12, 11, 14, "charcoal", lambda x, y: 0.8 + t.noise(0.6))


def oven_glow(t: Texture) -> None:
    t.fill(5, 7, 11, 11, "ember", lambda x, y: 0.4 + (y - 7) * 0.25 + t.noise(0.3))
    t.coals(4, 11, 12, 14, 0.75)


block("brick_oven_bottom")(lambda t: t.bricks(0, 0, 16, 16, mortar=("mortar", 0.5)))
block("brick_oven_side")(lambda t: t.bricks(0, 0, 16, 16))
block("brick_oven_front")(oven_front(oven_soot))
block("brick_oven_front_warm")(oven_front(oven_glow))
block("brick_oven_front_on")(oven_front(lambda t: t.flames(4, 6, 12, 14)))


@block("brick_oven_top")
def brick_oven_top(t: Texture) -> None:
    t.bricks(0, 0, 16, 16)
    t.frame(0, 0, 16, 16, "brick", 2.6)
    t.fill(5, 5, 11, 11, "stone", lambda x, y: 2.6 + t.noise(0.4))
    t.fill(6, 6, 10, 10, "charcoal", lambda x, y: 0.6 + (x + y - 12) * 0.12 + t.noise(0.2))


@block("forge_bottom")
def forge_bottom(t: Texture) -> None:
    t.bricks(0, 0, 16, 16, mortar=("mortar", 0.5))


def iron_rim(t: Texture) -> None:
    """Chapa de ferro que cobre o alto da forja."""
    t.fill(0, 0, 16, 1, "iron", lambda x, y: 3.2 + t.noise(0.3))
    t.fill(0, 1, 16, 2, "iron", lambda x, y: 1.6 + t.noise(0.3))
    for x in (2, 13):
        t.put(x, 0, "iron", 4)


@block("forge_side")
def forge_side(t: Texture) -> None:
    t.bricks(0, 0, 16, 16)
    iron_rim(t)


def forge_front(heat: float) -> Painter:
    def paint(t: Texture) -> None:
        t.bricks(0, 0, 16, 16)
        iron_rim(t)
        arch(t, 4, 6, 12, 12, "iron", 2)
        t.fill(4, 6, 12, 8, "ember", lambda x, y: 0.3 + heat * 1.6 + t.noise(0.3))
        t.coals(4, 8, 12, 12, heat)
        t.fill(3, 12, 13, 13, "iron", lambda x, y: 2.8 + t.noise(0.3))
        for x in (4, 11):
            t.put(x, 6, "iron", 1.5)

    return paint


def forge_top(heat: float) -> Painter:
    def paint(t: Texture) -> None:
        t.metal(0, 0, 16, 16)
        t.fill(2, 2, 14, 14, "iron", 0)
        t.coals(3, 3, 13, 13, heat)
        for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
            t.rivet(x, y)

    return paint


block("forge_front")(forge_front(0))
block("forge_front_on")(forge_front(0.9))
block("forge_top")(forge_top(0))
block("forge_top_on")(forge_top(0.95))


@block("heat_pipe")
def heat_pipe(t: Texture) -> None:
    """O modelo recorta o meio da textura nos dois sentidos, por isso o brilho é uma cruz."""
    cloud = t.patches(4)

    def tone(x: int, y: int) -> float:
        nearest = min(abs(x - 7.5), abs(y - 7.5))
        return 3.4 - nearest * 0.75 + cloud(x, y) * 0.3 + t.noise(0.2)

    t.fill(0, 0, 16, 16, "copper", tone)
    for edge in (4, 11):
        t.fill(edge, 0, edge + 1, 16, "copper", lambda x, y: 0.8 + t.noise(0.3))
        t.fill(0, edge, 16, edge + 1, "copper", lambda x, y: 0.8 + t.noise(0.3))
    for x, y in ((5, 5), (10, 5), (5, 10), (10, 10)):
        t.put(x, y, "iron", 3.5)


# Caixa de gelo: tábuas claras com cantoneiras de ferro.

@block("icebox_bottom")
def icebox_bottom(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "darkwood", vertical=False)
    t.frame(0, 0, 16, 16, "darkwood", 1.4)


@block("icebox_side")
def icebox_side(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "wood", vertical=False, tone=2.8)
    t.frame(0, 0, 16, 16, "darkwood", 2.4)
    t.fill(1, 5, 15, 6, "darkwood", lambda x, y: 0.8 + t.noise(0.2))
    t.fill(6, 4, 10, 7, "iron", lambda x, y: 3.4 - (y - 4) * 0.8 + t.noise(0.2))
    t.put(7, 6, "charcoal", 0)
    t.put(8, 6, "charcoal", 0)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        t.fill(x, y, x + 2, y + 2, "iron", lambda px, py: 2.8 - (px - x + py - y) * 0.6)


@block("icebox_side_cryogenic")
def icebox_side_cryogenic(t: Texture) -> None:
    """A mesma caixa, com o núcleo em um visor de ferro e geada nas tábuas."""
    icebox_side(t)
    t.fill(4, 7, 12, 14, "iron", lambda x, y: 2.8 - (x - 4 + y - 7) * 0.12 + t.noise(0.2))
    t.fill(5, 8, 11, 13, "frost", lambda x, y: 0.6 + t.noise(0.3))
    for x, y, tone in ((7, 8, 1), (8, 8, 1), (6, 9, 1), (7, 9, 3), (8, 9, 2), (9, 9, 1), (6, 10, 2), (7, 10, 4), (8, 10, 3), (9, 10, 1),
                       (6, 11, 1), (7, 11, 2), (8, 11, 2), (9, 11, 0), (7, 12, 1), (8, 12, 0)):
        t.put(x, y, "ice", tone)
    for x, y in ((3, 2), (4, 2), (11, 3), (12, 3), (2, 8), (2, 9), (13, 10), (3, 12), (12, 7)):
        t.put(x, y, "ice", 3)


def icebox_top(cold: bool) -> Painter:
    def paint(t: Texture) -> None:
        t.planks(0, 0, 16, 16, "wood", vertical=False, tone=2.8)
        t.frame(0, 0, 16, 16, "darkwood", 2.4)
        t.fill(3, 3, 13, 13, "darkwood", 0.6)
        if cold:
            cloud = t.patches(4)
            t.fill(4, 4, 12, 12, "ice", lambda x, y: 1.9 + cloud(x, y) * 0.9 + (0.8 if (x - y) % 7 == 0 else 0) + t.noise(0.2))
            for x, y in ((5, 5), (6, 5), (5, 6), (10, 9)):
                t.put(x, y, "ice", 4)
        else:
            t.fill(4, 4, 12, 12, "darkwood", lambda x, y: 1.2 + (x + y - 8) * 0.06 + t.noise(0.3))

    return paint


block("icebox_top")(icebox_top(False))
block("icebox_top_cold")(icebox_top(True))


# Defumador aprimorado: pedra embaixo, cobre em cima, carnes penduradas na frente.

def smoker_body(t: Texture) -> None:
    t.bricks(0, 0, 16, 16, "stone", ("charcoal", 1.2))
    t.band(0, "copper", rivets=4)


block("improved_smoker_bottom")(lambda t: t.bricks(0, 0, 16, 16, "stone", ("charcoal", 0.8)))
block("improved_smoker_side")(smoker_body)


def smoker_front(lit: bool) -> Painter:
    def paint(t: Texture) -> None:
        smoker_body(t)
        t.fill(2, 3, 14, 9, "ember", lambda x, y: (0.5 if lit else 0.2) + t.noise(0.3))
        t.fill(2, 3, 14, 4, "iron", lambda x, y: 2.4 + t.noise(0.3))
        for x in (3, 6, 9, 12):
            t.put(x, 4, "bone", 2)
            for y in range(5, 8):
                t.put(x, y, "blood", 2.2 - (y - 5) * 0.5)
                t.put(x - 1 if x > 9 else x + 1, y, "brick", 1.6 - (y - 5) * 0.4)
        t.fill(2, 9, 14, 10, "copper", lambda x, y: 2.8 + t.noise(0.3))
        if lit:
            t.flames(3, 11, 13, 15)
        else:
            t.fill(3, 11, 13, 15, "ember", lambda x, y: 0.2 + t.noise(0.2))
            t.fill(4, 13, 12, 15, "darkwood", lambda x, y: 1.6 + (y == 13) * 0.8 + t.noise(0.5))

    return paint


block("improved_smoker_front")(smoker_front(False))
block("improved_smoker_front_on")(smoker_front(True))


@block("improved_smoker_top")
def improved_smoker_top(t: Texture) -> None:
    t.bricks(0, 0, 16, 16, "stone", ("charcoal", 1.2))
    t.frame(0, 0, 16, 16, "copper", 2.6)
    t.frame(3, 3, 13, 13, "copper", 2.2)
    t.fill(4, 4, 12, 12, "charcoal", lambda x, y: 0.3 + t.noise(0.2))
    for x in (5, 7, 9, 11):
        t.fill(x - 1, 4, x, 12, "iron", lambda px, py: 2.2 - (py - 4) * 0.12 + t.noise(0.2))


def condenser(charged: bool) -> Painter:
    """Para-raios: o modelo usa (0,0)-(4,4) na ponta e (0,4)-(2,16) na haste."""

    def paint(t: Texture) -> None:
        cloud = t.patches(4)
        tone = 3.2 if charged else 2.0
        t.fill(0, 0, 16, 16, "copper", lambda x, y: tone + cloud(x, y) * 0.4 + t.noise(0.25))
        t.fill(0, 0, 4, 4, "charge", lambda x, y: (2.4 if charged else 0.8) - (x + y - 3) * 0.2)
        t.fill(1, 1, 3, 3, "charge", 4 if charged else 0)
        t.fill(0, 4, 1, 16, "copper", lambda x, y: tone + 0.7 + t.noise(0.2))
        t.fill(1, 4, 2, 16, "copper", lambda x, y: tone - 0.8 + t.noise(0.2))
        for y in range(5, 16, 3):
            t.put(0, y, "charge", 3.2 if charged else 1.4)
            t.put(1, y, "charge", 2.6 if charged else 0.8)

    return paint


block("lightning_condenser")(condenser(False))
block("lightning_condenser_charged")(condenser(True))


@block("oil_cauldron_content")
def oil_cauldron_content(t: Texture) -> None:
    cloud, swirl = t.patches(8), t.patches(4)
    t.fill(0, 0, 16, 16, "oil", lambda x, y: 1.6 + cloud(x, y) * 0.9 + 0.6 * math.sin((x + y) * math.pi / 4 + swirl(x, y) * 2) + t.noise(0.1))


# Tenda: lona com costuras.

@block("portable_tent_wall")
def portable_tent_wall(t: Texture) -> None:
    t.cloth(0, 0, 16, 16, "canvas", 2.6, fold=0.5)
    t.fill(0, 14, 16, 16, "canvas", lambda x, y: 1.2 - (y - 14) * 0.6 + t.noise(0.2))
    for x in range(1, 16, 3):
        t.put(x, 13, "leather", 1.5)


@block("portable_tent_roof")
def portable_tent_roof(t: Texture) -> None:
    t.cloth(0, 0, 16, 16, "canvas", 3.0)
    for y in (0, 8):
        t.fill(0, y, 16, y + 1, "canvas", lambda x, _: 1.4 + t.noise(0.2))
        for x in range(1, 16, 4):
            t.put(x, y + 1, "leather", 1.5)


@block("portable_tent_door")
def portable_tent_door(t: Texture) -> None:
    t.cloth(0, 0, 16, 16, "canvas", 3.0, fold=0.3)
    t.fill(7, 0, 9, 16, "canvas", lambda x, y: 1.0 + (x - 7) * 0.8 + t.noise(0.2))
    for y in range(2, 15, 4):
        t.put(6, y, "leather", 2.5)
        t.put(7, y, "leather", 1)
        t.put(8, y, "leather", 1)
        t.put(9, y, "leather", 2)
    t.fill(0, 15, 16, 16, "canvas", lambda x, y: 1 + t.noise(0.2))


# Radiador: aletas entre dois coletores de cobre.

def radiator_side(hot: bool) -> Painter:
    def paint(t: Texture) -> None:
        for y in range(3, 13):
            for x in range(16):
                step = x % 3
                tone = (3.0, 2.0, 0.4)[step] - (y - 3) * 0.05 + t.noise(0.2)
                if hot:
                    t.put(x, y, "ember" if step == 2 else "fire", tone if step == 2 else tone - 1.1 + abs(y - 7.5) * -0.08)
                else:
                    t.put(x, y, "iron", tone)
        for y in (0, 13):
            t.fill(0, y, 16, y + 3, "copper", lambda x, py: (3.4, 2.4, 1.0)[py - y] + t.noise(0.25))
        for x in (2, 8, 13):
            t.put(x, 1, "copper", 4)
            t.put(x, 14, "copper", 4)

    return paint


block("radiator_side")(radiator_side(False))
block("radiator_side_on")(radiator_side(True))


@block("radiator_top")
def radiator_top(t: Texture) -> None:
    t.metal(0, 0, 16, 16, "iron", 1.6)
    for y in range(3, 13):
        for x in range(3, 13):
            t.put(x, y, "charcoal" if y % 2 else "iron", 0.3 if y % 2 else 2.6 + t.noise(0.3))
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        t.rivet(x, y, "copper")


@block("radiator_bottom")
def radiator_bottom(t: Texture) -> None:
    t.metal(0, 0, 16, 16, "iron", 1.6)
    t.frame(5, 5, 11, 11, "copper", 2.4)
    t.fill(6, 6, 10, 10, "charcoal", lambda x, y: 0.4 + t.noise(0.3))


block("reinforced_campfire_ring")(lambda t: t.cobble(0, 0, 16, 16))


# Barril de salga e barril térmico.

def barrel_staves(t: Texture, ramp: str) -> None:
    t.planks(0, 0, 16, 16, ramp, tone=2.4)


@block("salting_barrel_side")
def salting_barrel_side(t: Texture) -> None:
    barrel_staves(t, "wood")
    t.band(2, "iron", rivets=8)
    t.band(12, "iron", rivets=8)
    t.fill(5, 6, 11, 10, "salt", lambda x, y: 2.4 + (y == 6) - (y == 9) + t.noise(0.4))


@block("salting_barrel_bottom")
def salting_barrel_bottom(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "darkwood", tone=2.6)
    t.frame(0, 0, 16, 16, "wood", 1.6)


@block("salting_barrel_top")
def salting_barrel_top(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "wood", vertical=False)
    t.frame(0, 0, 16, 16, "wood", 2.2)
    t.frame(1, 1, 15, 15, "darkwood", 1.6)
    cloud = t.patches(4)
    t.fill(3, 3, 13, 13, "salt", lambda x, y: 2.6 + cloud(x, y) * 1.1 + t.noise(0.5))
    for row, (start, end) in enumerate(((6, 9), (5, 11), (5, 12), (6, 10))):
        t.fill(start, 6 + row, end, 7 + row, "blood", lambda x, y: 3.2 - row * 0.7 + t.noise(0.3))
    t.put(10, 8, "bone", 3)
    t.put(11, 7, "bone", 4)


@block("thermal_barrel_side")
def thermal_barrel_side(t: Texture) -> None:
    barrel_staves(t, "wood")
    t.fill(0, 4, 16, 12, "fleece", lambda x, y: 2.7 + (0.8 if (x + y * 3) % 5 == 0 else 0) - 0.5 * ((x * 2 + y) % 4 == 0) + t.noise(0.3))
    t.fill(0, 11, 16, 12, "fleece", lambda x, y: 0.6 + t.noise(0.3))
    t.band(2, "copper", rivets=8)
    t.band(12, "copper", rivets=8)


@block("thermal_barrel_bottom")
def thermal_barrel_bottom(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "darkwood", tone=2.8)
    t.frame(0, 0, 16, 16, "copper", 2.4)


@block("thermal_barrel_top")
def thermal_barrel_top(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "wood")
    t.frame(0, 0, 16, 16, "copper", 2.4)
    t.frame(1, 1, 15, 15, "fleece", 2.6)
    t.frame(2, 2, 14, 14, "darkwood", 1.4)
    t.fill(5, 7, 11, 9, "iron", lambda x, y: 3.4 - (y - 7) * 1.8 + t.noise(0.2))


# Barril de fermentação: madeira escura de vinho, aros de cobre e um respiro na tampa.

@block("fermentation_barrel_side")
def fermentation_barrel_side(t: Texture) -> None:
    barrel_staves(t, "darkwood")
    t.band(2, "copper", rivets=8)
    t.band(12, "copper", rivets=8)
    t.fill(6, 6, 10, 10, "wood", lambda x, y: 2.6 + t.noise(0.3))
    t.disc(7.5, 7.5, 1.2, "leather", 1.6)


@block("fermentation_barrel_bottom")
def fermentation_barrel_bottom(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "darkwood", tone=2.4)
    t.frame(0, 0, 16, 16, "copper", 2.0)


@block("fermentation_barrel_top")
def fermentation_barrel_top(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "darkwood", tone=2.8, vertical=False)
    t.frame(0, 0, 16, 16, "copper", 2.4)
    t.frame(1, 1, 15, 15, "darkwood", 1.4)
    t.disc(7.5, 7.5, 2.6, "leather", 2.4)
    t.disc(7.5, 7.5, 1.2, "glass", 2.6)


# Panela de ferro.

@block("iron_pot_side")
def iron_pot_side(t: Texture) -> None:
    """Ferro fundido: fosco e manchado de fuligem para baixo."""
    cloud = t.patches(4)
    t.fill(0, 0, 16, 16, "charcoal", lambda x, y: 2.9 - y * 0.08 + cloud(x, y) * 0.5 + t.noise(0.3))
    for x in range(16):
        t.put(x, 6, "iron", 2.6 + t.noise(0.3))
        t.put(x, 7, "charcoal", 1.2 + t.noise(0.2))


@block("iron_pot_rim")
def iron_pot_rim(t: Texture) -> None:
    t.metal(0, 0, 16, 16, "iron", 1.8)


@block("iron_pot_content")
def iron_pot_content(t: Texture) -> None:
    """Caldo com pedaços boiando."""
    cloud = t.patches(4)
    t.fill(0, 0, 16, 16, "maple", lambda x, y: 1.6 + cloud(x, y) * 0.6 + t.noise(0.25))
    for x, y, ramp in ((4, 5, "leaf"), (9, 4, "bone"), (7, 9, "maple"), (11, 10, "leaf"), (5, 11, "bone"), (10, 7, "gold")):
        t.put(x, y, ramp, 3)
        t.put(x + 1, y, ramp, 2.5)


# Saco de dormir.

@block("sleeping_bag")
def sleeping_bag(t: Texture) -> None:
    """Pano acolchoado: gomos com a costura funda entre eles."""
    cloud = t.patches(4)
    t.fill(0, 0, 16, 16, "maple", lambda x, y: (0.6 if y % 4 == 3 else 1.7 + 0.5 * (y % 4 == 0)) + cloud(x, y) * 0.3 + t.noise(0.15))
    t.fill(7, 0, 8, 16, "gold", lambda x, y: 3 if y % 2 else 1.6)


@block("sleeping_bag_lining")
def sleeping_bag_lining(t: Texture) -> None:
    t.hair(0, 0, 16, 16, "fleece", 2.6)
    t.frame(0, 0, 16, 16, "fleece", 2.0)


# Cocho de feno.

@block("hay_trough")
def hay_trough(t: Texture) -> None:
    t.planks(0, 0, 16, 16, "wood", vertical=False)
    t.frame(0, 0, 16, 16, "darkwood", 2.6)


@block("hay_trough_hay")
def hay_trough_hay(t: Texture) -> None:
    clump = t.patches(4)
    t.fill(0, 0, 16, 16, "gold", lambda x, y: 1.6 + clump(x, y) * 0.5 + t.noise(0.6))
    for _ in range(26):
        x, y, slope = t.random.randrange(16), t.random.randrange(16), t.random.choice((-1, 0, 1))
        tone = t.random.choice((0.6, 2.8, 3.4))
        for step in range(4):
            t.put((x + step) % 16, (y + slope * step // 2) % 16, "gold", tone)


# Rebolo: o modelo da pedra de amolar usa recortes próprios de cada textura.

@block("sharpening_wheel_side")
def sharpening_wheel_side(t: Texture) -> None:
    cloud = t.patches(4)
    for y in range(16):
        for x in range(16):
            ring = math.hypot(x - 5.5, y - 5.5)
            t.put(x, y, "grit", 2.4 + 0.5 * math.sin(ring * 2.2) + cloud(x, y) * 0.5 + t.noise(0.35))
    t.frame(0, 0, 12, 12, "grit", 1.8)
    t.disc(5.5, 5.5, 2.3, "iron", 2.2)
    t.put(5, 5, "iron", 4)


@block("sharpening_wheel_round")
def sharpening_wheel_round(t: Texture) -> None:
    cloud = t.patches(4)
    t.fill(0, 0, 16, 16, "grit", lambda x, y: 2.6 - abs(x - 3.5) * 0.25 + cloud(x, y) * 0.5 + t.noise(0.45))
    for _ in range(9):
        x, y = t.random.randrange(1, 7), t.random.randrange(16)
        t.put(x, y, "grit", 0.5)
        t.put(x + 1, y, "grit", 0.8)


block("sharpening_wheel_pivot")(lambda t: (t.metal(0, 0, 16, 16, "iron", 1.8), t.metal(0, 0, 6, 6, "iron", 2.2),
                                           t.disc(2.5, 2.5, 1.2, "iron", 0.6), t.metal(6, 0, 10, 6, "iron", 1.6)))
block("sharpening_wheel_leg")(lambda t: t.planks(0, 0, 16, 16, "darkwood", tone=2.4))


# Caldeira a vapor.

def boiler_shell(t: Texture) -> None:
    t.metal(0, 0, 16, 16, "iron", 2.1)
    t.band(1, "copper", rivets=5)
    t.band(13, "copper", rivets=5)


@block("steam_boiler_side")
def steam_boiler_side(t: Texture) -> None:
    boiler_shell(t)
    t.fill(7, 3, 8, 13, "iron", lambda x, y: 0.6 + t.noise(0.2))
    t.fill(8, 3, 9, 13, "iron", lambda x, y: 3.2 + t.noise(0.2))
    for y in range(4, 13, 3):
        for x in (5, 10):
            t.put(x, y, "iron", 4)
            t.put(x, y + 1, "iron", 0.5)


block("steam_boiler_bottom")(lambda t: (t.metal(0, 0, 16, 16, "iron", 1.4), t.frame(3, 3, 13, 13, "iron", 1.8),
                                        [t.rivet(x, y) for x, y in ((1, 1), (13, 1), (1, 13), (13, 13))]))


def boiler_front(lit: bool) -> Painter:
    def paint(t: Texture) -> None:
        boiler_shell(t)
        t.disc(7.5, 3.5, 2.6, "copper", 2.4)
        t.disc(7.5, 3.5, 1.6, "paper", 3.4, 0.1)
        needle = ((8, 3), (9, 2)) if lit else ((7, 3), (6, 4))
        for x, y in needle:
            t.put(x, y, "blood", 2)
        t.frame(3, 7, 13, 13, "charcoal", 1.6)
        if lit:
            t.flames(4, 8, 12, 12)
        else:
            t.fill(4, 8, 12, 12, "ember", lambda x, y: 0.1 + t.noise(0.2))
        for x in (5, 7, 9, 11):
            t.fill(x - 1, 8, x, 12, "charcoal", lambda px, y: 1.8 + t.noise(0.3))

    return paint


block("steam_boiler_front")(boiler_front(False))
block("steam_boiler_front_on")(boiler_front(True))


@block("steam_boiler_top")
def steam_boiler_top(t: Texture) -> None:
    t.metal(0, 0, 16, 16, "iron", 2)
    t.disc(7.5, 7.5, 5.2, "copper", 2.4, 0.2)
    t.disc(7.5, 7.5, 3.7, "iron", 2.2, 0.2)
    t.disc(7.5, 7.5, 1.8, "charcoal", 1, 0.2)
    for x, y in ((1, 1), (13, 1), (1, 13), (13, 13)):
        t.rivet(x, y)


# Roda d'água: a mesma conta desenha a roda parada, congelada e os quadros da animação.

WHEEL_FRAMES = 4


def wheel_face(t: Texture, turn: float, frozen: bool, top: int = 0) -> None:
    """Oito raios com pás na ponta e um aro. turn é a fração de um oitavo de volta."""
    wood, bright = ("ice", 0.3) if frozen else ("wood", 0)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            radius = math.hypot(dx, dy)
            sector = (math.atan2(dy, dx) / (math.pi / 4) - turn) % 1
            across = min(sector, 1 - sector) * (math.pi / 4) * radius
            light = -(dx + dy) * 0.06
            if radius < 1.7:
                t.put(x, top + y, "iron", 2.4 + light * 4)
            elif 4.7 <= radius <= 5.9:
                t.put(x, top + y, wood, 2.6 + bright + light + t.noise(0.2))
            elif across < 0.62 and radius < 7.0:
                t.put(x, top + y, wood, 1.7 + bright + light + t.noise(0.2))
            elif 5.9 < radius < 7.8 and across < 1.3:
                t.put(x, top + y, wood, 3.2 + bright + light)


block("water_wheel_face")(lambda t: wheel_face(t, 0, False))
block("water_wheel_face_frozen")(lambda t: wheel_face(t, 0, True))
block("water_wheel_face_turning", 16 * WHEEL_FRAMES)(lambda t: [wheel_face(t, frame / WHEEL_FRAMES, False, frame * 16) for frame in range(WHEEL_FRAMES)])


def wheel_rim(t: Texture, shift: int, frozen: bool, top: int = 0) -> None:
    """Tábuas do aro. Um deslocamento de um pixel por quadro fecha o ciclo em quatro."""
    ramp = "ice" if frozen else "wood"
    grain = Random(zlib.crc32(b"rim"))
    speckle = [[grain.uniform(-0.35, 0.35) for _ in range(4)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
            inner = (x + shift) % 4
            t.put(x, top + y, ramp, (3.1, 2.4, 2.0, 0.5)[inner] + speckle[y][inner])


block("water_wheel_rim")(lambda t: wheel_rim(t, 0, False))
block("water_wheel_rim_frozen")(lambda t: wheel_rim(t, 0, True))
block("water_wheel_rim_turning", 16 * WHEEL_FRAMES)(lambda t: [wheel_rim(t, frame, False, frame * 16) for frame in range(WHEEL_FRAMES)])
block("water_wheel_axle")(lambda t: t.metal(0, 0, 16, 16, "iron", 1.8))
for animated in ("water_wheel_face_turning", "water_wheel_rim_turning"):
    METADATA["block/" + animated] = {"animation": {"frametime": 3}}


# Estação meteorológica: o painel fica no recorte (4,2)-(12,8), que é o que o modelo mostra.

def station_side(warning: bool) -> Painter:
    def paint(t: Texture) -> None:
        cloud = t.patches(4)
        t.fill(0, 0, 16, 16, "copper", lambda x, y: 2.3 + cloud(x, y) * 0.5 + t.noise(0.2))
        t.frame(4, 2, 12, 8, "copper", 2.4)
        t.fill(5, 3, 9, 7, "screen", lambda x, y: 0.5 + (2.2 if warning else 0) - (x + y - 8) * 0.12)
        trace = ((5, 6), (6, 5), (7, 4), (8, 3)) if warning else ((5, 5), (6, 5), (7, 4), (8, 5))
        for x, y in trace:
            t.put(x, y, "screen", 4 if warning else 2.5)
        t.put(10, 4, "blood" if warning else "charcoal", 3 if warning else 1)
        t.put(10, 6, "gold", 3 if warning else 1)

    return paint


block("weather_station_side")(station_side(False))
block("weather_station_side_on")(station_side(True))
block("weather_station_top")(lambda t: (t.metal(0, 0, 16, 16, "copper", 2.5), [t.rivet(x, y, "copper") for x, y in ((4, 4), (10, 4), (4, 10), (10, 10))]))

# Instrumentos ---------------------------------------------------------------------------------------------------------

block("weathervane")(lambda t: t.metal(0, 0, 16, 16, "copper", 2.3))


@texture("entity/weathervane", 32, 16)
def weathervane_arrow(t: Texture) -> None:
    """A textura da seta, com as caixas de WeathervaneRenderer. A cauda leva riscos, como penas."""
    t.metal(0, 0, 32, 16, "copper", 2.7)
    for y in range(4, 8, 2):
        t.fill(12, y, 20, y + 1, "copper", 1.2)
    t.fill(20, 2, 28, 6, "iron", lambda x, y: 2.6 + t.noise(0.4))


@texture("entity/cargo_sled", 112, 64)
def cargo_sled(t: Texture) -> None:
    """A textura do trenó, com as caixas de CargoSledRenderer."""
    t.metal(0, 0, 56, 27, "iron", 2.4)
    t.planks(0, 27, 16, 38, "darkwood", tone=2.6)
    t.planks(0, 32, 80, 57, "wood", size=4)
    t.planks(12, 27, 16, 37, "darkwood", tone=2.8)
    t.planks(58, 22, 92, 24, "darkwood", tone=3.0, vertical=False)
    t.planks(58, 0, 102, 18, "wood", vertical=False, tone=2.0)
    for x0, y0, x1, y1 in ((68, 0, 80, 10), (80, 0, 92, 10), (58, 10, 68, 18), (68, 10, 80, 18), (80, 10, 90, 18), (90, 10, 102, 18)):
        t.frame(x0, y0, x1, y1, "darkwood", 1.8)
    t.metal(58, 18, 64, 22, "iron", 2.8)


SEASON_ICONS = {
    # Flor, sol, folha e floco de neve
    "spring": ("blossom", "a=blossom1 b=blossom2 c=gold2 d=leaf2", """
        ..bb.b..
        .bbabbb.
        .babcab.
        ..bccb..
        .bbabbb.
        ..b.bbd.
        ...d.d..
        """),
    "summer": ("gold", "a=gold1 b=gold2 c=gold3", """
        ...a....
        .a.bb.a.
        ..bccb..
        .abccba.
        ..bccb..
        .a.bb.a.
        ....a...
        """),
    "autumn": ("maple", "a=maple0 b=maple1 c=maple2 d=maple3", """
        ...cc...
        .c.cc.c.
        .ccdacc.
        .cbdabc.
        ..cbac..
        ...ab...
        ....a...
        """),
    "winter": ("frost", "a=frost2 b=frost3", """
        ...ab...
        .b.ab.b.
        ..babb..
        .aabbaa.
        ..bbab..
        .b.ba.b.
        ...ba...
        """),
}


def calendar_sheet(t: Texture, binding: str) -> None:
    """Folha de papel presa por uma faixa colorida com dois furos."""
    t.fill(0, 0, 16, 16, "paper", lambda x, y: 3 + t.noise(0.3))
    t.frame(2, 1, 14, 15, "paper", 2.2)
    t.fill(2, 1, 14, 4, binding, lambda x, y: 2.4 - 0.5 * (y - 1) + t.noise(0.2))
    for x in (4, 11):
        t.put(x, 2, "iron", 4)
        t.put(x, 3, "iron", 1)


def calendar_page(season: str, part: int) -> Painter:
    """O desenho da estação e, embaixo, um ponto cheio para cada parte já alcançada dela."""

    def paint(t: Texture) -> None:
        binding, key, rows = SEASON_ICONS[season]
        calendar_sheet(t, binding)
        t.grid(key, rows, 4, 5)
        for index in range(3):
            x = 4 + index * 3
            t.fill(x, 12, x + 2, 14, binding if index <= part else "paper", 1.6 if index <= part else 1.4)

    return paint


@block("wall_calendar_page_0")
def calendar_blank(t: Texture) -> None:
    calendar_sheet(t, "leather")
    for y in (6, 8, 10, 12):
        t.fill(4, y, 12, y + 1, "paper", 1.6)


for month in range(12):
    block(f"wall_calendar_page_{month + 1}")(calendar_page(tuple(SEASON_ICONS)[month // 3], month % 3))
block("wall_calendar_side")(lambda t: t.fill(0, 0, 16, 16, "paper", lambda x, y: (2.4 if y % 2 else 1.6) + t.noise(0.3)))


@block("wall_thermometer")
def wall_thermometer(t: Texture) -> None:
    """Tábua com o tubo de vidro no meio (colunas 7 e 8) e as marcas da escala dos dois lados."""
    t.planks(0, 0, 16, 16, "wood", size=16, tone=2.6)
    t.frame(5, 1, 11, 15, "darkwood", 2.4)
    t.fill(7, 2, 9, 14, "glass", lambda x, y: 3 if x == 7 else 2)
    for y in range(3, 12, 2):
        t.put(6, y, "paper", 4 if y % 4 == 3 else 3)
        t.put(9, y, "paper", 4 if y % 4 == 3 else 3)
    for x, y in ((6, 12), (9, 12), (6, 13), (9, 13)):
        t.put(x, y, "copper", 3)


@block("wall_thermometer_fluid")
def wall_thermometer_fluid(t: Texture) -> None:
    """Cinco faixas de três pixels, do congelante ao quente. O modelo recorta a faixa da leitura."""
    for index, (ramp, tone) in enumerate((("frost", 2), ("water", 3), ("leaf", 2.5), ("gold", 2), ("blood", 2))):
        t.fill(index * 3, 0, index * 3 + 3, 16, ramp, lambda x, y: tone + (0.8 if x % 3 == 0 else 0))
    t.fill(15, 0, 16, 16, "blood", 2)


sprite("item/weathervane", "a=copper0 b=copper1 c=copper2 d=copper3 e=copper4", """
    ................
    ..........aa....
    aaaa......ada...
    aeedaaaaaaaeda..
    .adeedddddddeda.
    ..adcccccccccdca
    .accbbbbbbbbcca.
    acbbaaacbaaaca..
    aaaa..acba.aa...
    ......acba......
    ...aaaacbaaaa...
    ...aeddcbcccba..
    ...aaaacbaaaa...
    ......acba......
    ....aaacbaaa....
    ....aeddccba....
    """)
sprite("item/wall_calendar", "a=darkwood0 r=blood1 s=blood2 t=blood3 i=iron4 p=paper3 q=paper4 l=paper1 k=paper0 g=gold2 h=gold3 m=leaf2", """
    .......a........
    ......a.a.......
    .....a...a......
    ..aaaaaaaaaaaa..
    ..attittttitta..
    ..assississsra..
    ..arrrrrrrrrra..
    ..aqqqqggqqqpa..
    ..aqqghhhhgqpa..
    ..aqqghhhhgqpa..
    ..aqqqqggqqqpa..
    ..aqqqqqqqqppa..
    ..aqmmqmmqllpa..
    ..aqmmqmmqllka..
    ..appppppppkka..
    ..aaaaaaaaaaa...
    """)
sprite("item/wall_thermometer", "a=darkwood0 b=darkwood3 c=wood3 d=wood2 g=glass3 h=glass2 r=blood2 s=blood3 t=blood1 m=paper4 k=copper3", """
    .....aaaaaa.....
    ....abccccda....
    ....acaaaada....
    ....acaghada....
    ....amaghama....
    ....acaghada....
    ....acaghada....
    ....amasrama....
    ....acasrada....
    ....acasrada....
    ....amasrama....
    ....acasrada....
    ....aasrrtaa....
    ....kasrrtak....
    ....adattada....
    .....aaaaaa.....
    """)



# Plantas silvestres, do broto à planta madura.

HERB_KEY = "a=leaf1 b=leaf2 c=leaf4 d=petal1 e=petal2 f=gold3 g=petal3 h=petal4 k=leaf0"
BERRY_KEY = "a=leaf0 b=bramble1 c=leaf1 d=leaf2 e=leaf3 f=petal2 g=petal4 r=berry1 s=berry2 t=berry3 k=bramble2 m=bramble3"
MUSHROOM_KEY = "a=gold1 b=gold2 c=gold3 d=gold4 e=soil2 f=soil3 g=soil4"


def ground(rows: str) -> str:
    """Completa com linhas vazias em cima: as plantas crescem a partir da base."""
    lines = rows.split()
    return "\n".join(["." * 16] * (16 - len(lines)) + lines)


for stage, rows in enumerate((
        """
        .......b........
        .....c.b.c......
        ......akab......
        """,
        """
        .......c........
        .....c.a........
        ....c.ab..c.....
        .....a.bkab.....
        .....abkaaa.....
        ......ak.a......
        """,
        """
        .......e........
        .......d........
        ....ec.a...e....
        ....daab...d....
        ....a..cacabc...
        .....abkaakaa...
        ..cabc.ca.a.....
        ...abkaaaaa.....
        .....k.abcabc...
        ......aakaaa....
        ......ak.a......
        """,
        """
        ......ghg.......
        ......hfh.......
        ..ghg..d..ghg...
        ..hfh..a..hfh...
        ...d...aab.d....
        .ca.ab.ca..a....
        ..abkaaabka.....
        ....a.ca.ba.ca..
        ....abkaakaaa...
        ..caba.ca.a.....
        ...aakaaaab.....
        .....a.abccac...
        ......aakaaa....
        ......ak.a......
        """)):
    sprite(f"block/medicinal_herb_stage{stage}", HERB_KEY, ground(rows))

for stage, rows in enumerate((
        """
        ......m.........
        ......k...m.....
        ....k.k..k......
        .....bbk.b......
        .......bb.......
        """,
        """
        ........de......
        .......ddd......
        ....de.dc..de...
        ...ddd..k.ddd...
        ...dcc..dbccd...
        ......dddck.....
        .....cddbddc....
        .....ccbbcc.....
        """,
        """
        .........de.....
        .....de.ddd.....
        ....ddd.cfgd....
        ....cfgdddd.....
        ..deddd.ccd..de.
        .ddgfcdedcd.ddd.
        .dcdddedd.cgfd..
        ..ddcacdcdddc...
        ...cacacdgfc....
        ....ddcdcddd....
        ....cacdccc.....
        ....b.cabca.....
        .......bb.......
        """,
        """
        .........ed.....
        .....ed.ddd.....
        ....ddd.dsr.....
        ....dsr.dre.....
        ..edred.dcts.ed.
        .dddcsts.dsrddd.
        .dsreddrds.ddd..
        ..dtssdcddd.de..
        ...srddceddsts..
        ...dcdcdtsdcsr..
        ....eddddsrce...
        ....tscbdcdts...
        ....srcbacdsr...
        .......bb.......
        """)):
    sprite(f"block/wild_raspberry_stage{stage}", BERRY_KEY, ground(rows))

for stage, rows in enumerate((
        """
        .......b........
        ......bcb.......
        .....efgfe......
        """,
        """
        ......cdc.......
        ......aba.cdc...
        .......b..aba...
        .......b...b....
        """,
        """
        .....d.d........
        ....cdcdc.......
        ....aabba.d.d...
        .....aba.cdcdc..
        .....aba.aabba..
        ......b...aba...
        ......b....b....
        ......b....b....
        """,
        """
        ....d.d.........
        ..cddcddc.......
        ..aabcbba.d.d...
        ...aabba.cddcdc.
        ...aabbaaaabbba.
        ....abad.dabba..
        ....abcddcaba...
        ....abaabbaba...
        .....b.aba.b....
        .....b..b..b....
        .....b..b..b....
        """)):
    sprite(f"block/golden_chanterelle_stage{stage}", MUSHROOM_KEY, ground(rows))


# ---------------------------------------------------------------------------------------------------------------------
# Itens
# ---------------------------------------------------------------------------------------------------------------------

sprite("item/salt", "a=salt0 b=salt1 c=salt2 d=salt3 e=salt4", """
    ................
    ................
    ................
    ................
    .......bb.......
    ......bedb......
    .....beedca.....
    .....bdeecba....
    ....bedbdedca...
    ...bdeedecdeca..
    ...cedcdeedcba..
    ..beecedcedecba.
    ..acdbccbdccbca.
    ...aaaaaaaaaaa..
    ................
    ................
    """)

# Um cristal de gelo preso em quatro garras de ferro.
sprite("item/cryogenic_core", "a=iron0 b=iron1 c=iron2 d=iron3 e=frost0 f=frost2 g=ice0 h=ice1 i=ice2 j=ice3 k=ice4", """
    ................
    ...aa......aa...
    ..acda.ee.adca..
    ..adcbeggebcba..
    ...abeghigeba...
    ....egijhhge....
    ...egijkihhge...
    ..egijkkihggfe..
    ..eghikjihggfe..
    ...eghiihggfe...
    ....eghhggfe....
    ...abeggffeba...
    ..adcbefgebcba..
    ..acba.ee.abca..
    ...aa......aa...
    ................
    """)

sprite("item/spoiled_food", "a=mold0 b=mold1 c=mold2 d=mold3 e=mold4 f=soil1", """
    ................
    ................
    ......d..d......
    .....aaaa.......
    ....abccbaa.d...
    ...abcdcbcba....
    ..abcdedcbbba...
    ..abbcdcfbcba...
    ..abfbbbbcdcba..
    ..abbbcbcdedca..
    ...abcdcbcdcba..
    ...abbcbbfbbba..
    ....aabbbbcba...
    ......aaaaaa....
    ................
    ................
    """)

sprite("item/leather_canteen", "a=leather0 b=leather1 c=leather2 d=leather3 e=leather4 f=bone1 g=bone3 h=copper3 i=copper1", """
    ................
    ......ff........
    .....f..f.......
    ....f.gg.f......
    ....f.hi..f.....
    .....aaaa..f....
    ...aacdcba.f....
    ..acdedccbaf....
    ..aceedcccba....
    .acdedcccccba...
    .accdccccccba...
    .accccccccbba...
    ..acccccccba....
    ..abccccbbba....
    ...aabbbbaa.....
    .....aaaa.......
    """)

sprite("item/charcoal_filter", "a=charcoal0 b=charcoal1 c=charcoal2 w=wood1 v=wood3 s=linen2 t=linen3 g=stone1 h=stone3 f=fleece3 e=fleece1 i=water2 j=water4", """
    ................
    ..wvvvvvvvvvvw..
    ..wffefffeffew..
    ..wefffeffffew..
    ...wabacabcaw...
    ...wbcababacw...
    ...wabcabcabw...
    ...wtsttsttsw...
    ...wsttsttstw...
    ....wghghggw....
    ....whgghhgw....
    ....weffefew....
    .....wvvvvw.....
    .......jj.......
    .......ji.......
    ........i.......
    """)

sprite("item/compost", "a=soil0 b=soil1 c=soil2 d=soil3 e=soil4 f=leaf2 g=leaf3 h=gold2", """
    ................
    ................
    .......gg.......
    ....g..gfg......
    ....fg.f..gg....
    .....fafbgf.....
    ....abcfbcca....
    ...abdcbcbdca...
    ..abcbbhbcbbba..
    ..acbedbbbdcba..
    .abbcbbfbcbbbea.
    .acdbbbbbdbhcba.
    .abbbecbbbbbcba.
    ..aabbbbdcbbaa..
    ....aaaaaaaa....
    ................
    """)

sprite("item/quenching_oil", "a=wood0 c=wood2 d=wood3 b=oil1 e=oil2 g=oil3 i=oil4 f=glass1 h=glass3 j=glass4", """
    ................
    ......aaaa......
    ......adca......
    ......adca......
    .......ff.......
    ......fj.f......
    .....fj.h.f.....
    ....fj.....f....
    ...fiiggggeef...
    ...fggeeeeebf...
    ...figeegeebf...
    ...fgeeeeeebf...
    ...fgeegeebbf...
    ....feebbbbf....
    .....ffffff.....
    ................
    """)

sprite("item/barometer", "a=charcoal1 b=copper0 c=blood2 d=copper2 e=copper3 k=copper4 f=paper1 g=paper3 h=paper2", """
    ......kek.......
    ......e.d.......
    ......bdb.......
    .....bbbbbb.....
    ...bbkeeeddbb...
    ..bkdggggggddb..
    ..bedgaggagddb..
    .bkgggggggcggdb.
    .beaggggggcgadb.
    .beggggaccgggdb.
    .bdgagggaagahdb.
    ..bdgggggggfdb..
    ..bddghaghfddb..
    ...bbddddddbb...
    .....bbbbbb.....
    ................
    """)

sprite("item/snow_boots", "a=leather0 b=leather1 c=leather2 d=leather3 f=fleece4 e=fleece1 g=fleece2", """
    ................
    ................
    .affffa..affffa.
    .fgfgef..fgfgef.
    .addcba..addcba.
    .adccba..adccba.
    .afffga..afffga.
    .adccba..adccba.
    .afffga..afffga.
    aadccba.aadccba.
    adccccaaadccccaa
    adccccbaadccccba
    abbbbbbaabbbbbba
    aaaaaaaaaaaaaaaa
    ................
    ................
    """)

sprite("item/skis", "a=iron0 b=charcoal2 c=blood2 d=blood3 e=iron3 f=iron4 g=blood1", """
    ............aa..
    ...........adca.
    ..........adcga.
    .........adcg.aa
    ........affa.adc
    .......afea.adcg
    ......adca.adcg.
    .....abba.affa..
    ....abea.afea...
    ...adca.adca....
    ..adcg.abba.....
    .adcg.abea......
    adcg.adca.......
    acg.adcg........
    aa.adcg.........
    ...aaa..........
    """)

sprite("item/splint", "a=wood0 b=wood2 c=wood3 d=fleece0 e=fleece3 f=wood4", """
    ................
    ...........af...
    ..........afc...
    .........afb..a.
    .......deeba.af.
    .......deed.afc.
    ......afbeeafba.
    .....afbadedba..
    ....deebafcee...
    ...adeedfbade...
    ..afbeeafba.....
    .afbadedba......
    .cb.afcee.......
    .a.afbade.......
    ...cba..........
    ...a............
    """)

sprite("item/bandage", "a=blood2 b=linen0 c=linen1 d=linen2 e=linen3 f=linen4", """
    ................
    ................
    ....bbbbbbb.....
    ...bfffeeedb....
    ..bffdddddeeb...
    ..bfdcbbcdefb...
    ..bfdbecbdafb...
    ..bfdcbbcaaab...
    ..bffdddddafb...
    ..bbfffffeebb...
    ..becffffecdb...
    ..bdecbbbcdefb..
    ...bdddddefffeb.
    ....bbbdddddddb.
    .......bbbbbbb..
    ................
    """)

TEA = """
    ......rssr..w...
    ......rstr.x....
    ......chfc..xw..
    ......chfc.w..x.
    .....cchfcc..w..
    ....chLLLKfc....
    ...chLLKKKJfc...
    ...coLKKKJJIc...
    ...coKKPKJJIc...
    ...chKKKPJJIc...
    ...chKPKKJIIc...
    ...cfKKJJIIfc...
    ....cfJIIIfc....
    .....cccccc.....
    ................
    ................
    """

for tea, liquid, leaf in (("herbal_tea", "oil", "leaf2"), ("berry_tea", "berry", "berry4")):
    key = f"r=wood1 s=wood3 t=wood2 c=glass0 h=glass3 f=glass2 o=glass4 P={leaf} " + " ".join(
        f"{letter}={liquid}{tone}" for tone, letter in enumerate("IJKL"))

    def paint_tea(t: Texture, key: str = key) -> None:
        t.grid(key + " w=salt4 x=salt4", TEA)
        for y, row in enumerate(TEA.split()):
            for x, letter in enumerate(row):
                if letter in "wx":
                    t.fade(x, y, 150 if letter == "w" else 90)

    texture("item/" + tea)(paint_tea)

sprite("item/dried_herbs", "a=blood1 b=blood2 c=herb0 d=petal2 e=herb1 f=herb2 g=herb3 h=herb4", """
    ................
    ....d....d......
    ...hdg...eh.d...
    ....f.d..f.gd...
    ..dg.fgh.f.e....
    ..gef.f..fe.gd..
    ...ecfeh.fceg...
    .hg.eccfgcec.gh.
    ..egfcecfcefge..
    ....eecceccee...
    ......cccc......
    .....babbab.....
    .....abaaba.....
    ......eccf......
    .....fe.cge.....
    .....e...f......
    """)

STEW = """
    ................
    ................
    ......i..i......
    .....i..i.......
    .....aaaaaa.....
    ...aakgghggaa...
    ..aghiihgfghga..
    .akgihggjiihgka.
    .aggfghijhgfgga.
    .aakggghgghgkaa.
    .aedaaaaaaaadba.
    ..aeddddddccba..
    ..aedddddccbba..
    ...addddccbba...
    ....aaccbbaa....
    ......aaaa......
    """

for stew, key in {
    "forest_stew": "a=wood0 b=wood1 c=wood2 d=wood3 e=wood4 f=leaf2 g=maple2 h=gold2 i=gold4 j=gold3 k=maple1",
    "hearty_stew": "a=wood0 b=wood1 c=wood2 d=wood3 e=wood4 f=leaf2 g=leather2 h=maple2 i=bone3 j=maple3 k=leather1",
    "vegetable_soup": "a=wood0 b=wood1 c=wood2 d=wood3 e=wood4 f=gold3 g=maple3 h=maple2 i=bone3 j=leaf3 k=maple1",
    "bone_broth": "a=wood0 b=wood1 c=wood2 d=wood3 e=wood4 f=leaf3 g=oil3 h=oil2 i=bone4 j=bone3 k=oil1",
}.items():
    sprite("item/" + stew, key, STEW)

GLASS_KEY = "r=wood1 s=wood3 t=wood2 c=glass0 h=glass3 f=glass2 o=glass4"


def liquid_key(ramp: str) -> str:
    return " ".join(f"{letter}={ramp}{tone}" for tone, letter in enumerate("IJKL"))


ICED_DRINK = """
    ................
    .........yy.....
    ......c.y.c.....
    ......chyfc.....
    ......chyfc.....
    .....cchyfcc....
    ....chiiLiifc...
    ...chiqiKiqifc..
    ...coiiiKiiiIc..
    ...coKKKyKKJIc..
    ...chKiiKKJJIc..
    ...chKiqiKJIIc..
    ...cfKiiiJIIfc..
    ....cfJIIIIfc...
    .....ccccccc....
    ................
    """

CORKED_BOTTLE = """
    ......rssr......
    ......rstr......
    ......ccfc......
    ......chfc......
    ......chfc......
    ......chfc......
    .....cchfcc.....
    ....chLLKKfc....
    ....chLKKKJc....
    ....coPPPPPc....
    ....coPpppPc....
    ....coPPPPPc....
    ....chKKKJIc....
    ....cfKJJIIc....
    .....cccccc.....
    ................
    """

JAR = """
    ................
    ....rrrrrrrr....
    ...rsssssssttr..
    ...rttttttttrr..
    ....chhhhhffc...
    ...coLLKKKJffc..
    ...coLKKKJJIfc..
    ...coKPKKKPIIc..
    ...chKKKPJJIIc..
    ...chPKKKJIPIc..
    ...chKKPKKJIIc..
    ...chKKKJPIIIc..
    ...cfKJJJIIIfc..
    ...cffIIIIffic..
    ....ccccccccc...
    ................
    """

for drink, liquid in {"iced_berry_juice": "berry", "iced_herbal_tea": "leaf"}.items():
    sprite("item/" + drink, f"{GLASS_KEY} i=ice3 q=ice4 y=blood3 {liquid_key(liquid)}", ICED_DRINK)
for drink, (liquid, mark) in {"cider": ("gold", "blood2"), "mead": ("oil", "gold2")}.items():
    sprite("item/" + drink, f"{GLASS_KEY} P=paper3 p={mark} {liquid_key(liquid)}", CORKED_BOTTLE)
for preserve, (content, pieces) in {"pickled_vegetables": ("leaf", "maple3"), "berry_jam": ("berry", "berry0"), "apple_jam": ("maple", "gold3")}.items():
    sprite("item/" + preserve, f"{GLASS_KEY} i=glass1 P={pieces} {liquid_key(content)}", JAR)
# O pote vazio é só o vidro, com a tampa.
sprite("item/preserve_jar", f"{GLASS_KEY} i=glass1", JAR.translate(str.maketrans("IJKLP", ".....")))

sprite("item/cargo_sled", "a=darkwood1 b=darkwood3 c=wood2 d=wood3 e=wood1 f=iron3 g=iron1 h=iron4", """
    ................
    ................
    .............aa.
    ..aaaaaaaa...ba.
    ..adddddda...ba.
    ..acccccca...ba.
    ..aeehfeea...ba.
    ..adddddda...ba.
    ..acccccca..ba..
    ..aeeeeeea..ba..
    abbbbbbbbbbbba..
    .aaaaaaaaaaaa...
    ...a......a.....
    gg.a......a...g.
    .gffffffffffffg.
    ..gggggggggggg..
    """)


@texture("item/sleeping_bag")
def sleeping_bag_item(t: Texture) -> None:
    """Enrolado, com a ponta em espiral e duas correias."""
    t.fill(4, 4, 14, 12, "maple", lambda x, y: 3.0 - (y - 4) * 0.3 + t.noise(0.2))
    for x in (7, 11):
        t.fill(x, 4, x + 1, 12, "leather", lambda x, y: 2.8 - (y - 4) * 0.25)
        t.put(x, 7, "gold", 3)
    t.disc(4, 7.5, 3.6, "fleece", 2.6, bulge=0.2)
    for x, y in ((4, 5), (5, 6), (6, 7), (5, 9), (4, 10), (3, 9), (2, 8), (3, 7), (4, 7)):
        t.put(x, y, "maple", 1.5)
    t.outline("maple")


sprite("item/medicinal_herb", HERB_KEY, """
    ................
    ......ghg.......
    ..ghg.hfh.ghg...
    ..hfh.ghg.hfh...
    ..ghg..d..ghg...
    ...d...a...d....
    ...a.c.a.c.a....
    .c.ab.cab.ab.c..
    ..aab.abka.baa..
    ....akaba.kb....
    ..ca.aakabaa.c..
    ...aabaakabaa...
    .....aakaka.....
    ......faf.......
    ......a.ka......
    .....k...a......
    """)

sprite("item/wild_raspberry", BERRY_KEY + " o=berry0 u=berry4", """
    ................
    .......kk.......
    .....e.k.e......
    ......ddd.......
    .....orsso......
    ....osutsro.....
    ....ostssro.....
    ..e.orssrro.e...
    ...dddrro.ddd...
    ..orssoo.orsso..
    .osutsro.osutsro
    .ostssro.ostssro
    .orssrro.orssrro
    ..orrro...orrro.
    ...ooo.....ooo..
    ................
    """)

sprite("item/golden_chanterelle", MUSHROOM_KEY + " o=gold0", """
    ................
    ................
    ...d..d..d......
    ..cddcddcddc....
    .oabcddccbbao...
    ..oaabcbbbao....
    ...oabbbbao.d...
    ....oabbacddcddo
    ....oabbaabcbbao
    ....oabbaoabbao.
    .....obbo.oabao.
    .....obbo.oabo..
    .....obbo.obbo..
    ......oo..obbo..
    ...........oo...
    ................
    """)

sprite("item/reinforced_campfire", "a=stone0 b=stone1 e=stone2 g=stone3 i=stone4 c=fire0 f=fire1 h=fire2 j=fire3 k=fire4 w=wood1 v=wood3", """
    ................
    ........f.......
    ......f.f.......
    ......fhhf......
    .....fhjhf......
    ....cfhjjhfc....
    ....chjkjjhc....
    ....chjkkjhc....
    ..wwcfjkkjfcww..
    ..vvwwcjjcwwvv..
    .aggawvwwvwagga.
    agiegageegagiega
    aegeeaegeeaegeea
    abeebabeebabeeba
    .aaaaaaaaaaaaaa.
    ................
    """)

sprite("item/portable_tent", "a=darkwood0 b=wood1 c=canvas0 d=canvas2 e=canvas3 f=canvas4 g=canvas1 h=fleece3", """
    ................
    .......bb.......
    .......cc.......
    ......cefc......
    .....ceffdc.....
    .....ceadfdc....
    ....cefaadfdc...
    ....ceeaaadfc...
    ...cefaaaaddfc..
    ...ceegaaagdfdc.
    ..ceefgaaaggdfc.
    ..cefeaaaaaagdfc
    .hceegaaaaaagddc
    h.ccccccccccccch
    b..b........b..b
    ................
    """)

sprite("item/almanac", "a=leaf0 b=leaf1 c=leaf2 d=leaf3 e=gold2 f=gold4 g=paper1 h=paper3 i=blood2 j=gold1", """
    ................
    ...aaaaaaaaaa...
    ..abccccccccca..
    ..abdbbbbbbbca..
    ..abcbbefbbbca..
    ..abcbfeejbbca..
    ..abceeffeebca..
    ..abcbjffjbbca..
    ..abcbebbebbca..
    ..abcbbbbbbbca..
    ..abdcccccccca..
    ..abaaaaaaaaaa..
    ..abhhhhhhhhga..
    ..aaghghiiggga..
    ...aaaaaiiaaa...
    .........i......
    """)


@texture("item/fur_pelt")
def fur_pelt(t: Texture) -> None:
    spans = ((3, 5, 11, 13), (2, 6, 10, 14), (3, 13), (4, 12), (3, 13), (3, 13), (4, 12), (4, 12), (3, 13), (2, 14), (2, 6, 10, 14), (3, 5, 11, 13))
    for row, span in enumerate(spans):
        for start, end in zip(span[::2], span[1::2]):
            t.hair(start, 2 + row, end, 3 + row)
    t.fill(6, 5, 10, 11, "fur", lambda x, y: 3.2 - abs(x - 7.5) * 0.4 + t.noise(0.5))
    t.outline("fur")


@texture("item/linen_cloth")
def linen_cloth(t: Texture) -> None:
    t.cloth(2, 5, 14, 13, "linen", 2.7)
    t.cloth(3, 3, 13, 5, "linen", 3.4)
    for y in (6, 9, 12):
        t.fill(2, y, 14, y + 1, "linen", lambda x, _: 1.5 + t.noise(0.3))
    t.fill(12, 5, 14, 13, "linen", lambda x, y: 1.7 + (y % 3 == 0) * 0.8 + t.noise(0.3))
    t.outline("linen")


# Roupas: um molde por peça, pintado com o material de cada conjunto. b é o corpo, t o acabamento, i o avesso.

GARMENTS = {
    "helmet": """
        ................
        ................
        ................
        .....bbbbbb.....
        ...bbbbbbbbbb...
        ..bbbbbbbbbbbb..
        ..bbbbbbbbbbbb..
        ..bbbbbbbbbbbb..
        ..tttttttttttt..
        ..bbbiiiiiibbb..
        ..bbb......bbb..
        ..ttt......ttt..
        ................
        ................
        ................
        ................
        """,
    "chest": """
        ................
        ..ttt......ttt..
        .bbbbtiiiitbbbb.
        .bbbbbtiitbbbbb.
        .bbbbbbttbbbbbb.
        .bbbbbbttbbbbbb.
        .bb.bbbttbbb.bb.
        .bb.bbbttbbb.bb.
        .tt.bbbttbbb.tt.
        ....bbbttbbb....
        ....bbbttbbb....
        ....bbbttbbb....
        ....bbbttbbb....
        ....tttttttt....
        ................
        ................
        """,
    "legs": """
        ................
        ................
        ...tttttttttt...
        ...bbbbttbbbb...
        ...bbbbbbbbbb...
        ...bbbbbbbbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...tttt..tttt...
        ................
        ................
        ................
        """,
    "boots": """
        ................
        ................
        ................
        ................
        ...tttt..tttt...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ...bbbb..bbbb...
        ..bbbbb..bbbbb..
        .bbbbbb..bbbbbb.
        .bbbbbb..bbbbbb.
        .iiiiii..iiiiii.
        ................
        ................
        ................
        """,
}

SETS = {
    # conjunto: (nomes das peças, material do corpo, acabamento, avesso, contorno)
    "fur": (("fur_hat", "fur_coat", "fur_pants", "fur_boots"), "fur", ("fleece", 3.0), ("fur", 0.0), ("fur", 0)),
    "linen": (("linen_hood", "linen_tunic", "linen_pants", "linen_shoes"), "linen", ("linen", 1.2), ("linen", 0.2), ("linen", 0)),
    "suit": (("climate_helmet", "climate_chestplate", "climate_leggings", "climate_boots"), "suit", ("copper", 2.6), ("suit", 0.0), ("suit", 0)),
}


def body_tone(t: Texture, ramp: str, x: int, y: int, light: float) -> float:
    """O tom do material de uma roupa em um ponto: tufos, trama ou chapa."""
    if ramp == "fur":
        return 2.2 + light + t.noise(0.9)
    if ramp == "linen":
        return 2.7 + light + (0.25 if (x + y) % 2 else -0.15) + t.noise(0.3)
    return 2.1 + light + t.noise(0.25)


def garment(mold: str, body: str, trim: tuple[str, float], lining: tuple[str, float], edge: tuple[str, float]) -> Painter:
    def paint(t: Texture) -> None:
        for y, row in enumerate(GARMENTS[mold].split()):
            for x, letter in enumerate(row):
                half = x % 8 if mold in ("legs", "boots") else x / 2
                light = 0.9 - half * 0.2 - (y - 7) * 0.05
                if letter == "b":
                    t.put(x, y, body, body_tone(t, body, x, y, light))
                elif letter == "t":
                    t.put(x, y, trim[0], trim[1] + light * 0.7 + t.noise(0.3))
                elif letter == "i":
                    t.put(x, y, lining[0], lining[1] + t.noise(0.3))
        if body == "suit":
            suit_details(t, mold)
        t.outline(*edge)

    return paint


def suit_details(t: Texture, mold: str) -> None:
    """Visor, núcleo e tubos do traje climatizado."""
    if mold == "helmet":
        t.fill(5, 9, 11, 11, "glass", lambda x, y: 3.0 - (x - 5) * 0.35 - (y - 9) * 0.6)
        t.put(7, 4, "copper", 3)
        t.put(8, 4, "copper", 2)
    elif mold == "chest":
        t.fill(7, 6, 9, 9, "fire", lambda x, y: 3.6 - (y - 6) * 0.7 - (x - 7) * 0.4)
        for x in (5, 10):
            t.fill(x, 5, x + 1, 13, "copper", lambda _, y: 2.6 - (y - 5) * 0.12)
    elif mold == "legs":
        for x in (4, 11):
            t.fill(x, 4, x + 1, 12, "copper", lambda _, y: 2.8 - (y - 4) * 0.12)
    else:
        for x in (4, 11):
            t.fill(x, 5, x + 1, 9, "copper", lambda _, y: 2.8 - (y - 5) * 0.2)


for pieces, *materials in SETS.values():
    for piece, mold in zip(pieces, GARMENTS):
        texture("item/" + piece)(garment(mold, *materials))


# ---------------------------------------------------------------------------------------------------------------------
# Efeitos (18x18) e ícones do HUD
# ---------------------------------------------------------------------------------------------------------------------

EFFECTS = {
    "bleeding": ("a=blood0 b=blood1 c=blood2 d=blood4 e=blood3", """
        ..................
        ..................
        .......a..........
        .......a..........
        ......aca.........
        ......cba.........
        .....eccba........
        .....eccba........
        ....eccccba...a...
        ....ecccbba...a...
        ...eccccccba.aca..
        ...edcccccba.eba..
        ...edccccbba.ecba.
        ...eccccbbba.dcba.
        ....cccbbba..eba..
        .....abbba....a...
        ..................
        ..................
        """),
    "common_cold": ("a=sick0 b=blood3 c=sick1 d=blood2 f=sick2 g=water4 h=sick3 i=ice3 k=sick4 e=water3", """
        ..................
        .............i....
        ......ccccc.......
        ....cckkhhhcc..i..
        ...ckkkhhhhhfci.i.
        ...ckhhhhhhhfc.i..
        ..ckhhhhhhhhffc...
        ..chaaahhhaaafc...
        ..chhhhhhhhfffc.i.
        ..chhhhhddffffc...
        ..chhhhhbdffffc...
        ...chhffgffffc....
        ...chhaaegaffc....
        ....ccffeffcc.....
        ......cccec.......
        .........e........
        ..................
        ..................
        """),
    "dehydration": ("a=soil2 b=linen1 c=linen2 d=linen3 e=soil3", """
        ..................
        ..................
        ........a.........
        .......aca........
        .......aca........
        ......adcba.......
        ......adaba.......
        .....addcaba......
        .....adcabcba.....
        ....addaccbba.....
        ....adccacbbba....
        ....adcacbabba....
        ....accbacabba....
        .....acbcbbba.....
        ......aabbaa......
        ........aa........
        ..................
        ..................
        """),
    "fracture": ("a=blood2 b=bone0 c=bone1 d=bone3 e=bone4 f=blood3", """
        ..................
        ..................
        ............bb....
        ...........bedb...
        ...........bdedb..
        ..........bededcb.
        .....f...bedccb...
        ......a.bedcb.....
        .......aadcb.a....
        .......ba.a.......
        ......bedaa.......
        .....bedcb.a......
        ...bbedcb...f.....
        ..bededb..........
        ..bdedcb..........
        ...bdcb...........
        ....bb............
        ..................
        """),
    "hyperthermia": ("a=fire0 b=fire1 c=fire2 d=fire3 e=fire4", """
        ..................
        ........a.........
        .......ab.........
        .......bba........
        ......abbba.......
        ....a.abcba.a.....
        ...abaabcbbaba....
        ...abbbccbbbba....
        ..abbbbccccbba....
        ..abbccddccbbba...
        ..abbcddddccbba...
        ..abbcddeddcbba...
        ..abbcdeeedcbba...
        ...abccdeedcba....
        ....abbcdccba.....
        .....aabbbaa......
        ..................
        ..................
        """),
    "hypothermia": ("a=frost0 b=frost2 c=frost4 d=frost3 e=frost1", """
        ..................
        ..................
        ......aaaaa.......
        ....aaddbbbaa.....
        ...addbbbbbbea....
        ...adbbbbbbbea....
        ..adbaabbbaabea...
        ..abbaabbbaabea...
        ..abbbbbbbbbbea...
        ...abbbaaabbea....
        ...abbabbbaeea....
        ....acbcbcbca.....
        .....c.c.c.c......
        .....c...c........
        .........c........
        ..................
        ..................
        ..................
        """),
    "nourished": ("a=leaf0 b=leaf2 c=leaf4 d=salt4 e=leaf3 f=leaf1", """
        ..................
        .........aaa......
        ........aeea......
        ....aaa.aba.aa....
        ...aeeeaaabbbfa...
        ..aeceebbbbbbbfa..
        ..aecebbdbbbbbfa..
        ..aeebbbdbbbbbfa..
        ..aebbdddddbbbfa..
        ..aebbbbdbbbbbfa..
        ..aebbbbdbbbbffa..
        ...aebbbbbbbbfa...
        ...afbbbbbbbffa...
        ....affbaabffa....
        .....aaa..aaa.....
        ..................
        ..................
        ..................
        """),
    "numbness": ("a=frost0 b=frost3 c=salt4 d=frost2 e=ice3", """
        ..................
        ..................
        ....aa.aa.aa......
        ....aeaabaaba.....
        ....abaabaabaaa...
        ....abaabaabaaba..
        ....abbabbabbabd..
        .aa.abbbbbbbbbbda.
        .abaabbbcbbbbbbda.
        .abbbbbcccbbbbda..
        ..abbbbbcbbbbbda..
        ...abbbbbbbbbda...
        ....abbbbbbbdda...
        .....abbbbbdda....
        .....aaaaaaaaa....
        ..................
        ..................
        ..................
        """),
    "shivering": ("a=frost3 b=ice3 c=salt4", """
        ..................
        ........a.........
        ..a...a.b.a...a...
        .......abba.......
        ....b...b...b.....
        ...a.b..b..b.a....
        ......b.b.b.......
        ..a.a..bbb..a.a...
        .abbbbbbcbbbbbba..
        ..a.a..bbb..a.a...
        ......b.b.b.......
        ...a.b..b..b.a....
        ....b...b...b.....
        .......abba.......
        ..a...a.b.a...a...
        ........a.........
        ..................
        ..................
        """),
    "smoke_inhalation": ("a=smoke0 b=smoke2 c=smoke3 d=smoke4 e=smoke1", """
        ..................
        ..................
        ......aaaa........
        ....aadccbaa......
        ...adccbbbbba.....
        ...acbbbccbbbaa...
        ..acbbbcdcbbcbea..
        ..abbbbbbbbbbbea..
        ..aebbccbbbbbeea..
        ...aeebbbeeeeaa...
        ....aaaaaaaaa.....
        ..................
        ....c...c...c.....
        .....c...c...c....
        ....b...b...b.....
        .....e...e...e....
        ..................
        ..................
        """),
    "upset_stomach": ("a=bile0 b=bile2 c=bile3 d=bile1 e=bile4", """
        ..................
        ..................
        .....aaaa.........
        .....acba.........
        .....acba.aaa.....
        .....acbaabcba....
        .....acbbbccbba...
        .....abbbbbbbbda..
        .....abebbbbebda..
        .....abbbbebbbda..
        ....abebbbbbbbda..
        ...abbbbbbebbda...
        ..abbcbbbbbbda....
        ..abbddddddaa.....
        ..abdaaaaaa.......
        ...aa.............
        ..................
        ..................
        """),
}

# Um sino sobre uma chama.
EFFECTS["winter_guardian"] = ("a=gold0 b=gold1 c=gold2 d=gold3 e=gold4 f=fire1 g=fire2 h=fire3 i=fire4 w=wood1", """
        ..................
        ....wwwwwwwwww....
        ........aa........
        .......abba.......
        ......adccba......
        ......adccba......
        .....adecccba.....
        .....adecccba.....
        .....adecccba.....
        ....adecccccba....
        ....abbbbbbbba....
        .....aaaccaaa.....
        ........ff........
        ...f...fggf...f...
        ..fgf.fghhgf.fgf..
        ..fhgfghiihgfghf..
        ...ffffffffffff...
        ..................
        """)

# Um coração com uma chama dentro e uma gota com um floco de neve.
EFFECTS["internal_warmth"] = ("a=blood0 b=blood2 c=blood3 f=fire1 g=fire2 h=fire3 i=fire4", """
        ..................
        ..................
        ...aaaa....aaaa...
        ..accbbaa.abbbba..
        .acbbbbbfabbbbbba.
        .acbbbbbffbbbbbba.
        .abbbbbfgfbbbbbba.
        .abbbbbfggfbfbbba.
        ..abbbfghgfgfbba..
        ..abbbfghhggfbba..
        ...abfghiihgfba...
        ....abfhiihfba....
        .....abfhhfba.....
        ......abffba......
        .......abba.......
        ........aa........
        ..................
        ..................
        """)
EFFECTS["internal_cooling"] = ("a=water0 b=water2 c=water3 d=water4 w=salt4", """
        ..................
        ........aa........
        .......acba.......
        .......acba.......
        ......accbba......
        .....accbbbba.....
        ....accbwbbbba....
        ....acwbwbwbba....
        ...acbbwwwbbbba...
        ...acwwwwwwwbba...
        ...adbbwwwbbbba...
        ...adbwbwbwbbba...
        ...adbbbwbbbbba...
        ....adbbbbbbba....
        .....aabbbbaa.....
        .......aaaa.......
        ..................
        ..................
        """)

for effect, (key, rows) in EFFECTS.items():
    sprite("mob_effect/" + effect, key, rows, 18)


def sun(t: Texture, cx: float, cy: float, radius: float, ramp: str, rays: tuple[tuple[int, int], ...]) -> None:
    """Disco com contorno e raios curtos, dados como direções a partir do centro."""
    t.disc(cx, cy, radius, ramp, 2.8, 0.45)
    t.outline(ramp, 1)
    for dx, dy in rays:
        reach = radius + 2.6
        length = math.hypot(dx, dy)
        for step in range(2):
            t.put(round(cx + dx / length * (reach + step)), round(cy + dy / length * (reach + step)), ramp, 2.5 - step * 0.5)


COMPASS = ((1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1))


@texture("mob_effect/heat_fatigue", 18, 18)
def heat_fatigue(t: Texture) -> None:
    sun(t, 8, 8, 3.3, "gold", COMPASS)


@texture("mob_effect/heat_exhaustion", 18, 18)
def heat_exhaustion(t: Texture) -> None:
    """O sol mais forte, com uma gota de suor."""
    sun(t, 8, 7, 3.3, "maple", COMPASS)
    t.grid("a=water0 b=water3 d=water4 g=water2", """
        ..a..
        .aba.
        .aba.
        adbga
        abbga
        .aaa.
        """, dx=9, dy=9)


# No HUD, os mesmos males em 16x16: a margem do ícone de efeito fica de fora.
for hurt in ("fracture", "bleeding", "common_cold"):
    texture("gui/sprites/hud/" + hurt)(lambda t, source=EFFECTS[hurt]: t.grid(*source, dx=-1, dy=-1))


def hud(name: str, key: str, rows: str) -> None:
    sprite("gui/sprites/hud/" + name, key, rows)


hud("nutrition", "a=berry0 b=berry1 c=berry2 d=berry4 e=leaf1 f=leaf3 g=gold1 h=gold3 i=darkwood0 j=wood1 k=wood2 l=wood3 m=gold4", """
    ................
    .......e...g....
    ......effeghg...
    .....aaeaahmhg..
    ....abcceccahg..
    ...abdcccbcbahg.
    ...abdccbccbagh.
    ...abccccccbahg.
    .iiiiiiiiiiiiiii
    .illlllllllllkki
    .ikllkkkkkkkkjji
    ..ikkkkkkkkkjji.
    ..iikkkkkkkjjii.
    ...iikkkkkjjii..
    ....iijjjjjii...
    .....iiiiiii....
    """)


hud("season_spring", "a=blossom0 b=blossom2 c=blossom3 d=blossom4 e=gold2 f=gold4 g=leaf1 h=leaf3 i=blossom1", """
    ................
    ......aaaa......
    .....adccba.....
    ..aaaacccbaaaa..
    .adccaccbbaccba.
    .accccabbacccba.
    .acccbaefaccbba.
    ..abbaeffeabba..
    ...aabaeeabaa...
    ..accccabacbba..
    ..acccbacaccba..
    ..accbbacabbba..
    ...abbaghaaba...
    ....aa.ghgaa....
    ......ghhg......
    ......ggg.......
    """)

hud("season_summer", "a=gold0 b=gold1 c=gold2 d=gold3 e=gold4", """
    .......bb.......
    .......cc.......
    ..bc...cc...cb..
    ..ccb......bcc..
    ...b..aaaa..b...
    .....aeddca.....
    ....aeeddcca....
    bcc.aeeddcca.ccb
    bcc.aeddccca.ccb
    ....adddccba....
    .....acccba.....
    ...b..aaaa..b...
    ..ccb......bcc..
    ..bc...cc...cb..
    .......cc.......
    .......bb.......
    """)

hud("season_autumn", "a=maple0 b=maple1 c=maple2 d=maple3 e=maple4", """
    ................
    .......aa.......
    ......adca......
    ..a..aedcba..a..
    .ada.adecba.aca.
    .adda.dcab.acba.
    .aeddaddcbacbba.
    ..addedccacbba..
    aadceddcacbbbaa.
    adddccecabbccba.
    .aabddceaccbba..
    ...abdccacbba...
    ....aabcbaaa....
    ......aca.......
    .....ada........
    .....aa.........
    """)

hud("season_winter", "a=frost2 b=frost3 c=ice3 d=ice4", """
    .......bb.......
    .....b.dc.b.....
    ..b...bdcb...b..
    .bdb...dc...bdb.
    ..bdc..dc..cdb..
    ...cdc.dc.cdc...
    .....cddccc.....
    .b.b..dddc..b.b.
    bddddddddccccccb
    .b.b..cdcc..b.b.
    .....cdcccc.....
    ...cdc.dc.cdc...
    ..bdc..dc..cdb..
    .bdb..bdcb..bdb.
    ..b..b.dc.b..b..
    .......bb.......
    """)


def thermometer(level: int, ramp: str) -> Painter:
    """Tubo de vidro com a coluna na altura pedida, de 1 a 8."""

    def paint(t: Texture) -> None:
        t.fill(6, 1, 9, 11, "glass", lambda x, y: 3.6 - (x - 6) * 0.7)
        t.disc(7, 12, 2.3, ramp, 2.4, 0.4)
        t.fill(6, 11 - level, 9, 12, ramp, lambda x, y: 3.0 - (x - 6) * 0.6)
        t.put(6, 11, ramp, 4)
        t.outline("charcoal", 1)
        for y in range(2, 10, 2):
            t.put(10, y, "smoke", 4)
            t.put(11, y, "smoke", 3 if y % 4 else 4)

    return paint


for band, (level, ramp) in {"freezing": (1, "frost"), "cold": (3, "water"), "mild": (5, "leaf"), "warm": (6, "gold"), "hot": (8, "blood")}.items():
    texture("gui/sprites/hud/thermometer_" + band)(thermometer(level, ramp))

DROP = """
    ................
    .......aa.......
    .......aa.......
    ......adca......
    ......adca......
    .....addcba.....
    ....adddccba....
    ....addcccba....
    ...addccccbba...
    ...adecccccba...
    ...aeeccccbba...
    ...aeecccccba...
    ...adecccbbba...
    ....accbbbba....
    .....aabbaa.....
    .......aa.......
    """
hud("water_full", "a=water0 b=water1 c=water2 d=water3 e=water4", DROP)
hud("water_empty", "a=water0 b=charcoal1 c=charcoal2 d=charcoal2 e=charcoal3", DROP)

hud("shelter_sealed", "a=darkwood0 b=brick1 c=brick2 d=brick3 e=wood3 f=wood2 g=gold3 h=darkwood2 i=wood4", """
    ................
    .......aa.......
    ......adca......
    .....adccba.....
    ....adccccba....
    ...adccccccba...
    ..adccccccccba..
    .adccccccccccba.
    aaaaaaaaaaaaaaaa
    ..aieeeeeeefa...
    ..aeggeahhafa...
    ..aeggeahhafa...
    ..aeeeeahhafa...
    ..aeefeahgafa...
    ..aefffahhafa...
    ..aaaaaaaaaaa...
    """)

hud("shelter_vented", "a=darkwood0 b=brick1 c=brick2 d=brick3 e=wood3 f=wood2 g=gold3 h=darkwood2 i=wood4 s=smoke4 t=smoke3 m=stone2 n=stone1", """
    ............st..
    ...........sts..
    ..........st....
    .......aaamna...
    ......adcamna...
    .....adccamna...
    ....adccccmna...
    ...adccccccaa...
    ..adccccccccba..
    .aaaaaaaaaaaaaa.
    ..aieeeeeeefa...
    ..aeggeahhafa...
    ..aeggeahhafa...
    ..aeeeeahgafa...
    ..aefffahhafa...
    ..aaaaaaaaaaa...
    """)

hud("greenhouse", "a=glass0 b=glass2 c=glass3 d=glass4 e=leaf2 f=leaf3 g=leaf1 h=soil2 i=soil3", """
    ................
    .......aa.......
    ......aaaa......
    .....adaaba.....
    ....adcaabba....
    ...adccaabcba...
    ..adccbaabbcba..
    .aaaaaaaaaaaaaa.
    ..adcbbaabbcba..
    ..acbfbaabfbba..
    ..abfffaafffba..
    ..abgfbaabfgba..
    ..abbebaabebba..
    ..abbebaabebba..
    ..aihhihhihiha..
    ..aaaaaaaaaaaa..
    """)

hud("wet", "a=water0 b=water1 c=water2 d=water3 e=water4", """
    ................
    ....a...........
    ....a.......a...
    ...ada......a...
    ...ada.....ada..
    ..adcba....ada..
    ..adcba...adcba.
    .adeccba..adcba.
    .aeecccba.aecba.
    .aeeccbba.aecba.
    .adecccba..aaa..
    ..acccba........
    ...aaaa..a......
    ........ada.....
    ........aeba....
    .........aa.....
    """)

hud("smoke", "a=smoke0 b=smoke1 c=smoke2 d=smoke3 e=smoke4", """
    ................
    .....aaaa.......
    ...aaeedcaa.....
    ..aeedccdccaa...
    ..aedccccccdca..
    .aedcccdeccccba.
    .adccccddcccbba.
    .abccccccccbbba.
    ..abbccbbbbbba..
    ...aaaaaaaaaa...
    ................
    ...d...d...d....
    ....d...d...d...
    ...c...c...c....
    ....b...b...b...
    ................
    """)

CLOUD = """
    ................
    .....aaaa.......
    ...aadddcaa.....
    ..adedcccccaa...
    .adedccccccdca..
    .adccccdecccbba.
    .abccccddccbbba.
    ..abbbbbbbbbba..
    ...aaaaaaaaaa...
    """


def storm(key: str, rows: str) -> Painter:
    """Uma nuvem com o que cai dela."""

    def paint(t: Texture) -> None:
        t.grid("a=charcoal0 b=charcoal2 c=charcoal3 d=smoke3 e=smoke4", CLOUD)
        t.grid(key, rows, dy=9)

    return paint


texture("gui/sprites/hud/monsoon")(storm("a=water3 b=water4 c=gold3 d=gold4 e=gold1", """
    ..b...ddc...b...
    ..a..ddce...a...
    .b...dccc.b.....
    .a.b...ce.a..b..
    ...a..ce.....a..
    .b....e..b......
    .a.......a......
    """))
texture("gui/sprites/hud/blizzard")(storm("a=ice2 b=ice4", """
    ...b.....b......
    ..bab...bab..b..
    ...b..b..b..bab.
    .....bab.....b..
    .b....b...b.....
    bab.....bab.....
    .b.......b......
    """))

@texture("gui/sprites/hud/heat_wave")
def heat_wave(t: Texture) -> None:
    """Sol forte acima do ar que treme."""
    sun(t, 7.5, 5, 2.6, "fire", ((1, 0), (-1, 0), (1, -1), (-1, -1)))
    t.grid("b=fire1 c=fire2 d=fire3", """
        ..dc...dc...dc..
        .c..c.c..c.c..c.
        ................
        ..cb...cb...cb..
        .b..b.b..b.b..b.
        """, dy=11)


hud("gale", "a=smoke1 b=smoke3 c=smoke4 d=maple2 e=maple3", """
    ................
    ........cccb....
    .......c...cb...
    ...........cb...
    ..ccccccccccb...
    .bbbbbbbbbbb....
    ............ed..
    .cccccccccc.dd..
    bbbbbbbbbbccb...
    ..........bcb...
    ..ed.......cb...
    ..dd.cccccccb...
    .....bbbbbbbbb..
    ..........bccb..
    ...........bb...
    ................
    """)

SMALL_DROP = """
    ....a....
    ....a....
    ...ada...
    ..adcba..
    ..adcba..
    .adeccba.
    .aeeccba.
    .adcccba.
    ..aaaaa..
    """


def small_drop(empty: bool, right_half: bool = False) -> Painter:
    """Gota de 9x9 da barra acima da fome, no tamanho dos ícones do jogo."""

    def paint(t: Texture) -> None:
        t.grid("a=water0 b=charcoal1 c=charcoal1 d=charcoal1 e=charcoal2" if empty else "a=water0 b=water1 c=water2 d=water3 e=water4", SMALL_DROP)
        if right_half:
            t.clear(0, 0, 4, 9)

    return paint


texture("gui/sprites/hud/droplet_empty", 9, 9)(small_drop(True))
texture("gui/sprites/hud/droplet_full", 9, 9)(small_drop(False))
texture("gui/sprites/hud/droplet_half", 9, 9)(small_drop(False, right_half=True))


# ---------------------------------------------------------------------------------------------------------------------
# Almanaque e conquistas
# ---------------------------------------------------------------------------------------------------------------------

def nine_slice(name: str, width: int, height: int, border: int) -> None:
    METADATA[name] = {"gui": {"scaling": {"type": "nine_slice", "width": width, "height": height, "border": border}}}


@texture("gui/sprites/almanac/page", 64, 64)
def almanac_page(t: Texture) -> None:
    """Capa de couro com a página de pergaminho dentro."""
    cloud = t.patches(16)
    t.fill(0, 0, 64, 64, "leaf", lambda x, y: 0.9 + cloud(x, y) * 0.3 + t.noise(0.2))
    t.frame(0, 0, 64, 64, "leaf", 1.4)
    t.fill(3, 3, 61, 61, "paper", lambda x, y: 2.5 + cloud(x, y) * 0.35 + t.noise(0.12))
    t.frame(3, 3, 61, 61, "paper", 1.3)
    for x, y, sx, sy in ((0, 0, 1, 1), (63, 0, -1, 1), (0, 63, 1, -1), (63, 63, -1, -1)):
        for step in range(5):
            for along in range(5 - step):
                t.put(x + sx * step, y + sy * along, "gold", 2.6 - 0.35 * (step + along))


nine_slice("gui/sprites/almanac/page", 64, 64, 8)


@texture("gui/container/preparation", 176, 166)
def preparation_screen(t: Texture) -> None:
    """Fundo da tela da panela e do barril, nas cores das telas do jogo. As posições são as de PreparationMenu."""
    t.fill(0, 0, 176, 166, "charcoal", 0)
    t.fill(1, 1, 175, 165, "salt", 4)
    t.fill(3, 3, 175, 165, "stone", 1)
    t.fill(3, 3, 173, 163, "stone", 4)
    for x, y in ((0, 0), (1, 0), (0, 1), (175, 0), (174, 0), (175, 1), (0, 165), (1, 165), (0, 164), (175, 165), (174, 165), (175, 164)):
        t.clear(x, y, x + 1, y + 1)

    def slot(x: int, y: int, size: int = 18) -> None:
        t.fill(x, y, x + size, y + size, "salt", 4)
        t.fill(x, y, x + size - 1, y + size - 1, "charcoal", 2)
        t.fill(x + 1, y + 1, x + size - 1, y + size - 1, "stone", 2.5)

    for column in range(2):
        for row in range(2):
            slot(29 + column * 18, 16 + row * 18)
    slot(79, 42)
    slot(119, 21, 26)
    for column in range(9):
        for row in range(3):
            slot(7 + column * 18, 83 + row * 18)
        slot(7 + column * 18, 141)
    # A sombra da seta que PreparationScreen preenche.
    t.fill(76, 28, 90, 31, "stone", 2.5)
    for step in range(8):
        t.fill(90 + step, 22 + step, 91 + step, 37 - step, "stone", 2.5)


def almanac_tab(ramp: str, tone: float, outer: int) -> Painter:
    """Aba da página. outer é a coluna de fora, em que os cantos são arredondados."""

    def paint(t: Texture) -> None:
        t.fill(0, 0, 24, 24, ramp, lambda x, y: tone + t.noise(0.15))
        t.frame(0, 0, 24, 24, "leaf", 1.2)
        t.fill(1, 1, 23, 2, ramp, tone + 0.8)
        t.fill(1, 1, 2, 23, ramp, tone + 0.5)
        for y in (0, 23):
            t.clear(outer, y, outer + 1, y + 1)

    return paint


for side, outer in {"tab_left": 0, "tab_right": 23}.items():
    for state, tone in {"": 1.0, "_highlighted": 1.7, "_selected": 2.5}.items():
        texture("gui/sprites/almanac/" + side + state, 24, 24)(almanac_tab("paper", tone, outer))
        nine_slice("gui/sprites/almanac/" + side + state, 24, 24, 4)

# Ícones das abas e seções que não têm um item próprio.

sprite("gui/sprites/almanac/icon_recipes", "a=darkwood0 b=leaf0 c=leaf2 d=paper1 e=paper3 f=paper4 g=wood1 h=wood3 i=gold2 j=blood2", """
    ................
    .aaaaaa..aaaaaa.
    abeeeeeaaeeeeeba
    abeffffddffffeba
    abegggeddeeeeeba
    abeghgeddeiieeba
    abegggeddeiieeba
    abeeeeeddeeeeeba
    abegggeddejjjeba
    abeghgeddejjjeba
    abegggeddeeeeeba
    abeeeeeddeeeeeba
    abdddddaadddddba
    abccccccccccccba
    .aaaaaaaaaaaaaa.
    ................
    """)

sprite("gui/sprites/almanac/icon_lens", "a=darkwood0 b=copper1 c=copper3 d=glass2 e=glass3 f=glass4 g=wood1 h=wood3", """
    ................
    ....aaaaa.......
    ..aacccccaa.....
    .accdddddbba....
    .acdffeedeba....
    acdffeeeddeba...
    acdfeeeedddba...
    acdeeeedddeba...
    acdeeedddeeba...
    acddeddddeeba...
    .abdddddeeba....
    .abbdeeeebba....
    ..aabbbbbahga...
    ....aaaaa.ahga..
    ...........ahga.
    ............aa..
    """)

sprite("gui/sprites/almanac/icon_datapacks", "a=darkwood0 b=wood1 c=wood2 d=wood3 e=wood4 f=paper2 g=paper4 h=water2 i=leaf3 j=gold2", """
    ................
    .....aaaaaa.....
    ....agggggfa....
    ....aghhggfa....
    ....aggggjfa....
    ....agiiggfa....
    .aaaaggggjfaaaa.
    .aeeaghhggfaeda.
    .aedaaaaaaaadca.
    .aeddddddddddca.
    .addcccaacccdca.
    .addccajjaccdba.
    .addcccaacccdba.
    .accccccccccbba.
    .aaaaaaaaaaaaaa.
    ................
    """)


@texture("gui/advancements/backgrounds/wilds")
def advancement_background(t: Texture) -> None:
    """Chão de floresta que se repete atrás das conquistas."""
    cloud, moss = t.patches(8), t.patches(4)

    def tone(x: int, y: int) -> float:
        return 1.8 + cloud(x, y) * 0.7 + t.noise(0.35)

    t.fill(0, 0, 16, 16, "soil", tone)
    for y in range(16):
        for x in range(16):
            if moss(x, y) + t.noise(0.2) > 0.35:
                t.put(x, y, "leaf", 0.9 + cloud(x, y) * 0.5 + t.noise(0.3))
    for x, y in ((3, 4), (11, 2), (7, 10), (13, 13)):
        t.put(x, y, "maple", 1.5)
        t.put(x + 1, y, "maple", 1)


# ---------------------------------------------------------------------------------------------------------------------
# Partículas: brancas, porque o jogo as tinge e apaga aos poucos
# ---------------------------------------------------------------------------------------------------------------------

def footprint(rows: str) -> Painter:
    """x é a pisada inteira e o é a borda, meio apagada."""

    def paint(t: Texture) -> None:
        t.grid("x=salt4 o=salt4 s=salt3", rows)
        for y, row in enumerate(rows.split()):
            for x, letter in enumerate(row):
                if letter in "os":
                    t.fade(x, y, 150 if letter == "o" else 205)

    return paint


texture("particle/footprint_boot")(footprint("""
    ................
    ......oxxo......
    .....oxxxxo.....
    .....xssssx.....
    .....xxxxxx.....
    .....xssssx.....
    .....xxxxxx.....
    .....oxssxo.....
    ......xxxx......
    ......oooo......
    ......xxxx......
    .....oxssxo.....
    .....xxxxxx.....
    .....xssssx.....
    ......xxxx......
    ................
    """))
texture("particle/footprint_paw")(footprint("""
    ................
    ................
    .....oo..oo.....
    .....xx..xx.....
    ..oo.xx..xx.oo..
    ..xx.ox..xo.xx..
    ..xx........xx..
    ..ox..oxxo..xo..
    .....oxssxo.....
    ....oxssssxo....
    ....xxssssxx....
    ....xxxxxxxx....
    ....oxxooxxo....
    .....oo..oo.....
    ................
    ................
    """))


@texture("particle/breath")
def breath(t: Texture) -> None:
    """Nuvem branca de bordas suaves, com o miolo um pouco irregular."""
    cloud = t.patches(4)
    for y in range(16):
        for x in range(16):
            distance = math.hypot(x - 7.5, y - 7.5) / 7.5 + cloud(x, y) * 0.18
            alpha = round(235 * max(0.0, 1 - distance) ** 1.2)
            if alpha > 8:
                t.put(x, y, "salt", 4 if distance < 0.6 else 3)
                t.fade(x, y, alpha)


# ---------------------------------------------------------------------------------------------------------------------
# Bordas da tela, esticadas pelo jogo para cobrir a janela
# ---------------------------------------------------------------------------------------------------------------------

def edge_closeness(t: Texture, x: int, y: int) -> float:
    """0 no centro e 1 nos cantos, subindo só perto das bordas."""
    dx, dy = abs((x + 0.5) / t.width * 2 - 1), abs((y + 0.5) / t.height * 2 - 1)
    return min(1.0, (dx ** 5 + dy ** 5) ** 0.9)


@texture("misc/frost_vignette", 256, 144)
def frost_vignette(t: Texture) -> None:
    """Cristais que avançam das bordas: agulhas retas que se ramificam sobre uma névoa azulada."""
    needles = [[0.0] * t.width for _ in range(t.height)]
    for _ in range(230):
        side = t.random.randrange(4)
        along = t.random.random()
        x, y = ((along * t.width, 0.0), (along * t.width, t.height - 1.0), (0.0, along * t.height), (t.width - 1.0, along * t.height))[side]
        angle = (math.pi / 2, -math.pi / 2, 0.0, math.pi)[side] + t.noise(0.9)
        length = t.random.uniform(8, 30)
        for step in range(int(length)):
            strength = 1 - step / length
            offsets = [(0.0, 0.0)]
            if step % 5 == 4:
                offsets += [(math.cos(angle + turn) * reach, math.sin(angle + turn) * reach) for turn in (-1.05, 1.05) for reach in (1, 2, 3)]
            for ox, oy in offsets:
                px, py = int(x + ox), int(y + oy)
                if 0 <= px < t.width and 0 <= py < t.height:
                    needles[py][px] = max(needles[py][px], strength)
            x += math.cos(angle)
            y += math.sin(angle)
    cloud = t.patches(16)
    for y in range(t.height):
        for x in range(t.width):
            haze = edge_closeness(t, x, y) * (0.75 + 0.25 * cloud(x, y))
            alpha = round(255 * min(1.0, 0.7 * haze + 0.55 * needles[y][x] * min(1.0, 0.35 + haze * 2)))
            if alpha > 3:
                t.put(x, y, "ice", 1.5 + 2.5 * needles[y][x] + haze)
                t.fade(x, y, alpha)


@texture("misc/heat_vignette", 256, 144)
def heat_vignette(t: Texture) -> None:
    """Brilho quente e liso, em ondas largas como ar que treme."""
    cloud = t.patches(32)
    for y in range(t.height):
        for x in range(t.width):
            glow = edge_closeness(t, x, y) * (0.8 + 0.2 * cloud(x, y))
            alpha = round(230 * min(1.0, glow))
            if alpha > 3:
                t.put(x, y, "fire", 1.5)
                t.fade(x, y, alpha)


# ---------------------------------------------------------------------------------------------------------------------
# Armaduras vestidas: 64x32 no corpo adulto e 64x64 no filhote, com as caixas de HumanoidModel
# ---------------------------------------------------------------------------------------------------------------------

Face = tuple[int, int, int, int]


def box(u: int, v: int, width: int, height: int, depth: int) -> dict[str, Face]:
    """Faces de uma caixa do modelo, como (x, y, largura, altura) na textura."""
    return {
        "top": (u + depth, v, width, depth),
        "bottom": (u + depth + width, v, width, depth),
        "right": (u, v + depth, depth, height),
        "front": (u + depth, v + depth, width, height),
        "left": (u + depth + width, v + depth, depth, height),
        "back": (u + 2 * depth + width, v + depth, width, height),
    }


SIDES = ("right", "front", "left", "back")
SHADE = {"top": 0.6, "front": 0.2, "right": -0.1, "left": -0.1, "back": -0.2, "bottom": -0.8}


class Wearable:
    """Pinta as peças de um conjunto sobre as caixas do modelo."""

    def __init__(self, t: Texture, body: str, trim: tuple[str, float], sole: tuple[str, float]) -> None:
        self.t = t
        self.body = body
        self.trim = trim
        self.sole = sole

    def cover(self, faces: dict[str, Face], names: tuple[str, ...], start: int, end: int) -> None:
        """Material do corpo nas linhas de start até antes de end de cada face."""
        for name in names:
            x0, y0, width, height = faces[name]
            for y in range(max(0, start), min(height, end)):
                for x in range(width):
                    light = SHADE[name] - 0.05 * y - (0.5 if x in (0, width - 1) and width > 2 else 0)
                    self.t.put(x0 + x, y0 + y, self.body, body_tone(self.t, self.body, x0 + x, y0 + y, light))

    def stripe(self, faces: dict[str, Face], names: tuple[str, ...], row: int, material: tuple[str, float]) -> None:
        for name in names:
            x0, y0, width, height = faces[name]
            if 0 <= row < height:
                for x in range(width):
                    self.t.put(x0 + x, y0 + row, material[0], material[1] + SHADE[name] + self.t.noise(0.3))

    def lid(self, faces: dict[str, Face], name: str, material: tuple[str, float] | None = None) -> None:
        if material is None:
            self.cover(faces, (name,), 0, 99)
        else:
            x0, y0, width, height = faces[name]
            self.t.fill(x0, y0, x0 + width, y0 + height, material[0], lambda x, y: material[1] + self.t.noise(0.3))

    def helmet(self, faces: dict[str, Face], brim: int) -> None:
        """Touca que cobre até a linha brim, com o rosto aberto e abas nas laterais."""
        self.lid(faces, "top")
        self.cover(faces, SIDES, 0, brim)
        self.cover(faces, ("right", "left", "back"), brim, brim + 2)
        self.stripe(faces, ("front",), brim - 1, self.trim)
        self.stripe(faces, ("right", "left", "back"), brim + 1, self.trim)
        x0, y0, width, _ = faces["front"]
        for y in range(brim, brim + 2):
            for x in (x0, x0 + width - 1):
                self.t.put(x, y0 + y, self.body, body_tone(self.t, self.body, x, y, -0.4))

    def chest(self, faces: dict[str, Face]) -> None:
        height = faces["front"][3]
        self.lid(faces, "top")
        self.cover(faces, SIDES, 0, height)
        self.stripe(faces, SIDES, height - 1, self.trim)
        x0, y0, width, _ = faces["front"]
        middle = x0 + width // 2
        for y in range(height - 1):
            self.t.put(middle - 1, y0 + y, self.trim[0], self.trim[1] + 0.3 + self.t.noise(0.2))
            self.t.put(middle, y0 + y, self.trim[0], self.trim[1] - 0.7 + self.t.noise(0.2))
        for x in range(middle - 2, middle + 2):
            self.t.put(x, y0, self.trim[0], self.trim[1] + 0.4)
        if self.body == "suit":
            for y in range(2, max(4, height // 2 - 1)):
                self.t.put(middle - 1, y0 + y, "fire", 3.6 - (y - 2) * 0.6)
                self.t.put(middle, y0 + y, "fire", 2.8 - (y - 2) * 0.6)
            back_x, back_y, back_width, _ = faces["back"]
            for x in (back_x + 1, back_x + back_width - 2):
                self.t.fill(x, back_y + 1, x + 1, back_y + height - 1, "copper", lambda _, y: 2.6 + self.t.noise(0.3))

    def sleeve(self, faces: dict[str, Face], length: int) -> None:
        self.lid(faces, "top")
        self.cover(faces, SIDES, 0, length)
        self.stripe(faces, SIDES, length - 1, self.trim)

    def belt(self, faces: dict[str, Face], start: int) -> None:
        self.cover(faces, SIDES, start, 99)
        self.stripe(faces, SIDES, start, self.trim)

    def leg(self, faces: dict[str, Face], end: int) -> None:
        self.lid(faces, "top")
        self.cover(faces, SIDES, 0, end)
        self.stripe(faces, SIDES, end - 1, self.trim)
        if self.body == "suit":
            for name in ("right", "left"):
                x0, y0, width, _ = faces[name]
                x = x0 + width // 2
                self.t.fill(x, y0, x + 1, y0 + end - 1, "copper", lambda _, y: 2.8 + self.t.noise(0.3))

    def boot(self, faces: dict[str, Face], start: int) -> None:
        height = faces["front"][3]
        self.lid(faces, "bottom", self.sole)
        self.cover(faces, SIDES, start, height)
        if height > 1:
            self.stripe(faces, SIDES, start, self.trim)
            self.stripe(faces, SIDES, height - 1, self.sole)


WORN = {
    "fur": ("fur", ("fleece", 2.9), ("fur", 0.2)),
    "linen": ("linen", ("linen", 1.2), ("linen", 0.4)),
    "climate_suit": ("suit", ("copper", 2.4), ("suit", 0.2)),
}
FOOTWEAR = {
    "snow_boots": ("leather", ("fleece", 3.6), ("leather", 0.2)),
    "skis": ("iron", ("fleece", 3.4), ("blood", 2.2)),
}


def ski_binding(t: Texture, faces: dict[str, Face], row: int) -> None:
    """Fivela branca acima do esqui vermelho."""
    for name in SIDES:
        x0, y0, width, _ = faces[name]
        t.fill(x0, y0 + row, x0 + width, y0 + row + 1, "salt", lambda x, y: 3.4 + t.noise(0.3))


def worn_adult(name: str) -> Painter:
    def paint(t: Texture) -> None:
        wear = Wearable(t, *(WORN.get(name) or FOOTWEAR[name]))
        if name in WORN:
            wear.helmet(box(0, 0, 8, 8, 8), 4)
            wear.chest(box(16, 16, 8, 12, 4))
            wear.sleeve(box(40, 16, 4, 12, 4), 6 if name == "climate_suit" else 9)
        leg = box(0, 16, 4, 12, 4)
        wear.boot(leg, 6)
        if name == "skis":
            ski_binding(t, leg, 10)

    return paint


def worn_leggings(name: str) -> Painter:
    def paint(t: Texture) -> None:
        wear = Wearable(t, *WORN[name])
        wear.belt(box(16, 16, 8, 12, 4), 7)
        wear.leg(box(0, 16, 4, 12, 4), 10)

    return paint


def worn_baby(name: str) -> Painter:
    """Todas as peças em uma só textura, com o tronco, a cintura e os pés em caixas próprias."""

    def paint(t: Texture) -> None:
        wear = Wearable(t, *(WORN.get(name) or FOOTWEAR[name]))
        if name in WORN:
            wear.helmet(box(0, 0, 9, 8, 8), 4)
            wear.chest(box(0, 17, 6, 5, 3))
            wear.belt(box(0, 36, 6, 2, 3), 0)
            for v in (17, 25):
                wear.sleeve(box(30, v, 2, 5, 3), 4)
            for v in (17, 24):
                wear.leg(box(18, v, 3, 4, 3), 3)
        for v in (25, 29):
            foot = box(0, v, 3, 1, 3)
            wear.lid(foot, "top")
            wear.boot(foot, 0)

    return paint


for outfit in (*WORN, *FOOTWEAR):
    texture("entity/equipment/humanoid/" + outfit, 64, 32)(worn_adult(outfit))
    texture("entity/equipment/humanoid_baby/" + outfit, 64, 64)(worn_baby(outfit))
for outfit in WORN:
    texture("entity/equipment/humanoid_leggings/" + outfit, 64, 32)(worn_leggings(outfit))


# ---------------------------------------------------------------------------------------------------------------------
# Atlas
# ---------------------------------------------------------------------------------------------------------------------

def atlas(name: str, key: str, rows: str) -> None:
    sprite("gui/sprites/map/" + name, key, rows)


@texture("gui/sprites/map/badge")
def map_badge(t: Texture) -> None:
    """Placa clara, tingida no jogo com a cor do marcador."""
    t.disc(7.5, 7.5, 7.2, "salt", 3.2, 0.07)
    t.outline("charcoal", 0.5)
    for y in range(16):
        for x in range(16):
            if t.opaque(x, y) and math.hypot(x - 7.5, y - 7.5) < 5.4:
                t.put(x, y, "charcoal", 1.5)


atlas("player_arrow", "a=charcoal0 b=salt2 c=salt3 d=salt4 e=smoke3", """
    .......aa.......
    .......aa.......
    ......adca......
    ......adca......
    .....addcca.....
    .....addcca.....
    ....adddccca....
    ....adddccca....
    ...addddcccca...
    ...adddbeccca...
    ..adddbaaeccca..
    ..addba..aecca..
    .addba....aecca.
    .adba......aeca.
    .aaa........aaa.
    ................
    """)

atlas("wind_arrow", "a=water1 b=ice1 c=ice3 d=ice4", """
    .......aa.......
    ......adda......
    .....adccda.....
    ....adccccda....
    ...adccccccda...
    ..adccaccaccda..
    ..aaaaaccaaaaa..
    ......accba.....
    ......abcca.....
    .......accba....
    .......abcca....
    ......accba.....
    ......abcca.....
    .....accba......
    .....aaaa.......
    ................
    """)

atlas("weather_clear", "a=gold1 b=gold2 c=gold3 d=gold4", """
    ................
    .......bb.......
    ..b....bb....b..
    ...b........b...
    ......bbbb......
    .....bcddcb.....
    ....bcddddcb....
    .bb.bdddddcb.bb.
    .bb.bddddccb.bb.
    ....bcddccca....
    .....bcccca.....
    ......aaaa......
    ...b........b...
    ..b....bb....b..
    .......bb.......
    ................
    """)

atlas("weather_night", "a=frost1 b=petal2 c=petal3 d=petal4 e=gold3", """
    ................
    .....acca....e..
    ....acdca...eee.
    ...acdca.....e..
    ..acddca........
    ..acddca........
    .acdddca....e...
    .acdddca........
    .acddddca.......
    .acdddddcaa.....
    ..acddddddccca..
    ..abcddddddcca..
    ...abcddddcca...
    ....abbcccba....
    ......aaaa......
    ................
    """)

SKY_CLOUD = """
    ......abbba.....
    .....abdddcba...
    ..aaabddddddcba.
    .abbbddddddddcba
    abdddddddddddcca
    abddddddddddccca
    abcddddddcccccba
    .abccccccccccba.
    ..aaaaaaaaaaaa..
    """


def weather(name: str, cloud: str, key: str, rows: str) -> None:
    """Uma nuvem com o que cai dela."""

    def paint(t: Texture) -> None:
        t.grid(cloud, SKY_CLOUD, 0, 1)
        t.grid(key, rows, 0, 10)

    texture("gui/sprites/map/weather_" + name)(paint)


weather("cloudy", "a=smoke2 b=smoke3 c=smoke4 d=salt4", "e=smoke3 f=smoke4", """
    ................
    ....efffffe.....
    ................
    ..efffffe.......
    ................
    ................
    """)
weather("rain", "a=smoke1 b=smoke2 c=smoke3 d=smoke4", "e=water3 f=water4", """
    ...e...e...e....
    ..fe..fe..fe....
    .....e...e...e..
    ....fe..fe..fe..
    ..e...e...e.....
    .fe..fe..fe.....
    """)
weather("snow", "a=smoke2 b=smoke3 c=smoke4 d=salt4", "e=ice2 f=ice4", """
    ................
    ..f....f....f...
    .fef..fef..fef..
    ..f....f....f...
    ....f....f......
    ...fef..fef.....
    """)
weather("storm", "a=charcoal1 b=charcoal3 c=smoke2 d=smoke3", "e=gold1 f=gold3 g=gold4", """
    ......egge......
    .....eggfe......
    ....egggffe.....
    ......eggfe.....
    .....egge.......
    .....ee.........
    """)

atlas("icon_home", "a=darkwood0 b=brick1 c=brick2 d=brick3 e=linen2 f=linen3 g=wood1 h=gold3", """
    ................
    .......aa.......
    ......adda......
    .....addcca.....
    ....addccbca....
    ...addccccbca...
    ..addccccccbca..
    .aaaaaaaaaaaaaa.
    ..affffffffeea..
    ..afhhffggfeea..
    ..afhhffggfeea..
    ..affffgggfeea..
    ..affffgggeeea..
    ..aaaaaaaaaaaa..
    ................
    ................
    """)

atlas("icon_shelter", "a=darkwood0 b=wood1 c=wood2 d=wood3 e=wood4 f=charcoal1", """
    ................
    ..............a.
    .............ada
    ...........aadca
    .........aaddcba
    .......aaddccba.
    .....aaddcccba..
    ...aaddcccbaba..
    ..addcccbaafca..
    .adcccbaafffca..
    .acbbaaffffaca..
    .aaaafffffaeca..
    ..aeafffffaeca..
    ..aeafffffaeca..
    ..aaaaaaaaaaaa..
    ................
    """)

atlas("icon_village", "a=darkwood0 b=copper1 c=copper2 d=gold1 e=gold2 f=gold3 g=gold4", """
    ................
    ......aaaa......
    .....abccba.....
    ......acba......
    .....aeffea.....
    ....aegffeda....
    ....aegffeda....
    ....aegffeda....
    ...aeggfffeda...
    ...aegffffeda...
    ..aeggffffeeda..
    ..affffffffeea..
    ..addddddddddda.
    ...aaaabbaaaaa..
    ......abba......
    .......aa.......
    """)

atlas("icon_greenhouse", "a=glass0 b=glass2 c=glass4 d=leaf0 e=leaf2 f=leaf3 g=soil2", """
    ................
    ......aaaa......
    ....aabccbaa....
    ...abcbaabcba...
    ..abcb.aa.bcba..
    ..acb..aa..bca..
    .abc...ff...cba.
    .acb..effe..bca.
    .aaaaaaaaaaaaaa.
    .acb.fe.ef..bca.
    .acb..fef.f.bca.
    .acb.f.e.ee.bca.
    .acb..eeee..bca.
    .aggggggggggdga.
    .aaaaaaaaaaaaaa.
    ................
    """)

atlas("icon_forge", "a=charcoal0 b=charcoal2 c=charcoal4 d=iron4 e=fire2 f=fire3", """
    ................
    .......f........
    ....f..ef..f....
    .....f.fe.f.....
    ......effe......
    .aaaaaaaaaaaaa..
    .addddddddddcca.
    .accccccccccbaa.
    ..aabbccccbbaa..
    ....aabbbbaa....
    ......abba......
    ......abba......
    .....abccba.....
    ....abccccba....
    ....aaaaaaaa....
    ................
    """)

atlas("icon_mine", "a=charcoal0 b=iron1 c=iron3 d=iron4 e=wood1 f=wood3", """
    ................
    ....aaaaaaa.....
    ..aaddddddcaa...
    ..abcccccddcba..
    ...aaaaaafddcba.
    .......aeffcdca.
    ......aefeaacda.
    .....aefea.acdca
    ....aefea...acda
    ...aefea....acda
    ..aefea.....abca
    .aefea.......aba
    .afea........aa.
    .aaa............
    ................
    ................
    """)

atlas("icon_ice_cave", "a=frost0 b=frost2 c=ice1 d=ice3 e=ice4 f=charcoal0", """
    ................
    .....aaaaaa.....
    ...aacdeedcaa...
    ..acdeddddddca..
    ..adddcddcddba..
    .acdcffeffecdca.
    .addfffdffdfdba.
    .adcfffdfffffca.
    .acffffcfffffca.
    .adffffffffffba.
    .acffffffeffcba.
    .adffefffdffcba.
    .addfdffcddfdca.
    .acdcdcfcddcdba.
    .aaaaaaaaaaaaaa.
    ................
    """)

atlas("icon_camp", "a=darkwood0 b=canvas1 c=canvas2 d=canvas3 e=canvas4 f=charcoal1 g=fire2 h=fire3", """
    ................
    ......a..a......
    .......aa.......
    ......aeda......
    ......aedca.....
    .....aeddca.....
    .....aedffca....
    ....aeddffca....
    ....aedfffcca...
    ...aeddfhffca...
    ...aedffhgfcca..
    ..aeddfhhgffca..
    ..aedffhhggfcca.
    .aaaaaaaaaaaaaa.
    ................
    ................
    """)

atlas("icon_danger", "a=charcoal0 b=gold1 c=gold2 d=gold3 e=gold4", """
    ................
    .......aa.......
    ......adda......
    ......aeca......
    .....aedcca.....
    .....edaaca.....
    ....aedaacca....
    ....aedaacca....
    ...aeddaaccca...
    ...aeddaaccca...
    ..aedddddcccca..
    ..aedddaaccccba.
    .aeddddaacccccba
    .acccccccbbbbbba
    ..aaaaaaaaaaaaa.
    ................
    """)

atlas("icon_skull", "a=charcoal0 b=bone1 c=bone2 d=bone3 e=bone4", """
    ................
    ....aaaaaaaa....
    ...aeeeedddca...
    ..aeeeeeddddca..
    ..aeeeeddddddca.
    ..aeaaaddaaadca.
    ..adaaaddaaadca.
    ..adaaadcaaadca.
    ..acddcaadddcba.
    ...accdaacdcba..
    ....adddddcca...
    ....adadadaca...
    ....abababaca...
    .....aaaaaaa....
    ................
    ................
    """)

atlas("icon_star", "a=darkwood0 b=gold1 c=gold2 d=gold3 e=gold4", """
    ................
    .......aa.......
    ......aeda......
    ......aeda......
    .....aeedca.....
    .aaaaaeedcaaaaa.
    .aeeeeeeddddcba.
    ..aeeeeeddddba..
    ...aeeeeddcba...
    ....aeeddcca....
    ....aeddddca....
    ...aeeddccdca...
    ...aedcaabcca...
    ..aecba..abbca..
    ..aaa......aaa..
    ................
    """)

atlas("icon_sled", "a=darkwood0 b=wood1 c=wood2 d=wood4 e=iron3 f=iron4 g=leather3 h=leather1", """
    ................
    ................
    ....aaaaaaaa....
    ...aggggagggha..
    ...agggaaagga...
    ...agghhahhga...
    ...aaaaaaaaaaa..
    .aaddddddddddca.
    aeaccccccccccba.
    afaaabaaaabaaaa.
    afe.aba..aba....
    .afeaaaaaaaaaaa.
    ..afffffffffffea
    ...aaaaaaaaaaaa.
    ................
    ................
    """)

atlas("action_shown", "a=charcoal0 b=salt3 c=salt4 d=water2 e=water0", """
    ................
    ................
    ................
    .....aaaaaa.....
    ...aaccccccaa...
    ..accccddcccca..
    .acccdddddcccba.
    acccddecedddccba
    acccddeeeddcccba
    .acccdeeeddccba.
    ..accccddcccca..
    ...aabbbbbbaa...
    .....aaaaaa.....
    ................
    ................
    ................
    """)

atlas("action_hidden", "a=charcoal2 b=smoke2 c=smoke3 d=blood2 e=blood3", """
    ................
    ............dd..
    ...........ded..
    .....aaaaaded...
    ...aacccccdeda..
    ..acccbbcdedcca.
    .acccbbbdedbccba
    accccbbdedbbcccb
    acccccdedbbccccb
    .accccdedbccccb.
    ..accdedccccab..
    ...adedbbbbab...
    ...dedaaaaa.....
    ..ded...........
    ..dd............
    ................
    """)

atlas("action_edit", "a=darkwood0 b=gold1 c=gold2 d=gold3 e=blossom2 f=blossom3 g=wood4 h=smoke3", """
    ................
    ...........aa...
    ..........affa..
    .........ahfeea.
    ........adhheea.
    .......addchha..
    ......addccba...
    .....addccba....
    ....addccba.....
    ...addccba......
    ..aggccba.......
    ..agggba........
    .aagggaa........
    .aaaaa..........
    ................
    ................
    """)

atlas("action_share", "a=charcoal0 b=leaf2 c=leaf3 d=leaf4", """
    ................
    ................
    .........aa.....
    .........ada....
    .........adda...
    ....aaaaaaddda..
    ...addddddddcca.
    ..addcccccccccba
    ..adccccccccccba
    .adccbbbbbbccba.
    .adcbaaaaabcba..
    .adca....abba...
    .adca....aba....
    .aba.....aa.....
    ..a.............
    ................
    """)

atlas("action_delete", "a=charcoal0 b=blood1 c=blood2 d=blood3", """
    ................
    ................
    ..aaa......aaa..
    ..adca....adca..
    ..acdca..adcca..
    ...acdcaadcca...
    ....acdcdcca....
    .....acdcca.....
    .....adccba.....
    ....adccccba....
    ...adccaaccba...
    ..adcca..accba..
    ..acca....acba..
    ..aaa......aaa..
    ................
    ................
    """)

sprite("item/cartographer_compass", "a=darkwood0 b=copper1 c=copper2 d=copper3 e=copper4 f=paper2 g=paper3 h=paper4 i=blood2 j=iron1 k=leaf2", """
    ................
    .....aaaaaa.....
    ...aaedddddaa...
    ..aedffffffdca..
    ..adfghhkhgfca..
    .aedghhhhiigfcba
    .adfghhhiiihfcba
    .adfhhhiiihhfcba
    .adfkhhjjihhfcba
    .adfhhjjjhhhfcba
    .adfhjjjhhhhfcba
    .adfgjjhhhhgfcba
    .aedfghhkhgfcbba
    ..acdffffffccba.
    ..aaccccccbbaa..
    ....aaaaaaaa....
    """)


# ---------------------------------------------------------------------------------------------------------------------
# Linha de comando
# ---------------------------------------------------------------------------------------------------------------------

def paint_all() -> dict[str, Image.Image]:
    images = {}
    for name, (width, height, painter) in JOBS.items():
        canvas = Texture(name, width, height)
        painter(canvas)
        images[name] = canvas.image
    return images


def metadata_text(name: str) -> str:
    return json.dumps(METADATA[name], indent=2) + "\n"


def is_current(name: str, image: Image.Image) -> bool:
    path = TEXTURES / f"{name}.png"
    if not path.is_file():
        return False
    with Image.open(path) as saved:
        if saved.size != image.size or saved.convert("RGBA").tobytes() != image.tobytes():
            return False
    meta = TEXTURES / f"{name}.png.mcmeta"
    return meta.is_file() and meta.read_text("utf-8") == metadata_text(name) if name in METADATA else not meta.exists()


def save(name: str, image: Image.Image) -> None:
    path = TEXTURES / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)
    if name in METADATA:
        path.with_name(path.name + ".mcmeta").write_text(metadata_text(name), "utf-8", newline="\n")


def contact_sheet(images: dict[str, Image.Image], path: Path, prefix: str, cell: int = 80, columns: int = 14) -> None:
    chosen = [image for name, image in images.items() if name.startswith(prefix)]
    sheet = Image.new("RGBA", (columns * cell, -(-len(chosen) // columns) * cell), (92, 92, 102, 255))
    for index, image in enumerate(chosen):
        if image.height > image.width * 2:
            image = image.crop((0, 0, image.width, image.width))
        factor = max(1, (cell - 8) // max(image.size))
        large = image.resize((image.width * factor, image.height * factor), Image.Resampling.NEAREST)
        sheet.alpha_composite(large, (index % columns * cell + 4, index // columns * cell + 4))
    sheet.save(path)


def main() -> int:
    parser = argparse.ArgumentParser(description="Desenha todas as texturas do TerraCore.")
    parser.add_argument("--check", action="store_true", help="só confere se os arquivos do projeto estão atualizados")
    parser.add_argument("--sheet", type=Path, help="grava também uma folha de contato ampliada")
    parser.add_argument("--only", default="", help="prefixo das texturas que entram na folha, como item/")
    parser.add_argument("--cell", type=int, default=80, help="lado de cada quadro da folha, em pixels")
    options = parser.parse_args()

    images = paint_all()
    if options.sheet:
        contact_sheet(images, options.sheet, options.only, options.cell, max(1, 1120 // options.cell))
    known = {TEXTURES / f"{name}.png" for name in images}
    orphans = sorted(path.relative_to(TEXTURES).as_posix() for path in TEXTURES.rglob("*.png") if path not in known)
    stale = [name for name, image in images.items() if not is_current(name, image)]
    if options.check:
        for name in stale:
            print(f"desatualizada: {name}")
        for name in orphans:
            print(f"sem gerador: {name}")
        return 1 if stale or orphans else 0
    for name in stale:
        save(name, images[name])
    print(f"{len(images)} texturas, {len(stale)} gravadas em {TEXTURES.relative_to(ROOT).as_posix()}")
    for name in orphans:
        print(f"aviso: {name} não vem deste gerador")
    return 0


if __name__ == "__main__":
    sys.exit(main())
