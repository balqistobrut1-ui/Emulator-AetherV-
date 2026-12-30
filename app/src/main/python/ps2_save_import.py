"""Transactional PS2 save-package importer based on the public-domain mymc code."""
import os
import ps2mc
import ps2save


def import_save(card_path, save_path):
    with open(save_path, "rb") as save_file:
        file_type = ps2save.detect_file_type(save_file)
        save_file.seek(0)
        save = ps2save.ps2_save_file()
        if file_type == "max":
            save.load_max_drive(save_file)
        elif file_type == "psu":
            save.load_ems(save_file)
        elif file_type == "cbs":
            save.load_codebreaker(save_file)
        elif file_type == "sps":
            save.load_sharkport(save_file)
        elif file_type == "psv":
            save.load_psv(save_file)
        else:
            raise ValueError(
                "Format save tidak dikenali. Format yang didukung: PSU, MAX, CBS, SPS, PSV."
            )

    directory = save.get_directory()[8]
    file_count = save.get_directory()[2]
    with open(card_path, "r+b") as card_file:
        card = ps2mc.ps2mc(card_file, False)
        try:
            card.import_save_file(save, False, None)
            card.flush()
            if not card.check():
                raise RuntimeError("Pemeriksaan filesystem memory card gagal setelah impor.")
        finally:
            card.close()
        card_file.flush()
        os.fsync(card_file.fileno())

    return "\t".join((file_type.upper(), directory, str(file_count)))


def format_memory_card(card_path):
    """Create and verify a standard 8 MiB PS2 memory-card image."""
    with open(card_path, "w+b") as card_file:
        card = ps2mc.ps2mc(card_file, True, (True, 512, 16, 16384))
        try:
            card.flush()
            if not card.check():
                raise RuntimeError("Pemeriksaan kartu gagal setelah format.")
        finally:
            card.close()
        card_file.flush()
        os.fsync(card_file.fileno())

    with open(card_path, "r+b") as card_file:
        check_card = ps2mc.ps2mc(card_file, False)
        try:
            if not check_card.check():
                raise RuntimeError("Image kartu hasil format tidak valid.")
        finally:
            check_card.close()
    return os.path.getsize(card_path)
