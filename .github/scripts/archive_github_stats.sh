#!/usr/bin/env bash
# Saves GitHub's download counts (and, with DIANA_TRAFFIC_TOKEN, the 14-day traffic) into the
# "estadisticas" branch, merged with what was saved before (.github/scripts/github_stats.py).
# Used by stats-summary.yml every Monday and by build-apk.yml before it deletes old releases.
#
# Needs: GH_TOKEN (the workflow's token, contents: write), GITHUB_REPOSITORY.
# Optional: TRAFFIC_TOKEN, a token that can read the repo's traffic (Administration: read).
set -euo pipefail

SCRIPTS="$(cd "$(dirname "$0")" && pwd)"
WORK="${RUNNER_TEMP:-/tmp}/estadisticas-github"
rm -rf "$WORK" && mkdir -p "$WORK/traffic"

gh api "repos/${GITHUB_REPOSITORY}/releases?per_page=100" > "$WORK/releases.json"

TDIR=""
if [ -n "${TRAFFIC_TOKEN:-}" ]; then
  ok=1
  for t in views clones popular/referrers popular/paths; do
    if ! GH_TOKEN="$TRAFFIC_TOKEN" gh api "repos/${GITHUB_REPOSITORY}/traffic/$t" > "$WORK/traffic/$(basename "$t").json"; then
      echo "::warning::No se pudo leer el tráfico ($t): ¿el token tiene Administration: read?"
      ok=0
      break
    fi
  done
  [ "$ok" = 1 ] && TDIR="$WORK/traffic"
else
  echo "::notice::Sin el secreto DIANA_TRAFFIC_TOKEN: solo se guardan las descargas"
fi

git config --global user.name "github-actions[bot]"
git config --global user.email "41898282+github-actions[bot]@users.noreply.github.com"

# Another run may push to the branch at the same time: start again from its newest commit
for attempt in 1 2 3 4; do
  rm -rf "$WORK/branch"
  if git ls-remote --exit-code --heads origin estadisticas > /dev/null; then
    git fetch -q --depth 1 origin estadisticas
    git worktree add -q -f "$WORK/branch" FETCH_HEAD
    git -C "$WORK/branch" checkout -q -B estadisticas
  else
    git worktree add -q -f --detach "$WORK/branch"
    git -C "$WORK/branch" checkout -q --orphan estadisticas
    git -C "$WORK/branch" rm -rfq .
    printf '# Estadísticas de Diana\n\n- [stats/github.md](stats/github.md): descargas y visitas según GitHub.\n- [stats/resumen.md](stats/resumen.md): estadísticas anónimas de la app.\n' > "$WORK/branch/README.md"
  fi
  python3 "$SCRIPTS/github_stats.py" "$WORK/branch/stats" "$WORK/releases.json" $TDIR
  git -C "$WORK/branch" add -A
  if git -C "$WORK/branch" diff --cached --quiet; then
    echo "Sin cambios en las cifras de GitHub"
    git worktree remove -f "$WORK/branch"
    exit 0
  fi
  git -C "$WORK/branch" commit -qm "Cifras de GitHub $(date -u +%F)"
  if git -C "$WORK/branch" push -q origin estadisticas; then
    git worktree remove -f "$WORK/branch"
    exit 0
  fi
  echo "La rama cambió mientras tanto, reintento ($attempt)"
  git worktree remove -f "$WORK/branch"
  sleep $((attempt * 5))
done
echo "::error::No se pudo guardar en la rama estadisticas"
exit 1
