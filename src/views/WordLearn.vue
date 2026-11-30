<template>
  <div class="min-h-screen bg-gray-50 flex flex-col">
    <!-- 导航栏 -->
    <NavBar :nav-items="navItems">
      <template #actions>
        <ActionButtons
          @suggestions="showSuggestions"
          @settings="gotoSettings"
          @home="goHome"
        />
      </template>
    </NavBar>

    <!-- 主内容区 -->
    <main class="flex-grow">
      <div class="max-w-6xl mx-auto p-6">
        <div
          v-if="currentWord"
          class="max-w-2xl mx-auto"
        >
          <!-- 顶部行：右上角今日已打卡 X / 计划 Y -->
          <div class="flex items-center justify-end mb-6">
            <p class="text-right">
              <span class="text-base text-gray-500 mr-2">今日已打卡</span>
              <span class="text-4xl font-bold text-gray-800">{{
                learnedCount
              }}</span>
              <span class="text-xl font-semibold text-gray-400">
                / 计划 {{ planTotal }} 词
              </span>
            </p>
          </div>

          <!-- 超额打卡提示 -->
          <p
            v-if="isOverCheck"
            class="text-center text-sm text-amber-600 mb-2"
          >
            <i class="fas fa-trophy mr-1" />已超额完成今日计划，正在超额打卡中
          </p>

          <!-- 单词卡片（多词性分组展示已内置） -->
          <WordCard
            :word="currentWord"
            color="emerald"
            class="mb-6"
          />

          <!-- 操作行：上一个｜打卡（主按钮绿渐变）｜下一个 -->
          <div class="flex flex-wrap items-center justify-center gap-3 mt-8">
            <button
              class="flex items-center px-6 py-3 bg-white border-2 border-gray-200 text-gray-700 rounded-xl hover:bg-gray-50 font-semibold transition-all shadow-sm"
              @click="previousWord"
            >
              <i class="fas fa-arrow-left mr-2" />上一个
            </button>
            <button
              :disabled="marking"
              :title="isCurrentWordPassed ? '点击取消打卡' : '打卡'"
              :class="checkInButtonClass"
              @click="checkIn"
            >
              <i class="fas fa-check-circle mr-2" />{{
                isCurrentWordPassed ? "已打卡" : "打卡"
              }}
            </button>
            <button
              class="flex items-center px-6 py-3 bg-white border-2 border-gray-200 text-gray-700 rounded-xl hover:bg-gray-50 font-semibold transition-all shadow-sm"
              @click="nextWord"
            >
              下一个<i class="fas fa-arrow-right ml-2" />
            </button>
          </div>

          <p class="text-center text-sm text-gray-500 mt-4">
            <i class="fas fa-info-circle mr-1" />打卡后随即进入下一个单词，完成今日计划后弹出完成提示；超额打卡每 50 个单词弹出休息提示
          </p>

          <!-- 卡片下方：暂停退出主按钮（回打卡主页） -->
          <div class="flex justify-center mt-6">
            <button
              class="flex items-center px-8 py-3 bg-orange-500 text-white rounded-xl hover:bg-orange-600 font-semibold transition-all shadow-md hover:shadow-lg transform hover:-translate-y-1"
              @click="pauseAndExit"
            >
              <i class="fas fa-pause mr-2" />暂停退出
            </button>
          </div>
        </div>

        <!-- 加载状态 -->
        <div
          v-else
          class="text-center py-20"
        >
          <i class="fas fa-spinner fa-spin text-4xl text-emerald-600 mb-4" />
          <p class="text-xl text-gray-600">
            加载中...
          </p>
        </div>
      </div>
    </main>

    <!-- 完成单词打卡提示小窗 -->
    <CompletionModal
      :visible="completionVisible"
      @confirm="onCompletionConfirm"
    />

    <!-- 休息提示小窗（超额打卡每 50 个单词弹出一次） -->
    <RestReminderModal
      :visible="restVisible"
      @continue="onRestContinue"
      @rest="onRestRest"
    />

    <!-- 学习建议弹窗（共享组件） -->
    <SuggestionModal
      :visible="showSuggestionsModal"
      :items="suggestionsData"
      @close="showSuggestionsModal = false"
    />

    <!-- 底部导航栏 -->
    <EndBar />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { wordProgressManager } from "@/utils/wordData.js";
