#!/usr/bin/env python3
"""Turns the Worker's /v1/summary JSON into stats/resumen.md (used by stats-summary.yml).

Usage: summary_to_md.py resumen.json resumen.md
Only aggregates (groups of 3+ sessions) ever reach this script.
"""
import json
import sys

PACING = {
    "warp2": "Warp 2",
    "warp": "Warp",
    "latency": "Menor latencia posible",
    "latency-one": "Menor latencia, un fotograma por refresco",
    "balanced": "Equilibrado",
    "cap-fps": "Equilibrado (alt.)",
    "smoothness": "Fluidez",
}
SYNC = {"auto": "Automático", "fast": "Intermedio", "on": "Siempre", "off": "Nunca"}
DEVICE = {"phone": "móvil", "tablet": "tablet", "tv": "TV", "firetv": "Fire TV"}
NETWORK = {"wifi": "wifi", "ethernet": "cable", "mobile": "datos", "other": "otra"}


def num(v, fmt="{:.0f}"):
    return "-" if v is None else fmt.format(v)


def safe(v):
    """Models and chips are whatever a sender wrote: shown as plain text, never as links or HTML."""
    if isinstance(v, str):
        v = " ".join(v.split())
        return "".join("&#%d;" % ord(c) if c in "&<>|[]()!`*_\\:@." else c for c in v)
    if isinstance(v, list):
        return [safe(x) for x in v]
    if isinstance(v, dict):
        return {k: safe(x) for k, x in v.items()}
    return v


def active(out, a):
    """Active installs: only totals, from the once-a-day ping of installs with the box ticked."""
    out.append("## Instalaciones activas")
    out.append("")
    if not a or not (a.get("weeks") or a.get("months")):
        out.append("Todavía sin datos (solo cuentan las instalaciones con la casilla marcada).")
        out.append("")
        return
    out.append("Solo instalaciones con la casilla de estadísticas marcada, sin aparatos de pruebas. "
               "Una instalación cuenta una vez por semana o por mes aunque se use cada día.")
    out.append("")
    if a.get("weeks"):
        out.append("| Semana (lunes) | Instalaciones activas | Días de uso |")
        out.append("|---|---|---|")
        for w in reversed(a["weeks"]):
            out.append(f"| {w['week_start']} | {w['installs']} | {w['daily_pings']} |")
        out.append("")
    if a.get("months"):
        out.append("| Mes | Instalaciones activas |")
        out.append("|---|---|")
        for m in reversed(a["months"]):
            out.append(f"| {m['month']} | {m['installs']} |")
        out.append("")
    if a.get("last_week"):
        out.append("Última semana completa, por versión:")
        out.append("")
        out.append("| Versión | Tipo | Instalaciones |")
        out.append("|---|---|---|")
        for v in a["last_week"]:
            out.append(f"| diana-{v['app_build']} | {DEVICE.get(v['device_type'], v['device_type'])} | {v['installs']} |")
        out.append("")


def group_table(out, title, groups):
    out.append(title)
    out.append("")
    out.append("| Modelo | Vídeo | Códec | Red | Ritmo | Partidas | Latencia | FPS del PC | FPS mostrados | Perdidos |")
    out.append("|---|---|---|---|---|---|---|---|---|---|")
    for g in groups:
        out.append(
            f"| {g['model']} | {g['resolution']}@{g['fps']} | {g['codec']} "
            f"| {NETWORK.get(g['network'], g['network'])} | {PACING.get(g['frame_pacing'], g['frame_pacing'])} "
            f"| {g['sessions']} | {num(g['latency_ms'])} ms | {num(g.get('rx_fps'), '{:.1f}')} "
            f"| {num(g['shown_fps'], '{:.1f}')} "
            f"| {num(g['lost_pct'], '{:.2f}')} % |"
        )


def split_table(out, title, label, value, groups):
    """The same sessions split by one more thing (version, or home and away)."""
    out.append("")
    out.append(title)
    out.append("")
    out.append(f"| Modelo | Vídeo | Códec | Ritmo | Estad. en pantalla | {label} | Partidas | Latencia "
               "| FPS del PC | FPS mostrados | Perdidos | Parones cada 10 min | Con pérdida | Ya del PC | Red |")
    out.append("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|")
    for g in groups:
        out.append(
            f"| {g['model']} | {g['resolution']}@{g['fps']} | {g['codec']} "
            f"| {PACING.get(g['frame_pacing'], g['frame_pacing'])} | {'sí' if g['perf_overlay'] else 'no'} "
            f"| {value(g)} | {g['sessions']} | {num(g['latency_ms'])} ms | {num(g.get('rx_fps'), '{:.1f}')} "
            f"| {num(g['shown_fps'], '{:.1f}')} | {num(g['lost_pct'], '{:.2f}')} % "
            f"| {num(g.get('pauses_10_min'), '{:.1f}')} | {num(g.get('pauses_lost_pct'))} % "
            f"| {num(g.get('pauses_pc_pct'))} % | {num(g.get('rtt_ms'))} ms |"
        )


