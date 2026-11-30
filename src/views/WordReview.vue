<template>
  <div class="min-h-screen bg-gradient-to-br from-blue-50 to-cyan-50 flex flex-col">
    <!-- 导航栏 -->
    <NavBar :nav-items="navItems">
      <template #actions>
        <ActionButtons
          @settings="gotoSettings"
          @home="goHome"
        />
      </template>
    </NavBar>

    <!-- 主内容区 -->
    <main class="flex-grow">
      <div class="max-w-6xl mx-auto p-6">
        <!-- 加载状态 -->
        <div
          v-if="loading"
          class="text-center py-24"
        >
          <i class="fas fa-spinner fa-spin text-4xl text-blue-600 mb-4" />
          <p class="text-xl text-gray-600">
            加载中...
          </p>
        </div>

        <template v-else>
          <!-- 复习 / 练习 Tab 切换 -->
          <div class="max-w-2xl mx-auto mb-6 flex gap-3">
            <button
              :class="activeTab === 'review' ? tabOn : tabOff"
              @click="activeTab = 'review'"
            >
              <i class="fas fa-redo mr-2" />单词复习
            </button>
            <button
              :class="activeTab === 'practice' ? tabOn : tabOff"
              @click="activeTab = 'practice'"
            >
              <i class="fas fa-dumbbell mr-2" />单词练习
            </button>
          </div>

          <!-- ============ 复习 Tab ============ -->
          <template v-if="activeTab === 'review'">
            <!-- 词汇类型筛选（复习词来自记忆本） -->
            <div class="max-w-2xl mx-auto mb-6 flex flex-wrap items-center gap-2">
              <span class="text-sm text-gray-500 mr-1">
                <i class="fas fa-layer-group mr-1" />词汇类型：
              </span>
              <button
                :class="reviewTypeId === 0 ? chipOn : chipOff"
                @click="reviewTypeId = 0"
              >
                全部
              </button>
              <button
                v-for="t in typeList"
                :key="t.typeId"
                :class="reviewTypeId === Number(t.typeId) ? chipOn : chipOff"
                @click="reviewTypeId = Number(t.typeId)"
              >
                {{ t.name }}
              </button>
              <span
                v-if="currentReviewRound"
                class="ml-auto text-sm font-semibold text-blue-600"
              >
                <i class="fas fa-sync-alt mr-1" />第 {{ currentReviewRound }} 轮复习
              </span>
            </div>

            <template v-if="currentWord">
              <!-- 顶部行：左"退出"文字按钮 / 右上角计数 已复习X/N -->
              <div class="max-w-2xl mx-auto bg-white rounded-xl shadow-sm border border-gray-200 p-4 mb-6">
                <div class="flex items-center justify-between">
                  <button
                    class="flex items-center px-4 py-2 text-orange-600 hover:text-orange-700 hover:bg-orange-50 rounded-lg transition-all font-semibold"
                    @click="backToCheckIn"
                  >
                    <i class="fas fa-sign-out-alt mr-2" />退出
                  </button>
                  <div class="text-right">
                    <p class="text-lg font-bold text-blue-600">
                      {{ reviewedCount }}
                      <span class="text-sm text-gray-500 font-normal">/ {{ words.length }}</span>
                    </p>
                    <p class="text-xs text-gray-500 mt-0.5">
                      本轮已复习 {{ reviewedCount }} · 待复习 {{ words.length - reviewedCount }}
                    </p>
                  </div>
                </div>
              </div>

              <!-- 单词卡片（学习页同款，蓝色主题） -->
              <div
                :key="currentWord.wordId"
                class="max-w-2xl mx-auto mb-6"
              >
                <WordCard
                  :word="currentWord"
                  color="blue"
                />
              </div>

              <!-- 操作行：上一个（循环）｜复习/已复习 双状态按钮｜下一个（循环） -->
              <div class="max-w-2xl mx-auto bg-white rounded-xl shadow-sm border border-gray-200 p-6">
                <div class="flex flex-wrap justify-center gap-3">
                  <button
                    class="flex items-center px-8 py-3 bg-white border-2 border-blue-500 text-blue-600 rounded-lg hover:bg-blue-50 transition-all font-semibold shadow-sm"
                    @click="prevWord"
                  >
                    <i class="fas fa-arrow-left mr-2" />上一个
                  </button>
                  <!-- 未完成本轮：蓝色渐变按钮，文案按次数显示（复习 / 已复习一次 / …） -->
                  <button
                    v-if="!isCurrentCompleted"
                    :disabled="reviewing"
                    class="flex items-center px-8 py-3 bg-gradient-to-r from-blue-500 to-cyan-600 text-white rounded-lg hover:shadow-lg font-bold text-lg transition-all transform hover:-translate-y-1 disabled:opacity-60 disabled:cursor-not-allowed"
                    @click="toggleReviewed"
                  >
                    <i class="fas fa-book-open mr-2" />{{ reviewBtnLabel(currentWord.wordId) }}
                  </button>
                  <!-- 已完成本轮：浅绿实底/描边，点击回退一次 -->
                  <button
                    v-else
                    :disabled="reviewing"
                    title="点击取消本次复习"
                    class="flex items-center px-8 py-3 bg-green-100 border-2 border-green-400 text-green-700 rounded-lg hover:bg-green-200 transition-all font-bold text-lg shadow-sm disabled:opacity-60 disabled:cursor-not-allowed"
                    @click="toggleReviewed"
                  >
                    <i class="fas fa-check-circle mr-2" />{{ reviewBtnLabel(currentWord.wordId) }}
                  </button>
                  <button
                    class="flex items-center px-8 py-3 bg-white border-2 border-blue-500 text-blue-600 rounded-lg hover:bg-blue-50 transition-all font-semibold shadow-sm"
                    @click="nextWord"
                  >
                    下一个<i class="fas fa-arrow-right ml-2" />
                  </button>
                </div>
                <p class="text-center text-sm text-gray-500 mt-4">
                  <i class="fas fa-info-circle mr-1" />点击按钮完成本轮复习并自动进入下一个；再次点击可回退一次
                </p>
              </div>
            </template>

            <!-- 空态一：记忆本还没有任何已打卡单词 -->
            <div
              v-else-if="allPassed.length === 0"
              class="text-center py-24"
            >
              <i class="fas fa-book-open text-5xl text-gray-300 mb-4" />
              <p class="text-xl text-gray-600">
                记忆本还没有已打卡的单词
              </p>
              <p class="mt-2 text-sm text-gray-400">
                完成单词打卡后，单词会自动收录到记忆本，即可在此复习
              </p>
              <button
                class="mt-6 px-6 py-3 bg-blue-500 text-white rounded-lg hover:bg-blue-600 transition-all font-semibold"
                @click="backToCheckIn"
              >
                <i class="fas fa-arrow-left mr-2" />返回单词打卡
              </button>
            </div>

            <!-- 空态二：该词汇类型暂无已打卡单词 / 暂无待复习单词（可切换类型） -->
            <div
              v-else
              class="text-center py-24"
            >
              <i class="fas fa-search text-4xl text-gray-400 mb-4" />
              <p class="text-xl text-gray-600">
                {{ typeHasPassedWords ? "该词汇类型暂无待复习单词" : "该词汇类型暂无已打卡单词" }}
              </p>
              <p class="mt-2 text-sm text-gray-400">
                {{
                  typeHasPassedWords
                    ? "已打卡单词的复习次数均超过当前轮次，完成该类型全部单词的打卡后即可继续复习"
                    : "切换上方词汇类型，或完成打卡后再来复习"
                }}
              </p>
              <button
                class="mt-6 px-6 py-3 border border-blue-400 text-blue-500 rounded-lg hover:bg-blue-50 transition-all font-semibold"
                @click="reviewTypeId = 0"
              >
                <i class="fas fa-list mr-2" />查看全部类型
              </button>
            </div>
          </template>

          <!-- ============ 练习 Tab ============ -->
          <template v-else>
            <section class="max-w-2xl mx-auto bg-white rounded-2xl shadow-sm border border-gray-200 p-6">
              <h2 class="text-xl font-bold text-gray-800 flex items-center">
                <i class="fas fa-dumbbell text-blue-500 mr-2" />单词练习
              </h2>
              <p class="mt-2 text-sm text-gray-500">
                练习单词来自记忆本（已打卡单词），可自由选择词汇类型与练习类型
              </p>

              <!-- 词汇类型选择 -->
              <div class="mt-6">
                <p class="text-sm font-semibold text-gray-700 mb-2 flex items-center">
                  <i class="fas fa-layer-group text-blue-500 mr-2" />词汇类型
                </p>
                <div class="flex flex-wrap gap-2">
                  <button
                    :class="practiceTypeId === 0 ? chipOn : chipOff"
                    @click="practiceTypeId = 0"
                  >
                    全部
                  </button>
                  <button
                    v-for="t in typeList"
                    :key="t.typeId"
                    :class="practiceTypeId === Number(t.typeId) ? chipOn : chipOff"
                    @click="practiceTypeId = Number(t.typeId)"
                  >
                    {{ t.name }}
                  </button>
                  <span
                    v-if="currentPracticeRound"
                    class="ml-auto text-sm font-semibold text-emerald-600"
                  >
                    <i class="fas fa-sync-alt mr-1" />第 {{ currentPracticeRound }} 轮练习
                  </span>
                </div>
              </div>

              <!-- 练习类型选择（多选） -->
              <div class="mt-6">
                <p class="text-sm font-semibold text-gray-700 mb-2 flex items-center">
                  <i class="fas fa-list-check text-blue-500 mr-2" />练习类型（可多选，按顺序进行）
                </p>
                <div class="space-y-2">
                  <button
                    v-for="opt in practiceOptions"
                    :key="opt.value"
                    class="w-full flex items-center gap-3 p-3 rounded-xl border-2 text-left transition-all"
                    :class="
                      practiceModes.includes(opt.value)
                        ? 'border-blue-500 bg-blue-50 shadow'
                        : 'border-gray-200 hover:border-blue-300 hover:bg-blue-50/40'
                    "
                    @click="togglePracticeMode(opt.value)"
                  >
                    <span
                      class="w-6 h-6 rounded-md flex items-center justify-center shrink-0"
                      :class="practiceModes.includes(opt.value) ? 'bg-blue-500 text-white' : 'bg-gray-100 text-gray-500'"
                    >
                      <i v-if="practiceModes.includes(opt.value)" class="fas fa-check text-sm" />
                    </span>
                    <span>
                      <span class="block font-semibold text-gray-800">{{ opt.label }}</span>
                      <span class="block text-sm text-gray-500 mt-0.5">{{ opt.desc }}</span>
                    </span>
                  </button>
                </div>
              </div>

              <!-- 开始练习 / 返回单词打卡 -->
              <div class="mt-6">
                <button
                  class="w-full px-6 py-3 bg-gradient-to-r from-blue-500 to-cyan-600 text-white rounded-xl font-bold text-lg hover:shadow-lg transition-all transform hover:-translate-y-0.5"
                  @click="startPractice"
                >
                  <i class="fas fa-play mr-2" />开始练习
                </button>
                <p class="text-xs text-gray-500 mt-2 text-center">
                  每练习 100 个单词将弹出休息提示
                </p>
                <button
                  class="mt-3 flex items-center mx-auto px-5 py-2.5 border border-blue-400 text-blue-500 rounded-lg hover:bg-blue-50 transition-all font-semibold"
                  @click="backToCheckIn"
                >
                  <i class="fas fa-arrow-left mr-2" />返回单词打卡
                </button>
              </div>
            </section>
          </template>
        </template>
      </div>
    </main>

    <!-- 底部导航栏 -->
    <EndBar />
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { wordProgressManager } from "@/utils/wordData.js";
import { timesLabel } from "@/utils/wordExercise.js";
import WordCard from "@/components/word/WordCard.vue";
import NavBar from "@/components/common/NavBar.vue";
import ActionButtons from "@/components/common/ActionButtons.vue";
import EndBar from "@/components/common/EndBar.vue";
import { buildWordNav } from "@/utils/wordNav.js";

