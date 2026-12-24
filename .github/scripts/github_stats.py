#!/usr/bin/env python3
"""Keeps a history of GitHub's own numbers for Diana in the "estadisticas" branch.

GitHub only keeps 14 days of traffic, and a release's download counts vanish when the release is
deleted. This merges what GitHub says now into what was saved before, so nothing is lost:

  stats/descargas.json  downloads per release and file (deleted releases stay), and the
                        running total at the end of each day ("days")
  stats/trafico.json    visits and clones per day, and the top referrers and pages per week
  stats/github.md       the same, readable

Usage: github_stats.py <stats dir> <releases.json> [<traffic dir>]
The traffic dir holds views.json, clones.json, referrers.json and paths.json from the
traffic API; without it (no token with Administration: read) only downloads are updated.
Everything here is already public on GitHub or aggregated by GitHub: no personal data.
"""
import datetime
import json
import os
import sys


def load(path, default):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except (FileNotFoundError, ValueError):
        return default


def save(path, data):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1, sort_keys=True)
        f.write("\n")


def build_number(tag):
    try:
        return int(tag.rsplit("-", 1)[-1])
    except ValueError:
        return -1


def kind(asset):
    if "tv" in asset:
        return "tv"
    if "movil" in asset or "arm64" in asset:
        return "movil"
    return "otro"


def merge_downloads(saved, releases, today):
    rel = saved.setdefault("releases", {})
    for r in releases:
        tag = r.get("tag_name")
        if not tag:
            continue
        entry = rel.setdefault(tag, {"published_at": r.get("published_at"), "assets": {}})
        entry["published_at"] = r.get("published_at") or entry.get("published_at")
        for a in r.get("assets", []):
            name, count = a.get("name"), a.get("download_count", 0)
            # A count never goes down: keep the highest seen (the release may be gone later)
            entry["assets"][name] = max(count, entry["assets"].get(name, 0))
        entry["seen"] = today
    saved.setdefault("days", {})[today] = sum(
        c for r in rel.values() for c in r.get("assets", {}).values())
    saved["updated"] = today
    return saved


def merge_traffic(saved, tdir, today):
    for key in ("views", "clones"):
        data = load(os.path.join(tdir, key + ".json"), {})
        days = saved.setdefault(key, {})
        for d in data.get(key, []):
            day = d["timestamp"][:10]
            # GitHub's numbers for a day can still grow while it lasts: the newest read wins
            days[day] = {"count": d["count"], "uniques": d["uniques"]}
    monday = (datetime.date.fromisoformat(today)
              - datetime.timedelta(days=datetime.date.fromisoformat(today).weekday())).isoformat()
    for key in ("referrers", "paths"):
        data = load(os.path.join(tdir, key + ".json"), [])
        if isinstance(data, list):
            saved.setdefault(key, {})[monday] = data
    saved["updated"] = today
    return saved


def week_of(day):
    d = datetime.date.fromisoformat(day)
    return (d - datetime.timedelta(days=d.weekday())).isoformat()


def markdown(downloads, traffic):
    out = ["# Lunimbo en GitHub", ""]
    out.append(
        "Descargas y visitas según GitHub, guardadas cada día porque GitHub solo guarda 14 días "
        "de tráfico y borra los contadores al borrar una release. Incluye los aparatos del "
        "desarrollador y las actualizaciones desde la app. Sin datos personales: solo totales."
    )
    out.append("")

    rels = downloads.get("releases", {})
    totals = {"tv": 0, "movil": 0, "otro": 0}
    for r in rels.values():
        for name, c in r.get("assets", {}).items():
            totals[kind(name)] += c
    out.append(f"Actualizado el {downloads.get('updated', '?')}.")
    out.append("")
    out.append("## Descargas")
    out.append("")
    out.append(f"**Total: {sum(totals.values())}** ({totals['movil']} de móvil, {totals['tv']} de TV"
               + (f", {totals['otro']} otras" if totals["otro"] else "") + ").")
    out.append("")
    out.append("| Versión | Publicada | Móvil | TV | Total |")
    out.append("|---|---|---|---|---|")
    for tag in sorted(rels, key=build_number, reverse=True):
        r = rels[tag]
        t = {"tv": 0, "movil": 0, "otro": 0}
        for name, c in r.get("assets", {}).items():
            t[kind(name)] += c
        out.append(f"| {tag} | {(r.get('published_at') or '?')[:10]} | {t['movil']} | {t['tv']} "
                   f"| {sum(t.values())} |")
    out.append("")

    if traffic:
        out.append("## Visitas al repositorio por semana")
        out.append("")
        out.append("Los «únicos» son la suma de los únicos de cada día (una persona que vuelve "
                   "otro día cuenta dos veces). Los clones son sobre todo la CI: no miden uso.")
        out.append("")
        out.append("| Semana (lunes) | Visitas | Únicos | Clones |")
        out.append("|---|---|---|---|")
        weeks = {}
        for key in ("views", "clones"):
            for day, v in traffic.get(key, {}).items():
                w = weeks.setdefault(week_of(day), {"views": 0, "uniques": 0, "clones": 0})
                if key == "views":
                    w["views"] += v["count"]
                    w["uniques"] += v["uniques"]
                else:
                    w["clones"] += v["count"]
        for w in sorted(weeks, reverse=True):
            v = weeks[w]
            out.append(f"| {w} | {v['views']} | {v['uniques']} | {v['clones']} |")
        out.append("")
        refs = traffic.get("referrers", {})
        if refs:
            last = max(refs)
            out.append(f"## De dónde llega la gente (14 días hasta la semana del {last})")
            out.append("")
            out.append("| Origen | Visitas | Únicos |")
            out.append("|---|---|---|")
            for r in refs[last]:
                out.append(f"| {r.get('referrer')} | {r.get('count')} | {r.get('uniques')} |")
            out.append("")
    else:
        out.append("Sin datos de visitas: falta el secreto `DIANA_TRAFFIC_TOKEN` "
                   "(ver `stats-server/README.md`).")
        out.append("")
    return "\n".join(out)


def main(stats_dir, releases_path, traffic_dir=None):
    today = datetime.date.today().isoformat()
    os.makedirs(stats_dir, exist_ok=True)
    dpath = os.path.join(stats_dir, "descargas.json")
    tpath = os.path.join(stats_dir, "trafico.json")
    downloads = merge_downloads(load(dpath, {}), load(releases_path, []), today)
    save(dpath, downloads)
    traffic = load(tpath, {})
    if traffic_dir and os.path.isdir(traffic_dir):
        traffic = merge_traffic(traffic, traffic_dir, today)
        save(tpath, traffic)
    with open(os.path.join(stats_dir, "github.md"), "w", encoding="utf-8") as f:
        f.write(markdown(downloads, traffic))


if __name__ == "__main__":
    main(*sys.argv[1:4])
