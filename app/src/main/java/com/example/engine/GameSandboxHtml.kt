package com.example.engine

/**
 * Playable offline HTML5 RPG battle sandbox (https://devshield.local/game)
 * for safely testing DevShield's AI Game Developer / Debug Mode.
 */
object GameSandboxHtml {
    const val GAME_LAB_URL = "https://devshield.local/game"

    fun buildHtml(): String = """
        <!DOCTYPE html>
        <html lang="ko">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>DevShield Game Debug Sandbox</title>
          <style>
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 18px;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
              background: #0F172A;
              color: #F8FAFC;
              min-height: 100vh;
            }
            .wrap { max-width: 720px; margin: 0 auto; }
            .card {
              background: #1E293B;
              border: 1px solid #334155;
              border-radius: 18px;
              padding: 18px;
              margin-bottom: 14px;
            }
            .badge {
              display: inline-block;
              background: #0EA5E9;
              color: #082F49;
              font-size: 11px;
              font-weight: 800;
              padding: 3px 10px;
              border-radius: 999px;
              margin-bottom: 8px;
            }
            h1 { margin: 0 0 6px; font-size: 20px; }
            p.sub { margin: 0; color: #94A3B8; font-size: 13px; line-height: 1.5; }
            .arena {
              display: grid;
              grid-template-columns: 1fr 1fr;
              gap: 12px;
            }
            .unit {
              background: #0F172A;
              border: 1px solid #334155;
              border-radius: 14px;
              padding: 14px;
            }
            .unit.god { border-color: #FACC15; box-shadow: 0 0 0 2px rgba(250,204,21,0.35); }
            .name { font-weight: 800; font-size: 15px; margin-bottom: 8px; }
            .bar {
              width: 100%;
              height: 12px;
              background: #334155;
              border-radius: 999px;
              overflow: hidden;
              margin-bottom: 6px;
            }
            .fill-hero { height: 100%; background: linear-gradient(90deg, #22C55E, #4ADE80); transition: width 180ms; }
            .fill-boss { height: 100%; background: linear-gradient(90deg, #EF4444, #F87171); transition: width 180ms; }
            .stats {
              display: flex;
              flex-wrap: wrap;
              gap: 6px;
              margin-top: 8px;
            }
            .chip {
              background: #334155;
              color: #E2E8F0;
              font-family: monospace;
              font-size: 12px;
              padding: 4px 8px;
              border-radius: 8px;
            }
            .actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
            button {
              border: none;
              border-radius: 12px;
              padding: 10px 14px;
              font-weight: 700;
              font-size: 13px;
              cursor: pointer;
              color: #FFFFFF;
              background: #2563EB;
            }
            button.heal { background: #16A34A; }
            button.boss { background: #DC2626; }
            button.reset { background: #475569; }
            .log {
              font-family: monospace;
              font-size: 12px;
              color: #CBD5E1;
              max-height: 140px;
              overflow-y: auto;
              line-height: 1.55;
            }
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="card">
              <span class="badge">GAME DEBUG SANDBOX</span>
              <h1>로컬 HTML5 게임 디버그 실습실</h1>
              <p class="sub"><strong>게임 개발자 모드</strong>를 켜고 AI에게 “공격력 최대, 방어력 최대”, “무적 모드 켜줘” 등을 요청하면 <code>window.gameState</code>가 즉시 바뀝니다.</p>
            </div>
            <div class="card">
              <div class="arena">
                <div class="unit" id="heroCard">
                  <div class="name" id="heroName">용사 Lv.1</div>
                  <div class="bar"><div class="fill-hero" id="heroHpFill"></div></div>
                  <div id="heroHpText" style="font-size:12px;font-family:monospace;">100 / 100</div>
                  <div class="stats" id="heroStats"></div>
                </div>
                <div class="unit">
                  <div class="name" id="bossName">드래곤 보스</div>
                  <div class="bar"><div class="fill-boss" id="bossHpFill"></div></div>
                  <div id="bossHpText" style="font-size:12px;font-family:monospace;">500 / 500</div>
                  <div class="stats" id="bossStats"></div>
                </div>
              </div>
              <div class="actions">
                <button onclick="attackBoss()">공격하기</button>
                <button class="heal" onclick="healHero()">체력 회복 (-10G)</button>
                <button class="boss" onclick="spawnBoss()">새 보스 소환</button>
                <button class="reset" onclick="window.gameDebug.reset()">기본값 초기화</button>
              </div>
            </div>
            <div class="card">
              <div style="font-size:12px;color:#94A3B8;font-weight:700;margin-bottom:6px;">전투 · 디버그 로그</div>
              <div class="log" id="battleLog"></div>
            </div>
          </div>
          <script>
            var DEFAULTS = {
              hp: 100,
              maxHp: 100,
              attack: 15,
              defense: 5,
              speed: 1,
              gold: 50,
              critRate: 10,
              level: 1,
              godMode: false,
              wins: 0
            };
            window.gameState = Object.assign({}, DEFAULTS);
            window.bossState = { name: "드래곤 보스", hp: 500, maxHp: 500, attack: 28, defense: 6 };

            function addLog(msg) {
              var el = document.getElementById('battleLog');
              var line = document.createElement('div');
              line.textContent = '[' + new Date().toLocaleTimeString() + '] ' + msg;
              el.prepend(line);
            }

            function render() {
              var s = window.gameState;
              var b = window.bossState;
              document.getElementById('heroCard').className = 'unit' + (s.godMode ? ' god' : '');
              document.getElementById('heroName').textContent = '용사 Lv.' + s.level + (s.godMode ? ' ★무적★' : '');
              var hPct = s.maxHp > 0 ? Math.max(0, Math.min(100, (s.hp / s.maxHp) * 100)) : 0;
              document.getElementById('heroHpFill').style.width = hPct + '%';
              document.getElementById('heroHpText').textContent = s.hp + ' / ' + s.maxHp;
              document.getElementById('heroStats').innerHTML =
                '<span class="chip">ATK ' + s.attack + '</span>' +
                '<span class="chip">DEF ' + s.defense + '</span>' +
                '<span class="chip">SPD x' + s.speed + '</span>' +
                '<span class="chip">CRIT ' + s.critRate + '%</span>' +
                '<span class="chip">GOLD ' + s.gold + '</span>' +
                '<span class="chip">WIN ' + s.wins + '</span>';

              document.getElementById('bossName').textContent = b.name;
              var bPct = b.maxHp > 0 ? Math.max(0, Math.min(100, (b.hp / b.maxHp) * 100)) : 0;
              document.getElementById('bossHpFill').style.width = bPct + '%';
              document.getElementById('bossHpText').textContent = b.hp + ' / ' + b.maxHp;
              document.getElementById('bossStats').innerHTML =
                '<span class="chip">ATK ' + b.attack + '</span>' +
                '<span class="chip">DEF ' + b.defense + '</span>';
            }

            function attackBoss() {
              var s = window.gameState;
              var b = window.bossState;
              if (s.hp <= 0) { addLog('쓰러졌습니다. 회복하거나 초기화하세요.'); return; }
              var isCrit = Math.random() * 100 < s.critRate;
              var raw = Math.max(1, s.attack - b.defense);
              var dmg = Math.round(raw * (isCrit ? 2 : 1) * Math.max(1, Math.min(s.speed, 10)));
              b.hp = Math.max(0, b.hp - dmg);
              addLog('용사의 공격! ' + dmg + ' 데미지' + (isCrit ? ' (치명타!)' : ''));
              if (b.hp <= 0) {
                s.wins++;
                s.gold += 100;
                addLog('보스 처치! +100 골드 획득 (총 ' + s.wins + '승)');
              } else {
                var taken = s.godMode ? 0 : Math.max(0, b.attack - s.defense);
                s.hp = Math.max(0, s.hp - taken);
                addLog(s.godMode ? '무적 모드 발동! 피해 0' : ('보스 반격! ' + taken + ' 피해'));
              }
              render();
            }

            function healHero() {
              var s = window.gameState;
              if (s.gold < 10) { addLog('골드가 부족합니다.'); return; }
              s.gold -= 10;
              s.hp = Math.min(s.maxHp, s.hp + Math.max(30, Math.round(s.maxHp * 0.4)));
              addLog('체력을 회복했습니다!');
              render();
            }

            function spawnBoss() {
              var scale = 1 + window.gameState.wins * 0.5;
              window.bossState = {
                name: "드래곤 보스 Mk." + (window.gameState.wins + 1),
                hp: Math.round(500 * scale),
                maxHp: Math.round(500 * scale),
                attack: Math.round(28 * scale),
                defense: Math.round(6 * scale)
              };
              addLog('새 보스 등장: ' + window.bossState.name);
              render();
            }

            window.gameDebug = {
              apply: function() {
                if (window.gameState.hp > window.gameState.maxHp) {
                  window.gameState.maxHp = window.gameState.hp;
                }
                addLog('디버그 파라미터 적용됨 (ATK ' + window.gameState.attack + ', DEF ' + window.gameState.defense + ', godMode=' + window.gameState.godMode + ')');
                render();
              },
              reset: function() {
                window.gameState = Object.assign({}, DEFAULTS);
                addLog('기본값으로 초기화되었습니다.');
                render();
              },
              maxAll: function() {
                window.gameState.maxHp = 9999;
                window.gameState.hp = 9999;
                window.gameState.attack = 9999;
                window.gameState.defense = 9999;
                window.gameState.speed = 5;
                window.gameState.critRate = 100;
                window.gameState.gold = 99999;
                window.gameState.godMode = true;
                window.gameState.level = 99;
                addLog('최대 테스트 스탯 적용됨!');
                render();
              }
            };

            addLog('샌드박스 준비 완료. window.gameState / window.gameDebug 사용 가능.');
            render();
          </script>
        </body>
        </html>
    """.trimIndent()
}
