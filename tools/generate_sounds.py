#!/usr/bin/env python3
"""Sintetiza todos os sons do TerraCore. Nada é gravado nem copiado: cada onda sai das contas deste arquivo.

Uso, a partir da raiz do projeto (veja tools/requirements.txt):

    python tools/generate_sounds.py             grava os .ogg em src/main/resources
    python tools/generate_sounds.py --check     só confere se os arquivos estão atualizados
    python tools/generate_sounds.py --wav DIR   grava também cópias em .wav, para ouvir

Todo som é um laço sem emenda: o ruído nasce de um espectro, que já é periódico, os eventos dão a volta no fim do
arquivo e o eco é uma convolução circular. O acaso de cada som nasce do nome dele, então rodar de novo não muda nada.
"""

from __future__ import annotations

import argparse
import io
import math
import sys
import wave
import zlib
from pathlib import Path
from typing import Callable

try:
    import numpy as np
    import soundfile
except ModuleNotFoundError as missing:
    sys.exit(f"Falta {missing.name}. Rode: python -m pip install -r tools/requirements.txt")

ROOT = Path(__file__).resolve().parent.parent
SOUNDS = ROOT / "src/main/resources/assets/terracore/sounds"

RATE = 44100
# Quanto o Vorbis comprime, de 0 a 1. Sons de ambiente aguentam bem mais que música.
COMPRESSION = 0.75
# Diferença média aceita entre o arquivo e o som recém-sintetizado: versões do codificador variam no arredondamento.
TOLERANCE = 0.01

Signal = np.ndarray


class Loop:
    """Um laço estéreo e as ferramentas para enchê-lo."""

    def __init__(self, name: str, seconds: float) -> None:
        self.size = int(seconds * RATE)
        self.seconds = seconds
        self.time = np.arange(self.size) / RATE
        self.random = np.random.default_rng(zlib.crc32(name.encode()))
        self.data = np.zeros((self.size, 2))

    # Fontes

    def noise(self, shape: Callable[[Signal], Signal]) -> Signal:
        """Ruído com o espectro pedido, que recebe as frequências em Hz. Já nasce periódico e com RMS 1."""
        frequencies = np.fft.rfftfreq(self.size, 1 / RATE)
        phases = self.random.uniform(0, 2 * math.pi, frequencies.size)
        weights = shape(np.maximum(frequencies, 1))
        weights[0] = 0
        signal = np.fft.irfft(weights * np.exp(1j * phases), self.size)
        return signal / np.sqrt(np.mean(signal ** 2))

    def swell(self, slowest: int, fastest: int, low: float, high: float) -> Signal:
        """Curva lenta e periódica entre low e high, com a quantidade de voltas por laço nessa faixa."""
        curve = np.zeros(self.size)
        for turns in range(slowest, fastest + 1):
            curve += self.random.uniform(0.4, 1) / turns * np.sin(2 * math.pi * turns * self.time / self.seconds + self.random.uniform(0, 2 * math.pi))
        curve = (curve - curve.min()) / (curve.max() - curve.min())
        return low + (high - low) * curve

    def glide(self, frequency: Signal) -> Signal:
        """Seno cuja frequência varia. Um ajuste mínimo fecha um número inteiro de ciclos, sem estalo na volta."""
        cycles = np.cumsum(frequency) / RATE
        return np.sin(2 * math.pi * cycles * round(cycles[-1]) / cycles[-1])

    # Mistura

    def add(self, signal: Signal, pan: float = 0) -> None:
        """Soma um sinal do tamanho do laço. pan vai de -1, à esquerda, a 1, à direita."""
        angle = (pan + 1) * math.pi / 4
        self.data[:, 0] += signal * math.cos(angle)
        self.data[:, 1] += signal * math.sin(angle)

    def place(self, target: Signal, event: Signal, start: float) -> None:
        """Soma um evento curto a partir de start segundos, dando a volta no fim do laço."""
        np.add.at(target, (int(start * RATE) + np.arange(event.size)) % self.size, event)

    def echo(self, seconds: float, amount: float) -> None:
        """Espaço aberto em volta: cauda de ruído que decai, diferente em cada ouvido."""
        tail = int(seconds * RATE)
        for side in range(2):
            impulse = np.zeros(self.size)
            impulse[:tail] = self.random.normal(0, 1, tail) * np.exp(-5 * np.arange(tail) / tail)
            impulse /= np.sqrt(np.sum(impulse ** 2))
            wet = np.fft.irfft(np.fft.rfft(self.data[:, side]) * np.fft.rfft(impulse), self.size)
            self.data[:, side] += wet * amount

    def finish(self, peak: float) -> Signal:
        return self.data * peak / np.abs(self.data).max()


