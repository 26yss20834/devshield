package com.example.engine

object TestLabHtml {
    fun buildHtml(): String = """
        <!DOCTYPE html>
        <html lang="ko">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <title>DevShield Test Lab</title>
          <style>
            :root {
              color-scheme: light dark;
              --bg: #f4f7fc;
              --card: #ffffff;
              --text: #141b29;
              --muted: #5b667a;
              --accent: #1a6bff;
              --border: #d6dce8;
            }
            @media (prefers-color-scheme: dark) {
              :root {
                --bg: #0e131b;
                --card: #171e29;
                --text: #e9eef7;
                --muted: #9aa7bd;
                --accent: #5c9dff;
                --border: #2d384d;
              }
            }
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 16px;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
              background: var(--bg);
              color: var(--text);
              line-height: 1.5;
            }
            .hero-card {
              background: linear-gradient(135deg, #132650, #1a6bff);
              color: #fff;
              padding: 18px;
              border-radius: 18px;
              margin-bottom: 14px;
              border: 1px solid rgba(255,255,255,0.16);
            }
            .hero-card h1 { margin: 0 0 6px; font-size: 20px; }
            .hero-card p { margin: 0; font-size: 13px; opacity: 0.9; }
            .section-card {
              background: var(--card);
              border: 1px solid var(--border);
              border-radius: 16px;
              padding: 14px;
              margin-bottom: 12px;
            }
            .section-title { font-weight: 700; font-size: 14px; margin: 0 0 10px; }
            .btn-grid {
              display: grid;
              grid-template-columns: repeat(2, 1fr);
              gap: 8px;
            }
            button {
              padding: 10px 12px;
              border-radius: 12px;
              border: 1px solid var(--border);
              background: var(--bg);
              color: var(--text);
              font-size: 12px;
              font-weight: 600;
              cursor: pointer;
            }
            button.primary {
              background: var(--accent);
              color: #fff;
              border-color: transparent;
            }
            button.danger {
              background: #dc2626;
              color: #fff;
              border-color: transparent;
            }
            button.warn {
              background: #d97706;
              color: #fff;
              border-color: transparent;
            }
            .box-demo {
              margin: 12px 6px;
              padding: 14px;
              border: 3px solid var(--accent);
              border-radius: 14px;
              background: rgba(26,107,255,0.08);
            }
            .devshield-demo-ad {
              background: #fef3c7;
              color: #92400e;
              border: 2px dashed #f59e0b;
              border-radius: 12px;
              padding: 14px;
              margin-bottom: 12px;
              text-align: center;
              font-size: 13px;
              font-weight: 600;
            }
            #status-output {
              margin-top: 10px;
              padding: 10px;
              border-radius: 10px;
              font-family: monospace;
              font-size: 11px;
              background: rgba(26,107,255,0.07);
              color: var(--text);
              word-break: break-all;
            }
          </style>
        </head>
        <body>
          <div class="hero-card" id="lab-hero">
            <h1>DevShield Test Lab</h1>
            <p>F12 개발자 도구와 광고 차단 엔진을 오프라인에서도 바로 테스트해 보세요.</p>
          </div>

          <div class="devshield-demo-ad" id="demo-ad-banner">
            [광고 요소 샘플] 코스메틱 필터가 꺼져 있으면 이 배너가 표시됩니다.
          </div>

          <div class="section-card">
            <div class="section-title">1. Console 로그 & 에러 테스트</div>
            <div class="btn-grid">
              <button class="primary" onclick="console.log('DevShield 테스트 로그', { mode: 'balanced', ok: true }); setStatus('console.log 전송됨');">console.log</button>
              <button class="warn" onclick="console.warn('성능 경고: 큰 이미지 감지 (demo)'); setStatus('console.warn 전송됨');">console.warn</button>
              <button class="danger" onclick="console.error('TypeError: demoObject is undefined'); setStatus('console.error 전송됨');">console.error</button>
              <button onclick="console.info('빌드 정보: Chrome PC DevTools UI 준비 완료'); setStatus('console.info 전송됨');">console.info</button>
            </div>
          </div>

          <div class="section-card">
            <div class="section-title">2. 광고 차단 · 팝업 · 네트워크 테스트</div>
            <div class="btn-grid">
              <button class="danger" onclick="triggerBlockedAd()">광고 도메인 요청</button>
              <button class="warn" onclick="triggerTracker()">트래커 요청(엄격)</button>
              <button onclick="triggerPopup()">팝업 차단 테스트</button>
              <button class="primary" onclick="triggerMockApi()">Mock API Fetch</button>
            </div>
            <div id="status-output">상태: 대기 중</div>
          </div>

          <div class="section-card">
            <div class="section-title">3. Elements / Box Model 검사 샘플</div>
            <div id="inspect-target" class="box-demo" data-role="sample-widget" data-version="1.0">
              <strong>검사 대상 박스</strong><br>
              F12 → 요소 선택기(커서 아이콘)를 누른 뒤 이 박스를 탭하면 Elements 탭과 Box Model 다이어그램이 열립니다.
            </div>
          </div>

          <div class="section-card">
            <div class="section-title">4. Application (Storage & Cookies)</div>
            <div class="btn-grid">
              <button onclick="seedStorage()">샘플 데이터 저장</button>
              <button onclick="clearDemoStorage()">샘플 데이터 비우기</button>
            </div>
          </div>

          <div class="section-card">
            <div class="section-title">5. 사이트 메시지 (Chrome PC alert / confirm / prompt)</div>
            <div class="btn-grid">
              <button class="primary" onclick="testAlert()">alert() 띄우기</button>
              <button class="warn" onclick="testConfirm()">confirm() 확인</button>
              <button onclick="testPrompt()">prompt() 입력</button>
              <button class="danger" onclick="testDoubleAlert()">연속 2회 호출</button>
            </div>
          </div>

          <script>
            function setStatus(text) {
              var el = document.getElementById('status-output');
              if (el) el.textContent = '상태: ' + text;
            }
            function testAlert() {
              alert('Chrome PC 스타일 알림 창입니다! (devshield.local 내용)');
              setStatus('alert() 확인 클릭됨');
            }
            function testConfirm() {
              var ok = confirm('정말 이 작업을 진행하시겠습니까?');
              setStatus('confirm() 결과: ' + (ok ? '확인(true)' : '취소(false)'));
            }
            function testPrompt() {
              var name = prompt('사용할 닉네임을 입력하세요:', 'DevShieldUser');
              setStatus('prompt() 결과: ' + (name === null ? '취소됨' : name));
            }
            function testDoubleAlert() {
              alert('첫 번째 메시지입니다.');
              alert('두 번째 메시지에는 "추가 대화상자 생성 금지" 체크박스가 표시됩니다.');
              setStatus('연속 alert 테스트 완료');
            }
            function triggerBlockedAd() {
              fetch('https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js')
                .then(function() { setStatus('광고 요청 통과(화이트리스트?)'); })
                .catch(function() { setStatus('광고 도메인 차단됨!'); });
            }
            function triggerTracker() {
              fetch('https://www.google-analytics.com/analytics.js')
                .then(function() { setStatus('트래커 통과 (균형 모드 — 엄격 모드에서 차단)'); })
                .catch(function() { setStatus('트래커 차단됨!'); });
            }
            function triggerPopup() {
              var w = window.open('https://popads.net/promo', '_blank');
              setStatus(w ? '팝업 열림' : 'window.open 팝업 차단됨!');
            }
            function triggerMockApi() {
              var data = 'data:application/json,' + encodeURIComponent(JSON.stringify({
                service: 'DevShield',
                status: 'ok',
                blockedAds: 12,
                ts: Date.now()
              }));
              fetch(data).then(function(r) { return r.json(); }).then(function(j) {
                console.log('API 응답:', j);
                setStatus('Mock JSON 응답 수신 완료');
              });
            }
            function seedStorage() {
              try {
                localStorage.setItem('devshield_theme', 'auto');
                localStorage.setItem('last_inspect', '#inspect-target');
                sessionStorage.setItem('session_token', 'lab-demo-9481');
                document.cookie = 'ds_pref=balanced; path=/';
                console.info('Storage / Cookie 샘플 데이터가 저장되었습니다.');
                setStatus('localStorage, sessionStorage, Cookie 저장됨');
              } catch (e) {
                setStatus('스토리지 오류: ' + e.message);
              }
            }
            function clearDemoStorage() {
              try {
                localStorage.removeItem('devshield_theme');
                localStorage.removeItem('last_inspect');
                sessionStorage.removeItem('session_token');
                document.cookie = 'ds_pref=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
                setStatus('샘플 데이터 삭제 완료');
              } catch (e) {}
            }
            seedStorage();
            console.log('DevShield Test Lab 로드됨. F12를 열어 확인하세요.');
          </script>
        </body>
        </html>
    """.trimIndent()
}