const router = useRouter();
const route = useRoute();

// —— 状态 ——
const typeId = ref(null);
const loading = ref(true);
const allPassed = ref([]); // 记忆本全部已打卡单词（今日打卡的词排最前）
const reviewTypeId = ref(0); // 复习 Tab 的词汇类型筛选（0 = 全部）
const currentIndex = ref(0);
const reviewCounts = ref({}); // 复习次数 { wordId: n } 的响应式镜像（由后端 user_word_progress 行字段重建）
const practiceCounts = ref({}); // 练习次数 { wordId: n } 的响应式镜像（由后端 user_word_progress 行字段重建）
const reviewing = ref(false); // 复习上报进行中锁（防双击重复上报）

// Tab 状态：review | practice
const activeTab = ref("review");

/**
 * 各类型复习轮次（派生值，不单独存储）：
 * - 该类型仍存在未被标记为已打卡的单词时，轮次恒为 1（未打卡单词视为未完成本轮复习）；
 * - 该类型全部单词（含未打卡）都已打卡后，轮次 = 已打卡单词复习次数的最小值 + 1；
 *   所有单词都完成该轮复习（次数全部 +1）后轮次自动 +1。
 */
const reviewRoundByType = computed(() => {
  const passedCountByType = {};
  const minByType = {};
  for (const w of allPassed.value) {
    const t = Number(w.typeId);
    passedCountByType[t] = (passedCountByType[t] || 0) + 1;
    const c = Number(reviewCounts.value[w.wordId]) || 0;
    if (!(t in minByType) || c < minByType[t]) minByType[t] = c;
  }
  const out = {};
  const tl = Array.isArray(typeList.value) ? typeList.value : [];
  for (const typeObj of tl) {
    const t = Number(typeObj.typeId);
    if (!Number.isFinite(t)) continue;
    const total = Number(typeObj.totalWords) || 0;
    const passed = passedCountByType[t] || 0;
    // 仍有未打卡单词（types 接口 totalWords 恒准确）
    out[t] = total > 0 && passed < total ? 1 : (minByType[t] ?? 0) + 1;
  }
  return out;
});

