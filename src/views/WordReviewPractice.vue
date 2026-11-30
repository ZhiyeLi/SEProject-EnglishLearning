<template>
  <div class="min-h-screen bg-gradient-to-br from-emerald-50 to-teal-50 flex flex-col">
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
          class="text-center py-16"
        >
          <i class="fas fa-spinner fa-spin text-4xl text-emerald-600 mb-4" />
          <p class="text-xl text-gray-600">
            加载中...
          </p>
        </div>

        <!-- 空态：该词汇类型暂无已打卡单词 -->
        <div
          v-else-if="words.length === 0"
          class="max-w-2xl mx-auto bg-white rounded-2xl shadow-sm border border-gray-200 p-16 text-center"
        >
          <i class="fas fa-book-open text-6xl text-emerald-300 mb-6" />
          <p class="text-xl font-bold text-gray-700 mb-2">
            该词汇类型暂无已打卡单词
          </p>
          <p class="text-gray-500 mb-6">
            练习单词来自记忆本（已打卡单词），请先完成打卡或选择其他词汇类型
          </p>
          <div class="flex flex-wrap justify-center gap-3">
            <button
              class="px-6 py-3 bg-gradient-to-r from-emerald-500 to-teal-600 text-white rounded-xl font-semibold hover:shadow-lg transition-all"
              @click="backToReview"
            >
              <i class="fas fa-arrow-left mr-2" />返回单词复习
            </button>
            <button
              class="px-6 py-3 border-2 border-emerald-500 text-emerald-600 rounded-xl font-semibold hover:bg-emerald-50 transition-all"
              @click="backToCheckIn"
            >
              <i class="fas fa-home mr-2" />返回单词打卡
            </button>
          </div>
        </div>

        <template v-else>
          <!-- 顶部行：练习类型标题（左） + 右上角计数（右） -->
          <div class="max-w-3xl mx-auto mb-6 bg-white rounded-xl shadow-sm border border-gray-200 p-4 animate-fadeIn">
            <div class="flex items-center justify-between">
              <h1 class="text-lg md:text-xl font-bold text-gray-800 flex items-center gap-2">
                <i :class="modeIconClass" />
                <span>{{ modeTitle }}</span>
              </h1>
              <p class="text-xl font-bold text-emerald-600 shrink-0 ml-4">
                {{ currentIndex + 1 }}
                <span class="text-sm text-gray-500 font-normal">
                  / {{ words.length }}
                </span>
              </p>
            </div>
            <div class="mt-3 flex flex-wrap gap-3 items-center">
              <button
                class="flex items-center px-4 py-2 text-orange-600 hover:text-orange-700 hover:bg-orange-50 rounded-lg transition-all font-semibold"
                @click="pauseAndExit"
              >
                <i class="fas fa-sign-out-alt mr-2" />退出练习
              </button>
              <button
                class="flex items-center px-4 py-2 text-emerald-600 hover:text-emerald-700 hover:bg-emerald-50 rounded-lg transition-all font-semibold"
                @click="backToCheckIn"
              >
                <i class="fas fa-arrow-left mr-2" />返回单词打卡
              </button>
              <span
                v-if="practiceRound"
                class="ml-auto text-sm font-semibold text-emerald-600"
              >
                <i class="fas fa-sync-alt mr-1" />第 {{ practiceRound }} 轮练习
              </span>
            </div>
          </div>

          <!-- 练习组件（按 mode 渲染三合一：1 读音补拼写 / 2 选翻译 / 3 看图选词） -->
          <div
            v-if="currentWord && currentState"
            class="max-w-3xl mx-auto mb-6"
          >
            <PracticeSpell
              v-if="mode === 1"
              :key="compKey"
              :word="currentWord"
              v-model:typed="currentState.typed"
              :hint-positions="hintPositions"
              :revealed="currentState.revealed"
              :answered="currentState.answered"
              :is-correct="currentState.isCorrect"
              @submit="confirmAnswer"
              @reveal="revealAnswer"
              @play="playCurrent"
            />
            <PracticeTranslate
              v-else-if="mode === 2"
              :key="compKey"
              :word="currentWord"
              :options="translateOptions"
              :selected="currentState.selected"
              :revealed="currentState.revealed"
              :answered="currentState.answered"
              :is-correct="currentState.isCorrect"
              @toggle="onToggle"
              @submit="confirmAnswer"
              @reveal="revealAnswer"
              @play="playCurrent"
            />
            <PracticeImage
              v-else
              :key="compKey"
              :word="currentWord"
              :options="wordOptions"
              :selected="currentState.selected"
              :revealed="currentState.revealed"
              :answered="currentState.answered"
              :is-correct="currentState.isCorrect"
              @select="onSelect"
              @submit="confirmAnswer"
              @reveal="revealAnswer"
              @play="playCurrent"
            />
          </div>

          <!-- 底部按钮行（页面统一渲染）：小灯泡 / 确认 -->
          <div class="max-w-3xl mx-auto bg-white rounded-xl shadow-sm border border-gray-200 p-5 md:p-6">
            <p
              v-if="errorMsg"
              class="text-center text-red-600 font-semibold text-lg mb-4"
            >
              <i class="fas fa-times-circle mr-1" />{{ errorMsg }}
            </p>
            <div class="flex flex-wrap justify-center gap-3">
              <button
                :disabled="currentState && (currentState.revealed || currentState.answered)"
                class="flex items-center px-6 py-3 rounded-lg font-semibold transition-all"
                :class="bulbClass"
                @click="revealAnswer"
              >
                <i class="fas fa-lightbulb mr-2" />提示
              </button>
              <button
                :disabled="currentState && currentState.answered"
                class="flex items-center px-8 py-3 rounded-lg font-bold transition-all"
                :class="confirmClass"
                @click="confirmAnswer"
              >
                <i class="fas fa-check mr-2" />确认
              </button>
            </div>
          </div>
        </template>
      </div>
    </main>

    <!-- 休息提示小窗（每练习 100 个单词弹出一次） -->
    <RestReminderModal
      :visible="restVisible"
      @continue="onRestContinue"
      @rest="onRestRest"
    />

    <!-- 底部导航栏 -->
    <EndBar />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from "vue";
