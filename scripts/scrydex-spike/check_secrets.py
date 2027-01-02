#!/usr/bin/env python3
"""Fails if the Scrydex key or team id occurs in this repository's files or changes. Prints places, never values.

Looks at every file of the working tree (ignored ones included, build output excluded), the staged diff, the diff and
commits of this branch against a base, and any extra files or directories given as arguments.
"""

import argparse
import base64
import os
import subprocess
import sys
from pathlib import Path

from scrydex import Stop, load_credentials

SKIPPED_DIRECTORIES = {".git", ".gradle", ".kotlin", "build", "node_modules", "__pycache__"}


def git(root, *arguments):
    return subprocess.run(["git", "-C", root, *arguments], check=True, capture_output=True).stdout


def files_under(root):
    if Path(root).is_file():
        yield Path(root)
    for directory, names, files in os.walk(root):
        names[:] = [name for name in names if name not in SKIPPED_DIRECTORIES]
        for file in files:
            yield Path(directory, file)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="origin/modern")
    parser.add_argument("extra", nargs="*")
    options = parser.parse_args()
    try:
        secrets = load_credentials().secrets()
    except Stop as stop:
        sys.exit(f"Cannot check: {stop}")
    needles = [secret.encode() for secret in secrets] + [base64.b64encode(secret.encode()) for secret in secrets]

    def found(content):
        return any(needle in content for needle in needles)

    if not all(found(b"before " + needle + b" after") for needle in needles):
        sys.exit("The check does not work: it missed a planted value")

    root = git(".", "rev-parse", "--show-toplevel").decode().strip()
    places, count = [], 0
    for start in [root, *options.extra]:
        for file in files_under(start):
            if file.is_symlink() or not file.is_file():
                continue
            count += 1
            if found(file.read_bytes()) or found(str(file).encode()):
                places.append(str(file))
    changes = {
        "the staged diff": ["diff", "--cached"],
        f"the diff against {options.base}": ["diff", f"{options.base}...HEAD"],
        f"the commits since {options.base}": ["log", "-p", "--format=fuller", f"{options.base}..HEAD"],
    }
    places += [name for name, arguments in changes.items() if found(git(root, *arguments))]
    if places:
        print("FOUND a credential in:", *places, sep="\n  ")
        sys.exit(1)
    print(f"No credential in {count} files, the staged diff, or the commits and diff against {options.base}.")


if __name__ == "__main__":
    main()