/**
 * 各类型练习轮次 = 该类型已打卡单词练习次数的最小值 + 1（第一轮为 1）。
 * 与复习轮次口径不同：练习词仅来自已打卡单词，不涉及未打卡单词的阻挡判定。
 */
const practiceRoundByType = computed(() => {
  const minByType = {};
  for (const w of allPassed.value) {
    const t = Number(w.typeId);
    const c = Number(practiceCounts.value[w.wordId]) || 0;
    if (!(t in minByType) || c < minByType[t]) minByType[t] = c;
  }
  const out = {};
  for (const t of Object.keys(minByType)) out[t] = minByType[t] + 1;
  return out;
});

// 当前展示的复习/练习轮次（选中具体类型时展示；"全部"时为 0 = 不展示）
const currentReviewRound = computed(() =>
  reviewTypeId.value ? reviewRoundByType.value[Number(reviewTypeId.value)] ?? 1 : 0
);
const currentPracticeRound = computed(() =>
  practiceTypeId.value ? practiceRoundByType.value[Number(practiceTypeId.value)] ?? 1 : 0
);

// 所选类型是否有已打卡单词（空态文案区分：确实无词 vs 已打卡单词均被筛选隐藏）
const typeHasPassedWords = computed(() =>
  reviewTypeId.value
    ? allPassed.value.some((w) => Number(w.typeId) === Number(reviewTypeId.value))
    : allPassed.value.length > 0
);