import { useRouter, useRoute } from "vue-router";
import NavBar from "@/components/common/NavBar.vue";
import ActionButtons from "@/components/common/ActionButtons.vue";
import EndBar from "@/components/common/EndBar.vue";
import PracticeSpell from "@/components/word/PracticeSpell.vue";
import PracticeTranslate from "@/components/word/PracticeTranslate.vue";
import PracticeImage from "@/components/word/PracticeImage.vue";
import RestReminderModal from "@/components/word/RestReminderModal.vue";
import {
  playWordAudio,
  buildHintPositions,
  buildTranslateOptions,
  buildWordOptions,
  checkSpelling,
} from "@/utils/wordExercise.js";
import { wordProgressManager } from "@/utils/wordData.js";
import { buildWordNav } from "@/utils/wordNav.js";

const router = useRouter();
const route = useRoute();

// 页面状态
const loading = ref(true);
const typeId = ref(null);
const mode = ref(1); // 1 读音补拼写 / 2 选翻译 / 3 看图选词
const modeQueue = ref([]); // 剩余待进行的练习类型
const words = ref([]); // 练习词 = 记忆本（已打卡单词，按词汇类型与练习轮次筛选）
const currentIndex = ref(0);
const wordStates = ref([]); // 每词作答状态（reactive 对象数组）
const errorMsg = ref("");
const retryCount = ref(0); // 练习一答错后重挂载组件以重新聚焦输入框
const restVisible = ref(false); // 休息提示小窗
const practicedTotal = ref(0); // 累计已练习词数（每 100 个弹休息提示）
const practiceCounts = ref({}); // 练习次数 { wordId: n }（初始化自后端行字段 practiceCount）
const practiceRound = ref(0); // 当前练习轮次（选中具体类型时展示；"全部"为 0）
let advanceTimer = null;
let disposed = false; // 组件已卸载标记（上报 await 期间退出页面时阻止幽灵推进）