def times(seconds: float) -> Signal:
    return np.arange(int(seconds * RATE)) / RATE


def bump(size: int, attack: float) -> Signal:
    """Envelope que sobe em attack (fração da duração) e desce até zero, sem cantos."""
    position = np.arange(size) / size
    return np.where(position < attack, np.sin(np.pi / 2 * position / attack), np.cos(np.pi / 2 * (position - attack) / (1 - attack))) ** 2


def band(center: float, width: float) -> Callable[[Signal], Signal]:
    """Espectro em sino em volta de uma frequência, com a largura em oitavas."""
    return lambda frequencies: np.exp(-((np.log2(frequencies / center)) / width) ** 2)


JOBS: dict[str, tuple[float, float, Callable[[Loop], None]]] = {}


def sound(name: str, seconds: float, peak: float) -> Callable[[Callable[[Loop], None]], Callable[[Loop], None]]:
    """Registra a função que compõe um som."""

    def register(composer: Callable[[Loop], None]) -> Callable[[Loop], None]:
        JOBS[name] = seconds, peak, composer
        return composer

    return register


@sound("ambient/summer_cicadas", 10, 0.5)
def summer_cicadas(loop: Loop) -> None:
    """Cigarras: um chiado agudo que pulsa depressa e incha aos poucos, com três insetos em volta."""
    for center, pulses, pan, level in ((4300, 58, -0.6, 1.0), (5200, 71, 0.5, 0.8), (6100, 83, 0.1, 0.45)):
        rasp = loop.noise(band(center, 0.10)) * 0.7 + loop.noise(band(center * 1.5, 0.12)) * 0.25
        pulse = 0.5 + 0.5 * np.sin(2 * math.pi * pulses * loop.time)
        loop.add(rasp * (0.25 + 0.75 * pulse ** 2) * loop.swell(1, 4, 0.15, 1) * level, pan)
    loop.echo(0.35, 0.25)


@sound("ambient/summer_crickets", 8, 0.45)
def summer_crickets(loop: Loop) -> None:
    """Grilos: grupos de três ou quatro pulsos quase puros, cada inseto no próprio ritmo."""
    for pitch, chirps, pulses, pan, level in ((4450, 14, 3, -0.7, 1.0), (4720, 11, 4, 0.6, 0.8), (4180, 13, 3, 0.2, 0.5), (5050, 9, 4, -0.2, 0.3)):
        voice = np.zeros(loop.size)
        offset = loop.random.uniform(0, loop.seconds)
        for chirp in range(chirps):
            start = offset + chirp * loop.seconds / chirps + loop.random.uniform(-0.015, 0.015)
            for pulse in range(pulses):
                t = times(0.022)
                tone = np.sin(2 * math.pi * (pitch - 2500 * t) * t) + 0.12 * np.sin(4 * math.pi * pitch * t)
                loop.place(voice, tone * bump(t.size, 0.35) * (0.7 + 0.3 * pulse / pulses), start + pulse * 0.038)
        loop.add(voice * level, pan)
    loop.echo(0.5, 0.35)