/**
 * 待复习列表 = 记忆本单词按所选词汇类型筛选，且复习次数 ≤ 当前轮次
 * （等于轮次的词是"刚标记"的，保留在列表中支持点按回退；超过轮次的词不参与本轮）。
 */
const words = computed(() => {
  const base = reviewTypeId.value
    ? allPassed.value.filter((w) => Number(w.typeId) === Number(reviewTypeId.value))
    : allPassed.value;
  return base.filter(
    (w) =>
      (Number(reviewCounts.value[w.wordId]) || 0) <=
      (reviewRoundByType.value[Number(w.typeId)] ?? 1)
  );
});

// 切换复习词汇类型后游标回位，避免越界
watch(words, (list) => {
  if (!Array.isArray(list) || list.length === 0) {
    currentIndex.value = 0;
  } else if (currentIndex.value >= list.length) {
    currentIndex.value = 0;
  }
});

/**
 * 定位到第一个"复习次数为当前轮次减一"（即未完成本轮）的单词；
 * 全部完成时回到第一个。复习次数即断点（持久于后端 user_word_progress），
 * 重新进入复习页面时据此恢复进度，而非停在"复习次数与当前轮次相同"的词上。
 */
function positionAtFirstPending() {
  const list = words.value;
  if (!Array.isArray(list) || list.length === 0) {
    currentIndex.value = 0;
    return;
  }
  const idx = list.findIndex(
    (w) =>
      (Number(reviewCounts.value[w.wordId]) || 0) <
      (reviewRoundByType.value[Number(w.typeId)] ?? 1)
  );
  currentIndex.value = idx >= 0 ? idx : 0;
}

