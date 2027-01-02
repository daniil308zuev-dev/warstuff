"""Варианты звуков и фон комплекса.

    python -m pip install numpy soundfile
    python tools/sound_variants.py

Вторые и третьи варианты получаются из уже лежащих в репозитории записей: другая высота,
окраска, раннее отражение и рисунок громкости. Гул генератора, сирена и фон синтезируются.
Скрипт дописывает варианты в sounds.json и не трогает исходные файлы.
"""
import json
from pathlib import Path

import numpy as np
import soundfile as sf

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/warstuff"
SOUNDS = ASSETS / "sounds"
RATE = 44100
# Пролёт самолёта звучит редко и один раз, ему варианты не нужны.
SINGLE = {"airdrop_plane"}
# Сигналы и щелчки приборов должны узнаваться, поэтому меняются едва заметно.
GENTLE = {"radio_ping", "radio_static", "nvg_on", "nvg_off", "binoculars_zoom", "map_pencil"}


def rng(name):
    return np.random.default_rng(int.from_bytes(name.encode(), "little") % (2 ** 63))


def spectrum(signal, rate, gain):
    """Фильтр по функции усиления от частоты. Для циклов работает без шва."""
    f = np.fft.rfftfreq(len(signal), 1 / rate)
    return np.fft.irfft(np.fft.rfft(signal) * gain(f), len(signal))


def noise(n, rate, low, high, r):
    soft = lambda f: 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4)
    out = spectrum(r.standard_normal(n), rate, soft)
    return out / np.abs(out).max()


def write(name, data, peak):
    data = np.asarray(data, dtype=np.float64)
    data = data / np.abs(data).max() * peak
    # Кодировщик Vorbis в libsndfile падает на очень длинных блоках, поэтому пишем частями.
    with sf.SoundFile(SOUNDS / f"{name}.ogg", "w", RATE, 1, format="OGG", subtype="VORBIS") as out:
        for start in range(0, len(data), 4096):
            out.write(data[start:start + 4096].astype(np.float32))


