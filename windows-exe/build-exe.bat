@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo [DevShield] Windows .exe 빌드를 시작합니다...
where node >nul 2>nul
if errorlevel 1 (
    echo [오류] Node.js가 설치되어 있지 않습니다.
    echo https://nodejs.org 에서 LTS 버전을 설치한 뒤 다시 실행하세요.
    pause
    exit /b 1
)

echo [1/2] 패키지 설치 중...
call npm install --no-audit --no-fund
if errorlevel 1 (
    echo [오류] npm install 실패
    pause
    exit /b 1
)

echo [2/2] .exe 파일 생성 중 (설치형 + 포터블)...
set CSC_IDENTITY_AUTO_DISCOVERY=false
call npm run dist
if errorlevel 1 (
    echo [오류] 빌드 실패
    pause
    exit /b 1
)

echo [완료] dist 폴더에 .exe 파일이 생성되었습니다!
explorer "%~dp0dist"
pause