// 导航项
const navItems = buildWordNav("单词打卡", router);

// 计算属性
const currentWord = computed(() => words.value[currentIndex.value] || null);

const currentState = computed(() => wordStates.value[currentIndex.value] || null);

const hintPositions = computed(() =>
  currentWord.value
    ? buildHintPositions(currentWord.value.word, currentWord.value.wordId)
    : []
);

const translateOptions = computed(() =>
  currentWord.value ? buildTranslateOptions(currentWord.value, words.value) : []
);

const wordOptions = computed(() =>
  currentWord.value ? buildWordOptions(currentWord.value, words.value) : []
);

// 切词/切模式/答错重试时强制重挂载练习组件
const compKey = computed(() => `${mode.value}-${currentIndex.value}-${retryCount.value}`);

const modeTitle = computed(() => {
  if (mode.value === 2) return "练习二：依据单词选取对应的中文翻译";
  if (mode.value === 3) return "练习三：依据图片选取正确的单词";
  return "练习一：依据读音补全拼写单词";
});

// 当前词的新作答状态（切换词/切换模式时重置）
function freshState() {
  if (mode.value === 1) {
    return reactive({ typed: "", revealed: false, answered: false, isCorrect: null });
  }
  if (mode.value === 2) {
    return reactive({ selected: [], revealed: false, answered: false, isCorrect: null });
  }
  return reactive({ selected: null, revealed: false, answered: false, isCorrect: null });
}

function resetWordState() {
  wordStates.value[currentIndex.value] = freshState();
  retryCount.value = 0;
}

// 按钮样式（显式 class 映射，不动态拼接 Tailwind 类名）
function modeIconClass() {
  if (mode.value === 2) return "fas fa-language text-blue-500";
  if (mode.value === 3) return "fas fa-image text-violet-500";
  return "fas fa-headphones text-emerald-500";
}

function bulbClass() {
  const st = currentState.value;
  if (st && (st.revealed || st.answered)) {
    return "bg-gray-100 text-gray-400 cursor-not-allowed";
  }
  return "bg-amber-100 text-amber-700 hover:bg-amber-200 shadow hover:shadow-md transform hover:-translate-y-0.5";
}

function confirmClass() {
  const st = currentState.value;
  if (st && st.answered) {
    return "bg-gray-300 text-gray-500 cursor-not-allowed";
  }
  return "bg-gradient-to-r from-emerald-500 to-teal-600 text-white hover:shadow-lg transform hover:-translate-y-0.5";
}

// 正确选项下标
function correctIndices(options) {
  return options
    .map((o, i) => (o.isCorrect ? i : -1))
    .filter((i) => i >= 0);
}

function setsEqual(a, b) {
  const A = Array.from(a || []).sort((x, y) => x - y);
  const B = Array.from(b || []).sort((x, y) => x - y);
  return A.length === B.length && A.every((v, i) => v === B[i]);
}

// 小灯泡：给出/补全正确答案
function revealAnswer() {
  const st = currentState.value;
  if (!st || st.revealed || st.answered) return;
  st.revealed = true;
  errorMsg.value = "";
  if (mode.value === 2) {
    st.selected = correctIndices(translateOptions.value);
  } else if (mode.value === 3) {
    const idx = wordOptions.value.findIndex((o) => o.isCorrect);
    st.selected = idx >= 0 ? idx : null;
  }
}

// 练习二：选项多选切换
function onToggle(idx) {
  const st = currentState.value;
  if (!st || st.revealed || st.answered) return;
  const sel = [...(st.selected || [])];
  const i = sel.indexOf(idx);
  if (i >= 0) sel.splice(i, 1);
  else sel.push(idx);
  st.selected = sel;
  errorMsg.value = "";
}

// 练习三：选项单选
function onSelect(idx) {
  const st = currentState.value;
  if (!st || st.revealed || st.answered) return;
  st.selected = idx;
  errorMsg.value = "";
}

