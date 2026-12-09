#!/usr/bin/env python3
"""Generates the Phase 8 in-app archive corpus fixtures (spec Part 9.3).

Mirrors the P7 probe corpus (same payload rule, same password
"teledrive-probe") in small, check-in-sized files. RAR creation needs
WinRAR, which does not exist here, so plain.rar is written by hand in
the RAR4 format with the STORE method (see write_rar4).

Run:  python3 make_fixtures.py            (writes into this directory)
Deps: py7zr, pyzipper (pip install py7zr pyzipper)
"""
import io
import os
import random
import struct
import sys
import tarfile
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
PASSWORD = b"teledrive-probe"

# ---------------------------------------------------------------- payload set
rng = random.Random(20261209)
PAYLOAD_BIN = rng.randbytes(40560)  # the probe's payload size, byte for byte

NOTE_TXT = b"TeleDrive archive corpus note.\n"
NOTES_MD = b"# Corpus notes\n\nA markdown file inside the archive.\n"
PAGE_HTML = b"<html><head><title>corpus</title></head><body><p>An HTML file inside the archive.</p></body></html>\n"
INNER_1 = b"First inner file.\n"
INNER_2 = b"Second inner file.\n"


def photo_jpg() -> bytes:
    # The repo's own test JPEG, so the media entry is a real decodable image.
    path = os.path.join(HERE, "..", "plain.jpg")
    with open(path, "rb") as fh:
        return fh.read()


def tone_mp3() -> bytes:
    # Minimal valid MPEG-1 Layer III frames (128 kbps, 44.1 kHz, silence).
    frame = b"\xff\xfb\x90\x00" + bytes(417 - 4)
    return frame * 40


def doc_pdf() -> bytes:
    return (
        b"%PDF-1.4\n"
        b"1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
        b"2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
        b"3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]>>endobj\n"
        b"trailer<</Root 1 0 R>>\n%%EOF\n"
    )


def clip_mp4() -> bytes:
    ftyp = struct.pack(">I4s4sI4s4s", 24, b"ftyp", b"isom", 512, b"isom", b"iso2")
    free = struct.pack(">I4s", 1024, b"free") + bytes(1024 - 8)
    return ftyp + free


def payload_files() -> dict:
    """path -> bytes for the standard payload tree (files only)."""
    return {
        "payload/payload": PAYLOAD_BIN,
        "payload/note.txt": NOTE_TXT,
        "payload/notes.md": NOTES_MD,
        "payload/page.html": PAGE_HTML,
        "payload/photo.jpg": photo_jpg(),
        "payload/tone.mp3": tone_mp3(),
        "payload/doc.pdf": doc_pdf(),
        "payload/clip.mp4": clip_mp4(),
        "payload/sub/inner-1.txt": INNER_1,
        "payload/sub/inner-2.txt": INNER_2,
    }


PAYLOAD_DIRS = ["payload/", "payload/sub/"]


def write_zip(path: str, aes: bool = False) -> None:
    files = payload_files()
    if aes:
        import pyzipper

        with pyzipper.AESZipFile(
            path, "w", compression=pyzipper.ZIP_DEFLATED, encryption=pyzipper.WZ_AES
        ) as zf:
            zf.setpassword(PASSWORD)
            zf.setencryption(pyzipper.WZ_AES, nbits=256)
            for name in PAYLOAD_DIRS:
                zf.writestr(name, b"")
            for name, data in files.items():
                zf.writestr(name, data)
    else:
        with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as zf:
            for name in PAYLOAD_DIRS:
                zf.writestr(zipfile.ZipInfo(name), b"")
            for name, data in files.items():
                zf.writestr(name, data)