// 切换复习词汇类型时定位到该类型第一个未完成本轮的单词。
// 挂载期数据未加载完成时跳过（loading=true），由 onMounted 数据加载后的显式调用负责定位。
watch(reviewTypeId, () => {
  if (loading.value) return;
  positionAtFirstPending();
});

// 练习配置状态
const typeList = ref([]);
const practiceTypeId = ref(0); // 0 = 全部
const practiceModes = ref([]); // 选中的练习类型 [1,2,3]

const practiceOptions = [
  { value: 1, label: "练习一", desc: "依据读音补全拼写单词" },
  { value: 2, label: "练习二", desc: "依据单词选取对应的中文翻译" },
  { value: 3, label: "练习三", desc: "依据图片选取正确的单词" },
];

const currentWord = computed(() => {
  if (words.value.length === 0) return null;
  return words.value[currentIndex.value] || null;
});

// 顶部计数 X/N：X = 已完成当前轮次复习的词数，N = 本轮参与词数
const reviewedCount = computed(() =>
  words.value.filter(
    (w) =>
      (Number(reviewCounts.value[w.wordId]) || 0) >=
      (reviewRoundByType.value[Number(w.typeId)] ?? 1)
  ).length
);

// 当前词是否已完成本轮复习（按钮双状态用）
const isCurrentCompleted = computed(() => {
  if (!currentWord.value) return false;
  return (
    (Number(reviewCounts.value[currentWord.value.wordId]) || 0) >=
    (reviewRoundByType.value[Number(currentWord.value.typeId)] ?? 1)
  );
});

// 按钮文案：0 次 → "复习"；n 次 → "已复习{n}次"
function reviewBtnLabel(wordId) {
  const n = Number(reviewCounts.value[wordId]) || 0;
  return n === 0 ? "复习" : `已复习${timesLabel(n)}`;
}

// Tab / chips 样式（显式 class 映射，不动态拼接）
const tabOn =
  "flex-1 px-5 py-2.5 bg-gradient-to-r from-blue-500 to-cyan-600 text-white rounded-xl font-bold shadow transition-all";
