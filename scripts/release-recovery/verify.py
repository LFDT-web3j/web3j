#!/usr/bin/env python3
"""Verify and recover only the original, unpublished Web3j 6.2.0 payload."""

import base64
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

CENTRAL = "https://repo.maven.apache.org/maven2/"
RECOVERABLE = {"hosted-providers", "parity", "rlp", "tuples", "utils"}
PINS = {
    "release-checksums.sha256": "279b9a76dbee865bb34ad3a469b09ca08162b8284c5f8746117ccc4cdcde3e5b",
    "release-expected-files.txt": "82e4d08de3a5df32be2d52aaec678c6f80ffce876f64fcbea464185f967b3739",
    "release-metadata.txt": "76cf82a516fed55407daff24849b8e366b73b5b186d3345e397c9e3221b6f504",
}


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def inventory(root):
    for name, expected in PINS.items():
        if digest(root / name) != expected:
            raise RuntimeError("Original release identity mismatch: " + name)
    checksums = {}
    for line in (root / "release-checksums.sha256").read_text().splitlines():
        expected, name = line.split("  ", 1)
        path = root / name
        if path.is_symlink() or not path.resolve().is_relative_to(root.resolve()):
            raise RuntimeError("Unsafe artifact path: " + name)
        if digest(path) != expected:
            raise RuntimeError("Original artifact checksum mismatch: " + name)
        checksums[name] = expected
    actual = {str(path.relative_to(root)) for path in root.rglob("*") if path.is_file()}
    if actual != set(checksums) | set(PINS):
        raise RuntimeError("Unexpected files in the original release artifact")
    primary = (root / "release-expected-files.txt").read_text().splitlines()
    if len(checksums) != 326 or len(primary) != 65 or len(set(primary)) != 65:
        raise RuntimeError("Unexpected release inventory")
    return {name: checksums[name] for name in primary}


def fetch(name):
    url = CENTRAL + name.split("/staging-deploy/", 1)[1]
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url, timeout=60) as response:
                return response.read()
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return None
            if error.code not in (429, 500, 502, 503, 504) or attempt == 2:
                raise
        except (urllib.error.URLError, TimeoutError):
            if attempt == 2:
                raise
        time.sleep(3 * (attempt + 1))


def missing_modules(primary):
    presence = {}
    with ThreadPoolExecutor(max_workers=8) as executor:
        for name, body in zip(primary, executor.map(fetch, primary)):
            module = name.split("/", 1)[0]
            if body is not None and hashlib.sha256(body).hexdigest() != primary[name]:
                raise RuntimeError("Published artifact differs from original staging: " + name)
            presence.setdefault(module, []).append(body is not None)
    missing = []
    for module, files in sorted(presence.items()):
        if any(files) and not all(files):
            raise RuntimeError("Partial publication; inspect before retrying: " + module)
        if not any(files):
            if module not in RECOVERABLE:
                raise RuntimeError("Previously published module is unavailable: " + module)
            missing.append(module)
    return missing


def output(name, value):
    print(f"{name}={value}", flush=True)
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a") as destination:
            destination.write(f"{name}={value}\n")


def detached_signature(body, home):
    result = subprocess.run(
        ["gpg", "--batch", "--homedir", str(home), "--dearmor"],
        input=body, capture_output=True, check=True,
    )
    packet = result.stdout
    # JReleaser wraps the signature packet in an uncompressed OpenPGP message.
    # Unwrap only that container in memory; GPG still verifies the original signature.
    if packet.startswith(b"\xa3\x00"):
        return packet[2:]
    return packet


def verify_signatures_and_checksums(root, primary):
    public_key = os.environ["JRELEASER_GPG_PUBLIC_KEY"].encode()
    if not public_key.startswith(b"-----BEGIN PGP"):
        public_key = base64.b64decode(public_key, validate=True)
    with tempfile.TemporaryDirectory(prefix="release-620-signatures-") as temporary:
        home = Path(temporary)
        subprocess.run(
            ["gpg", "--batch", "--homedir", str(home), "--import"],
            input=public_key, capture_output=True, check=True,
        )
        auxiliary = [name + "." + suffix for name in primary
                     for suffix in ("md5", "sha1", "sha256", "sha512", "asc")]
        with ThreadPoolExecutor(max_workers=8) as executor:
            for name, body in zip(auxiliary, executor.map(fetch, auxiliary)):
                if body is None:
                    raise RuntimeError("Missing release signature/checksum: " + name)
                original, suffix = name.rsplit(".", 1)
                if suffix == "asc":
                    signature = home / "artifact.asc"
                    signature.write_bytes(detached_signature(body, home))
                    result = subprocess.run(
                        ["gpg", "--batch", "--no-auto-key-retrieve", "--homedir", str(home),
                         "--verify", str(signature), str(root / original)],
                        capture_output=True,
                    )
                    if result.returncode != 0:
                        print(result.stderr.decode(errors="replace"), file=sys.stderr)
                        raise RuntimeError("Invalid release signature: " + original)
                else:
                    expected = hashlib.new(suffix, (root / original).read_bytes()).hexdigest()
                    if body.decode("ascii").strip().lower() != expected:
                        raise RuntimeError("Invalid published checksum: " + name)
    print("Verified all 65 public payloads, 65 signatures and 260 checksum sidecars.")


def main():
    command, directory, *arguments = sys.argv[1:]
    root = Path(directory)
    primary = inventory(root)
    if command == "prepare" and not arguments:
        output("modules", json.dumps(missing_modules(primary), separators=(",", ":")))
    elif command in {"stage", "check-copy"} and len(arguments) == 2:
        module, source = arguments
        if module not in RECOVERABLE:
            raise RuntimeError("Module is not authorized for recovery")
        selected = {name: value for name, value in primary.items()
                    if name.startswith(module + "/")}
        if command == "stage":
            missing = missing_modules(selected)
            output("needed", str(bool(missing)).lower())
            if missing:
                destination = Path(source) / module / "build/staging-deploy"
                if destination.exists():
                    raise RuntimeError("Refusing to overwrite staged artifacts")
                shutil.copytree(root / module / "build/staging-deploy", destination)
        else:
            for name in (root / "release-checksums.sha256").read_text().splitlines():
                expected, path = name.split("  ", 1)
                if path.startswith(module + "/") and digest(Path(source) / path) != expected:
                    raise RuntimeError("Deployment changed original bytes: " + path)
    elif command == "complete" and not arguments:
        missing = missing_modules(primary)
        if missing:
            raise RuntimeError("Release remains incomplete: " + ", ".join(missing))
        verify_signatures_and_checksums(root, primary)
    else:
        raise RuntimeError("Unsupported verification command")


if __name__ == "__main__":
    main()
