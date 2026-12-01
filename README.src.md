# 디탁 (Ditak)

<img src="docs/design/ditak-icon/icon-512.png" width="96" alt="디탁 아이콘: 탁상시계 안의 ㄷ:ㅌ과 노란 콜론">

**디탁**(디지털 탁상시계)은 갤럭시 폰을 충전기에 세워 두면 **시계·날씨·음악**을 크게 보여주는 앱이에요. 침대 옆에서도, 책상 위에서도 탁상시계처럼 쓸 수 있어요.

대표 디자인은 **플레이 닷 모노**예요. 색색의 굵은 숫자가 겹쳐서 멀리서도 시각이 한눈에 들어와요. 한글로 시각을 읽어 주는 **한글 글자 시계**도 고를 수 있어요.

![플레이 닷 모노: 분홍·주황·라벤더·민트색 숫자가 겹친 큰 시계와 노란 콜론, 오른쪽에 날짜·날씨·배터리·음악](docs/readme/play-dot-land.png)

> [!CAUTION]
> 화면을 몇 시간씩 켜 두는 앱이라 **번인(화면에 남는 자국)이 생길 수 있어요.** 사용하기 전에 [번인 주의](#번인-주의)를 꼭 읽어 주세요.

## 빠른 시작

### 1. 설치하기

1. [**최신 버전 받기**](https://github.com/inhoinno86-hub/ditak/releases/latest)에서 `Ditak-1.3.0.apk`처럼 버전이 붙은 APK를 폰으로 받아요.
2. 받은 파일을 눌러 설치해요. 설치가 막히면 **이 출처 허용**을 켜고, 삼성 폰은 **자동 차단**을 잠시 꺼요.
3. 앱 목록에서 **디탁**을 열어요. Android 12 이상에서 쓸 수 있어요.

받은 파일이 맞는지 확인하는 방법은 [설치하기](#설치하기)에 있어요.

### 2. 처음 실행

1. 처음 열면 설정 맨 위 **충전하면 자동으로 열기**가 **알림**과 **다른 앱 위에 표시**를 차례로 물어봐요. 둘 다 허용해요.
2. **준비됨: 충전하면 자동으로 열려요**가 보이면 끝이에요. 화면 보호기나 삼성 루틴은 설정하지 않아도 돼요.
3. 이제 충전기를 꽂으면 디탁이 저절로 열려요. 날씨와 음악을 보려면 **위치**와 **알림 접근**도 허용해요. [처음 설정](#처음-설정)

### 3. 사용 설명서

그림 15장으로 설치부터 침대 옆 시계까지 설명해요. [그림 설명서 크게 보기](docs/manual/README.md) · [영상으로 보기 (전체 3분 36초, MP4)](https://github.com/inhoinno86-hub/ditak/releases/download/v1.2.0/ditak-manual-00-full.mp4)

<details>
<summary>그림 설명서 목차 펼치기 (15장)</summary>
<br>
<table>
<tr>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-01-install.png"><img src="docs/manual/ditak-manual-01-install.png" width="140" alt="01 설치하기"></a><br>01 설치하기</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-02-first-run-auto-open.png"><img src="docs/manual/ditak-manual-02-first-run-auto-open.png" width="140" alt="02 처음 실행"></a><br>02 처음 실행</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-03-other-permissions.png"><img src="docs/manual/ditak-manual-03-other-permissions.png" width="140" alt="03 그 밖의 권한"></a><br>03 그 밖의 권한</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-04-clock-screen.png"><img src="docs/manual/ditak-manual-04-clock-screen.png" width="140" alt="04 시계 화면"></a><br>04 시계 화면</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-05-swipe-weather-music.png"><img src="docs/manual/ditak-manual-05-swipe-weather-music.png" width="140" alt="05 날씨·음악"></a><br>05 날씨·음악</td>
</tr>
<tr>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-06-choose-design.png"><img src="docs/manual/ditak-manual-06-choose-design.png" width="140" alt="06 디자인 고르기"></a><br>06 디자인 고르기</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-07-hangul-word-clock.png"><img src="docs/manual/ditak-manual-07-hangul-word-clock.png" width="140" alt="07 한글 글자 시계"></a><br>07 한글 글자 시계</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-08-rest-screen.png"><img src="docs/manual/ditak-manual-08-rest-screen.png" width="140" alt="08 쉬는 화면"></a><br>08 쉬는 화면</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-09-turn-off-this-charge.png"><img src="docs/manual/ditak-manual-09-turn-off-this-charge.png" width="140" alt="09 이번 충전 동안 끄기"></a><br>09 이번 충전 동안 끄기</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-10-notifications.png"><img src="docs/manual/ditak-manual-10-notifications.png" width="140" alt="10 알림"></a><br>10 알림</td>
</tr>
<tr>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-11-edge-swipe.png"><img src="docs/manual/ditak-manual-11-edge-swipe.png" width="140" alt="11 밝기·음량"></a><br>11 밝기·음량</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-12-bedside-clock.png"><img src="docs/manual/ditak-manual-12-bedside-clock.png" width="140" alt="12 침대 옆 시계"></a><br>12 침대 옆 시계</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-13-flip-cover-screen.png"><img src="docs/manual/ditak-manual-13-flip-cover-screen.png" width="140" alt="13 플립 커버 화면"></a><br>13 플립 커버 화면</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-14-other-settings.png"><img src="docs/manual/ditak-manual-14-other-settings.png" width="140" alt="14 그 밖의 설정"></a><br>14 그 밖의 설정</td>
<td align="center" valign="top"><a href="docs/manual/ditak-manual-15-faq.png"><img src="docs/manual/ditak-manual-15-faq.png" width="140" alt="15 자주 묻는 질문"></a><br>15 자주 묻는 질문</td>
</tr>
</table>
</details>

- 한 화면에 시계, 날짜, 날씨, 배터리, 재생 중인 음악을 보여줘요.
- 좌우로 밀면 날씨와 음악을 크게 볼 수 있어요.
- 광고나 계정 가입이 없어요. 한국어가 기본이고 English를 고를 수 있어요.
- Android 12 이상에서 설치할 수 있어요. [GitHub Releases](https://github.com/inhoinno86-hub/ditak/releases/latest)에서 APK를 받아요. 지금 버전은 **1.3.0**이에요. [설치하기](#설치하기)

이 앱은 Mark Kim의 [Standface](https://github.com/svmark/standface)(MIT)에서 앱의 기본 구조 코드를 가져와 응용한 별도의 앱이에요. 원작자가 배포하거나 지원하는 앱이 아니에요. 앱 이름과 패키지 ID, 아이콘은 원작과 달라요. [원작과 다른 점](#원작-standface와-다른-점) · [라이선스와 출처](#라이선스와-출처)

[빠른 시작](#빠른-시작) · [디자인](#디자인) · [주요 기능](#주요-기능) · [원작과 다른 점](#원작-standface와-다른-점) · [지원 기기](#지원-기기) · [설치하기](#설치하기) · [처음 설정](#처음-설정) · [번인 주의](#번인-주의)

## 디자인

설정의 **기본 디자인**에서 골라요. 폴드는 커버 화면과 내부 화면의 디자인을 따로 고를 수 있고, 접힘과 회전에 맞춰 배치가 바뀌어요. 고르기 전에 가로·세로, 주간·야간·쉬는 화면, 잠금 상태를 **미리보기**로 볼 수 있어요. 아래 그림은 예시 데이터로 앱이 직접 그린 화면이에요.

### I · 플레이 닷 모노

겹치는 큰 숫자와 노란 콜론으로 시각을 보여줘요. 글꼴 파일이 아니라 앱이 직접 그리는 숫자예요.

| 가로 | 세로 |
|---|---|
| ![플레이 닷 모노 가로 화면](docs/readme/play-dot-land.png) | <img src="docs/readme/play-dot-port.png" width="220" alt="세로 화면의 플레이 닷 모노: 시와 분을 두 줄로 크게"> |

야간에는 I의 숫자가 붉은 계열 **단색**이 돼요. 야간에도 숫자 색을 살리려면 아래 J를 고르세요.

### J · 플레이 닷 모노 · 날씨 애니메이션

I와 같은 숫자에 날씨를 입혔어요. 날씨에 따라 숫자 색이 바뀌고 비·눈 같은 움직임이 더해져요. 새로 설치하면 J로 시작해요.

| 비 | 눈 |
|---|---|
| ![비 오는 날의 푸른 숫자](docs/readme/play-dot-weather-land.png) | ![눈 오는 날의 옅은 숫자](docs/readme/play-dot-snow-land.png) |

**야간에도 숫자 그라데이션이 남아요.** 낮보다 차분한 색으로 바뀌고, 배경은 위에서 아래로 짙어지는 어두운 붉은 갈색 그라데이션이에요. 날씨가 맑음·구름 조금·흐림·비·눈일 때 그래요. 안개·뇌우이거나 날씨를 아직 못 받았으면 I처럼 단색이 돼요.

| 야간 가로 (맑음) | 야간 세로 (맑음) |
|---|---|
| ![차분한 색의 그라데이션 숫자와 어두운 그라데이션 배경의 야간 화면](docs/readme/play-dot-night-land.png) | <img src="docs/readme/play-dot-night-port.png" width="220" alt="세로 화면의 야간 그라데이션 숫자"> |

### K · 한글 글자 시계

이 디자인은 [hangul-word-clock](https://github.com/parkds-claude/hangul-word-clock-public)(MIT, Copyright (c) 2026 hangul-word-clock contributors)의 한글 글자 시계를 응용해 Android 앱에 맞게 다시 만들었어요. 원작자가 배포하거나 지원하는 앱이 아니에요.

| 가져와 응용한 것 | 이 앱에 있고 원작 글자 시계에는 없는 것 |
|---|---|
| 6×6 **글자판 배열**<br>지금 시각에 어느 글자를 켤지와 문장으로 읽는 **규칙**(낮 12시 정각의 `정오`, 아침 5시·낮 11시·저녁 18시·밤 21시 구분 포함)<br>**빛 색** 두 가지(전구색·주광색)의 켜진 글자 색 | 가로 화면의 **아날로그 시계**와 **시계판 4종**<br>**EBS 훈민정음** 글꼴<br>**번인 쉬는 화면**과 야간의 붉은 화면<br>**일출·일몰** 때 구분<br>날짜·날씨·배터리·음악 표시와 폴드·플립 배치 |

6×6 한글 글자판에서 지금 시각을 읽는 글자에만 불이 켜져요. 1분 단위로 바뀌고, 낮 12시 정각은 `정오`예요. 세로 화면은 글자판을, 가로 화면은 시곗바늘이 있는 시계와 글자판을 나란히 보여줘요.

- **빛 색**: 전구색, 주광색
- **판 아래 문장**: 보이기, 숨기기
- **때 구분 (아침·낮·저녁·밤)**: **고정 시각**(5·11·18·21시, 기본) 또는 **일출·일몰**. 일출·일몰을 고르면 아침은 해 뜨기 30분 전(5–6시), 저녁은 해 지기 30분 전(17–19시), 밤은 해 지고 2시간 뒤(20–22시)에 가까운 정시로 맞춰요. 낮은 11시 그대로예요. 대략적 위치를 모르면 고정 시각을 써요.
- **시계판 (가로 화면)**: 산수(기본), 매화, 학, 연꽃. 낮 바탕색이 시계판을 따라가요.

| 산수 | 매화 |
|---|---|
| ![산수 시계판](docs/readme/hangul-sansu-land.png) | ![매화 시계판](docs/readme/hangul-maehwa-land.png) |
| **학** | **연꽃** |
| ![학 시계판](docs/readme/hangul-hak-land.png) | ![연꽃 시계판](docs/readme/hangul-yeonkkot-land.png) |
| **세로** | **야간** |
| <img src="docs/readme/hangul-port.png" width="60%" alt="세로 화면의 한글 글자 시계"> | ![어두운 붉은색의 한글 글자 시계](docs/readme/hangul-night-land.png) |

## 주요 기능

### 번인을 줄이는 쉬는 화면

한동안 만지지 않으면 화면이 쉬는 모습으로 바뀌어요. 디자인마다 다르게 그리고, 야간 모드가 동작 중이 아니면 밝기도 30% 이하로 낮춰요. 화면을 만지면 돌아와요.

**플레이 닷 모노(I·J)는 숫자와 콜론의 테두리만 남겨요.** 속이 비어서 켜져 있는 면적이 크게 줄어요. J의 날씨 움직임도 멈춰요.

![외곽선만 남은 플레이 닷 모노 쉬는 화면](docs/readme/play-dot-rest-land.png)

**충전 중 화면 보호로 쉴 때는 어두운 방에서도 위와 같은 쉬는 화면**이에요. 야간 색의 쉬는 화면은 따로 없어요.

**한글 글자 시계는 필요한 것만 남기고 자리를 옮겨요.** 검은 바탕에 켜진 글자, 시침·분침과 12시 점, 날짜·날씨·배터리 한 줄(음악이 있으면 곡 정보 한 줄)만 어둡게 보여줘요. **10분마다** 화면 안의 새 자리로 옮기고, 가로에서는 시계와 글자판의 좌우도 바뀌어요.

| 쉬는 화면 | 10분 뒤: 자리와 좌우가 바뀜 |
|---|---|
| ![왼쪽 위에 글자, 오른쪽에 시곗바늘](docs/readme/hangul-rest-a.png) | ![시곗바늘이 왼쪽, 글자가 오른쪽으로 옮겨진 화면](docs/readme/hangul-rest-b.png) |

그 위에 모든 디자인에서 **1분마다 화면 전체를 조금씩(최대 16dp) 옮기는 픽셀 이동**이 더해져요.

언제 쉬는지는 설정의 **화면 보호 › 충전 중 자동 화면 보호**에서 정해요.

| 선택 | 동작 (충전 중) |
|---|---|
| **자동 꺼짐** (기본) | **쉬는 화면 전환 시간**이 지나면 쉬는 화면, 마지막 터치 15분 뒤에는 닫아요 |
| **쉬는 화면 유지** | 쉬는 화면으로 바뀐 채 계속 켜 둬요 |
| **끄기** | 이 보호를 쓰지 않아요. 아래 **가만히 두면 쉬기**가 대신 적용돼요 |

- **쉬는 화면 전환 시간**: 1–60분 막대, 기본 5분. 자동 꺼짐은 15분에 먼저 닫으므로 15분 이상은 쉬는 화면 유지에서 뜻이 있어요.
- **가만히 두면 쉬기**(침대 옆 시계, 기본 켜기): 충전 중 화면 보호가 동작하지 않을 때 적용돼요. 낮에는 10분 뒤 쉬는 화면이 되고(음악 재생 중에는 쉬지 않아요), 어두운 방에서는 1분 뒤 거의 꺼요. 움직임이나 새 알림으로도 깨어나요.

### 이번 충전 동안 끄기 — 폰의 AOD를 쓰고 싶을 때

충전 중에는 시계 화면 아래에 **이번 충전 동안 끄기** 버튼이 있어요. 누르면 디탁이 닫히고, **충전기를 다시 연결할 때까지** 디탁이 저절로 열리지 않아요. 그동안 화면을 끄면 폰에 설정해 둔 Always On Display를 그대로 쓸 수 있어요.

![시계 화면 오른쪽 아래의 이번 충전 동안 끄기 버튼](docs/readme/charging-off-button.png)

- 바로 다시 켜려면 앱 아이콘을 길게 눌러 **디탁 설정**에 들어가 **이번 충전에서 다시 켜기**를 눌러요.
- 쉬는 화면에서는 버튼이 숨어요. 화면을 한 번 만지면 나타나요.
- **자동 꺼짐**으로 닫힌 뒤에도 같은 상태가 돼요.

### 알림 팝업

새 알림이 오면 화면 위쪽에 **6초 동안** 크게 띄워요. 앱 아이콘, 앱 이름, 제목, 내용(두 줄까지)을 보여줘요.

![새 메시지 알림 팝업이 위쪽에 뜬 화면](docs/readme/notification-popup.png)

- **보이는 조건**: **알림 접근** 권한을 허용했을 때. 켜고 끄는 별도 설정은 없어요.
- **잠겨 있으면** 앱 이름과 "새 알림"만 보여주고 제목과 내용은 숨겨요.
- 시계 화면이 켜지기 전에 온 알림, 진행 중 알림, 음악·서비스 알림, 중요도가 낮은 알림(소리 없는 알림)은 띄우지 않아요. 알람이 울리는 알림은 팝업으로 띄우지 않아요(알람 빛을 켜 두었으면 빛으로 알려요).
- 충전 중 화면 보호로 쉬는 동안에는 팝업을 띄우지 않아요.

### 알림 아이콘

아직 지우지 않은 알림이 있는 **앱의 아이콘**을 화면 위쪽 가운데에 작게 남겨요. 팝업이 사라진 뒤에도 어느 앱에 알림이 남았는지 알 수 있어요. 최신 순으로 4개까지 보여주고 나머지는 `+1`처럼 개수로 알려줘요.

![시계 화면 위쪽 가운데에 알림 아이콘 네 개와 +1](docs/readme/notification-icons.png)

![알림 아이콘 줄을 확대한 모습](docs/readme/notification-icons-zoom.png)

- **보이는 조건**: **알림 접근** 권한을 허용했을 때. 켜고 끄는 별도 설정은 없어요.
- 폰에서 알림을 지우면 아이콘도 사라져요.
- **잠겨 있어도** 아이콘은 보여요. 제목이나 내용은 보여주지 않아요.
- 쉬는 화면에도 남아요(한글 글자 시계의 쉬는 화면에서는 함께 자리를 옮겨요). 화면이 거의 꺼지거나 잠자는 시간으로 검게 된 동안에는 함께 어두워져요.
- 진행 중 알림, 음악·서비스 알림, 중요도가 가장 낮은 알림은 세지 않아요.

그림의 아이콘은 예시예요. 두 기능 모두 알림 접근을 끄면 안 보이지만, 그러면 음악 정보도 함께 안 보여요.

### 가장자리 스와이프: 왼쪽 밝기, 오른쪽 음량

설정의 **가장자리 스와이프 조절**에서 **왼쪽: 밝기**와 **오른쪽: 미디어 볼륨**을 각각 켜요(기본 꺼짐). 켜 두면 가장자리에서 위로 밀어 올리고 아래로 밀어 내려요.

![왼쪽 가장자리를 밀어 밝기 80%가 표시된 화면](docs/readme/edge-swipe.png)

- **터치 영역** 32–56dp, **감도** 50–200%를 조절할 수 있어요.
- 야간 모드에서도 동작하고, 화면이 어두워졌을 때는 첫 스와이프로 깨우면서 조절해요.
- 직접 정한 밝기는 이번에 열려 있는 동안만 유지해요.

### 날씨와 음악 화면

좌우로 밀면 **시계 → 날씨 → 재생 중** 순서로 바뀌어요. 시계 화면과 재생 중 화면에서 이전 곡·재생/일시 정지·다음 곡을 누를 수 있어요(잠겨 있으면 조작은 안 돼요).

| 날씨 | 재생 중 |
|---|---|
| ![큰 기온과 시간별 예보](docs/readme/weather-page.png) | ![앨범 그림, 곡명, 진행 막대, 재생 버튼](docs/readme/music-page.png) |

### 침대 옆에서

- **야간 모드**: **자동 (어두우면)**(기본), **항상**, **끄기**. 배경이 어두운 붉은 갈색 그라데이션으로 바뀌고 글자도 붉은 계열이 돼요. 숫자는 **J**에서는 [차분한 그라데이션](#j--플레이-닷-모노--날씨-애니메이션), **I**에서는 단색이에요.
- **알람 15분 전부터 은은한 빛**(기본 켜기): 폰 시계 앱의 다음 알람에 맞춰 화면이 호박색으로 천천히 밝아져요.
- **잠자는 시간 끄기**(기본 끄기): 시작·끝 시각(기본 0–6시)을 정하면 그 시간에는 화면을 검게 해요. 만지면 10초 동안 시각이 보여요.

![호박색으로 밝아지는 알람 전 화면](docs/readme/alarm-glow.png)

### 그 밖의 설정

- **언어**: 한국어(기본), English
- **온도 단위**: 섭씨(기본), 화씨
- **배터리 잔량**: 보이기(기본), 숨기기
- **잠금화면**: 잠금을 풀지 않아도 위에 바로 보여요. 음악의 곡명·아티스트·앨범 그림은 잠긴 상태에서도 보여요. 길게 눌러 설정을 열면 잠금 해제를 먼저 물어요.
- 폰의 화면 회전 잠금이 켜져 있어도 폰 방향대로 돌아가요.

## 원작 Standface와 다른 점

비교 기준은 원작 [v1.1.0-beta.7](https://github.com/svmark/standface/tree/e187b539b261d5cc01517edc7044a13680d4e1f1)(2026-11 확인)이에요. 원작은 그 뒤에 달라질 수 있어요.

| 항목 | 원작 Standface | 이 앱 |
|---|---|---|
| 시계 디자인 | 달력+시계 · 디지털 · 달력, 세로로 밀어 전환, 강조색 5가지 | **플레이 닷 모노 · 날씨 애니메이션 · 한글 글자 시계**, 설정에서 선택(커버·내부 따로, 미리보기) |
| 달력·일정 | 보여줌 | 보여주지 않음 |
| 사진 | 폴드 펼친 화면의 사진 카드 | 없음 |
| 반쯤 접어 세우기 | 윗면 시계, 아랫면 날짜·일정 | 고른 디자인을 화면 전체에 표시. 한글 글자 시계만 접힘선 위아래로 나눔(플립·폴드) |
| 날씨·재생 중 화면 | 있음 | 있음 |
| 한글 글자 시계 | 없음 | **있음** ([hangul-word-clock](https://github.com/parkds-claude/hangul-word-clock-public) MIT 응용) |
| 새 알림 팝업 | 있음 | 있음 |
| 알림 아이콘 남기기 | 없음 | **있음** |
| 쉬는 화면 | 10분 뒤 어둡게, 큰 숫자 외곽선, 1분 픽셀 이동 | 같은 방식 + **충전 중 화면 보호**(1–60분, 15분 자동 꺼짐), 한글 시계 전용 이동형 쉬는 화면 |
| 이번 충전 동안 끄기 | 없음 | **있음** |
| 가장자리 스와이프 밝기·음량 | 없음 | **있음** |
| 충전하면 자동으로 열기 | 없음(화면 보호기·루틴 설정 필요) | **있음**(기본, 알림·다른 앱 위에 표시 권한 필요) |
| 폰 사용 중에는 루틴으로 열지 않기 | 있음 | 없음 |
| 야간 모드 · 알람 전 빛 · 잠자는 시간 | 있음 | 있음 |
| 설치 | APK 내려받기 | APK 내려받기(GitHub Releases) |

## 지원 기기

Android 12 이상이면 설치할 수 있고, 화면 크기와 방향을 보고 배치를 골라요. 아래 모델은 화면 크기별 테스트(앱이 직접 그린 화면)로 지키고 있어요. **실기기 미확인**이라고 적은 모델은 실제 기기에서 아직 확인하지 않았어요. 카메라 구멍 위치나 삼성 설정(화면 해상도, 화면 크기)에 따라 조금 다를 수 있어요.

| 모델 | 테스트한 화면 | 확인 |
|---|---|---|
| 갤럭시 Z 폴드8 | 커버 701×444dp, 안쪽 870×657dp, 반쯤 접기 | 원작 Standface가 기준으로 만든 기기. 1.1.0의 반접기 한글 글자 시계는 실기기 미확인 |
| 갤럭시 Z 폴드8 울트라 | 커버 896×384dp(21:9), 안쪽 890×802dp(거의 정사각형), 반쯤 접기 | 실기기 미확인 |
| 갤럭시 Z 플립7 · 플립8 | 메인 896×384dp, 커버 337×373dp, 반쯤 접기 | 실기기 미확인 |
| 갤럭시 Z 폴드5 | 커버 344×882dp, 안쪽 690×829dp, 반쯤 접기 | 실기기 미확인 |
| 갤럭시 Z 플립5 | 메인 412×1005dp(22:9), 커버 274×285dp, 반쯤 접기 | 실기기 미확인 |
| 갤럭시 S26 · S25 · S24 | 360×780dp | 실기기 미확인 |
| 갤럭시 S26+ · S26 울트라 · S25+ · S25 울트라 · S25 Edge · S24 울트라 | 412×891dp | 실기기 미확인 |
| 갤럭시 S24+ · S24 FE · S25 FE | 384×832dp | 실기기 미확인 |
| 갤럭시 S21 | 360×800dp | 실기기 미확인 |
| 갤럭시 S21+ · S21 울트라 | 384×854dp | 실기기 미확인 |

![세로 화면 예시 세 가지: 폴드 커버 세로의 플레이 닷 모노, 세로 한글 글자 시계, 폴드 내부 화면을 반쯤 접어 세운 플레이 닷 모노](screenshots/portrait-trio.png)

| 폴드 커버 가로 | 폴드 내부 가로 |
|---|---|
| ![폴드 커버 가로 화면의 플레이 닷 모노](screenshots/fold8_cover_land_clock.png) | ![폴드 내부 가로 화면의 한글 글자 시계와 아날로그 시계](screenshots/hangul_inner_land_clock.png) |

- 반쯤 접어 세우면 한글 글자 시계는 글자판을 접힘선 위에, 문장을 아래에 보여줘요(플립, 폴드 안쪽 화면).
- 폴드 안쪽 화면을 반쯤 접으면 I · J 디자인의 큰 숫자는 접힘선에 걸쳐요.
- 플립5 커버 화면 왼쪽 아래의 카메라 자리는 시스템이 알려 주는 만큼만 비워요. 음악 버튼이 카메라에 조금 가릴 수 있어요(실기기 미확인).
- S21 계열은 Android 12 이상으로 업데이트한 뒤 설치할 수 있어요.

## 설치하기

플레이 스토어에는 없어요. [GitHub Releases](https://github.com/inhoinno86-hub/ditak/releases/latest)에서 APK를 받아 설치해요.

### 1. APK 받기

[최신 버전 받기](https://github.com/inhoinno86-hub/ditak/releases/latest)에서 `Ditak-1.3.0.apk`처럼 버전이 붙은 APK를 받아요. 설치하면 앱 목록에 **디탁**으로 보여요(영어 폰에서는 **Ditak**).

릴리스 노트에 APK의 SHA-256과 서명 인증서 SHA-256이 있어요. 받은 파일이 맞는지 확인하려면 컴퓨터에서 이렇게 비교해요.

```bash
sha256sum Ditak-1.3.0.apk
apksigner verify --print-certs Ditak-1.3.0.apk   # Android SDK build-tools
```

정식 APK의 서명 인증서 SHA-256은 `4D:12:B9:9F:31:15:97:A4:5F:8E:F7:A8:20:CC:AD:C5:6F:70:EA:B2:E0:B6:0F:2C:2C:25:E6:FC:EE:35:0F:9E`예요. 다르면 설치하지 마세요.

### 2. 폰에 설치하기

APK를 폰으로 옮겨 누르거나 `adb install`로 설치해요. 폰에서 직접 열 때는 아래를 확인해요.

- 삼성의 **자동 차단**이 켜져 있으면 설치할 수 없어요. 설정 › 보안 및 개인정보 보호 › 자동 차단에서 잠시 꺼요.
- "이 출처의 앱을 설치하도록 허용되지 않았어요"가 나오면 **설정**에서 **이 출처 허용**을 켜요.
- Play 프로텍트가 설치를 막을 수 있어요. 이 앱은 알림 접근 같은 민감한 권한을 쓰기 때문이에요. GitHub Releases에서 받은 파일인지, 위의 인증서가 맞는지 확인하고 판단해 주세요.

| 빌드 | 앱 이름 | 패키지 ID |
|---|---|---|
| 정식 (GitHub Releases) | 디탁 | `io.github.inhoinno86hub.ditak` |
| debug (직접 빌드) | 디탁 Personal | `io.github.inhoinno86hub.ditak.personal` |

원작 Standface와는 다른 앱이라 서로 덮어쓰지 않아요. 정식 앱과 debug 빌드도 패키지 ID가 달라 따로 설치돼요. **예전 이름의 빌드(`com.marksnd.foldstandby.personal`, Standface Personal)에서 옮겨 올 때도 업데이트가 아니라 새 앱으로 설치돼요.** 설정과 권한은 옮겨지지 않으니 [처음 설정](#처음-설정)을 다시 해 주세요. 예전 앱에 화면 보호기나 삼성 루틴을 설정해 두었다면 꺼도 돼요. 디탁은 그런 설정 없이 충전하면 자동으로 열려요. 두 앱이 함께 있으면 충전할 때 서로 겹칠 수 있으니 쓰지 않는 앱은 지우는 것이 좋아요.

### 3. 직접 빌드하기 (선택)

JDK 21과 Android SDK(플랫폼 37)가 필요해요.

```bash
git clone https://github.com/inhoinno86-hub/ditak.git
cd ditak
./gradlew assembleDebug
```

`app/build/outputs/apk/debug/` 아래에 APK가 생겨요. 직접 빌드한 debug 앱은 **디탁 Personal**로 보이고, 정식 앱과 따로 설치돼요.

## 처음 설정

시계 화면을 길게 누르면 설정이 열려요.

### 1. 권한

| 권한 | 사용하는 곳 | 허용하지 않으면 |
|---|---|---|
| 대략적 위치 | 지금 있는 곳의 날씨, 한글 글자 시계의 일출·일몰 | 서울 날씨를 보여주고 고정 시각을 써요 |
| 알림 접근 | 재생 중 음악, 새 알림 표시, 알람이 울리는 동안 빛 유지 | 음악·알림이 보이지 않아요 |
| 알림 | 충전하면 자동으로 열기의 감시 알림 | 충전할 때 자동으로 열리지 않아요 |
| 다른 앱 위에 표시 | 충전하면 자동으로 열기(화면이 꺼졌을 때 시계 열기) | 충전할 때 자동으로 열리지 않아요 |

설정의 권한 목록에는 **캘린더**도 있지만, 지금 디자인은 일정을 화면에 보여주지 않아요. 허용하지 않아도 돼요.

**알림 접근**이 회색으로 막혀 켜지지 않으면, 폰 설정 › 애플리케이션 › 디탁 › 오른쪽 위 **⋮** › **제한된 설정 허용**을 누른 뒤 다시 켜요.

### 2. 충전하면 자동으로 열기

따로 켤 것은 없어요. 처음 열면 설정 맨 위 **충전하면 자동으로 열기**에서 **알림**과 **다른 앱 위에 표시**를 차례로 허용해 달라고 해요. 둘 다 허용하면, 충전 중 화면이 꺼지거나 잠긴 화면에서 충전기를 꽂을 때 약 1.5초 뒤 디탁이 열려요. 잠금은 그대로예요.

- 권한이 없으면 자동으로 열리지 않아요. 같은 곳에서 상태를 보고 다시 허용할 수 있어요.
- 재부팅하거나 앱을 업데이트해도 다시 켜져요. 강제 종료한 뒤에는 디탁을 한 번 열어 주세요.
- 폰의 백그라운드 정책에 따라 막힐 수 있어요. 앱 정보 › 배터리를 **제한 없음**으로 두고, 삼성 폰은 절전·초절전 앱 목록에서도 빼 주세요.
- 이번 충전만 열지 않으려면 시계 화면이나 알림의 **이번 충전 동안 끄기**를 눌러요.

## 사용법

- **좌우로 밀기**: 시계 → 날씨 → 재생 중
- **길게 누르기**: 설정. 위쪽 버튼을 누르면 시계로 돌아가요.
- **닫기**: 홈 동작이나 뒤로 가기. 충전 중에 열려 있었다면 충전기에서 떼고 10초 뒤 저절로 닫혀요.

## 번인 주의

OLED 화면은 같은 그림을 오래 띄워 두면 그 모양이 희미하게 남을 수 있어요. 한번 생기면 없어지지 않고, 보증 수리를 받지 못할 수도 있어요. [쉬는 화면과 픽셀 이동](#번인을-줄이는-쉬는-화면)은 위험을 줄일 뿐 없애지는 못해요.

- 필요할 때만 켜 두고, 화면 밝기를 낮게 두세요.
- 충전 중 화면 보호를 끄지 마세요.

밤새 켜 두는 장시간 시험은 하지 않았어요. 번인으로 생긴 화면 손상은 책임질 수 없으니, 읽고 판단해서 사용해 주세요.

## 개인정보

- 계정, 광고, 사용 기록 수집이 없어요.
- 알림과 음악 정보는 화면에 보여주는 데만 써요.
- 날씨를 받을 때 대략적 위치를 [Open-Meteo](https://open-meteo.com/)에 보내요. 지역 이름은 Android의 주소 찾기 기능으로 알아내요.
- 일출·일몰 계산에 쓰는 위치는 약 10km 단위로 폰에만 저장하고, 백업과 기기 이전에서 빼요.

## 문제와 의견

[GitHub 이슈](https://github.com/inhoinno86-hub/ditak/issues)에 남겨 주세요. 모델 번호, 폰을 둔 방향, 충전 중이었는지, 스크린샷이 있으면 도움이 돼요. 바뀐 점은 [변경 기록](CHANGELOG.md)에 있어요.

## 라이선스와 출처

### 바탕이 된 작업

- **[Standface](https://github.com/svmark/standface)** (Mark Kim, MIT): 앱의 기본 구조 코드를 가져와 응용했어요. MIT License, Copyright (c) 2026 Mark Kim. 원작자의 저작권 표시를 그대로 두고, 디탁에서 고친 부분의 저작권 표시(Copyright (c) 2026 Inho Kim)를 더했어요. 전문은 [LICENSE](LICENSE)에 있어요.
- **[hangul-word-clock](https://github.com/parkds-claude/hangul-word-clock-public)** (MIT): 한글 글자 시계(디자인 K)는 이 작업의 글자판, 시각 규칙, 빛 색 같은 디자인 요소를 응용했어요. MIT License, Copyright (c) 2026 hangul-word-clock contributors. [전문](licenses/MIT-hangul-word-clock.txt)

### 글꼴, 그림, 데이터, 라이브러리

- 이 저장소의 코드: [MIT](LICENSE). Copyright (c) 2026 Mark Kim, Copyright (c) 2026 Inho Kim. 앱 안에도 같은 전문이 `assets/licenses/MIT-Ditak.txt`로 들어 있어요.
- 글자판·문장 글꼴 **EBS 훈민정음**: 저작권 EBS 한국교육방송공사. 받은 파일 내용 그대로 담았고, Android 규칙 때문에 파일 이름만 바꿨어요. EBS의 사전 서면승인 없이 서체를 임의로 개작하거나 이름을 바꿔 재배포·재판매할 수 없어요. [EBS 사용안내](licenses/EBS-Hunminjeongeum.txt)
- 시계 숫자 글꼴 **EB Garamond**(숫자만 담은 서브셋): [SIL Open Font License 1.1](licenses/OFL-EBGaramond.txt)
- 글꼴 **Nunito**: [SIL Open Font License 1.1](licenses/OFL-Nunito.txt)
- 시계판 그림(산수·매화·학·연꽃) 원본: 오너가 ChatGPT(OpenAI)로 생성, OpenAI 이용약관에 따라 사용. 장식 레이어는 `tools/make-analog-face-layers.py`로 추출. [기록](licenses/ARTWORK-analog-faces.txt)
- 날씨 데이터: [Weather data by Open-Meteo.com](https://open-meteo.com/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). 날씨 코드를 아이콘·문구로 바꾸고 단위를 맞춰 보여줘요.
- **AndroidX, Jetpack Compose, Kotlin, kotlinx.coroutines**: [Apache License 2.0](licenses/Apache-2.0.txt)
