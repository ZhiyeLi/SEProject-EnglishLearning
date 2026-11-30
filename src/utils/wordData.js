/**
 * 单词数据管理文件
 * 全部数据以后端数据库为唯一事实源（Spring Boot 新后端）：
 *   - 类型列表 → GET /api/words/types（word_types 表，无本地硬编码兜底）
 *   - 选中类型 → GET/POST /api/words/selected-type、set-selected-type（user_selected_types 表，无本地镜像）
 *   - 打卡计划 → GET/POST /api/words/plan/detail、plan（checkin_plans 表，每用户×每词库一份，无本地缓存/幽灵计划）
 *   - 今日已打卡列表 → GET /api/words/today-words（checkin_records learn 流水，无本地今日列表）
 *   - 复习/练习/收藏 → user_word_progress 表列，经 /review、/practice、/star、/unstar 上报与 /passed 回读
 * 旧后端（Java 全局唯一 active 计划 / Node stage 判据）已废弃，不再兼容。
 */
import { wordApi } from "@/api";

// 打卡计划每日词数范围（后端与前端共享校验口径）
export const WORD_PLAN_MIN = 20;
export const WORD_PLAN_MAX = 200;

/**
 * 生成幂等键（契约：每动作一个键，UUID 格式）。
 * 优先 crypto.randomUUID（安全上下文下可用，localhost 算安全上下文）；
 * 经局域网 IP（http://192.168.x.x）访问时该 API 不存在，退回 Math.random 版 v4 兜底
 * ——幂等键只需"极大概率不重复"，不承担安全职责，兜底方案足够。
 */
