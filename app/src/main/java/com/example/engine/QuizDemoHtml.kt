package com.example.engine

/**
 * Offline interactive quiz lab (https://devshield.local/quiz) so users can test
 * AI Quiz Mode auto-solving & animated in-app screen control immediately.
 */
object QuizDemoHtml {
    fun buildHtml(): String = """
        <!DOCTYPE html>
        <html lang="ko">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>DevShield AI Quiz Lab</title>
          <style>
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 20px;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
              background: #F4F7FC;
              color: #161C26;
              min-height: 100vh;
            }
            .card {
              max-width: 680px;
              margin: 12px auto;
              background: #FFFFFF;
              border: 1px solid #DCE3F0;
              border-radius: 20px;
              padding: 24px;
              box-shadow: 0 8px 28px rgba(22, 28, 38, 0.06);
            }
            .badge {
              display: inline-block;
              background: #E8F0FE;
              color: #1D4ED8;
              font-size: 12px;
              font-weight: 700;
              padding: 4px 10px;
              border-radius: 999px;
              margin-bottom: 12px;
            }
            h1 { font-size: 20px; margin: 0 0 8px; }
            p.sub { font-size: 13px; color: #526075; margin: 0 0 18px; }
            .question {
              font-size: 18px;
              font-weight: 700;
              margin: 12px 0 18px;
              line-height: 1.5;
            }
            .options { display: flex; flex-direction: column; gap: 10px; }
            button.opt {
              width: 100%;
              text-align: left;
              padding: 14px 16px;
              border-radius: 14px;
              border: 1.5px solid #D0D8E8;
              background: #F8FAFE;
              color: #161C26;
              font-size: 15px;
              font-weight: 600;
              cursor: pointer;
              transition: all 140ms ease;
            }
            button.opt:hover { border-color: #2563EB; background: #EFF6FF; }
            button.opt.correct { border-color: #15803D; background: #DCFCE7; color: #14532D; }
            button.opt.wrong { border-color: #DC2626; background: #FEE2E2; color: #7F1D1D; }
            .feedback {
              margin-top: 14px;
              font-size: 14px;
              font-weight: 700;
              min-height: 22px;
            }
            .actions { margin-top: 16px; display: flex; justify-content: flex-end; gap: 8px; }
            button.primary {
              padding: 12px 18px;
              border-radius: 12px;
              border: none;
              background: #1D4ED8;
              color: #FFFFFF;
              font-size: 14px;
              font-weight: 700;
              cursor: pointer;
            }
            button.primary:disabled { opacity: 0.45; cursor: not-allowed; }
            .score { font-size: 13px; color: #526075; font-weight: 600; margin-left: auto; }
            .header-row { display: flex; align-items: center; }
          </style>
        </head>
        <body>
          <div class="card">
            <div class="header-row">
              <span class="badge">AI 퀴즈 실습실</span>
              <span class="score" id="scoreLabel">점수 0 / 0</span>
            </div>
            <h1>AI 화면 자동 제어 테스트</h1>
            <p class="sub">상단 퀴즈 모드를 켜고 <strong>지금 풀고 클릭</strong>을 누르면 Gemini AI가 문제를 읽고 정답 버튼을 직접 찾아 누릅니다.</p>
            <div id="quizBody">
              <div class="question" id="questionText"></div>
              <div class="options" id="optionsBox"></div>
              <div class="feedback" id="feedback"></div>
              <div class="actions">
                <button class="primary" id="nextBtn" onclick="nextQuestion()" style="display:none;">다음 문제</button>
                <button class="primary" id="restartBtn" onclick="restartQuiz()" style="display:none;">처음부터 다시</button>
              </div>
            </div>
          </div>
          <script>
            var QUESTIONS = [
              {
                q: "Q1. 대한민국의 수도는 어디인가요?",
                options: ["부산광역시", "서울특별시", "인천광역시", "대구광역시"],
                answer: 1
              },
              {
                q: "Q2. HTTP 상태 코드 중 '요청 성공'을 의미하는 번호는?",
                options: ["200", "301", "404", "500"],
                answer: 0
              },
              {
                q: "Q3. 태양계에서 태양과 가장 가까운 행성은?",
                options: ["금성", "지구", "수성", "화성"],
                answer: 2
              },
              {
                q: "Q4. 12 × 13의 값은 얼마인가요?",
                options: ["144", "156", "169", "132"],
                answer: 1
              },
              {
                q: "Q5. HTML에서 하이퍼링크를 만들 때 사용하는 태그는?",
                options: ["<div>", "<img>", "<a>", "<span>"],
                answer: 2
              }
            ];
            var current = 0;
            var score = 0;
            var answered = false;

            function render() {
              answered = false;
              var q = QUESTIONS[current];
              document.getElementById('scoreLabel').textContent = '문제 ' + (current + 1) + '/' + QUESTIONS.length + ' · 점수 ' + score;
              document.getElementById('questionText').textContent = q.q;
              document.getElementById('feedback').textContent = '';
              document.getElementById('nextBtn').style.display = 'none';
              document.getElementById('restartBtn').style.display = 'none';
              var box = document.getElementById('optionsBox');
              box.innerHTML = '';
              q.options.forEach(function(opt, idx) {
                var btn = document.createElement('button');
                btn.className = 'opt';
                btn.textContent = (idx + 1) + '. ' + opt;
                btn.onclick = function() { selectOption(idx, btn); };
                box.appendChild(btn);
              });
            }

            function selectOption(idx, btn) {
              if (answered) return;
              answered = true;
              var q = QUESTIONS[current];
              var buttons = document.querySelectorAll('#optionsBox button.opt');
              buttons.forEach(function(b, i) {
                if (i === q.answer) b.classList.add('correct');
              });
              var fb = document.getElementById('feedback');
              if (idx === q.answer) {
                score++;
                fb.textContent = '정답입니다!';
                fb.style.color = '#15803D';
              } else {
                btn.classList.add('wrong');
                fb.textContent = '오답입니다. 정답은 ' + (q.answer + 1) + '번입니다.';
                fb.style.color = '#DC2626';
              }
              document.getElementById('scoreLabel').textContent = '문제 ' + (current + 1) + '/' + QUESTIONS.length + ' · 점수 ' + score;
              if (current < QUESTIONS.length - 1) {
                document.getElementById('nextBtn').style.display = 'inline-block';
              } else {
                fb.textContent += ' 모든 문제를 풀었습니다! (최종 ' + score + '/' + QUESTIONS.length + ')';
                document.getElementById('restartBtn').style.display = 'inline-block';
              }
            }

            function nextQuestion() {
              if (current < QUESTIONS.length - 1) {
                current++;
                render();
              }
            }

            function restartQuiz() {
              current = 0;
              score = 0;
              render();
            }

            render();
          </script>
        </body>
        </html>
    """.trimIndent()
}