// 发音（优先 audioUrl 音频，缺失/失败回退 TTS）
function playCurrent() {
  if (currentWord.value) playWordAudio(currentWord.value);
}

// 答对：记录 + 短暂展示绿色反馈 + 自动下一词（每 100 词先弹休息提示）
async function finishWord() {
  const st = currentState.value;
  if (st) {
    st.answered = true;
    st.isCorrect = true;
  }

  // 练习次数 +1（练习状态更新口径）：
  // - 单选一种练习：每答对一个单词 +1；
  // - 多选多种练习：该词正确完成所有已选练习（进行到最后一个所选练习）时才 +1。
  // modeQueue 是剩余待进行的练习类型：只剩当前这一个（长度 1）即当前为最后一个所选练习。
  const w = currentWord.value;
  if (w && modeQueue.value.length <= 1) {
    const res = await wordProgressManager.reportPractice(w.wordId, w.typeId);
    // await 期间用户已退出页面 → 静默返回，不再推进/弹窗
    if (disposed) return;
    if (!res || !res.success) {
      st.answered = false;
      st.isCorrect = null;
      alert("练习上报失败，请重试");
      return;
    }
    const n = (Number(practiceCounts.value[w.wordId]) || 0) + 1;
    practiceCounts.value[w.wordId] = n;
    practicedTotal.value += 1;
  }

  errorMsg.value = "";

  // 每练习 100 个单词 → 弹休息提示（暂停自动前进，等待用户选择）
  if (practicedTotal.value % 100 === 0) {
    restVisible.value = true;
    return;
  }

  advanceTimer = setTimeout(() => {
    advanceTimer = null;
    advanceToNext();
  }, 650);
}

// 进入下一个词 / 下一个练习
function advanceToNext() {
  if (disposed) return;
  if (currentIndex.value < words.value.length - 1) {
    currentIndex.value += 1;
    resetWordState();
    // 练习一依据读音补全：进入新词自动朗读（audioUrl 优先，TTS 兜底）
    if (mode.value === 1 && currentWord.value) playWordAudio(currentWord.value);
  } else {
    finishPracticeMode();
  }
}

// 确认：判定对错
async function confirmAnswer() {
  const st = currentState.value;
  const word = currentWord.value;
  if (!st || !word || st.answered) return;
  // 小灯泡给出答案后确认恒为正确
  if (st.revealed) {
    await finishWord();
    return;
  }
  let correct = false;
  if (mode.value === 1) {
    correct = checkSpelling(st.typed, word.word);
  } else if (mode.value === 2) {
    correct = setsEqual(st.selected, correctIndices(translateOptions.value));
  } else {
    const rightIdx = wordOptions.value.findIndex((o) => o.isCorrect);
    correct = rightIdx >= 0 && st.selected === rightIdx;
  }
  if (correct) {
    await finishWord();
  } else {
    st.answered = false;
    st.isCorrect = null;
    errorMsg.value = mode.value === 1 ? "拼写错误，请重试" : "选择错误，请重试";
    // 练习一重挂载组件以重新聚焦隐藏输入框，便于重试
    if (mode.value === 1) retryCount.value += 1;
  }
}

// 本练习全部完成：出队 → 下一个练习 / 回单词复习页
function finishPracticeMode() {
  if (Array.isArray(modeQueue.value)) {
    modeQueue.value.shift();
  }
  if (Array.isArray(modeQueue.value) && modeQueue.value.length > 0) {
    const nextMode = Number(modeQueue.value[0]);
    mode.value = nextMode;
    currentIndex.value = 0;
    wordStates.value = words.value.map(() => freshState());
    retryCount.value = 0;
    return;
  }
  // 全部练习完成
  alert("本组练习已完成！");
  backToReview();
}

/* ============ 休息提示小窗 ============ */

function onRestContinue() {
  restVisible.value = false;
  advanceToNext();
}

function onRestRest() {
  restVisible.value = false;
  backToReview();
}

/* ============ 导航 ============ */

