import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "python")))

import ps2mc
import ps2mc_dir
import ps2save
import ps2_save_import


class MemoryCardSaveImportTest(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.card_path = os.path.join(self.temp_dir.name, "card.ps2")
        self.save_path = os.path.join(self.temp_dir.name, "complete.psu")
        self.payload = b"AetherV PS2 save import test payload"

        with open(self.card_path, "w+b") as card_file:
            card = ps2mc.ps2mc(
                card_file,
                True,
                (True, 512, 16, 16384)
            )
            card.close()

        save = ps2save.ps2_save_file()
        timestamp = ps2mc_dir.tod_now()
        save.set_directory((
            ps2mc_dir.DF_RWX | ps2mc_dir.DF_DIR | ps2mc_dir.DF_0400 | ps2mc_dir.DF_EXISTS,
            0,
            1,
            timestamp,
            0,
            0,
            timestamp,
            0,
            "BASLUS-TEST"
        ))
        save.set_file(0, (
            ps2mc_dir.DF_RWX | ps2mc_dir.DF_FILE | ps2mc_dir.DF_0400 | ps2mc_dir.DF_EXISTS,
            0,
            len(self.payload),
            timestamp,
            0,
            0,
            timestamp,
            0,
            "DATA.BIN"
        ), self.payload)
        with open(self.save_path, "wb") as save_file:
            save.save_ems(save_file)

    def tearDown(self):
        self.temp_dir.cleanup()

    def test_psu_is_inserted_and_readable_from_card(self):
        result = ps2_save_import.import_save(self.card_path, self.save_path)
        self.assertEqual(result.split("\t")[0], "PSU")

        with open(self.card_path, "r+b") as card_file:
            card = ps2mc.ps2mc(card_file)
            try:
                save_file = card.open("/BASLUS-TEST/DATA.BIN", "rb")
                try:
                    self.assertEqual(save_file.read(), self.payload)
                finally:
                    save_file.close()
                self.assertTrue(card.check())
            finally:
                card.close()

    def test_format_creates_valid_8mb_card_image(self):
        formatted_path = os.path.join(self.temp_dir.name, "formatted.ps2")
        size = ps2_save_import.format_memory_card(formatted_path)
        self.assertEqual(size, 16_384 * 528)  # 512 data + 16 ECC bytes per page
        with open(formatted_path, "r+b") as card_file:
            card = ps2mc.ps2mc(card_file)
            try:
                self.assertTrue(card.check())
            finally:
                card.close()

    def test_unknown_package_is_rejected(self):
        invalid_path = os.path.join(self.temp_dir.name, "invalid.bin")
        with open(invalid_path, "wb") as invalid_file:
            invalid_file.write(b"not a PS2 save package")
        with self.assertRaises(ValueError):
            ps2_save_import.import_save(self.card_path, invalid_path)


if __name__ == "__main__":
    unittest.main()
