#!/bin/sh
# 기존 호출 형식 유지: sh scripts/check-large-files.sh <기준 커밋> <끝 커밋> <한도 KB>
set -eu
exec python3 -I "$(dirname "$0")/check-large-files.py" "$@"