import {
  buildCheckInQueue,
  locateStartIndex,
} from "@/utils/wordCheckInSession.js";
import WordCard from "@/components/word/WordCard.vue";
import CompletionModal from "@/components/word/CompletionModal.vue";
import RestReminderModal from "@/components/word/RestReminderModal.vue";
import NavBar from "@/components/common/NavBar.vue";
import ActionButtons from "@/components/common/ActionButtons.vue";
import SuggestionModal from "@/components/common/SuggestionModal.vue";
import EndBar from "@/components/common/EndBar.vue";
import { buildWordNav } from "@/utils/wordNav.js";

const router = useRouter();
const route = useRoute();

/* ============ 数据（全部由后端数据库派生，页面内仅内存态，无本地持久化） ============ */

const typeId = ref(null);
const words = ref([]); // 学习队列（进入页面时由后端 unpassed/passed/today-words 重建）
const currentIndex = ref(0); // 游标（定位到第一个今日未打卡的词）
const todayWords = ref([]); // 今日已打卡词（后端 checkin_records 流水经 today-words 拉取，页面内内存镜像）
const planTotal = ref(0); // 今日计划词数（来自 plan/detail）
const marking = ref(false);
const showSuggestionsModal = ref(false);

// 弹窗状态
const completionVisible = ref(false); // 完成单词打卡提示小窗
const completionShown = ref(false); // 本页会话内完成提示是否已弹过（防重复弹窗）
const restVisible = ref(false); // 休息提示小窗（超额打卡每 50 词弹出一次）

// 当前单词
const currentWord = computed(() => {
  if (!Array.isArray(words.value) || words.value.length === 0) return null;
  return words.value[currentIndex.value] || words.value[0] || null;
});

// 当前词是否已打卡：以今日已打卡词（后端权威今日列表）判定
const isCurrentWordPassed = computed(() => {
  const w = currentWord.value;
  if (!w) return false;
  const wordIdNum = Number(w.wordId);
  return todayWords.value.some((t) => Number(t.wordId) === wordIdNum);
});

// 今日已打卡单词数（按 wordId 去重——today-words 为义项级扁平行，多义项词多行，
// 权威口径 = 当日 learn 流水 COUNT(DISTINCT word_id)）
const learnedCount = computed(() => {
  const tid = Number(typeId.value);
  const list = tid
    ? todayWords.value.filter((w) => Number(w.typeId) === tid)
    : todayWords.value;
  return new Set(list.map((w) => Number(w.wordId))).size;
});

// 是否处于超额打卡阶段
const isOverCheck = computed(
  () => planTotal.value > 0 && learnedCount.value > planTotal.value
);

// 打卡按钮样式（显式两态映射：已打卡实底绿 / 未打卡绿渐变）
const checkInButtonClass = computed(() => {
  return isCurrentWordPassed.value
    ? "flex items-center px-10 py-3 bg-green-500 hover:bg-green-600 text-white rounded-xl font-bold text-lg shadow-md hover:shadow-lg transform hover:-translate-y-1 transition-all disabled:opacity-60 disabled:cursor-not-allowed"
    : "flex items-center px-10 py-3 bg-gradient-to-r from-emerald-500 to-teal-600 text-white rounded-xl font-bold text-lg shadow-md hover:shadow-lg transform hover:-translate-y-1 transition-all disabled:opacity-60 disabled:cursor-not-allowed";
});

// 学习建议数据（精简 3 条）
const suggestionsData = ref([
  {
    title: "坚持每日打卡",
    content:
      "研究表明，每日坚持背单词比一次性突击记忆效果更好。\n\n建议：\n• 每天固定时间学习，形成习惯\n• 即使只有10分钟，也要坚持\n\n相信你能做到！",
    tags: ["打卡习惯", "坚持"],
  },
  {
    title: "利用零碎时间",
    content:
      "上下班、等车等零碎时间用来背单词，积累起来效果显著。\n\n建议：\n• 用碎片时间做单词练习\n• 在精力充沛时段巩固新词\n\n每天15-20分钟的有效学习胜过1小时的被动学习。",
    tags: ["时间管理", "效率"],
  },
  {
    title: "重视拼写和发音",
    content:
      "单纯记忆中文意思容易遗忘，建议同时关注拼写、发音和用法。\n\n建议：\n• 大声朗读单词，加强发音记忆\n• 多做拼写练习，尤其是易混淆的词\n\n这样记忆时间会延长3倍以上。",
    tags: ["拼写", "发音"],
  },
]);

// 导航项
const navItems = buildWordNav("单词打卡", router);

// 方法
function goHome() {
  router.push({ name: "Home" }).catch(() => {});
}

