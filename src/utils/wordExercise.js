/**
 * 单词公共工具（v4，后端数据库化后）
 * 发音（audioUrl 音频优先、浏览器 TTS 兜底）、释义处理、次数文案、
 * 三种练习的提示/选项生成、拼写判定。
 * 已删除：旧 Node 后端 translation 字段兜底、练习题选项的内置硬编码兜底数据
 * （选项一律由后端返回的 Word Row 池生成）、getUid（会话键已废除，无消费者）。
 */

/* ============ 发音（audioUrl 音频优先，浏览器 TTS 兜底） ============ */

export function speakWord(wordText) {
  if (!wordText || typeof speechSynthesis === "undefined") return;
  try {
    const utterance = new SpeechSynthesisUtterance(String(wordText));
    utterance.lang = "en-US";
    utterance.rate = 0.9;
    speechSynthesis.speak(utterance);
  } catch (e) {
    // 部分浏览器无 TTS，静默失败
    console.warn("发音失败:", e);
  }
}

/**
 * 播放单词发音：Word Row 的 audioUrl 存在时播放 mp3（word_senses.audio_url，
 * /api/files/audio/*.mp3 静态映射），缺失或播放失败回退浏览器 TTS。
 * @param {Object} wordObj Word Row 对象（含 word/audioUrl）
 */
export function playWordAudio(wordObj) {
  const url = String(wordObj?.audioUrl ?? "").trim();
  if (url) {
    try {
      const audio = new Audio(url);
      audio
        .play()
        .catch((e) => {
          console.warn("音频播放失败，回退 TTS:", e);
          speakWord(wordObj?.word);
        });
      return;
    } catch (e) {
      console.warn("音频初始化失败，回退 TTS:", e);
    }
  }
  speakWord(wordObj?.word);
}

/* ============ 释义处理 ============ */

/** 完整释义：按中文分隔符切分去重后重拼（Word Row 契约字段 definition） */
export function cleanDefinition(wordObj) {
  const text = String(wordObj?.definition ?? "").trim();
  if (!text) return "";
  const segments = text.split(/[；;。]/).map((s) => s.trim()).filter(Boolean);
  const seen = new Set();
  const unique = [];
  for (const s of segments) {
    if (!seen.has(s)) {
      seen.add(s);
      unique.push(s);
    }
  }
  return unique.join("；");
}

/** 释义切分为数组：["抛弃","放弃"] */
function splitDefinitions(text) {
  return String(text ?? "")
    .split(/[；;。]/)
    .map((s) => s.trim())
    .filter(Boolean);
}

/** 取首段短释义（选项用） */
function shortDefinition(wordObj) {
  const text = String(wordObj?.definition ?? "").trim();
  if (!text) return "";
  const segments = splitDefinitions(text);
  return segments[0] || "";
}

/** 词性缩写（取首个词性的首字符，如 v./n./adj.） */
function shortPos(pos) {
  const p = String(pos ?? "").trim();
  if (!p) return "";
  const parts = p.split(/[.、,，\s]/).filter(Boolean);
  if (parts.length > 1) {
    // "verb" / "v" → "v."
    const first = parts[0];
    return first.length > 2 ? first.slice(0, 1) : first;
  }
  return p.length > 2 ? p.slice(0, 1) : p;
}

/* ============ 次数文案 ============ */

const CN_NUM = ["零", "一", "两", "三", "四", "五", "六", "七", "八", "九", "十"];

/** 次数文案：0→"0次"，1~10→中文数字+"次"（一次/两次/…/十次），>10→阿拉伯数字 */
export function timesLabel(n) {
  const num = Math.max(0, Math.floor(Number(n) || 0));
  if (num === 0) return "0次";
  if (num <= 10) return `${CN_NUM[num]}次`;
  return `${num}次`;
}

/* ============ 确定性散布（同词每次生成一致） ============ */

function wordSeed(wordId, wordText) {
  const n = Number(wordId);
  if (Number.isFinite(n) && n > 0) return n;
  let h = 0;
  for (const ch of String(wordText ?? "")) h = (h * 31 + ch.charCodeAt(0)) % 100000;
  return h;
}

/* ============ 练习一：提示字母位置 ============ */

/**
 * 生成提示字母位置：个数在 单词长度 1/3 ~ 1/2 之间（向上取整），
 * 位置按 wordId 确定性散布（避开全集中在头部）。
 */
