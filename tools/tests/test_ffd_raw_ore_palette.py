import importlib.util
import tempfile
import unittest
from pathlib import Path

from PIL import Image


SCRIPT = Path(__file__).resolve().parents[1] / "ffd_raw_ore_palette.py"
SPEC = importlib.util.spec_from_file_location("ffd_raw_ore_palette", SCRIPT)
palette = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(palette)


class RawOrePaletteTest(unittest.TestCase):
    def test_old_and_new_registration_functions(self):
        names = sorted(set(palette.BUILTINS) | set(palette.CUSTOM))
        for function in ("rawOreregister", "rawregister"):
            with self.subTest(function=function), tempfile.TemporaryDirectory() as directory:
                path = Path(directory) / "rawOre.zs"
                lines = ['// {}("Ignored", 0xffffff);'.format(function)]
                lines.extend('{}("{}", 0x{:06x});'.format(function, name, index)
                             for index, name in enumerate(names))
                path.write_text("\n".join(lines), encoding="utf-8")
                self.assertEqual(palette.palette_from_script(path),
                                 {name: index for index, name in enumerate(names)})

    def test_recolor_uses_target_hue_and_preserves_alpha(self):
        source = Image.frombytes("RGBA", (2, 1), bytes((
            255, 30, 40, 255, 0, 128, 5, 0,
        )))
        actual = palette.recolor(source, 0x740c0c)
        self.assertEqual(actual.tobytes(), bytes((116, 12, 12, 255, 58, 6, 6, 0)))


if __name__ == "__main__":
    unittest.main()
