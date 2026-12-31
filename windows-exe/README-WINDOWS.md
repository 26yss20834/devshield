# DevShield Windows `.exe` 빌드 가이드

이 폴더(`/windows-exe`)는 실제 **Chromium 엔진**과 **네이티브 F12 DevTools**를 통째로 내장한 Windows용 독립 브라우저 프로젝트입니다. (기존 Android 앱 및 `DevShield-Latest.apk`는 변경되지 않았습니다.)

## 포함된 기능
- Chromium 멀티탭 브라우저 및 주소창/검색, 뒤로/앞으로/새로고침/홈
- 네트워크 요청 레벨 광고 차단 (`광고` 토글 및 차단 수 카운터)
- Tor SOCKS5 프록시 연결 (`socks5://127.0.0.1:9050` 기본값) + 출구 IP 확인
- 실제 Chromium F12 개발자 도구 (`F12` 또는 `Ctrl+Shift+I`)
- 단축키: `Ctrl+T` 새 탭, `Ctrl+W` 탭 닫기, `Ctrl+R`/`F5` 새로고침
- **Gemini API 7개 슬롯** (Windows DPAPI `safeStorage` 로컬 암호화, 모델 선택기, 실시간 모델 목록 조회, 연결 테스트, 자동 로테이션)
- **AI 웹페이지 요약** 및 **AI 화면 제어** (DOM + 스크린샷 기반 퀴즈/수학 자동 풀이, `click_xy` / `fill_enter`, 연속 25단계)

---

## 방법 1: GitHub Actions로 `.exe` 자동 생성 (추천 — 설치 불필요)
1. 이 프로젝트를 GitHub 저장소로 푸시합니다.
2. GitHub 저장소의 **Actions** 탭 → **Build Windows EXE** 선택 → **Run workflow** 클릭.
   - 만약 **Build Windows EXE**가 안 보이면: AI Studio의 GitHub 푸시 권한 문제로 숨김 폴더(`.github`)가 빠진 경우입니다. **Actions → New workflow → set up a workflow yourself**를 눌러 파일명을 `build-windows-exe.yml`로 두고, `windows-exe/build-windows-exe.yml` 내용을 그대로 붙여넣어 **Commit changes** 하세요.
3. 빌드가 끝나면 하단 **Artifacts**에서 **`DevShield-Windows-EXE`**를 내려받으면 다음 파일이 들어 있습니다.
   - 설치형: `DevShield-Setup-1.0.0-x64.exe`
   - 무설치 포터블: `DevShield-Portable-1.0.0-x64.exe`

---

## 방법 2: 내 Windows PC에서 직접 `.exe` 빌드
1. [Node.js LTS (20 이상)](https://nodejs.org) 설치.
2. `windows-exe` 폴더 안의 **`build-exe.bat`**을 더블클릭하면 자동으로 설치·빌드 후 `dist` 폴더를 열어줍니다.
   (직접 명령으로 실행하려면 PowerShell에서 `npm install` 후 `npm run dist` 실행)
3. 완료되면 `windows-exe\dist\` 폴더 안에 설치형/포터블 `.exe` 파일이 생성됩니다.

---

## 참고 사항
- **API 키 보안**: Gemini API 키는 코드에 포함되지 않으며, 앱 실행 후 상단 **API 키** 버튼에서 직접 입력하면 Windows 사용자 계정에 묶인 DPAPI(`safeStorage`)로 로컬에 암호화 저장됩니다.
- **Tor 사용법 (PC)**: Windows에서는 별도로 Tor Expert Bundle(`tor.exe`) 또는 Tor Browser를 실행해 로컬 `127.0.0.1:9050` SOCKS5 포트를 열어둔 상태에서 상단 **Tor** 버튼을 켜면 됩니다.
- **Windows SmartScreen 경고**: 개인 빌드(코드 서명 인증서 미적용) `.exe`는 최초 실행 시 "Windows의 PC 보호" 창이 뜰 수 있으며, **추가 정보 → 실행**으로 실행할 수 있습니다.