def variant(name, number):
    data, rate = sf.read(SOUNDS / f"{name}.ogg", dtype="float64", always_2d=True)
    data = data[:, 0]
    r = rng(f"{name}{number}")
    sign = -1 if number == 2 else 1
    gentle = name in GENTLE
    speed = 1 + sign * (r.uniform(0.012, 0.022) if gentle else r.uniform(0.055, 0.09))
    length = int(len(data) * RATE / rate / speed)
    out = np.interp(np.linspace(0, len(data) - 1, length), np.arange(len(data)), data)
    tilt = sign * (0.06 if gentle else 0.22)
    out = spectrum(out, RATE, lambda f: np.clip((np.maximum(f, 60) / 900) ** tilt, 0.45, 2.0))
    if not gentle:
        knots = r.uniform(0.78, 1.15, max(3, int(length / RATE * 14)))
        out *= np.interp(np.linspace(0, len(knots) - 1, length), np.arange(len(knots)), knots)
        delay = int(RATE * r.uniform(0.011, 0.027))
        echo = np.zeros(length)
        echo[delay:] = out[:length - delay]
        out += echo * r.uniform(0.12, 0.24)
    fade = min(200, length // 8)
    out[-fade:] *= np.linspace(1, 0, fade)
    write(f"{name}_{number}", out, min(0.97, np.abs(data).max()))


def generator_loop():
    """Четырёхцилиндровый дизель, 4 секунды, начало точно стыкуется с концом."""
    n = 4 * RATE
    t = np.arange(n) / RATE
    r = rng("generator")
    out = np.zeros(n)
    for harmonic in range(1, 26):
        weight = (1.0 if harmonic % 4 == 0 else 0.45) / harmonic ** 0.85
        out += weight * np.sin(2 * np.pi * 12.5 * harmonic * t + r.uniform(0, 6.28))
    # Удары поршней: короткие всплески шума 25 раз в секунду, чуть разные по силе.
    strokes = np.zeros(n)
    for k in range(100):
        at = int(k * n / 100)
        span = int(RATE * 0.022)
        index = (at + np.arange(span)) % n
        strokes[index] += r.uniform(0.7, 1.0) * np.exp(-np.arange(span) / (RATE * 0.005))
    out = out / np.abs(out).max() + 0.55 * strokes * noise(n, RATE, 180, 1500, r)
    out += 0.10 * noise(n, RATE, 700, 3200, r)
    out *= 1 + 0.06 * np.sin(2 * np.pi * 0.5 * t)
    write("generator_loop", np.tanh(out * 1.2), 0.7)


def alarm_siren():
    n = 2 * RATE
    t = np.arange(n) / RATE
    pitch = 430 + 330 * np.sin(np.pi * t / 2) ** 2
    phase = 2 * np.pi * np.cumsum(pitch) / RATE
    out = sum(np.sin(k * phase) / k ** 1.1 for k in (1, 2, 3, 5))
    out = spectrum(out, RATE, lambda f: 1 / (1 + (f / 2600) ** 4))
    for delay, gain in ((0.061, 0.35), (0.113, 0.22), (0.187, 0.13)):
        d = int(delay * RATE)
        out[d:] += out[:-d] * gain
    edge = int(0.05 * RATE)
    out[:edge] *= np.linspace(0, 1, edge)
    out[-edge:] *= np.linspace(1, 0, edge)
    write("alarm_siren", out, 0.8)


def swell(n, edge):
    e = int(edge * RATE)
    shape = np.ones(n)
    shape[:e] = np.sin(np.linspace(0, np.pi / 2, e)) ** 2
    shape[-e:] = shape[:e][::-1]
    return shape


def complex_server(number):
    r = rng(f"server{number}")
    n = int(2.6 * RATE)
    t = np.arange(n) / RATE
    out = 0.5 * noise(n, RATE, 250, 1800, r)
    out += 0.22 * np.sin(2 * np.pi * 120 * t) + 0.10 * np.sin(2 * np.pi * (610 + 30 * number) * t)
    for _ in range(3 + number):
        at, span = int(r.uniform(0.4, 2.1) * RATE), int(r.uniform(0.03, 0.07) * RATE)
        tone = r.choice([1320, 1760, 2093])
        out[at:at + span] += 0.16 * np.sin(2 * np.pi * tone * t[:span]) * np.hanning(span)
    write(f"complex_server{'' if number == 1 else f'_{number}'}", out * swell(n, 0.5), 0.5)


def complex_lamp(number):
    r = rng(f"lamp{number}")
    n = int(r.uniform(0.7, 1.1) * RATE)
    t = np.arange(n) / RATE
    out = sum(np.sin(2 * np.pi * 100 * k * t) / k ** 0.6 for k in range(1, 22, 2)) / 4
    gate = np.repeat(r.random(n // 900 + 1) > 0.35, 900)[:n].astype(float)
    gate = spectrum(gate, RATE, lambda f: 1 / (1 + (f / 400) ** 2))
    out = out * gate + 0.25 * gate * noise(n, RATE, 2500, 7000, r)
    write(f"complex_lamp{'' if number == 1 else f'_{number}'}", out * swell(n, 0.04), 0.5)


def complex_creak(number):
    r = rng(f"creak{number}")
    n = int(2.8 * RATE)
    t = np.arange(n) / RATE
    out = np.zeros(n)
    if number < 3:
        # Прерывистое трение: частота толчков плывёт, металл отвечает своими тонами.
        pace = np.interp(t, [0, 1.0, 2.0, 2.8], r.uniform(24, 70, 4))
        pulses = np.diff(np.floor(np.cumsum(pace) / RATE), prepend=0) * r.uniform(0.5, 1, n)
        span = int(0.5 * RATE)
        ring = sum(np.exp(-t[:span] * r.uniform(7, 18)) * np.sin(2 * np.pi * f * t[:span]) / (i + 1) ** 0.5
                   for i, f in enumerate(r.uniform(0.94, 1.06, 6) * np.array([187, 331, 524, 790, 1130, 1710])))
        size = 2 ** int(np.ceil(np.log2(n + span)))
        out = np.fft.irfft(np.fft.rfft(pulses, size) * np.fft.rfft(ring, size), size)[:n] * swell(n, 0.9)
    else:
        # Капли воды с отголоском пустого коридора.
        for at in (0.15, 1.25, 1.62):
            span = int(0.09 * RATE)
            drop = np.sin(2 * np.pi * np.cumsum(np.linspace(780, 1500, span)) / RATE) * np.exp(-t[:span] * 45)
            start = int(at * RATE)
            out[start:start + span] += drop * r.uniform(0.6, 1)
    dry = out.copy()
    for i in range(1, 9):
        d = int(0.083 * i * RATE)
        out[d:] += dry[:-d] * 0.55 ** i
    out[-4000:] *= np.linspace(1, 0, 4000)
    write(f"complex_creak{'' if number == 1 else f'_{number}'}", out, 0.55)


NEW = {
    "generator.loop": ["generator_loop"],
    "alarm.siren": ["alarm_siren"],
    "complex.server": ["complex_server", "complex_server_2"],
    "complex.lamp": ["complex_lamp", "complex_lamp_2"],
    "complex.creak": ["complex_creak", "complex_creak_2", "complex_creak_3"],
}


def main():
    path = ASSETS / "sounds.json"
    table = json.loads(path.read_text(encoding="utf-8"))
    for event, data in table.items():
        if event in NEW:
            continue
        name = data["sounds"][0].removeprefix("warstuff:")
        if name in SINGLE:
            continue
        for number in (2, 3):
            variant(name, number)
        data["sounds"] = [f"warstuff:{name}"] + [f"warstuff:{name}_{k}" for k in (2, 3)]
    generator_loop()
    alarm_siren()
    for number in (1, 2):
        complex_server(number)
        complex_lamp(number)
    for number in (1, 2, 3):
        complex_creak(number)
    for event, names in NEW.items():
        table[event] = {"subtitle": "subtitles.warstuff." + event.replace(".", "_"),
                        "sounds": [f"warstuff:{name}" for name in names]}
    path.write_text(json.dumps(table, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(len(table), "events,", len(list(SOUNDS.glob("*.ogg"))), "files")


if __name__ == "__main__":
    main()