def write_7z(path: str, files: dict, password=None, header_encryption=False) -> None:
    import py7zr

    stage = os.path.join(HERE, "_stage")
    os.makedirs(stage, exist_ok=True)
    try:
        for name, data in files.items():
            target = os.path.join(stage, name)
            os.makedirs(os.path.dirname(target), exist_ok=True)
            with open(target, "wb") as fh:
                fh.write(data)
        kwargs = {}
        if password is not None:
            kwargs["password"] = password
            kwargs["header_encryption"] = header_encryption
        with py7zr.SevenZipFile(path, "w", **kwargs) as zf:
            for name in files:
                zf.writeall(os.path.join(stage, name), name)
    finally:
        import shutil

        shutil.rmtree(stage, ignore_errors=True)


def write_tar(path: str, mode: str) -> None:
    files = payload_files()
    with tarfile.open(path, mode) as tf:
        for name in PAYLOAD_DIRS:
            info = tarfile.TarInfo(name)
            info.type = tarfile.DIRTYPE
            tf.addfile(info)
        for name, data in files.items():
            info = tarfile.TarInfo(name)
            info.size = len(data)
            tf.addfile(info, io.BytesIO(data))


def write_rar4(path: str) -> None:
    """A minimal RAR 4.x archive, STORE method, written by hand."""

    def block_crc(body: bytes) -> int:
        return zlib.crc32(body) & 0xFFFF

    out = bytearray()
    out += b"Rar!\x1a\x07\x00"  # marker block

    # main archive header: type, flags, size, reserved1(2), reserved2(4)
    body = struct.pack("<BHHHI", 0x73, 0x0000, 13, 0, 0)
    out += struct.pack("<H", block_crc(body)) + body

    def file_header(name: str, data: bytes, is_dir: bool) -> bytes:
        name_b = name.encode("utf-8")
        pack = 0 if is_dir else len(data)
        flags = 0xE000 if is_dir else 0x8000
        attr = (0o40755 << 16) if is_dir else (0o100644 << 16)
        head_size = 32 + len(name_b)
        body = struct.pack(
            "<BHHIIBIIBBHI",
            0x74,  # HEAD_TYPE: file header
            flags,
            head_size,
            pack,  # PACK_SIZE
            pack,  # UNP_SIZE (stored)
            3,  # HOST_OS: Unix
            (zlib.crc32(data) & 0xFFFFFFFF) if not is_dir else 0,  # FILE_CRC
            0x5A210000,  # FTIME (DOS format): 2025-01-01 00:00:00
            29,  # UNP_VER
            0x30,  # METHOD: store
            len(name_b),  # NAME_SIZE
            attr,  # ATTR
        )
        return struct.pack("<H", block_crc(body + name_b)) + body + name_b

    files = payload_files()
    for name in PAYLOAD_DIRS:
        # RAR directory entries carry the trailing slash in the name.
        out += file_header(name, b"", True)
    for name, data in files.items():
        out += file_header(name, data, False)
        out += data

    # end-of-archive block
    body = struct.pack("<BHH", 0x7B, 0x0000, 7)
    out += struct.pack("<H", block_crc(body)) + body

    with open(path, "wb") as fh:
        fh.write(out)


