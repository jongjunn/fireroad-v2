#!/usr/bin/env bash
set -u

repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)" || exit 1
# --strict(CI): 준비 안 된 모듈의 SKIP 도 실패로 본다. SKIP 은 통과 증거가 아니다.
strict=0
[[ "${1:-}" == "--strict" ]] && strict=1
contracts_status=SKIP
mcp_status=SKIP
backend_status=FAIL
frontend_status=SKIP
ai_status=SKIP

printf '\n[contracts]\n'
if [[ ! -d "$repo_root/node_modules" ]]; then
    printf 'npm ci 필요 · skip\n'
elif (cd "$repo_root" && npm run contracts:check); then
    contracts_status=PASS
else
    contracts_status=FAIL
fi

printf '\n[mcp]\n'
if [[ ! -d "$repo_root/node_modules" ]]; then
    printf 'npm ci 필요 · skip\n'
elif (cd "$repo_root" && npm run -s mcp:test); then
    mcp_status=PASS
else
    mcp_status=FAIL
fi

printf '\n[backend]\n'
if (
    cd "$repo_root/backend" || exit 1
    if [[ -z "${JAVA_HOME:-}" ]]; then
        if [[ -d /opt/homebrew/opt/openjdk@17 ]]; then
            export JAVA_HOME=/opt/homebrew/opt/openjdk@17
        else
            printf 'JAVA_HOME 없음 · Homebrew Java 17 경로 없음 · 기본 Java로 시도\n'
        fi
    fi
    ./gradlew test --no-daemon
); then
    backend_status=PASS
fi

printf '\n[frontend]\n'
if [[ ! -d "$repo_root/frontend/node_modules" ]]; then
    printf 'npm ci 필요 · skip\n'
elif (
    cd "$repo_root/frontend" || exit 1
    frontend_failed=0
    npx tsc --noEmit || frontend_failed=1
    npx eslint . || frontend_failed=1
    npx jest --ci || frontend_failed=1
    exit "$frontend_failed"
); then
    frontend_status=PASS
else
    frontend_status=FAIL
fi

printf '\n[ai]\n'
ai_python="${AI_PYTHON:-$repo_root/ai/.venv/bin/python}"
if [[ ! -x "$ai_python" ]]; then
    printf 'ai/.venv 필요 · README의 ai 환경 준비 참고 · skip\n'
elif (
    cd "$repo_root/ai" || exit 1
    "$ai_python" -m pytest -q
); then
    ai_status=PASS
else
    ai_status=FAIL
fi

printf '\n| 모듈 | 결과 |\n| --- | --- |\n'
printf '| contracts | %s |\n' "$contracts_status"
printf '| mcp | %s |\n' "$mcp_status"
printf '| backend | %s |\n' "$backend_status"
printf '| frontend | %s |\n' "$frontend_status"
printf '| ai | %s |\n' "$ai_status"

for status in "$contracts_status" "$mcp_status" "$backend_status" "$frontend_status" "$ai_status"; do
    [[ "$status" == FAIL ]] && exit 1
    [[ "$strict" == 1 && "$status" == SKIP ]] && { printf 'strict: SKIP 은 실패로 처리\n'; exit 1; }
done
exit 0