function generateIdempotencyKey() {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === "x" ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

/**
 * 清理旧版 localStorage 遗留键（旧后端时代的本地自给自足数据，已全部迁后端/改为派生）：
 * wordCheckInSession / wordCheckInPlan / wordTodayCheckedIn / selectedWordType /
 * wordReviewed / wordPracticed / wordStarred / wordReviewPracticeTotal
 */
function cleanupLegacyWordStorage() {
  const prefixes = [
    "wordCheckInSession:",
    "wordCheckInPlan:",
    "wordTodayCheckedIn:",
    "wordReviewed:",
    "wordPracticed:",
    "wordStarred:",
    "wordReviewPracticeTotal:",
  ];
  const removeKeys = ["selectedWordType"];
  try {
    for (let i = localStorage.length - 1; i >= 0; i--) {
      const key = localStorage.key(i);
      if (!key) continue;
      if (prefixes.some((p) => key.startsWith(p)) || removeKeys.includes(key)) {
        localStorage.removeItem(key);
      }
    }
  } catch (e) {
    // ignore
  }
}

/**
 * 用户单词打卡数据管理
 */
export class WordProgressManager {
  constructor() {
    this.initialized = false;
    this.typeList = [];
  }

  /**
   * 初始化 - 从后端获取单词类型列表；失败时抛出错误（不再回退本地硬编码常量）
   */
  async init() {
    if (this.initialized) return;
    cleanupLegacyWordStorage();
    const response = await wordApi.getWordTypeList();
    if (response.code === 200) {
      this.typeList = response.data;
      this.initialized = true;
      return;
    }
    throw new Error(response.message || "获取单词类型失败");
  }

  /**
   * 获取单词类型列表
   */
  async getWordTypeList() {
    if (!this.initialized) {
      await this.init();
    }
    return this.typeList;
  }

  /**
   * 获取用户进度
   * data: { "1": { passedCount, passedWords? }, ..., totalPassed, totalPractice? }
   */
  async getProgress() {
    try {
      const response = await wordApi.getUserWordProgress();
      if (response.code === 200) {
        return response.data;
      }
    } catch (error) {
      console.error("获取用户进度失败:", error);
    }
    return null;
  }

  /**
   * 获取指定类型的进度
   */
  async getTypeProgress(typeId) {
    try {
      const allProgress = await this.getProgress();
      if (allProgress && allProgress[typeId]) {
        return allProgress[typeId];
      }
      // 返回默认值
      return { passedCount: 0, passedWords: [] };
    } catch (error) {
      console.error("获取类型进度失败:", error);
      return { passedCount: 0, passedWords: [] };
    }
  }

  /**
   * 获取已打卡的单词（记忆本全量；每行含 starred/reviewCount/practiceCount）
   */
  async getPassedWords() {
    try {
      const response = await wordApi.getPassedWords();
      if (response.code === 200) {
        return response.data;
      }
    } catch (error) {
      console.error("获取已打卡单词失败:", error);
    }
    return [];
  }

  /**
   * 获取已打卡的单词（记忆本分页查询，服务端筛选 + PageHelper 词级分页）
   * @param {Object} [params] { page, pageSize, typeIds, pos, starred, reviewed }
   * @returns {Promise<{list:Array, total:Number, page:Number, pageSize:Number, totalPages:Number}>}
   */
  async getPassedWordsPage(params = {}) {
    try {
      const response = await wordApi.getPassedWordsPage(params);
      if (response.code === 200) {
        return (
          response.data || {
            list: [],
            total: 0,
            page: params.page || 1,
            pageSize: params.pageSize || 20,
            totalPages: 0,
          }
        );
      }
    } catch (error) {
      console.error("获取已打卡单词分页失败:", error);
    }
    return {
      list: [],
      total: 0,
      page: params.page || 1,
      pageSize: params.pageSize || 20,
      totalPages: 0,
    };
  }

  /**
   * 获取今日已打卡单词列表（checkin_records learn 流水，按打卡时间升序）
   * @param {Number} [typeId] 可选：按词汇类型过滤
   */
  async getTodayWords(typeId) {
    try {
      const params = {};
      if (typeId) {
        params.typeId = typeId;
      }
      const response = await wordApi.getTodayWords(params);
      if (response.code === 200) {
        return Array.isArray(response.data) ? response.data : [];
      }
    } catch (error) {
      console.error("获取今日已打卡单词失败:", error);
    }
    return [];
  }

  /**
   * 标记单词为已打卡
   */
  async markWordAsPassed(typeId, wordId) {
    try {
      const response = await wordApi.markWordPassed({
        typeId,
        wordId,
      });
      if (response.code === 200) {
        return { success: true, data: response.data };
      }
    } catch (error) {
      console.error("标记单词失败:", error);
    }
    return { success: false };
  }

  /**
   * 取消标记单词
   */
  async unmarkWordAsPassed(typeId, wordId) {
    try {
      const response = await wordApi.unmarkWordPassed({
        typeId,
        wordId,
      });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("取消标记单词失败:", error);
    }
    return { success: false };
  }

  /**
   * 收藏单词（user_word_progress.starred）
   */
  async starWord(wordId, typeId) {
    try {
      const response = await wordApi.starWord({ wordId, typeId });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("收藏单词失败:", error);
    }
    return { success: false };
  }

  /**
   * 取消收藏单词
   */
  async unstarWord(wordId) {
    try {
      const response = await wordApi.unstarWord({ wordId });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("取消收藏失败:", error);
    }
    return { success: false };
  }

  /**
   * 上报复习动作（review_count + 1）
   * 每次调用生成一个幂等键随请求上报：后端 Redis idem:* 检查 + uk_user_idempotency 唯一键防重
   * （同一请求重发时命中幂等键静默成功；不同点击各自持新键，重复计数仍由锁与流水唯一键拦截）。
   */
  async reportReview(wordId, typeId) {
    try {
      const response = await wordApi.reportReview({
        wordId,
        typeId,
        idempotencyKey: generateIdempotencyKey(),
      });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("上报复习失败:", error);
    }
    return { success: false };
  }

  /**
   * 撤销复习动作（review_count - 1，下限 0）
   */
  async undoReview(wordId) {
    try {
      const response = await wordApi.undoReview({ wordId });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("撤销复习失败:", error);
    }
    return { success: false };
  }

  /**
   * 上报练习动作（practice_count + 1）
   * 幂等键语义同 reportReview：每次动作一个键，后端 idem:* + uk_user_idempotency 防重。
   */
  async reportPractice(wordId, typeId) {
    try {
      const response = await wordApi.reportPractice({
        wordId,
        typeId,
        idempotencyKey: generateIdempotencyKey(),
      });
      if (response.code === 200) {
        return { success: true };
      }
    } catch (error) {
      console.error("上报练习失败:", error);
    }
    return { success: false };
  }

  /**
   * 获取已选择的词汇类型（后端 user_selected_types；返回裸数字 typeId）
   */
  async getSelectedType() {
    try {
      const response = await wordApi.getSelectedWordType();
      if (response.code === 200 && response.data) {
        const typeId = Number(response.data);
        if (Number.isFinite(typeId) && typeId > 0) {
          return typeId;
        }
      }
    } catch (error) {
      console.error("获取选择的词汇类型失败:", error);
    }
    return null;
  }

  /**
   * 设置已选择的词汇类型（后端唯一事实源，失败不落本地）
   */
  async setSelectedType(typeId) {
    try {
      const response = await wordApi.setSelectedWordType({ typeId });
      if (response.code === 200) {
        return { success: true };
      }
      return { success: false, message: response.message };
    } catch (error) {
      console.error("设置词汇类型失败:", error);
    }
    return { success: false };
  }

  /**
   * 获取指定类型的打卡计划（后端 checkin_plans；无计划返回 null）
   */
  async getPlan(typeId) {
    try {
      const response = await wordApi.getUserCheckInPlan(typeId);
      if (response.code === 200) {
        return response.data || null;
      }
    } catch (error) {
      console.error("获取打卡计划失败:", error);
      return null;
    }
    return null;
  }

  /**
   * 创建/修改打卡计划（后端按 (user,type) upsert；失败返回 {error}，无本地幽灵计划）
   */
  async createPlan(typeId, wordsPerDay) {
    // 验证输入范围（与后端共享校验口径）
    if (!wordsPerDay || wordsPerDay < WORD_PLAN_MIN || wordsPerDay > WORD_PLAN_MAX) {
      return { error: `每日打卡数量必须在${WORD_PLAN_MIN}-${WORD_PLAN_MAX}之间` };
    }

    try {
      const response = await wordApi.createCheckInPlan({
        typeId,
        wordsPerDay,
      });
      if (response.code === 200) {
        return response.data;
      }
      return { error: response.message || "创建计划失败" };
    } catch (error) {
      console.error("创建打卡计划失败:", error);
      return { error: "创建计划失败，请稍后重试" };
    }
  }

  /**
   * 获取未打卡的单词列表
   */
  async getUnpassedWords(typeId) {
    try {
      const response = await wordApi.getUnpassedWords({
        typeId,
      });
      if (response.code === 200) {
        return response.data || [];
      }
    } catch (error) {
      console.error("获取未打卡单词列表失败:", error);
    }
    return [];
  }

  /**
   * 获取连续打卡天数
   */
  async getConsecutiveCheckInDays() {
    try {
      const response = await wordApi.getConsecutiveCheckInDays();
      if (response.code === 200) {
        return Number(response.data) || 0;
      }
    } catch (error) {
      console.error("获取连续打卡天数失败:", error);
    }
    return 0;
  }
}

// 导出单一实例
export const wordProgressManager = new WordProgressManager();