def one_refresh(out, o):
    """"One frame per refresh": what it would fix, what it costs and whether people keep it."""
    models, total, by_model = o.get("models"), o.get("use_total"), o.get("use_by_model")
    if not (models or total):
        return
    out.append("")
    out.append("## «Un fotograma por refresco» (experimental)")
    out.append("")
    out.append("Solo *Menor latencia* en Android 13 o superior. «Chocan» es una cuenta de la app con la opción quitada, "
               "no lo que Android tiró de verdad. «Añade» es el retardo medio con la opción puesta.")
    if models:
        out.append("")
        out.append("| Modelo | FPS | Partidas sin ella | Chocan | Partidas con 3 % o más | Decod. sin ella "
                   "| Partidas con ella | Añade | Decod. con ella |")
        out.append("|---|---|---|---|---|---|---|---|---|")
        for m in models:
            out.append(
                f"| {m['model']} | {m['fps']} | {num(m['off_sessions'])} | {num(m['shared_pct'], '{:.1f} %')} "
                f"| {num(m['sessions_over_3_pct'])} | {num(m['off_decode_ms'], '{:.1f} ms')} "
                f"| {num(m['on_sessions'])} | {num(m['added_ms'], '{:.1f} ms')} "
                f"| {num(m['on_decode_ms'], '{:.1f} ms')} |"
            )
    if total:
        out.append("")
        out.append("Quien la prueba, ¿la deja? Cuenta instalaciones, sin identificarlas. «La dejan»: 3 partidas seguidas "
                   "con ella y no la han quitado después. «La quitan»: 3 seguidas sin ella.")
        out.append("")
        out.append("| Modelo | La probaron | La dejan | La quitan | Sin decidir |")
        out.append("|---|---|---|---|---|")
        for u in [dict(total, model="Todos"), *(by_model or [])]:
            # Someone may have tried it before the 90 days and decided within them
            out.append(f"| {u['model']} | {u['tried']} | {max(0, u['kept'] - u['dropped_later'])} "
                       f"| {u['dropped'] + u['dropped_later']} | {max(0, u['tried'] - u['kept'] - u['dropped'])} |")


def sync_table(out, groups):
    """Balanced synced to the screen: frames that wait one more refresh, and those skipped."""
    out.append("")
    out.append("## La espera de *Equilibrado*")
    out.append("")
    out.append("Cuando Lunimbo sincroniza los fotogramas con la pantalla. Es una cuenta de la app: «Esperan», los que "
               "salen un refresco más tarde de lo posible; «Saltados», por cada 3.600 (un minuto a 60 fps).")
    out.append("")
    out.append("| Modelo | FPS | Ajuste | Versión | Partidas | Minutos | Esperan | Saltados |")
    out.append("|---|---|---|---|---|---|---|---|")
    for g in groups:
        out.append(
            f"| {g['model']} | {g['fps']} | {SYNC.get(g['vsync_present'], g['vsync_present'])} | {g['app_build']} "
            f"| {g['sessions']} | {g['minutes']} | {num(g['waited_pct'], '{:.1f} %')} "
            f"| {num(g['skipped_min'], '{:.1f}')} |"
        )


def sync_chip_table(out, groups):
    """The same by chip: whether a setting suits every device with it, or only one model."""
    out.append("")
    out.append("### Por chip")
    out.append("")
    out.append("«Retardo» es lo que suma esa espera de media: un refresco por cada fotograma que espera. Con un solo "
               "modelo no se sabe nada de los demás aparatos con ese chip.")
    out.append("")
    out.append("| Chip | FPS | Ajuste | Modelos | Partidas | Minutos | Esperan | Retardo | Saltados |")
    out.append("|---|---|---|---|---|---|---|---|---|")
    for g in groups:
        out.append(
            f"| {g['soc']} | {g['fps']} | {SYNC.get(g['vsync_present'], g['vsync_present'])} | {g['models']} "
            f"| {g['sessions']} | {g['minutes']} | {num(g['waited_pct'], '{:.1f} %')} "
            f"| {num(g['wait_ms'], '{:.1f} ms')} | {num(g['skipped_min'], '{:.1f}')} |"
        )