@sound("ambient/howling_wind", 12, 0.75)
def howling_wind(loop: Loop) -> None:
    """Vento forte: massa grave de ar e três uivos que sobem e descem junto com as rajadas."""
    gust = loop.swell(1, 5, 0.35, 1)
    for pan in (-0.8, 0.8):
        loop.add(loop.noise(lambda f: 1 / (f ** 0.9) * np.exp(-(35 / f) ** 2)) * 0.75 * gust, pan)
        loop.add(loop.noise(band(700, 0.9)) * 0.16 * gust ** 2, pan)
    for center, reach, pan, level in ((310, 0.35, -0.45, 0.42), (465, 0.4, 0.5, 0.34), (720, 0.3, 0.05, 0.16)):
        bend = loop.swell(1, 4, -1, 1) * 0.5 + (gust - 0.7)
        # A frequência treme um pouco, para o uivo soar como ar e não como um instrumento.
        flutter = loop.noise(lambda f: np.where(f < 9, 1.0, 0.0))
        howl = loop.glide(center * 2 ** (bend * reach + flutter * 0.012))
        breath = 0.7 + 0.3 * loop.noise(lambda f: np.where(f < 30, 1.0, 0.0))
        loop.add(howl * np.clip(breath, 0, None) * loop.swell(2, 5, 0, 1) ** 1.5 * gust * level, pan)


def whistle(start: float, end: float, seconds: float, warble: float = 0, speed: float = 0) -> Signal:
    """Nota de passarinho: um assobio que desliza de uma frequência a outra, com trinado opcional."""
    t = times(seconds)
    frequency = start + (end - start) * t / seconds + warble * np.sin(2 * math.pi * speed * t)
    phase = 2 * math.pi * np.cumsum(frequency) / RATE
    return (np.sin(phase) + 0.08 * np.sin(2 * phase)) * bump(t.size, 0.25)


@sound("ambient/spring_birds", 16, 0.4)
def spring_birds(loop: Loop) -> None:
    """Pássaros espalhados, com silêncio entre as frases."""
    phrases: list[tuple[float, float, list[tuple[float, Signal]]]] = [
        # Duas notas, a segunda mais grave.
        (-0.7, 1.0, [(0, whistle(3900, 3750, 0.22)), (0.3, whistle(3150, 3050, 0.34))]),
        # Trinado curto que sobe.
        (0.6, 0.7, [(step * 0.085, whistle(4300 + 120 * step, 5200 + 120 * step, 0.06)) for step in range(6)]),
        # Pios soltos e agudos.
        (0.25, 0.5, [(0, whistle(5600, 4700, 0.07)), (0.16, whistle(5700, 4800, 0.07)), (0.5, whistle(5600, 4600, 0.09))]),
        # Gorjeio ondulado.
        (-0.3, 0.6, [(0, whistle(2900, 3500, 0.4, 260, 17)), (0.48, whistle(3700, 2800, 0.25))]),
    ]
    for (pan, level, notes), starts in zip(phrases, ((0.6, 5.2, 11.4), (2.4, 9.1), (3.9, 7.4, 13.2), (6.3, 14.6))):
        voice = np.zeros(loop.size)
        for start in starts:
            loudness = loop.random.uniform(0.7, 1)
            for delay, note in notes:
                loop.place(voice, note * loudness, start + delay)
        loop.add(voice * level, pan)
    loop.echo(0.9, 0.4)


