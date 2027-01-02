"""Ensure WarStuff audio can be positioned in the world and has localized subtitles."""
import json
import struct
import unittest
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/warstuff"
SOUNDS_JSON = ASSETS / "sounds.json"
SOUND_DIR = ASSETS / "sounds"
LANG_DIR = ASSETS / "lang"


def load_json(path):
    with path.open("r", encoding="utf-8") as handle:
        return json.load(handle)


def reference_name(reference):
    if isinstance(reference, str):
        return reference
    if isinstance(reference, dict) and isinstance(reference.get("name"), str):
        return reference["name"]
    raise AssertionError(f"invalid sound reference: {reference!r}")


def read_exact(stream, size):
    data = stream.read(size)
    if len(data) != size:
        raise AssertionError("unexpected end of Ogg file")
    return data


def first_ogg_packet(path):
    packet = bytearray()
    with path.open("rb") as stream:
        while True:
            if read_exact(stream, 4) != b"OggS":
                raise AssertionError(f"{path}: missing OggS capture pattern")
            header = read_exact(stream, 23)
            if header[0] != 0:
                raise AssertionError(f"{path}: unsupported Ogg version {header[0]}")
            segment_count = header[22]
            segments = read_exact(stream, segment_count)
            payload = read_exact(stream, sum(segments))
            offset = 0
            for lace in segments:
                packet.extend(payload[offset:offset + lace])
                offset += lace
                if lace < 255:
                    return bytes(packet)


def vorbis_identification(path):
    packet = first_ogg_packet(path)
    if len(packet) < 30 or packet[:7] != b"\x01vorbis":
        raise AssertionError(f"{path}: missing Vorbis identification packet")
    version = struct.unpack_from("<I", packet, 7)[0]
    channels = packet[11]
    sample_rate = struct.unpack_from("<I", packet, 12)[0]
    return version, channels, sample_rate


class SoundAssetsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sounds = load_json(SOUNDS_JSON)
        cls.langs = {
            code: load_json(LANG_DIR / f"{code}.json")
            for code in ("en_us", "ru_ru")
        }

    def test_sound_references_and_subtitles(self):
        references = set()
        for event, data in self.sounds.items():
            with self.subTest(event=event):
                self.assertTrue(data["sounds"])
                for ref in data["sounds"]:
                    name = reference_name(ref)
                    self.assertTrue(name.startswith("warstuff:"))
                    references.add(name.removeprefix("warstuff:"))
                for lang in self.langs.values():
                    self.assertTrue(lang[data["subtitle"]].strip())
        self.assertEqual(references, {
            p.relative_to(SOUND_DIR).with_suffix("").as_posix()
            for p in SOUND_DIR.rglob("*.ogg")
        })

    def test_ogg_vorbis_mono_sample_rate(self):
        for path in SOUND_DIR.rglob("*.ogg"):
            with self.subTest(path=path.name):
                version, channels, rate = vorbis_identification(path)
                self.assertEqual((version, channels), (0, 1))
                self.assertIn(rate, (44100, 48000))

    def test_throw_flare_and_plane(self):
        # Short sounds have three takes so that repeats don't ring the same; the long plane pass needs one.
        for event, name, takes in [("grenade.throw", "grenade_throw", 3),
                                   ("flare.burst", "flare_burst", 3),
                                   ("airdrop.plane", "airdrop_plane", 1)]:
            with self.subTest(event=event):
                self.assertEqual([reference_name(ref) for ref in self.sounds[event]["sounds"]],
                                 ["warstuff:" + name + (f"_{i}" if i > 1 else "") for i in range(1, takes + 1)])


if __name__ == "__main__":
    unittest.main()