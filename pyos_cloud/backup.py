"""Portable JSON .pycloud backups with legacy ZIP import support."""

from __future__ import annotations

import io
import json
import zipfile
from typing import Any

from . import __version__
from .store import validate_state

FORMAT_VERSION = 1
MAX_BACKUP_BYTES = 20 * 1024 * 1024


def export_backup(state: dict[str, Any]) -> bytes:
    """Create the shared JSON format used by the web app and Android APK."""
    payload = {
        "format": "pycloud",
        "format_version": FORMAT_VERSION,
        "app_version": __version__,
        "state": validate_state(state),
    }
    return (json.dumps(payload, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def import_backup(data: bytes) -> dict[str, Any]:
    if len(data) > MAX_BACKUP_BYTES:
        raise ValueError("Backup is too large (20 MB maximum).")

    # Current cross-platform format: UTF-8 JSON.
    try:
        payload = json.loads(data.decode("utf-8"))
        if not isinstance(payload, dict) or payload.get("format") != "pycloud":
            raise ValueError("Unrecognized backup format.")
        version = payload.get("format_version", payload.get("version"))
        if version != FORMAT_VERSION:
            raise ValueError("This .pycloud version is not supported.")
        return validate_state(payload.get("state"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        pass

    # Backward compatibility with early ZIP-based .pycloud backups.
    try:
        with zipfile.ZipFile(io.BytesIO(data), "r") as archive:
            names = set(archive.namelist())
            if not {"manifest.json", "state.json"}.issubset(names):
                raise ValueError("This is not a valid .pycloud backup.")
            manifest_info = archive.getinfo("manifest.json")
            state_info = archive.getinfo("state.json")
            if manifest_info.file_size > 64_000 or state_info.file_size > MAX_BACKUP_BYTES:
                raise ValueError("Backup contains an oversized metadata file.")
            manifest = json.loads(archive.read("manifest.json"))
            if manifest.get("format") != "pycloud":
                raise ValueError("Unrecognized backup format.")
            if manifest.get("format_version") != FORMAT_VERSION:
                raise ValueError("This .pycloud version is not supported.")
            state = json.loads(archive.read("state.json"))
    except (zipfile.BadZipFile, KeyError, json.JSONDecodeError) as exc:
        raise ValueError("The selected file is not a readable .pycloud backup.") from exc
    return validate_state(state)