@sound("ambient/winter_ice", 14, 0.4)
def winter_ice(loop: Loop) -> None:
    """Gelo que estala: cliques secos em grupos e, de vez em quando, a tensão que corre por uma placa grande."""
    left, right = np.zeros(loop.size), np.zeros(loop.size)
    for start in (0.9, 3.1, 4.7, 7.6, 9.2, 11.8):
        moment = start
        for _ in range(int(loop.random.integers(3, 8))):
            t = times(loop.random.uniform(0.012, 0.045))
            pitch = loop.random.uniform(1700, 5200)
            snap = (np.sin(2 * math.pi * pitch * t) * 0.6 + loop.random.normal(0, 0.5, t.size)) * np.exp(-t * loop.random.uniform(150, 320))
            loudness = loop.random.uniform(0.25, 1)
            side = loop.random.uniform(0.15, 0.85)
            loop.place(left, snap * loudness * (1 - side), moment)
            loop.place(right, snap * loudness * side, moment)
            moment += loop.random.exponential(0.07) + 0.012
    for start, pan in ((2.0, 0.25), (8.4, 0.75)):
        # No gelo os agudos chegam antes dos graves: o estalo vira um silvo que desce.
        t = times(0.5)
        frequency = 260 + 3000 * np.exp(-t * 16)
        zing = np.sin(2 * math.pi * np.cumsum(frequency) / RATE) * np.exp(-t * 9) * np.minimum(1, t * 400) * 0.35
        loop.place(left, zing * (1 - pan), start)
        loop.place(right, zing * pan, start)
    loop.data += np.stack((left, right), axis=1)
    loop.echo(1.4, 0.45)


def compose(name: str) -> Signal:
    seconds, peak, composer = JOBS[name]
    loop = Loop(name, seconds)
    composer(loop)
    return loop.finish(peak)


def encode(samples: Signal) -> bytes:
    buffer = io.BytesIO()
    with soundfile.SoundFile(buffer, "w", RATE, 2, "VORBIS", format="OGG", compression_level=COMPRESSION) as output:
        # Em blocos: o codificador reserva na pilha memória proporcional a cada escrita.
        for start in range(0, len(samples), 4096):
            output.write(samples[start:start + 4096])
    return buffer.getvalue()


def is_current(name: str, encoded: bytes) -> bool:
    """Compara o som, e não os bytes: o Ogg grava um número de série sorteado em cada arquivo."""
    path = SOUNDS / f"{name}.ogg"
    if not path.is_file():
        return False
    saved, saved_rate = soundfile.read(path)
    fresh, fresh_rate = soundfile.read(io.BytesIO(encoded))
    return saved_rate == fresh_rate and saved.shape == fresh.shape and float(np.sqrt(np.mean((saved - fresh) ** 2))) < TOLERANCE


def save_wav(path: Path, samples: Signal) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as output:
        output.setnchannels(2)
        output.setsampwidth(2)
        output.setframerate(RATE)
        output.writeframes((samples * 32767).astype("<i2").tobytes())


def main() -> int:
    parser = argparse.ArgumentParser(description="Sintetiza todos os sons do TerraCore.")
    parser.add_argument("--check", action="store_true", help="só confere se os arquivos do projeto estão atualizados")
    parser.add_argument("--wav", type=Path, help="grava também cópias em .wav nesta pasta")
    options = parser.parse_args()

    stale = {}
    for name in JOBS:
        samples = compose(name)
        if options.wav:
            save_wav(options.wav / f"{name}.wav", samples)
        encoded = encode(samples)
        if not is_current(name, encoded):
            stale[name] = encoded
    known = {SOUNDS / f"{name}.ogg" for name in JOBS}
    orphans = sorted(path.relative_to(SOUNDS).as_posix() for path in SOUNDS.rglob("*.ogg") if path not in known)
    if options.check:
        for name in stale:
            print(f"desatualizado: {name}")
        for name in orphans:
            print(f"sem gerador: {name}")
        return 1 if stale or orphans else 0
    for name, encoded in stale.items():
        path = SOUNDS / f"{name}.ogg"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(encoded)
    print(f"{len(JOBS)} sons, {len(stale)} gravados em {SOUNDS.relative_to(ROOT).as_posix()}")
    for name in orphans:
        print(f"aviso: {name} não vem deste gerador")
    return 0


if __name__ == "__main__":
    sys.exit(main())
