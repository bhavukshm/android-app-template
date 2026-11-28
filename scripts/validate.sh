#!/usr/bin/env bash
# =============================================================================================
# validate.sh — verify the project compiles, passes lint, and passes unit tests, WITHOUT
# building an APK. Designed for VS Code tasks and CLI AI agents (clear PASS/FAIL, exit code).
#
#   scripts/validate.sh           # compileDebugKotlin + lintDebug + testDebugUnitTest
#   scripts/validate.sh --fast    # compileDebugKotlin only (syntax, types, Compose compiler)
#
# Exit code: 0 = all steps passed, 1 = at least one step failed, 2 = environment problem.
# Every step runs even if an earlier one fails, so you see ALL problems in one go.
# =============================================================================================
set -uo pipefail

cd "$(dirname "$0")/.." || exit 2
ROOT="$(pwd)"

MODE="full"
for arg in "$@"; do
  case "$arg" in
    --fast) MODE="fast" ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg (use --fast or --help)"; exit 2 ;;
  esac
done

# Colours only when writing to a terminal (keeps CI / agent logs clean).
if [[ -t 1 ]]; then RED=$'\e[31m'; GREEN=$'\e[32m'; YELLOW=$'\e[33m'; BOLD=$'\e[1m'; RESET=$'\e[0m'
else RED=""; GREEN=""; YELLOW=""; BOLD=""; RESET=""; fi

# ---------- Environment checks ----------------------------------------------------------------
if ! command -v java >/dev/null 2>&1 && [[ -z "${JAVA_HOME:-}" ]]; then
  echo "${RED}✗ Java not found. Install JDK 17+ and set JAVA_HOME.${RESET}"; exit 2
fi
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
JAVA_MAJOR="$("$JAVA_BIN" -version 2>&1 | awk -F'"' '/version/ {split($2,v,"."); print (v[1]=="1") ? v[2] : v[1]}')"
if [[ -n "$JAVA_MAJOR" && "$JAVA_MAJOR" -lt 17 ]]; then
  echo "${RED}✗ JDK $JAVA_MAJOR detected; AGP 8.7 needs JDK 17+. Point JAVA_HOME at a newer JDK.${RESET}"; exit 2
fi

if [[ -z "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ]] && ! grep -qs '^sdk.dir=' local.properties; then
  echo "${RED}✗ Android SDK not found. Set ANDROID_HOME or add sdk.dir=/path/to/sdk to local.properties.${RESET}"; exit 2
fi

chmod +x ./gradlew 2>/dev/null || true

# ---------- Steps -----------------------------------------------------------------------------
if [[ "$MODE" == "fast" ]]; then
  STEPS=("compileDebugKotlin")
else
  STEPS=("compileDebugKotlin" "lintDebug" "testDebugUnitTest")
fi

declare -a RESULTS=()
FAILED=0
START_ALL=$(date +%s)

echo "${BOLD}▶ validate.sh ($MODE mode) — ${STEPS[*]}${RESET}"
for step in "${STEPS[@]}"; do
  echo
  echo "${BOLD}── $step ─────────────────────────────────────────${RESET}"
  start=$(date +%s)
  if ./gradlew --console=plain "$step"; then
    RESULTS+=("${GREEN}PASS${RESET}  $step ($(( $(date +%s) - start ))s)")
  else
    RESULTS+=("${RED}FAIL${RESET}  $step ($(( $(date +%s) - start ))s)")
    FAILED=1
  fi
done

# ---------- Summary ---------------------------------------------------------------------------
echo
echo "${BOLD}═════════════ Validation summary ═════════════${RESET}"
for r in "${RESULTS[@]}"; do echo "  $r"; done
echo "  Total: $(( $(date +%s) - START_ALL ))s"

if [[ "$MODE" == "full" ]]; then
  echo "  Lint report:  $ROOT/app/build/reports/lint-results-debug.html"
  echo "  Test report:  $ROOT/app/build/reports/tests/testDebugUnitTest/index.html"
fi

if [[ $FAILED -ne 0 ]]; then
  echo "${RED}${BOLD}✗ VALIDATION FAILED${RESET}"
  exit 1
fi
echo "${GREEN}${BOLD}✓ VALIDATION PASSED${RESET}"
[[ "$MODE" == "fast" ]] && echo "${YELLOW}  (fast mode: lint and unit tests were skipped)${RESET}"
exit 0
