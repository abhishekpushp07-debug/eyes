"""Render mono 48 kHz signed 16-bit little-endian PCM before intake normalization."""

import hashlib
import re
import subprocess
import tomllib
from pathlib import Path


def room_filter(name: str, additions: dict | None = None) -> str:
    with Path(__file__).with_name("presets.toml").open("rb") as source:
        rooms = tomllib.load(source)["rooms"]
    if additions is None:
        additions = {}
    if not isinstance(additions, dict):
        raise ValueError("expected a table of extra rooms")
    for key, settings in additions.items():
        if not isinstance(key, str) or not re.fullmatch("[a-z][a-z0-9_]{0,31}", key) or key in rooms:
            raise ValueError("invalid or reserved room name")
        if not isinstance(settings, dict) or set(settings) != {"highpass", "lowpass"}:
            raise ValueError("expected highpass and lowpass in Hz")
        low, high = settings["highpass"], settings["lowpass"]
        if type(low) is not int or type(high) is not int or not 20 <= low < high <= 20000:
            raise ValueError("invalid room band")
        rooms[key] = f"highpass=f={low},lowpass=f={high}"
    if not isinstance(name, str) or name not in rooms:
        raise ValueError("unknown room")
    return rooms[name]


def treat(dry: bytes, name: str, *, encoder: Path, expected_sha256: str, additions: dict | None = None) -> bytes:
    """Return wet PCM only. The caller retains the original outside the shipping tree."""
    chain = room_filter(name, additions)
    if not isinstance(dry, bytes) or not dry or len(dry) % 2:
        raise ValueError("expected whole mono s16le samples")
    binary = encoder.resolve(strict=True)
    if hashlib.sha256(binary.read_bytes()).hexdigest() != expected_sha256:
        raise ValueError("FFmpeg differs from the intake pin")
    pcm = ["-f", "s16le", "-ar", "48000", "-ac", "1"]
    command = [str(binary), "-nostdin", "-v", "error", "-filter_threads", "1",
               *pcm, "-i", "pipe:0", "-af", chain, *pcm, "pipe:1"]
    result = subprocess.run(command, input=dry, capture_output=True, timeout=90)
    if result.returncode or len(result.stdout) < len(dry) or len(result.stdout) % 2:
        raise ValueError("room render failed or lost samples")
    return result.stdout