function gotoSettings() {
  router.push({ name: "Settings" }).catch(() => {});
}

function showSuggestions() {
  showSuggestionsModal.value = true;
}

/* ============ 导航（线性，不再按 30 词循环） ============ */

function nextWord() {
  if (!Array.isArray(words.value) || words.value.length === 0) return;
  if (currentIndex.value < words.value.length - 1) {
    currentIndex.value = currentIndex.value + 1;
  }
}

/**
 * 上一个：第一个时不动
 */
function previousWord() {
  if (!Array.isArray(words.value) || words.value.length === 0) return;
  if (currentIndex.value > 0) {
    currentIndex.value = currentIndex.value - 1;
  }
}

/**
 * 学习游标前进到下一个单词（自动继续学习）。
 * 队列耗尽（该类型单词全部打卡完成）→ 回填该类型已打卡单词（超额复盘）继续学习，
 * 保证完成当日计划后仍可继续超额打卡，不再提示切换词汇类型。
 */
async function continueLearning() {
  if (!Array.isArray(words.value) || words.value.length === 0) return;
  if (currentIndex.value < words.value.length - 1) {
    currentIndex.value = currentIndex.value + 1;
    return;
  }

  // 队列耗尽 → 超额复盘：回填已打卡单词重建队列，重新从第一个单词继续学习
  try {
    const refill = await buildCheckInQueue(Number(typeId.value));
    if (refill.length) {
      words.value = refill;
      currentIndex.value = locateStartIndex(refill, todayWords.value);
    } else {
      alert("该词汇类型暂无单词，可切换其他词汇类型继续学习");
      router
        .push({ name: "WordCheckIn", params: { typeId: typeId.value } })
        .catch(() => {});
    }
  } catch (error) {
    console.error("超额复盘加载失败:", error);
    alert("获取单词失败，请稍后重试");
  }
}

/* ============ 打卡 / 取消打卡 ============ */

/**
 * 打卡 / 取消打卡（两态共用）：
 * - 未打卡：POST /mark-passed 标记（后端落库 checkin_records 流水）＋ 今日已打卡词内存镜像追加
 *   → afterCheckIn()（完成每日计划最后一个词 → 完成提示小窗；其余 → 自动进入下一个单词）
 * - 已打卡：POST /unmark-passed 取消标记 ＋ 今日已打卡词内存镜像移除（停留当前词，不自动前进）
 */
async function checkIn() {
  const word = currentWord.value;
  if (!word || marking.value) return;

  const wordIdNum = Number(word.wordId);
  const alreadyPassed = isCurrentWordPassed.value;

  // 已打卡 → 取消打卡
  if (alreadyPassed) {
    marking.value = true;
    try {
      const result = await wordProgressManager.unmarkWordAsPassed(
        Number(typeId.value),
        word.wordId
      );
      if (result && result.success) {
        // 今日已打卡词内存镜像移除（后端 unmark-passed 同步撤销流水）
        todayWords.value = todayWords.value.filter(
          (w) => Number(w.wordId) !== wordIdNum
        );
        // 取消打卡后停留当前词，不自动前进
      } else {
        alert("取消打卡失败，请重试");
      }
    } catch (error) {
      console.error("取消打卡失败:", error);
      alert("取消打卡失败，请重试");
    } finally {
      marking.value = false;
    }
    return;
  }

  // 未打卡 → 正常打卡
  marking.value = true;
  try {
    const result = await wordProgressManager.markWordAsPassed(
      Number(typeId.value),
      word.wordId
    );
    if (result && result.success) {
      // 该词今日是否已打过卡（超额复盘的回填词今日已在今日列表中，重复打卡不再累计今日已打卡数）
      const wasCheckedToday = todayWords.value.some(
        (w) => Number(w.wordId) === wordIdNum
      );
      // 今日列表来自后端 today-words 流水，持久化由 mark-passed 落库承担，页面内仅追加内存镜像
      // （字段对齐 Word Row 契约；reviewCount/practiceCount/starred 打卡时必然为 0/false）
      if (!wasCheckedToday) {
        todayWords.value.push({
          wordId: word.wordId,
          word: word.word ?? "",
          phonetic: word.phonetic ?? "",
          partOfSpeech: word.partOfSpeech ?? "",
          definition: word.definition ?? "",
          example: word.example ?? "",
          imageUrl: word.imageUrl ?? "",
          audioUrl: word.audioUrl ?? "",
          typeId: Number(typeId.value),
          starred: false,
          reviewCount: 0,
          practiceCount: 0,
        });
      }

      afterCheckIn();
    } else {
      alert("打卡失败，请重试");
    }
  } catch (error) {
    console.error("打卡失败:", error);
    alert("打卡失败，请重试");
  } finally {
    marking.value = false;
  }
}

