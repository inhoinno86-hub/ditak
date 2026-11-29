# 릴리스 순서

새 버전을 낼 때마다 이 순서를 그대로 따라요. 명령은 Linux 빌드 서버의 저장소 폴더에서 실행해요.

- 개발은 비공개 저장소에서 해요. 공개 저장소 **`inhoinno86-hub/ditak`**에는 [내보낸 폴더](#6-공개-폴더로-내보내기)만 올리고, 커밋 기록은 옮기지 않아요.
- 배포는 `inhoinno86-hub/ditak`의 **GitHub Releases APK**만 해요. 플레이 스토어에는 올리지 않아요.

빌드 도구(JDK 21, Android SDK 37, Gradle 캐시)는 저장소 밖에 있어요. 빌드 전에 한 번 불러와요.

```bash
. ~/.local/share/standface-toolchain/env.sh
```

## 버전 번호

정식 버전은 `app/build.gradle.kts`의 `ditakVersionName`, `ditakVersionCode`에 있어요. 디탁은 **1.0.0 (versionCode 1)**에서 시작했어요.

| 바뀐 것 | 예 |
|---|---|
| 버그만 고침 | 1.0.0 → 1.0.1 |
| 기능이나 지원 기기가 늘어남 | 1.0.1 → 1.1.0 |
| 실기기로 확인하지 않은 변경 | 1.1.0-beta.1, 1.1.0-beta.2 … |
| 베타를 확인하고 정식으로 | 1.1.0-beta.2 → 1.1.0 |

- `ditakVersionCode`는 배포하는 빌드마다(베타 포함) 1씩 올려요. 내려가면 덮어 설치가 안 돼요.
- **Personal(debug) 빌드**는 정식과 패키지 ID가 달라요(`….ditak.personal`). 번호는 `personalBuild` 하나로 정하고, 버전 코드와 표시 버전 `<정식 버전>-personal.<personalBuild>`에 함께 쓰여요(예: `1.0.0-personal.39`, 코드 39). Personal APK를 새로 만들어 설치할 때마다 1씩 올려요. 1.0.0 이전 Personal 빌드가 v38까지 나가 있어서 39부터 이어 가요.

## 1. 테스트

```bash
./gradlew testDebugUnitTest      # 단위 테스트와 화면 테스트
./gradlew verifyRoborazziDebug   # 화면을 app/screenshots/의 기준 그림과 비교
```

화면을 일부러 바꿨다면 `./gradlew recordRoborazziDebug`로 기준 그림을 다시 만들고, 바뀐 그림을 눈으로 확인한 뒤 커밋해요. README에 쓰는 그림은 `docs/readme/`와 `screenshots/`에 있어요. `screenshots/`(대표 화면과 세로 3장 묶음)는 `python3 scripts/make-portrait-trio.py`, 소셜 미리보기 `social-preview.png`는 `python3 scripts/make-social-preview.py`로 기준 그림에서 다시 만들어요. 소셜 미리보기는 GitHub 저장소 Settings › Social preview에서 직접 올려야 바뀌어요.

## 2. 버전과 변경 기록

1. `app/build.gradle.kts`에서 `ditakVersionCode`를 1 올리고 `ditakVersionName`을 바꿔요. Personal 빌드도 낼 거면 `personalBuild`도 1 올려요.
2. `CHANGELOG.md` 맨 위에 새 버전과 바뀐 점을 적어요.
3. README에 버전 이름이 들어간 곳(소개의 "지금 버전", 설치하기의 APK 이름 예시)을 `README.src.md`에서 고치고 `python3 scripts/build-readme.py`로 `README.md`를 만들어요. `README.md`를 직접 고치지 않아요.

## 3. 정식 빌드와 서명 확인

```bash
./gradlew assembleRelease --no-configuration-cache
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

- 서명 설정은 저장소 밖의 `~/.android-keys/ditak-release.properties`(권한 600)에서 읽어요. 다른 곳에 두었으면 `DITAK_SIGNING_PROPERTIES`에 그 파일 경로를 넣어요. 파일 없이 환경변수(`DITAK_KEYSTORE_FILE`, `DITAK_KEYSTORE_PASSWORD`)로도 줄 수 있어요. release 작업일 때만 읽어요.
- 비밀번호가 설정 캐시에 남지 않도록 `--no-configuration-cache`를 꼭 붙여요. 비밀번호를 명령줄·로그·커밋에 쓰지 않아요.
- 인증서 SHA-256이 아래와 같은지 확인해요. **다르면 배포하지 않아요.**

```
4D:12:B9:9F:31:15:97:A4:5F:8E:F7:A8:20:CC:AD:C5:6F:70:EA:B2:E0:B6:0F:2C:2C:25:E6:FC:EE:35:0F:9E
```

### 서명키

| 파일 | 내용 |
|---|---|
| `~/.android-keys/ditak-release.jks` | 서명키(PKCS12, RSA 4096, 별칭 `ditak`) |
| `~/.android-keys/ditak-release.properties` | 키 위치와 비밀번호 |
| `~/.android-keys/ditak-release.txt` | 확인용 정보(비밀 값 없음) |

- 처음 한 번 `bash scripts/create-release-key.sh`로 만들었어요(2026-11-29). 이미 있으면 덮어쓰지 않고 멈춰요.
- **키나 비밀번호를 잃어버리면 이미 설치된 디탁을 업데이트할 수 없어요.** `.jks`와 `.properties`를 저장소 밖 안전한 곳에 백업해 두고, 저장소에는 절대 넣지 않아요.

## 4. 기기 확인

- 정식 APK를 설치해 열어 보고, 시계, 날씨, 음악, 넘김, 길게 누르기를 확인해요. R8 축소가 켜져 있어 개발 빌드와 다를 수 있어요.
- 폰에 덮어 설치해요(`adb install -r`). 지우고 설치하면 설정이 사라지니, 지워야 할 때는 먼저 물어봐요.

## 5. 커밋과 PR

```bash
git switch -c feature/release-X.Y.Z
git add -A && git commit -m "Release X.Y.Z"
git push -u origin feature/release-X.Y.Z
gh pr create --base main
```

GitHub Actions의 테스트가 통과하고 main에 머지된 뒤에 다음으로 가요.

## 6. 공개 폴더로 내보내기

```bash
bash scripts/export-public.sh ~/ditak-export-X.Y.Z main
```

- `main`의 커밋한 파일만 꺼내고, `scripts/public-export-exclude.txt`에 적힌 작업 기록(PLAN, 결과·검증 문서, 디자인 시안과 QA 그림, 참고 그림, 원작에서 남은 그림 등)을 빼요. 비공개 저장소에서는 지우지 않아요.
- 내보낸 폴더에서 서버 경로, 메일 주소, 비밀번호·토큰, 키 파일, `.md`의 깨진 링크를 검사해요. 걸리면 실패로 끝나요.
- 내보낸 폴더에서도 빌드와 테스트가 되는지 확인해요.

```bash
cd ~/ditak-export-X.Y.Z && ./gradlew testDebugUnitTest verifyRoborazziDebug
```

공개 저장소에 반영해요. 처음에는 기록 없는 새 저장소로 시작해요.

```bash
# 처음 한 번
cd ~/ditak-export-X.Y.Z && git init -b main && git add -A && git commit -m "디탁 X.Y.Z"
gh repo create inhoinno86-hub/ditak --public --source . --push

# 다음부터: 공개 저장소 사본에 덮어쓰고 커밋
rsync -a --delete --exclude .git ~/ditak-export-X.Y.Z/ ~/ditak/
cd ~/ditak && git add -A && git commit -m "디탁 X.Y.Z" && git push
```

커밋 메일은 GitHub noreply 주소를 써요.

## 7. GitHub 릴리스

```bash
cp app/build/outputs/apk/release/app-release.apk ~/Ditak-X.Y.Z.apk
sha256sum ~/Ditak-X.Y.Z.apk
gh release create vX.Y.Z ~/Ditak-X.Y.Z.apk --repo inhoinno86-hub/ditak \
  --title "디탁 X.Y.Z" --notes-file notes.md --target main
```

- 베타는 `--prerelease`를 붙여요. 그러면 README의 "최신 버전 받기"는 계속 정식 버전을 가리켜요.
- 릴리스 노트(`notes.md`)는 `CHANGELOG.md`에서 옮기고, **서명 인증서 SHA-256**과 **APK SHA-256**을 함께 적어요.

## 8. 올린 파일 확인

```bash
mkdir -p ~/ditak-check && cd ~/ditak-check
gh release download vX.Y.Z --repo inhoinno86-hub/ditak --pattern 'Ditak-X.Y.Z.apk' --clobber
sha256sum Ditak-X.Y.Z.apk
apksigner verify --print-certs Ditak-X.Y.Z.apk
```

해시가 7단계에서 잰 값과 같고 인증서 SHA-256이 3단계의 값과 같은지 확인해요. 정식 릴리스라면 `https://github.com/inhoinno86-hub/ditak/releases/latest`가 새 버전을 가리키는지도 봐요.