const tabOff =
  "flex-1 px-5 py-2.5 bg-white border border-gray-300 text-gray-600 rounded-xl font-semibold hover:bg-blue-50 transition-all";

const chipOn =
  "px-3 py-1.5 rounded-full text-sm font-medium bg-blue-500 text-white shadow-sm transition-colors";
const chipOff =
  "px-3 py-1.5 rounded-full text-sm font-medium bg-gray-100 text-gray-600 hover:bg-blue-100 hover:text-blue-600 transition-colors";

// 导航项
const navItems = buildWordNav("单词打卡", router);

// —— 方法 ——
function goHome() {
  router.push({ name: "Home" }).catch(() => {});
}

function gotoSettings() {
  router.push({ name: "Settings" }).catch(() => {});
}

function backToCheckIn() {
  router
    .push({ name: "WordCheckIn", params: typeId.value ? { typeId: typeId.value } : {} })
    .catch(() => {});
}

/** 上一个：循环（第一个 → 最后一个），不自动朗读 */
function prevWord() {
  if (words.value.length === 0) return;
  currentIndex.value = (currentIndex.value - 1 + words.value.length) % words.value.length;
}

/** 下一个：循环（最后一个 → 第一个），不自动朗读 */
function nextWord() {
  if (words.value.length === 0) return;
  currentIndex.value = (currentIndex.value + 1) % words.value.length;
}

/**
 * 复习按钮双状态互切（次数模型）：
 * - 未完成本轮（次数 < 轮次）→ 复习次数 +1 并自动进入下一个（循环，词不移除）；
 *   当本组全部完成本轮时轮次自动 +1（派生值），弹完成提示；
 * - 已完成本轮（次数 == 轮次）→ 次数 -1（回退，停留在当前词）。
 * 次数变更先上报后端（review_count），成功后更新本地镜像。
 */
async function toggleReviewed() {
  const word = currentWord.value;
  if (!word || words.value.length === 0 || reviewing.value) return;
  reviewing.value = true;
  const wordId = word.wordId;
  // 切换前的各类型轮次快照（用于完成判定；轮次 = 次数最小值 + 1，切换后会自动重算）
  const preRounds = { ...reviewRoundByType.value };
  const round = preRounds[Number(word.typeId)] ?? 1;
  const count = Number(reviewCounts.value[wordId]) || 0;

  try {
    if (count < round) {
      // 未完成本轮 → 先上报后端次数 +1
      const res = await wordProgressManager.reportReview(wordId, word.typeId);
      if (!res || !res.success) {
        alert("复习上报失败，请重试");
        return;
      }
      reviewCounts.value[wordId] = count + 1;

      // 本组是否全部完成切换前的那一轮（按切换前的轮次快照判定）
      const remain = words.value.filter(
        (w) =>
          (Number(reviewCounts.value[w.wordId]) || 0) <
          (preRounds[Number(w.typeId)] ?? 1)
      ).length;
      if (remain === 0) {
        // 轮次是否真正 +1 取决于该类型是否还有未打卡单词（含未打卡时轮次恒为 1）
        const newRound = reviewRoundByType.value[Number(word.typeId)] ?? 1;
        if (newRound > round) {
          alert("本组单词已全部复习完成，已进入下一轮复习！");
          positionAtFirstPending(); // 新轮次从第一个未完成本轮的单词开始（多类型视图下按各自类型判定）
        } else {
          alert("本组已打卡单词已全部复习完成！");
          currentIndex.value = (currentIndex.value + 1) % words.value.length;
        }
      } else {
        // 标记后自动进入下一个（循环，词不移除）
        currentIndex.value = (currentIndex.value + 1) % words.value.length;
      }
    } else {
      // 已完成本轮 → 先撤销后端上报（次数 -1，下限 0）
      const res = await wordProgressManager.undoReview(wordId);
      if (!res || !res.success) {
        alert("撤销复习失败，请重试");
        return;
      }
      reviewCounts.value[wordId] = count - 1;
    }
  } finally {
    reviewing.value = false;
  }
}