def main() -> int:
    plain_zip = os.path.join(HERE, "plain.zip")
    write_zip(plain_zip)
    write_zip(os.path.join(HERE, "password.zip"), aes=True)

    files = payload_files()
    write_7z(os.path.join(HERE, "plain.7z"), files)
    write_7z(
        os.path.join(HERE, "password.7z"),
        files,
        password=PASSWORD.decode(),
        header_encryption=True,
    )

    write_tar(os.path.join(HERE, "plain.tar"), "w")
    write_tar(os.path.join(HERE, "plain.tar.gz"), "w:gz")
    write_tar(os.path.join(HERE, "plain.tar.xz"), "w:xz")
    write_rar4(os.path.join(HERE, "plain.rar"))

    # nested: the 7z and the tar.gz inside one zip (the probe's shape)
    with zipfile.ZipFile(os.path.join(HERE, "nested.zip"), "w", zipfile.ZIP_DEFLATED) as zf:
        zf.write(os.path.join(HERE, "plain.7z"), "plain.7z")
        zf.write(os.path.join(HERE, "plain.tar.gz"), "plain.tar.gz")

    # media-inside: the media set at the root
    media = {
        "tone.mp3": tone_mp3(),
        "photo.jpg": photo_jpg(),
        "clip.mp4": clip_mp4(),
        "doc.pdf": doc_pdf(),
        "note.txt": NOTE_TXT,
        "notes.md": NOTES_MD,
        "page.html": PAGE_HTML,
        "payload": PAYLOAD_BIN,
    }
    with zipfile.ZipFile(os.path.join(HERE, "media-inside.zip"), "w", zipfile.ZIP_DEFLATED) as zf:
        for name, data in media.items():
            zf.writestr(name, data)

    # tiny-entry: one ~15 KB README (the Gate G2 case)
    line = (
        "This README is the only entry in tiny-entry.7z - a known-good "
        "minimal entry a guard must never refuse.\n"
    )
    readme = (line * 200).encode()[:15085]
    write_7z(os.path.join(HERE, "tiny-entry.7z"), {"README.txt": readme})

    # bengali names (the probe's exact names, built from code points)
    def u(*codes):
        return "".join(chr(c) for c in codes)

    amar = u(0x0986, 0x09AE, 0x09BE, 0x09B0)
    note_w = u(0x09A8, 0x09CB, 0x099F)
    porikkha = u(0x09AA, 0x09B0, 0x09C0, 0x0995, 0x09CD, 0x09B7, 0x09BE, 0x09B0)
    proshno = u(0x09AA, 0x09CD, 0x09B0, 0x09B6, 0x09CD, 0x09A8)
    gaan = u(0x0997, 0x09BE, 0x09A8)
    folder_w = u(0x09AB, 0x09CB, 0x09B2, 0x09CD, 0x09A1, 0x09BE, 0x09B0)
    bengali = {
        f"{amar} {note_w}.txt": b"Bengali filename test file.",
        f"{porikkha} {proshno}.txt": b"Bengali filename test file.",
        f"{gaan} {u(0x09E6, 0x09E7)}.mp3": tone_mp3(),
    }
    for i in range(1, 10):
        bengali[f"{note_w} {u(0x09E6 + i)}.txt"] = b"Numbered Bengali note."
    for i in range(1, 4):
        bengali[f"{amar} {folder_w}/inside-{i}.txt"] = b"File inside a Bengali-named folder."
    write_7z(os.path.join(HERE, "bengali-names.7z"), bengali)

    # solid-deep: 144 small entries, the payload last in a solid block
    deep = {}
    for i in range(1, 145):
        deep[f"deep/entry-{i:03d}.txt"] = f"Solid block filler entry {i}.\n".encode()
    deep["deep/payload"] = PAYLOAD_BIN
    write_7z(os.path.join(HERE, "solid-deep.7z"), deep)

    # corrupt: payload data damaged in place; central directory intact
    raw = bytearray(open(plain_zip, "rb").read())
    mid = len(raw) // 2
    for i in range(mid, mid + 64):
        raw[i] ^= 0xFF
    with open(os.path.join(HERE, "corrupt.zip"), "wb") as fh:
        fh.write(raw)
    # corrupt-truncated: the first 40% only
    with open(os.path.join(HERE, "corrupt-truncated.zip"), "wb") as fh:
        fh.write(raw[: int(len(raw) * 0.4)])

    # split volumes: plain.zip's bytes across .001 / .002
    blob = open(plain_zip, "rb").read()
    half = len(blob) // 2
    with open(os.path.join(HERE, "split.zip.001"), "wb") as fh:
        fh.write(blob[:half])
    with open(os.path.join(HERE, "split.zip.002"), "wb") as fh:
        fh.write(blob[half:])

    print("fixtures written to", HERE)
    return 0


if __name__ == "__main__":
    sys.exit(main())
