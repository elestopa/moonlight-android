#!/usr/bin/env python3
"""Spanish "what's new" for a Diana release, shown inside the app's update notice.

Usage: notas_version.py CHANGELOG_NOW CHANGELOG_AT_PREVIOUS_RELEASE COMMIT_SUBJECTS

Prints markdown bullets (with optional "### Title" groups). Sources, first that gives anything:
  1. NOTAS env var (text typed when running the workflow by hand).
  2. Items of "## Próxima versión" (heading may carry a suffix) in CHANGELOG.es.md that weren't there at the previous
     stable release (so a section nobody renamed after publishing isn't repeated).
  3. Commit subjects since the previous stable release.
The app reads the "## Novedades" section of the release body, so keep this plain markdown.
"""
import os
import re
import sys

NEXT_HEADINGS = ("## próxima versión", "## proxima version")
MAX_COMMITS = 15


def read(path):
    try:
        with open(path, encoding="utf-8") as f:
            return f.read()
    except OSError:
        return ""


def next_version_items(text):
    """[(group title or None, item text)] from the "Próxima versión" section."""
    items, group, inside = [], None, False
    for raw in text.splitlines():
        line = raw.rstrip()
        if line.startswith("## "):
            if inside:
                break
            inside = line.strip().lower().startswith(NEXT_HEADINGS)
            continue
        if not inside or not line.strip():
            continue
        if line.startswith("### "):
            group = line[4:].strip()
        elif line.lstrip().startswith(("- ", "* ")):
            items.append((group, line.lstrip()[2:].strip()))
        elif items:
            # Wrapped continuation of the previous bullet
            g, t = items[-1]
            items[-1] = (g, t + " " + line.strip())
    return items


def from_changelog(now_text, prev_text):
    seen = {t for _, t in next_version_items(prev_text)}
    out, last_group = [], object()
    for group, text in next_version_items(now_text):
        if text in seen:
            continue
        if group != last_group:
            if group:
                if out:
                    out.append("")
                out.append("### " + group)
            last_group = group
        out.append("- " + text)
    return out


def from_commits(subjects_text):
    out = []
    for s in subjects_text.splitlines():
        s = s.strip()
        if not s or s.startswith(("Merge ", "Revert \"Merge")):
            continue
        s = re.sub(r"\s*\(#\d+\)$", "", s)
        if s not in out:
            out.append(s)
    extra = len(out) - MAX_COMMITS
    lines = ["- " + s for s in out[:MAX_COMMITS]]
    if extra > 0:
        lines.append("- …y %d cambios más." % extra)
    return lines


def main():
    now, prev, commits = (sys.argv[1:4] + ["", "", ""])[:3]
    typed = os.environ.get("NOTAS", "").strip()
    if typed:
        lines = []
        for part in re.split(r"\r?\n|\s*;\s*", typed):
            part = part.strip()
            if part:
                lines.append(part if part.startswith(("- ", "### ")) else "- " + part)
    else:
        lines = from_changelog(read(now), read(prev)) or from_commits(read(commits))
    if not lines:
        lines = ["- Mejoras y correcciones."]
    print("\n".join(lines))


if __name__ == "__main__":
    main()