/** 切换练习类型多选 */
function togglePracticeMode(value) {
  const idx = practiceModes.value.indexOf(value);
  if (idx >= 0) {
    practiceModes.value.splice(idx, 1);
  } else {
    practiceModes.value.push(value);
  }
}

/** 开始练习：跳转到复习练习页（练习词来自记忆本，按所选词汇类型过滤） */
function startPractice() {
  const modes = [...practiceModes.value]
    .filter((n) => [1, 2, 3].includes(Number(n)))
    .map(Number)
    .sort((a, b) => a - b);
  if (modes.length === 0) {
    alert("请至少选择一种练习类型");
    return;
  }
  const tid = practiceTypeId.value ? String(practiceTypeId.value) : "all";
  router
    .push({
      name: "WordReviewPractice",
      params: { typeId: tid },
      query: { modes: modes.join(",") },
    })
    .catch(() => {});
}

/**
 * 由后端行字段重建复习/练习次数镜像：
 * allPassed 每行含 reviewCount / practiceCount（来自 user_word_progress）。
 */
function rebuildCounts() {
  const rv = {};
  const pv = {};
  for (const w of allPassed.value) {
    rv[String(w.wordId)] = Number(w.reviewCount) || 0;
    pv[String(w.wordId)] = Number(w.practiceCount) || 0;
  }
  reviewCounts.value = rv;
  practiceCounts.value = pv;
}

// 初始化
onMounted(async () => {
  try {
    // typeId 解析：路由参数 → 已选类型（getSelectedType 返回裸数字 typeId）→ 回选词页
    let rawTypeId = route.params.typeId;
    if (!rawTypeId) {
      rawTypeId = await wordProgressManager.getSelectedType();
    }
    if (!rawTypeId) {
      alert("请先选择单词类型");
      router.push({ name: "WordTypeSelection" }).catch(() => {});
      return;
    }
    typeId.value = Number(rawTypeId);
    // 复习/练习 Tab 默认选中当前词汇类型（便于直接复习/练习该类型）
    reviewTypeId.value = Number(rawTypeId) || 0;
    practiceTypeId.value = Number(rawTypeId) || 0;

    // 词汇类型列表（复习/练习两个 Tab 共用）
    typeList.value = await wordProgressManager.getWordTypeList();

    // 复习词来源 = 记忆本（后端全部已打卡单词）；今日打卡的词（后端 checkin_records 流水）排最前
    let passedList;
    try {
      const rawPassed = await wordProgressManager.getPassedWords();
      passedList = Array.isArray(rawPassed) ? rawPassed : [];
    } catch (error) {
      console.error("获取记忆本单词失败:", error);
      alert("获取记忆本单词失败，请重试");
      return;
    }
    let today = [];
    try {
      const rawToday = await wordProgressManager.getTodayWords();
      today = Array.isArray(rawToday) ? rawToday : [];
    } catch (error) {
      console.error("获取今日打卡单词失败:", error);
    }
    // 按 wordId 去重（passed/today-words 均为义项级扁平行，同词多义项多行；
    // 复习词源一词一行，今日打卡词排最前）
    const ordered = [];
    const seen = new Set();
    for (const t of today) {
      const id = String(t?.wordId);
      if (seen.has(id)) continue;
      seen.add(id);
      ordered.push(t);
    }
    for (const w of passedList) {
      const id = String(w?.wordId);
      if (seen.has(id)) continue;
      seen.add(id);
      ordered.push(w);
    }
    allPassed.value = ordered;

    // 复习/练习次数响应式镜像（由后端行字段 reviewCount / practiceCount 重建）
    rebuildCounts();
    // 定位到第一个未完成本轮的单词（次数即断点，重新进入时恢复进度）
    positionAtFirstPending();
  } catch (error) {
    console.error("复习页初始化失败:", error);
    alert("初始化失败，请重试");
    backToCheckIn();
  } finally {
    loading.value = false;
  }
});
</script>
