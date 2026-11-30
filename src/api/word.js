/**
 * 单词相关 API
 * 仅保留前端实际消费的接口；新后端（Spring Boot）按 docs/单词打卡服务_后端接口文档.md 契约实现，
 * 不再兼容旧 Java/Node 后端（无消费者接口的封装已删除）。
 */
import request from "@/utils/request";

export const wordApi = {
  // 获取单词类型列表
  getWordTypeList() {
    return request.get("/api/words/types");
  },

  // 获取用户单词学习进度
  getUserWordProgress() {
    return request.get("/api/words/progress");
  },

  // 获取已打卡的单词（记忆本全量，Word Row 含 starred/reviewCount/practiceCount）
  getPassedWords() {
    return request.get("/api/words/passed");
  },

  // 获取已打卡的单词（记忆本分页；params: page/pageSize/typeIds/pos/starred/reviewed）
  getPassedWordsPage(params) {
    return request.get("/api/words/passed/page", { params });
  },

  // 获取未打卡的单词列表
  getUnpassedWords(params) {
    return request.get("/api/words/unpassed", { params });
  },

  // 获取用户选择的单词类型
  getSelectedWordType() {
    return request.get("/api/words/selected-type");
  },

  // 设置选中的单词类型
  setSelectedWordType(data) {
    return request.post("/api/words/set-selected-type", data);
  },

  // 获取今日已打卡单词列表（checkin_records learn 流水，按打卡时间升序；替代前端本地今日列表）
  getTodayWords(params) {
    return request.get("/api/words/today-words", { params });
  },

  // 获取今日打卡状态
  getTodayCheckInStatus() {
    return request.get("/api/words/today-status");
  },

  // 获取打卡统计
  getCheckInStatistics() {
    return request.get("/api/words/statistics");
  },

  // 获取连续打卡天数
  getConsecutiveCheckInDays() {
    return request.get("/api/words/consecutive-days");
  },

  // 获取总单词量
  getTotalLearnedWords() {
    return request.get("/api/words/total-learned");
  },

  // 标记单词已打卡
  markWordPassed(data) {
    return request.post("/api/words/mark-passed", data);
  },

  // 取消标记单词已打卡
  unmarkWordPassed(data) {
    return request.post("/api/words/unmark-passed", data);
  },

  // 收藏单词（user_word_progress.starred）
  starWord(data) {
    return request.post("/api/words/star", data);
  },

  // 取消收藏单词
  unstarWord(data) {
    return request.post("/api/words/unstar", data);
  },

  // 上报复习动作（user_word_progress.review_count + 1）
  reportReview(data) {
    return request.post("/api/words/review", data);
  },

  // 撤销复习动作（review_count - 1，下限 0）
  undoReview(data) {
    return request.post("/api/words/review/undo", data);
  },

  // 上报练习动作（user_word_progress.practice_count + 1）
  reportPractice(data) {
    return request.post("/api/words/practice", data);
  },

  // 创建打卡计划（按 (user,type) upsert）
  createCheckInPlan(data) {
    return request.post("/api/words/plan", data);
  },

  // 获取用户打卡计划详情
  getUserCheckInPlan(typeId) {
    const params = {};
    if (typeId) {
      params.typeId = typeId;
    }
    return request.get("/api/words/plan/detail", { params });
  },
};