function backToReview() {
  router
    .push({
      name: "WordReview",
      params: typeId.value && typeId.value !== "all" ? { typeId: typeId.value } : {},
    })
    .catch(() => {});
}

function pauseAndExit() {
  if (advanceTimer) {
    clearTimeout(advanceTimer);
    advanceTimer = null;
  }
  backToReview();
}

/** 返回单词打卡页面（练习中途可随时返回） */
function backToCheckIn() {
  if (advanceTimer) {
    clearTimeout(advanceTimer);
    advanceTimer = null;
  }
  router
    .push({
      name: "WordCheckIn",
      params:
        typeId.value && typeId.value !== "all" ? { typeId: typeId.value } : {},
    })
    .catch(() => {});
}

function goHome() {
  router.push({ name: "Home" }).catch(() => {});
}

function gotoSettings() {
  router.push({ name: "Settings" }).catch(() => {});
}

// 初始化
onMounted(async () => {
  try {
    await wordProgressManager.init();

    // typeId 解析：路由参数（"all" 表示全部类型）
    const rawTypeId = route.params.typeId;
    typeId.value = rawTypeId && rawTypeId !== "all" ? Number(rawTypeId) : "all";

    // 练习类型：query.modes = "1,2,3"
    const rawModes = String(route.query.modes || "1")
      .split(",")
      .map((n) => Number(n))
      .filter((n) => [1, 2, 3].includes(n));
    const modes = rawModes.length > 0 ? rawModes : [1];
    modeQueue.value = [...modes];
    mode.value = modes[0];

    // 练习词 = 记忆本（后端全部已打卡单词），按「词汇类型 + 练习轮次」筛选：
    // 各类型练习轮次 = 该类型全部已打卡单词练习次数的最小值 + 1（第一轮为 1）；
    // 选取练习次数 < 当前轮次的单词（完成该轮练习后轮次自动 +1）。
    const rawPassed = await wordProgressManager.getPassedWords();
    const passedList = Array.isArray(rawPassed) ? rawPassed : [];
    const pv = {};
    for (const w of passedList) {
      pv[String(w.wordId)] = Number(w.practiceCount) || 0;
    }
    practiceCounts.value = pv;

    const minByType = {};
    for (const w of passedList) {
      const t = Number(w.typeId);
      const c = Number(practiceCounts.value[w.wordId]) || 0;
      if (!(t in minByType) || c < minByType[t]) minByType[t] = c;
    }
    const roundByType = {};
    for (const t of Object.keys(minByType)) roundByType[t] = minByType[t] + 1;

    let list = passedList;
    if (typeId.value !== "all") {
      const tid = Number(typeId.value);
      list = list.filter((w) => Number(w.typeId) === tid);
      practiceRound.value = roundByType[tid] ?? 1;
    }
    // 练习选取规则：练习次数 < 该类型当前轮次
    list = list.filter(
      (w) => (Number(practiceCounts.value[w.wordId]) || 0) < (roundByType[Number(w.typeId)] ?? 1)
    );
    // 按 wordId 去重（passed 为义项级扁平行，同词多义项多行；
    // 否则同词每轮练习多次、practice_count 每轮 +N）
    const seenIds = new Set();
    list = list.filter((w) => {
      const id = String(w?.wordId);
      if (seenIds.has(id)) return false;
      seenIds.add(id);
      return true;
    });
    words.value = list;
    currentIndex.value = 0;
    wordStates.value = words.value.map(() => freshState());
    retryCount.value = 0;

    try {
      const prog = await wordProgressManager.getProgress();
      practicedTotal.value = Number(prog?.totalPractice) || 0;
    } catch (e) {
      console.error("获取练习累计数失败:", e);
      practicedTotal.value = 0;
    }
  } catch (error) {
    console.error("练习页初始化失败:", error);
    alert("练习加载失败，请返回重试");
    backToReview();
  } finally {
    loading.value = false;
  }
});

onBeforeUnmount(() => {
  disposed = true;
  if (advanceTimer) {
    clearTimeout(advanceTimer);
    advanceTimer = null;
  }
});
</script>