def main(src, dst):
    with open(src, encoding="utf-8") as f:
        data = safe(json.load(f))
    groups = data.get("groups", [])

    # Best pacing per model + video settings + network: the lowest average latency
    best = {}
    for g in groups:
        key = (g["model"], g["soc"], g["device_type"], g["resolution"], g["fps"], g["codec"], g["network"])
        if key not in best or g["latency_ms"] < best[key]["latency_ms"]:
            best[key] = g

    out = []
    out.append("# Estadísticas anónimas de Lunimbo")
    out.append("")
    out.append(
        f"Resumen de los últimos {data.get('days', 90)} días, generado el {data.get('generated', '?')}: "
        f"{data.get('total_sessions', 0)} partidas de {data.get('total_models', 0)} modelos. "
        "Solo se publican grupos con 3 partidas o más. Así se recogen: "
        "[stats-server/README.md](https://github.com/elestopa/moonlight-android/blob/moonlight-noir/stats-server/README.md)."
    )
    if data.get("tester_sessions"):
        out.append("")
        out.append(f"No se cuentan {data['tester_sessions']} partidas de aparatos de pruebas.")
    out.append("")
    active(out, data.get("active"))
    if not groups:
        out.append("Todavía no hay datos suficientes.")
    else:
        out.append("## Mejor ritmo de fotogramas por aparato")
        out.append("")
        out.append("| Modelo | Chip | Tipo | Vídeo | Códec | Red | Mejor ritmo | Latencia | FPS mostrados | Perdidos |")
        out.append("|---|---|---|---|---|---|---|---|---|---|")
        for key in sorted(best):
            g = best[key]
            out.append(
                f"| {g['model']} | {g['soc']} | {DEVICE.get(g['device_type'], g['device_type'])} "
                f"| {g['resolution']}@{g['fps']} | {g['codec']} | {NETWORK.get(g['network'], g['network'])} "
                f"| {PACING.get(g['frame_pacing'], g['frame_pacing'])} | {num(g['latency_ms'])} ms "
                f"| {num(g['shown_fps'], '{:.1f}')} | {num(g['lost_pct'], '{:.2f}')} % |"
            )
        out.append("")
        group_table(out, "## Todos los grupos", groups)
        high = [g for g in groups if g["fps"] >= 90 and g.get("rx_fps")]
        if high:
            out.append("")
            out.append("## Aviso de 60 fps (90 fps o más)")
            out.append("")
            out.append("Pico = percentil 90 de los fps por segundo mientras llega vídeo. "
                       "«Bajo umbral» = partidas con mostrados/recibidos ≤ 0,80 (el aviso salta con la mediana).")
            out.append("")
            out.append("| Modelo | Vídeo | Códec | Ritmo | Partidas | Decod. | FPS del PC (pico) "
                       "| Mostrados (pico) | Hz mín. | Mostrados/recibidos | Bajo umbral |")
            out.append("|---|---|---|---|---|---|---|---|---|---|---|")
            for g in high:
                out.append(
                    f"| {g['model']} | {g['resolution']}@{g['fps']} | {g['codec']} "
                    f"| {PACING.get(g['frame_pacing'], g['frame_pacing'])} | {g['sessions']} "
                    f"| {num(g.get('decode_ms'), '{:.1f}')} ms "
                    f"| {num(g.get('rx_fps'), '{:.1f}')} ({num(g.get('peak_rx_fps'), '{:.0f}')}) "
                    f"| {num(g['shown_fps'], '{:.1f}')} ({num(g.get('peak_shown_fps'), '{:.0f}')}) "
                    f"| {num(g.get('display_hz_min'), '{:.0f}')} | {num(g.get('shown_rx_ratio'), '{:.2f}')} "
                    f"| {g.get('low_ratio_sessions', '-')} |"
                )
    overlay = data.get("groups_overlay")
    if overlay:
        out.append("")
        group_table(out, "## Con las estadísticas en pantalla (suman algo de latencia)", overlay)
    if data.get("by_version"):
        split_table(out, "## Por versión", "Versión", lambda g: g["app_build"], data["by_version"])
    if data.get("by_remote"):
        split_table(out, "## En casa y fuera", "Dónde", lambda g: "fuera" if g["remote"] else "en casa",
                    data["by_remote"])
    if data.get("one_frame_per_refresh"):
        one_refresh(out, data["one_frame_per_refresh"])
    if data.get("by_sync"):
        sync_table(out, data["by_sync"])
    if data.get("by_sync_chip"):
        sync_chip_table(out, data["by_sync_chip"])
    out.append("")
    with open(dst, "w", encoding="utf-8") as f:
        f.write("\n".join(out))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
