#!/usr/bin/env bash
set -u

repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)" || exit 1
contracts_status=SKIP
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
ai_python="$repo_root/ai/.venv/bin/python"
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
printf '| backend | %s |\n' "$backend_status"
printf '| frontend | %s |\n' "$frontend_status"
printf '| ai | %s |\n' "$ai_status"

if [[ "$contracts_status" == FAIL || "$backend_status" == FAIL || "$frontend_status" == FAIL || "$ai_status" == FAIL ]]; then
    exit 1
fi
exit 0