/**
 * 打卡后的触发（练习已并入复习模块，打卡流程不再触发练习）：
 * 1. 完成每日计划最后一个单词 → 完成提示小窗（页面会话内只弹一次）
 * 2. 超额打卡每满 50 个单词 → 休息提示小窗（超额数 = 今日已打卡数 - 计划数，实时派生）
 * 3. 其余 → 自动进入下一个单词
 */
function afterCheckIn() {
  // 完成每日计划最后一个单词 → 完成提示小窗
  if (
    !completionShown.value &&
    planTotal.value > 0 &&
    learnedCount.value === planTotal.value
  ) {
    completionShown.value = true;
    completionVisible.value = true;
    return;
  }

  // 超额打卡：每 50 个超额单词 → 休息提示小窗（暂停自动前进，等待用户选择）
  const overCount = planTotal.value > 0 ? learnedCount.value - planTotal.value : 0;
  if (overCount > 0 && overCount % 50 === 0) {
    restVisible.value = true;
    return;
  }

  // 继续学习下一个单词
  continueLearning();
}

/* ============ 完成提示小窗 ============ */

function onCompletionConfirm() {
  completionVisible.value = false;
  router
    .push({
      name: "WordCheckIn",
      params: { typeId: typeId.value },
    })
    .catch(() => {});
}

/* ============ 休息提示小窗（超额打卡每 50 词） ============ */

/** 坚持学习：关闭小窗，继续下一个单词 */
function onRestContinue() {
  restVisible.value = false;
  continueLearning();
}

/** 休息一下：返回单词打卡页面（进度以后端数据为准，重进页面自动重建队列） */
function onRestRest() {
  restVisible.value = false;
  router
    .push({
      name: "WordCheckIn",
      params: { typeId: typeId.value },
    })
    .catch(() => {});
}

/* ============ 暂停退出 ============ */

/**
 * 暂停退出：返回打卡主页（无本地状态需保存；重进页面由后端数据重建队列并定位游标）
 */
function pauseAndExit() {
  router
    .push({
      name: "WordCheckIn",
      params: { typeId: typeId.value },
    })
    .catch(() => {});
}

// 初始化
onMounted(async () => {
  try {
    await wordProgressManager.init();

    // typeId 解析：route.params.typeId → 后端已选类型 → 无则回类型选择页
    let typeIdRaw = route.params.typeId;
    if (!typeIdRaw) {
      typeIdRaw = await wordProgressManager.getSelectedType();
    }
    if (!typeIdRaw) {
      console.warn("未选择词汇类型，重定向到类型选择页面");
      router.push({ name: "WordTypeSelection" }).catch(() => {});
      return;
    }
    typeId.value = Number(typeIdRaw);

    // 今日已打卡词（全天累计口径，来自后端 checkin_records 流水，页面内仅内存镜像）
    try {
      todayWords.value = await wordProgressManager.getTodayWords(Number(typeId.value));
    } catch (e) {
      console.error("获取今日已打卡单词失败:", e);
      todayWords.value = [];
    }

    // 今日计划词数（来自 checkin_plans 该词库计划）
    try {
      const plan = await wordProgressManager.getPlan(Number(typeId.value));
      planTotal.value = Number(plan?.wordsPerDay) || 0;
    } catch (e) {
      console.error("获取打卡计划失败:", e);
      planTotal.value = 0;
    }

    // 学习队列：由后端数据重建（未打卡优先 → 今日已打卡 → 全部已打卡）
    const groups = await buildCheckInQueue(Number(typeId.value));
    if (!groups.length) {
      alert("该词汇类型暂无单词，可切换其他词汇类型继续学习");
      router
        .push({ name: "WordCheckIn", params: { typeId: typeId.value } })
        .catch(() => {});
      return;
    }
    words.value = groups;
    // 游标定位到第一个今日未打卡的词（今日已完成的词自动跳过）
    currentIndex.value = locateStartIndex(groups, todayWords.value);
  } catch (error) {
    console.error("学习页初始化失败:", error);
    alert("初始化失败，请重试");
    router.push({ name: "WordCheckIn" }).catch(() => {});
  }
});
</script>
