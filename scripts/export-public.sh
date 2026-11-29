#!/usr/bin/env bash
# 비공개 저장소의 한 커밋(기본 main)을 공개용 깨끗한 폴더로 내보낸다. git 기록은 담지 않는다.
#   bash scripts/export-public.sh <내보낼 빈 폴더> [커밋, 기본 main]
#
# 1. git archive로 커밋한 파일만 꺼낸다(작업 폴더의 커밋 안 한 파일·빌드 결과는 들어가지 않는다).
# 2. scripts/public-export-exclude.txt의 패턴에 맞는 파일을 뺀다. 비공개 저장소에서는 지우지 않는다.
# 3. 검사: 서버 경로·메일 주소·비밀번호·토큰·키 파일이 없는지, 남은 .md의 상대 링크와 그림이 모두 있는지.
#    하나라도 걸리면 0이 아닌 값으로 끝난다.
# 공개 저장소를 만들거나 push하지 않는다. 그 순서는 RELEASING.md를 본다.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${1:?사용법: bash scripts/export-public.sh <내보낼 빈 폴더> [커밋]}"
REF="${2:-main}"
EXCLUDE="$ROOT/scripts/public-export-exclude.txt"

git -C "$ROOT" rev-parse --verify -q "$REF^{commit}" >/dev/null || { echo "[중단] 커밋을 찾지 못함: $REF"; exit 1; }
if [ -e "$OUT" ] && [ -n "$(ls -A "$OUT" 2>/dev/null)" ]; then
  echo "[중단] 폴더가 비어 있지 않습니다: $OUT"; exit 1
fi
mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
case "$OUT/" in "$ROOT/"*) echo "[중단] 저장소 안에는 내보낼 수 없습니다: $OUT"; exit 1;; esac

SHA="$(git -C "$ROOT" rev-parse --short=12 "$REF^{commit}")"
LIST="$(mktemp)"; trap 'rm -f "$LIST" "$LIST.keep" "$LIST.drop"' EXIT
git -C "$ROOT" ls-tree -r --name-only -z "$REF" > "$LIST"

# 패턴 → 남길 목록/뺄 목록
python3 -I - "$EXCLUDE" "$LIST" <<'PY'
import re, sys
exclude, listing = sys.argv[1], sys.argv[2]
def rx(p):
    out, i = "", 0
    while i < len(p):
        if p.startswith("**", i): out += ".*"; i += 2
        elif p[i] == "*": out += "[^/]*"; i += 1
        elif p[i] == "?": out += "[^/]"; i += 1
        else: out += re.escape(p[i]); i += 1
    return re.compile(out + r"\Z")
pats = [rx(l.strip()) for l in open(exclude, encoding="utf-8") if l.strip() and not l.lstrip().startswith("#")]
files = [f for f in open(listing, "rb").read().decode("utf-8").split("\0") if f]
keep = [f for f in files if not any(p.match(f) for p in pats)]
drop = [f for f in files if f not in set(keep)]
open(listing + ".keep", "wb").write("\0".join(keep).encode() + b"\0")
open(listing + ".drop", "w", encoding="utf-8").write("\n".join(drop) + ("\n" if drop else ""))
PY

xargs -0 git -C "$ROOT" archive --format=tar "$REF" -- < "$LIST.keep" | tar -x -C "$OUT"
KEPT="$(tr -cd '\0' < "$LIST.keep" | wc -c)"
DROPPED="$(grep -c . "$LIST.drop" || true)"
echo "== 내보냄: $REF ($SHA) → $OUT"
echo "   남긴 파일 $KEPT개, 뺀 파일 $DROPPED개"
awk -F/ '{ d = (NF > 2 ? $1"/"$2"/" : (NF > 1 ? $1"/" : $0)); n[d]++ } END { for (d in n) printf "     - %s (%d)\n", d, n[d] }' "$LIST.drop" | sort

FAIL=0
echo "== 검사 1/2: 서버 경로·메일·비밀 값"
# 바이너리(그림 메타데이터 등)까지 본다. 패턴의 [s]·[D]는 이 파일 자신이 걸리지 않게 하려는 것.
PATTERNS=(
  '/home/[a-z]'
  '/mnt/na[s]'
  '/Users/[A-Za-z]'
  '[A-Za-z0-9._%+-]+@gmail\.com'
  '-----BEGIN [A-Z ]*PRIVATE KEY-----'
  'gh[pousr]_[A-Za-z0-9]{30,}'
  'github_pat_[A-Za-z0-9_]{20,}'
  '(store|key)Password[[:space:]]*[=:][[:space:]]*"?[A-Za-z0-9+/_-]{12,}"?([[:space:]]|$)'
  'DITAK_KEYSTORE_PASSWOR[D]=[^[:space:]$]'
)
for p in "${PATTERNS[@]}"; do
  hits="$(grep -rlaE -- "$p" "$OUT" || true)"
  if [ -n "$hits" ]; then FAIL=1; echo "   [걸림] $p"; echo "$hits" | sed "s|^$OUT/|     |"; fi
done
keys="$(find "$OUT" -type f \( -name '*.jks' -o -name '*.keystore' -o -name '*.p12' -o -name '*.pem' -o -name 'ditak-release.properties' -o -name 'local.properties' \))"
if [ -n "$keys" ]; then FAIL=1; echo "   [걸림] 키·로컬 설정 파일"; echo "$keys" | sed "s|^$OUT/|     |"; fi
# 이 서버에 서명 비밀번호 파일이 있으면 그 값이 어디에도 없는지도 본다(값은 출력하지 않는다).
PROPS="${DITAK_SIGNING_PROPERTIES:-$HOME/.android-keys/ditak-release.properties}"
if [ -r "$PROPS" ]; then
  pw="$(sed -n 's/^storePassword=//p' "$PROPS")"
  if [ -n "$pw" ] && grep -rlaF -- "$pw" "$OUT" >/dev/null; then FAIL=1; echo "   [걸림] 서명 비밀번호 값이 들어 있음"; fi
  unset pw
fi
[ $FAIL = 0 ] && echo "   통과"

echo "== 검사 2/2: .md의 상대 링크·그림"
if ! python3 -I - "$OUT" <<'PY'
import re, sys
from pathlib import Path
from urllib.parse import unquote
out = Path(sys.argv[1]); bad = 0
link = re.compile(r"!?\[[^\]]*\]\(([^)\s]+)[^)]*\)|<img[^>]*\bsrc=\"([^\"]+)\"")
for md in sorted(out.rglob("*.md")):
    text = re.sub(r"```.*?```", "", md.read_text(encoding="utf-8"), flags=re.S)
    for m in link.finditer(text):
        t = m.group(1) or m.group(2)
        if re.match(r"[a-z][a-z0-9+.-]*:", t, re.I) or t.startswith("#"):
            continue
        path = unquote(t.split("#", 1)[0])
        target = (out / path.lstrip("/")) if path.startswith("/") else (md.parent / path)
        if not target.exists():
            bad += 1; print(f"   [깨짐] {md.relative_to(out)} → {t}")
sys.exit(1 if bad else 0)
PY
then FAIL=1; else echo "   통과"; fi

if [ $FAIL != 0 ]; then echo "[실패] 위 항목을 고치고 다시 내보내세요."; exit 1; fi
echo "완료. 빌드·테스트 확인: cd $OUT && ./gradlew testDebugUnitTest verifyRoborazziDebug"