export function buildHintPositions(wordText, wordId) {
  const len = String(wordText ?? "").length;
  if (len === 0) return [];
  const minCount = Math.max(1, Math.ceil(len / 3));
  const maxCount = Math.min(len, Math.ceil(len / 2));
  const count = Math.min(maxCount, Math.max(minCount, (wordSeed(wordId, wordText) + len) % (maxCount + 1)));
  // 从种子起步、步长互质，均匀取位置
  const seed = wordSeed(wordId, wordText);
  const step = 1 + (seed % Math.max(1, len - 1));
  const positions = new Set();
  let i = seed % len;
  let guard = 0;
  while (positions.size < count && guard < len * 3) {
    positions.add(i % len);
    i = (i + step) % len;
    guard += 1;
  }
  // 兜底补足
  for (let p = 0; positions.size < count && p < len; p++) positions.add(p);
  return Array.from(positions).sort((a, b) => a - b);
}

/* ============ 练习二：翻译选项（含词性） ============ */

/**
 * 依据单词选翻译的选项。
 * 正确项 = 该行（Word Row 义项级扁平行）的词性与释义；
 * 干扰项取自 pool（后端返回的已打卡词池）其他行的释义，不足时选项少于 n 个（不再内置写死兜底）。
 * 正确项位置按 wordId 散布。
 */
export function buildTranslateOptions(wordObj, pool = [], n = 4) {
  const correctItems = [];
  const seenText = new Set();
  const text = shortDefinition(wordObj);
  if (text) {
    seenText.add(text);
    correctItems.push({ pos: shortPos(wordObj?.partOfSpeech), text, isCorrect: true });
  } else {
    correctItems.push({
      pos: shortPos(wordObj?.partOfSpeech),
      text: "—",
      isCorrect: true,
    });
  }

  // 干扰项：pool 其他行的释义
  const distractors = [];
  for (const w of Array.isArray(pool) ? pool : []) {
    if (distractors.length >= n - correctItems.length) break;
    if (w?.wordId !== undefined && Number(w.wordId) === Number(wordObj?.wordId)) continue;
    if (w?.word && String(w.word).toLowerCase() === String(wordObj?.word ?? "").toLowerCase()) continue;
    const t = shortDefinition(w);
    if (!t || seenText.has(t)) continue;
    seenText.add(t);
    distractors.push({ pos: shortPos(w?.partOfSpeech), text: t, isCorrect: false });
  }

  const mixed = [...correctItems, ...distractors].slice(0, n);
  // 正确项位置按 wordId 确定性散布：把正确项整体搬到 insertAt 起始（避免恒在最前）
  const seed = wordSeed(wordObj?.wordId, wordObj?.word);
  const arr = mixed.slice();
  const corrects = arr.splice(0, correctItems.length); // 正确项原本在最前，先取出
  const insertAt = 1 + (seed % Math.max(n - 1, 1));
  arr.splice(Math.min(insertAt, arr.length), 0, ...corrects);
  const letters = ["A", "B", "C", "D", "E", "F"];
  return arr.map((opt, i) => ({ key: letters[i], ...opt }));
}

/* ============ 练习三：单词选项 ============ */

/** 依据图片选单词的选项（单选，正确项位置按 wordId 散布；干扰项不足时选项少于 n 个） */
export function buildWordOptions(wordObj, pool = [], n = 4) {
  const correctText = String(wordObj?.word ?? "").trim();
  const seen = new Set([correctText.toLowerCase()]);
  const distractors = [];
  for (const w of Array.isArray(pool) ? pool : []) {
    if (distractors.length >= n - 1) break;
    const text = String(w?.word ?? "").trim();
    if (!text || seen.has(text.toLowerCase())) continue;
    seen.add(text.toLowerCase());
    distractors.push(text);
  }
  const mixed = [correctText, ...distractors].slice(0, n);
  const correctPos = wordSeed(wordObj?.wordId, wordObj?.word) % Math.max(mixed.length, 1);
  if (correctPos !== 0) {
    const [c] = mixed.splice(0, 1);
    mixed.splice(correctPos, 0, c);
  }
  const letters = ["A", "B", "C", "D", "E", "F"];
  return mixed.map((text, i) => ({ key: letters[i], text, isCorrect: i === correctPos }));
}

/* ============ 拼写判定 ============ */

export function checkSpelling(input, wordText) {
  return String(input ?? "").trim().toLowerCase() === String(wordText ?? "").trim().toLowerCase();
}
