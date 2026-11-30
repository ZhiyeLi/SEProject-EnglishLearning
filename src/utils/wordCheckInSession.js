/**
 * 打卡队列工具（v7，完全后端数据派生，无任何本地持久化）
 *
 * 2026-11-14 二次清理：删除会话本地持久化（wordCheckInSession:{uid}:{date}）。
 * 队列、游标、计划完成判定、超额计数全部由后端数据（GET /unpassed、/passed、
 * /today-words、/plan/detail）实时重建：
 *   - 学习队列 = buildCheckInQueue(typeId)（未打卡优先 → 今日已打卡 → 全部已打卡）
 *   - 游标 = 队列中第一个"今日未打卡"的词（后端 today-words 判定）
 *   - 计划完成/超额计数 = 今日已打卡去重词数（learn 流水 COUNT(DISTINCT word_id)）实时派生
 * 后端不存会话概念；前端单词模块不再使用 localStorage（仅鉴权 token/userStore 除外）。
 */
import { wordProgressManager } from "@/utils/wordData.js";

export function todayStr() {
  const d = new Date();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${m}-${day}`;
}

/* ============ 打卡单词队列构建 ============ */

/**
 * 单词按拼写分组：同词不同词性合并为 senses，wordId 取首行
 */
export function groupBySpelling(list) {
  const map = new Map();
  for (const w of Array.isArray(list) ? list : []) {
    const key = String(w?.word ?? "").trim().toLowerCase();
    if (!key) continue;
    if (!map.has(key)) {
      map.set(key, {
        wordId: w.wordId,
        word: w.word,
        phonetic: w.phonetic ?? "",
        partOfSpeech: w.partOfSpeech ?? "",
        definition: w.definition ?? "",
        example: w.example ?? "",
        imageUrl: w.imageUrl ?? "",
        audioUrl: w.audioUrl ?? "",
        senses: [],
      });
    }
    const group = map.get(key);
    const sense = { partOfSpeech: w.partOfSpeech ?? "", definition: w.definition ?? "" };
    const dup = group.senses.some(
      (s) =>
        String(s.partOfSpeech) === String(sense.partOfSpeech) &&
        String(s.definition) === String(sense.definition)
    );
    if (!dup) group.senses.push(sense);
  }
  return Array.from(map.values());
}

/**
 * 构建打卡单词队列（打卡页"开始打卡"与学习页队列耗尽处共用）：
 *   1. 该类型未打卡单词优先入队（正常打卡 / 超额打卡新词）
 *   2. 未打卡单词耗尽（该类型单词全部打卡完成）→ 回填今日该类型已打卡词（后端 checkin_records 流水，超额复盘）
 *   3. 今日该类型无已打卡词（如新的一天）→ 回填该类型全部已打卡词
 * 保证用户完成当日打卡计划后，再次点击"开始打卡"仍可继续超额打卡，不再提示切换词汇类型。
 * @param {Number|String} typeId 词汇类型 id
 * @returns {Promise<Array>} 按拼写分组后的单词队列（可为空数组）
 */
export async function buildCheckInQueue(typeId) {
  // 1. 未打卡单词
  let groups = groupBySpelling(await wordProgressManager.getUnpassedWords(typeId));
  if (groups.length) return groups;

  // 2. 今日该类型已打卡词（超额复盘；数据来自后端 checkin_records 流水）
  const todayWords = await wordProgressManager.getTodayWords(typeId);
  groups = groupBySpelling(
    (Array.isArray(todayWords) ? todayWords : []).filter(
      (w) => Number(w.typeId) === Number(typeId)
    )
  );
  if (groups.length) return groups;

  // 3. 该类型全部已打卡词（接口失败时返回空队列，由调用方提示）
  try {
    const passed = await wordProgressManager.getPassedWords();
    groups = groupBySpelling(
      (Array.isArray(passed) ? passed : []).filter(
        (w) => Number(w.typeId) === Number(typeId)
      )
    );
  } catch (error) {
    console.error("获取已打卡单词失败:", error);
  }
  return groups;
}

/**
 * 定位学习游标：队列中第一个"今日未打卡"的词（后端 today-words 判定）；
 * 队列全部今日已打卡时返回 0（超额复盘词均打卡过，从头开始）。
 * @param {Array} queue 按拼写分组后的队列
 * @param {Array} todayWords 今日已打卡词（Word Row 数组）
 * @returns {Number} 游标下标
 */
export function locateStartIndex(queue, todayWords) {
  const checked = new Set(
    (Array.isArray(todayWords) ? todayWords : []).map((w) => Number(w.wordId))
  );
  const idx = (Array.isArray(queue) ? queue : []).findIndex(
    (g) => !checked.has(Number(g.wordId))
  );
  return idx >= 0 ? idx : 0;
}
