#!/usr/bin/env bash
# 디탁 정식(출시용) 서명키를 한 번만 만든다. 빌드하는 Linux 서버에서 실행한다.
#   bash scripts/create-release-key.sh
#
# 만드는 것(모두 저장소 밖, 권한 600):
#   ~/.android-keys/ditak-release.jks          서명키(PKCS12, RSA 4096, 30년, 별칭 ditak)
#   ~/.android-keys/ditak-release.properties   비밀번호와 키 위치. app/build.gradle.kts가 release 빌드 때만 읽는다.
#   ~/.android-keys/ditak-release.txt          확인용 정보(비밀 값 없음): 인증서 SHA-256 등
#
# - 비밀번호는 임의로 만들고 화면·로그에 출력하지 않는다.
# - 이미 키가 있으면 덮어쓰지 않고 멈춘다.
# - 이 키나 비밀번호를 잃어버리면 이미 설치된 디탁을 같은 앱으로 업데이트할 수 없다.
#   키 파일과 .properties 파일을 저장소 밖 안전한 곳에 반드시 백업한다(이 스크립트는 복사하지 않는다).
set -euo pipefail
umask 077

KEY_DIR="${DITAK_KEY_DIR:-$HOME/.android-keys}"
KEY="$KEY_DIR/ditak-release.jks"
PROPS="$KEY_DIR/ditak-release.properties"
INFO="$KEY_DIR/ditak-release.txt"
ALIAS="ditak"
DNAME="${DITAK_KEY_DNAME:-CN=Inho Kim, O=Ditak, C=KR}"

TOOLCHAIN="${STANDFACE_TOOLCHAIN:-$HOME/.local/share/standface-toolchain}"
if [ -z "${JAVA_HOME:-}" ] && [ -x "$TOOLCHAIN/jdk/bin/keytool" ]; then JAVA_HOME="$TOOLCHAIN/jdk"; fi
KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
command -v "$KEYTOOL" >/dev/null || { echo "[중단] keytool 없음. . $TOOLCHAIN/env.sh 를 먼저 실행하세요."; exit 1; }
command -v openssl >/dev/null || { echo "[중단] openssl 없음"; exit 1; }

for f in "$KEY" "$PROPS"; do
  if [ -e "$f" ]; then
    echo "[중단] 이미 있습니다: $f"
    echo "기존 키를 바꾸면 설치된 정식 앱을 업데이트할 수 없게 됩니다. 덮어쓰지 않습니다."
    exit 1
  fi
done

echo "== 1/4 임의 비밀번호 만들기 (화면에 표시하지 않음)"
DITAK_KS_PASS="$(openssl rand -base64 36 | tr -d '/+=\n')"
export DITAK_KS_PASS

echo "== 2/4 서명키 만들기 (RSA 4096, 30년, 별칭 $ALIAS)"
mkdir -p "$KEY_DIR" && chmod 700 "$KEY_DIR"
"$KEYTOOL" -genkeypair -keystore "$KEY" -storetype PKCS12 -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10950 -dname "$DNAME" \
  -storepass:env DITAK_KS_PASS -keypass:env DITAK_KS_PASS >/dev/null 2>&1
chmod 600 "$KEY"

echo "== 3/4 비밀번호 파일 쓰기: $PROPS"
{
  echo "# 디탁 정식 서명 설정. 저장소에 넣지 않는다. 키 파일과 함께 백업한다."
  echo "storeFile=$KEY"
  echo "keyAlias=$ALIAS"
  echo "storePassword=$DITAK_KS_PASS"
  echo "keyPassword=$DITAK_KS_PASS"
} > "$PROPS"
chmod 600 "$PROPS"

echo "== 4/4 확인용 정보"
FP="$("$KEYTOOL" -list -v -keystore "$KEY" -alias "$ALIAS" -storepass:env DITAK_KS_PASS 2>/dev/null | awk -F': ' '/SHA256:/{print $2; exit}')"
unset DITAK_KS_PASS
cat > "$INFO" <<EOF
디탁 정식 서명키 (비밀 값 없음)
생성: $(date '+%Y-%m-%d %H:%M %Z')
키 파일: $KEY
별칭: $ALIAS
비밀번호: $PROPS (storePassword, keyPassword)
인증서 SHA-256: $FP
백업: 필요. 키 파일과 .properties 파일을 저장소 밖 안전한 곳에 보관한다.
EOF
chmod 600 "$INFO"
echo "인증서 SHA-256: $FP"
echo
echo "완료. 키 파일과 비밀번호 파일을 백업하세요(이 스크립트는 복사하지 않습니다)."
