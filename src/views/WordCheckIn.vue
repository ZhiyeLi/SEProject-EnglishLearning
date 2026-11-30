<template>
  <div class="min-h-screen bg-gray-50 flex flex-col">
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
        <!-- 加载中 -->
        <div v-if="!currentType" class="text-center py-16 text-gray-500">
          <i class="fas fa-spinner fa-spin text-2xl mr-2" />加载中...
        </div>

        <div v-else class="space-y-6">
          <!-- 区块一：词类型信息块 -->
          <section
            class="bg-white rounded-2xl shadow-sm border border-gray-200 p-6"
          >
            <div>
              <h1 class="text-3xl font-bold text-gray-800 flex items-center">
                <i class="fas fa-book text-emerald-500 mr-3" />{{
                  currentType.name
                }}
              </h1>
              <p class="mt-1 text-gray-500">
                <i class="fas fa-list mr-1" />总词汇数：{{ totalWords }}
              </p>
            </div>

            <div class="mt-6">
              <!-- 已打卡/总词数大数字 -->
              <div class="flex items-baseline gap-1.5">
                <span class="text-5xl font-extrabold text-gray-800">{{
                  passedCount
                }}</span>
                <span class="text-2xl font-semibold text-gray-400"
                  >/ {{ totalWords }}</span
                >
              </div>

              <!-- 进度条 -->
              <div class="mt-4 h-3 bg-gray-200 rounded-full overflow-hidden">
                <div
                  class="h-full bg-gradient-to-r from-emerald-400 to-teal-500 rounded-full transition-all duration-500"
                  :style="{ width: progressWidth }"
                />
              </div>

              <!-- 条右下方百分比（保留两位小数） -->
              <div class="flex justify-end mt-1.5">
                <span class="text-sm font-bold text-emerald-600"
                  >{{ progressPercent }}%</span
                >
              </div>

              <!-- 切换词汇类型 -->
              <div class="mt-5">
                <button
                  class="px-4 py-2 border-2 border-emerald-500 text-emerald-600 rounded-lg font-semibold hover:bg-emerald-50 transition-all"
                  @click="switchWordType"
                >
                  <i class="fas fa-exchange-alt mr-2" />切换词汇类型
                </button>
              </div>
            </div>
          </section>

          <!-- 区块二：打卡计划块 -->
          <section
            class="bg-white rounded-2xl shadow-sm border border-gray-200 p-6"
          >
            <h2 class="text-xl font-bold text-gray-800 flex items-center">
              <i class="fas fa-calendar-check text-emerald-500 mr-2" />打卡计划
            </h2>

            <!-- 无计划：醒目提示 + 制订按钮 -->
            <div v-if="!currentPlan" class="mt-4 text-center py-10">
              <div
                class="w-16 h-16 mx-auto rounded-full bg-emerald-50 flex items-center justify-center mb-4"
              >
                <i class="fas fa-calendar-plus text-3xl text-emerald-400" />
              </div>
              <p class="text-2xl font-bold text-gray-700">
                你还没有制订打卡计划
              </p>
              <p class="mt-2 text-gray-500">
                制订计划后即可开始每日单词打卡，坚持每天进步一点点
              </p>
              <button
                class="mt-6 px-6 py-3 bg-gradient-to-r from-emerald-500 to-teal-600 text-white font-bold rounded-xl hover:shadow-lg transition-all"
                @click="openCreatePlan"
              >
                <i class="fas fa-calendar-check mr-2" />制订打卡计划
              </button>
            </div>

            <!-- 有计划：词数大字 + 三项信息 + 修改按钮 -->
            <div v-else class="mt-4">
              <p class="text-4xl font-extrabold text-emerald-600">
                {{ wordsPerDay
                }}<span class="text-xl font-semibold text-gray-500">
                  单词/天</span
                >
              </p>
              <div class="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div class="p-4 bg-emerald-50 rounded-xl border border-emerald-100">
                  <p class="text-sm text-gray-500 flex items-center">
                    <i class="fas fa-flag-checkered text-emerald-500 mr-1.5" />最快完成
                  </p>
                  <p class="mt-1 text-2xl font-bold text-gray-800">
                    {{ fastestDays
                    }}<span class="text-sm font-semibold text-gray-500"> 天</span>
                  </p>
                </div>
                <div class="p-4 bg-blue-50 rounded-xl border border-blue-100">
                  <p class="text-sm text-gray-500 flex items-center">
                    <i class="fas fa-hourglass-half text-blue-500 mr-1.5" />最快截止日期
                  </p>
                  <p class="mt-1 text-2xl font-bold text-gray-800">
                    {{ deadlineDate || "—" }}
                  </p>
                </div>
                <div class="p-4 bg-orange-50 rounded-xl border border-orange-100">
                  <p class="text-sm text-gray-500 flex items-center">
                    <i class="fas fa-fire text-orange-500 mr-1.5" />连续打卡
                  </p>
                  <p class="mt-1 text-2xl font-bold text-gray-800">
                    {{ consecutiveDays
                    }}<span class="text-sm font-semibold text-gray-500"> 天</span>
                  </p>
                </div>
              </div>
              <div class="mt-4">
                <button
                  class="px-4 py-2 border-2 border-emerald-500 text-emerald-600 rounded-lg font-semibold hover:bg-emerald-50 transition-all"
                  @click="openEditPlan"
                >
                  <i class="fas fa-pen mr-2" />修改计划
                </button>
              </div>
            </div>
          </section>

          <!-- 区块三：打卡信息块 -->
          <section
            class="bg-white rounded-2xl shadow-sm border border-gray-200 p-6"
          >
            <h2 class="text-xl font-bold text-gray-800 flex items-center">
              <i class="fas fa-play-circle text-emerald-500 mr-2" />今日打卡
            </h2>

            <!-- 今日已打卡进度 X / 计划 Y -->
            <div class="mt-4 flex items-center justify-between">
              <span class="text-gray-600">今日已打卡</span>
              <span class="text-lg font-bold text-gray-800"
                >{{ learnedCount
                }}<span class="text-base font-semibold text-gray-500">
                  / 计划 {{ planTotal }} 词</span
                ></span
              >
            </div>
            <div class="mt-2 h-2 bg-gray-200 rounded-full overflow-hidden">
              <div
                class="h-full bg-gradient-to-r from-emerald-400 to-teal-500 rounded-full transition-all duration-500"
                :style="{ width: sessionPercent }"
              />
            </div>

            <!-- 超额打卡提示 -->
            <p
              v-if="isOverCheck"
              class="mt-2 text-sm text-amber-600 flex items-center"
            >
              <i class="fas fa-trophy mr-1" />已超额完成今日计划，正在超额打卡中
            </p>

            <!-- 按钮行：开始打卡 / 继续打卡（与"恢复进度"合并：仅当日会话属于当前词汇类型时显示"继续打卡"） -->
            <div class="mt-4 flex flex-wrap gap-3">
              <button
                :class="checkInBtnClass"
                :disabled="!canCheckIn"
                @click="startCheckIn"
              >
                <i :class="checkInBtnIcon" class="mr-2" />{{ checkInBtnLabel }}
              </button>
            </div>

            <p v-if="!currentPlan" class="mt-3 text-sm text-gray-500">
              <i class="fas fa-info-circle mr-1" />请先制订打卡计划后再开始打卡
            </p>
          </section>

          <!-- 区块四：复习块 -->
          <section
            class="bg-white rounded-2xl shadow-sm border border-gray-200 p-6"
          >
            <h2 class="text-xl font-bold text-gray-800 flex items-center">
              <i class="fas fa-redo text-blue-500 mr-2" />单词复习
            </h2>

            <!-- 复习统计 / 空态文案 -->
            <p v-if="reviewY > 0" class="mt-4 text-lg text-gray-700">
              记忆本已复习
              <span class="text-2xl font-extrabold text-blue-600">{{
                reviewX
              }}</span>
              <span class="text-gray-400 mx-1">/</span>
              共
              <span class="text-2xl font-extrabold text-blue-600">{{
                reviewY
              }}</span>
              <span class="text-gray-500"> 词</span>
            </p>
            <p v-else class="mt-4 text-gray-400 flex items-center">
              <i class="fas fa-inbox mr-2" />记忆本还没有已打卡单词，无可复习内容
            </p>
            <div class="mt-4 flex flex-wrap gap-3">
              <button
                v-if="reviewY > 0"
                class="px-5 py-2.5 bg-blue-500 text-white font-semibold rounded-lg hover:bg-blue-600 transition-all"
                @click="startReview"
              >
                <i class="fas fa-redo mr-2" />复习与练习
              </button>
              <button
                class="px-5 py-2.5 bg-amber-500 text-white font-semibold rounded-lg hover:bg-amber-600 transition-all"
                @click="gotoNotebook"
              >
                <i class="fas fa-bookmark mr-2" />查看记忆本
              </button>
            </div>
          </section>
        </div>
      </div>
    </main>

    <!-- 打卡计划小窗 -->
    <PlanModal
      :visible="planModalVisible"
      :edit-mode="planModalEdit"
      :initial-value="Number(currentPlan?.wordsPerDay) || 20"
      @close="planModalVisible = false"
      @confirm="onPlanConfirm"
    />

    <!-- 底部导航栏 -->
    <EndBar />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from "vue";
import { useRouter, useRoute } from "vue-router";
import { wordProgressManager } from "@/utils/wordData.js";
import { buildWordNav } from "@/utils/wordNav.js";
import { buildCheckInQueue, todayStr } from "@/utils/wordCheckInSession.js";
import NavBar from "@/components/common/NavBar.vue";
import ActionButtons from "@/components/common/ActionButtons.vue";
import EndBar from "@/components/common/EndBar.vue";
import PlanModal from "@/components/word/PlanModal.vue";

const router = useRouter();
const route = useRoute();

/* ============ 数据 ============ */

const currentType = ref(null);
const currentProgress = ref({ passedCount: 0, passedWords: [] });
const currentPlan = ref(null);
const consecutiveDays = ref(0);

// 今日已打卡单词（后端 checkin_records learn 流水，Word Row 数组）
const todayWords = ref([]);
// 记忆本全部已打卡单词（后端 passed 行；复习块统计用，含 reviewCount）
const notebookWords = ref([]);

// 弹窗状态
const planModalVisible = ref(false);
const planModalEdit = ref(false);
const creating = ref(false);

/* ============ 导航项 ============ */

const navItems = buildWordNav("单词打卡", router);

/* ============ 区块一：词类型信息 ============ */

const passedCount = computed(
  () => Number(currentProgress.value?.passedCount) || 0
);
const totalWords = computed(() => Number(currentType.value?.totalWords) || 0);

// 百分比保留两位小数
const progressPercent = computed(() => {
  if (!totalWords.value) return "0.00";
  return ((passedCount.value / totalWords.value) * 100).toFixed(2);
});

const progressWidth = computed(() => {
  if (!totalWords.value) return "0%";
  const pct = Math.min(100, (passedCount.value / totalWords.value) * 100);
  return pct.toFixed(2) + "%";
});

/* ============ 区块二：打卡计划 ============ */

const wordsPerDay = computed(() => Number(currentPlan.value?.wordsPerDay) || 0);

// 最快完成天数 = ceil(剩余未打卡词数 / 每天词数)，实时按当前类型进度计算
const fastestDays = computed(() => {
  if (!wordsPerDay.value) return 0;
  const remaining = Math.max(0, totalWords.value - passedCount.value);
  if (!remaining) return 0;
  return Math.ceil(remaining / wordsPerDay.value);
});

// 最快截止日期 = 今天 + 最快完成天数（实时计算）
const deadlineDate = computed(() => {
  if (!currentPlan.value || !wordsPerDay.value) return "";
  return addDays(todayStr(), fastestDays.value);
});

/* ============ 区块三：打卡信息 ============ */

// 今日计划词数（= 当前类型计划的 wordsPerDay；无计划为 0）
const planTotal = computed(() => wordsPerDay.value || 0);

// 今日已打卡数（按当前词汇类型统计，按 wordId 去重——today-words 为义项级扁平行，
// 多义项词多行，权威口径 = 当日 learn 流水 COUNT(DISTINCT word_id)）
const learnedCount = computed(() => {
  const tid = Number(currentType.value?.typeId);
  const list = tid
    ? todayWords.value.filter((w) => Number(w.typeId) === tid)
    : todayWords.value;
  return new Set(list.map((w) => Number(w.wordId))).size;
});

// 是否处于超额打卡阶段（今日已打卡数超过计划词数）
const isOverCheck = computed(
  () => planTotal.value > 0 && learnedCount.value > planTotal.value
);

// 今日已打卡进度条（超额后封顶 100%）
const sessionPercent = computed(() => {
  if (!planTotal.value) return "0%";
  const pct = Math.min(100, (learnedCount.value / planTotal.value) * 100);
  return pct.toFixed(2) + "%";
});

// 开始打卡：有计划即可点击。无会话概念——学习页每次进入都由后端数据重建队列
// 并定位到第一个今日未打卡的词，按钮恒为"开始打卡"。
const canCheckIn = computed(() => !!currentPlan.value && !creating.value);

const checkInBtnLabel = computed(() => "开始打卡");
const checkInBtnIcon = computed(() => "fas fa-play");

// 按钮样式映射（Tailwind 类名不动态拼接，用显式 class 映射）
const checkInBtnClass = computed(() =>
  canCheckIn.value
    ? "px-5 py-2.5 bg-gradient-to-r from-emerald-500 to-teal-600 text-white font-semibold rounded-lg hover:shadow-lg transition-all"
    : "px-5 py-2.5 bg-gray-300 text-white font-semibold rounded-lg cursor-not-allowed transition-all"
);

/* ============ 区块四：复习（复习词来自记忆本） ============ */

// 记忆本按 wordId 去重（passed 为义项级扁平行，同词多义项多行；统计按词数口径）
const notebookDistinct = computed(() => {
  const seen = new Set();
  return notebookWords.value.filter((w) => {
    const id = Number(w?.wordId);
    if (!Number.isFinite(id) || seen.has(id)) return false;
    seen.add(id);
    return true;
  });
});

const reviewY = computed(() => notebookDistinct.value.length);
// 已复习单词数：reviewCount 来自后端 passed 行
const reviewX = computed(
  () =>
    notebookDistinct.value.filter((w) => (Number(w.reviewCount) || 0) > 0)
      .length
);

/* ============ 生命周期与路由监听 ============ */

onMounted(async () => {
  try {
    // 初始化数据
    await wordProgressManager.init();

    // 优先从路由参数获取 typeId，然后从后端获取已选择的类型
    let typeId = route.params.typeId;

    if (!typeId) {
      try {
        const selectedTypeData = await wordProgressManager.getSelectedType();
        typeId = selectedTypeData;
      } catch (error) {
        console.error("获取已选择的类型失败:", error);
      }
    }

    if (!typeId) {
      console.warn("未选择词汇类型，重定向到类型选择页面");
      router.push({ name: "WordTypeSelection" }).catch(() => {});
      return;
    }

    await loadDataForType(typeId);
  } catch (error) {
    console.error("初始化失败:", error);
    router.push({ name: "WordTypeSelection" }).catch(() => {});
  }
});

// 监听路由参数变化，typeId 改变时重新加载
watch(
  () => route.params.typeId,
  async (newTypeId) => {
    if (newTypeId) {
      try {
        await loadDataForType(newTypeId);
      } catch (error) {
        console.error("切换词汇类型失败:", error);
        router.push({ name: "WordTypeSelection" }).catch(() => {});
      }
    }
  }
);

/**
 * 加载指定类型的打卡数据（数据来源：后端类型列表 / 进度 / 计划 /
 * 今日已打卡单词 / 已打卡单词列表）
 */
async function loadDataForType(typeId) {
  typeId = Number(typeId);

  const typeList = await wordProgressManager.getWordTypeList();
  const typeObj = typeList.find((t) => Number(t.typeId) === Number(typeId));

  if (!typeObj) {
    console.warn(`找不到对应的词汇类型: ${typeId}`);
    router.push({ name: "WordTypeSelection" }).catch(() => {});
    return;
  }

  currentType.value = {
    typeId: typeObj.typeId,
    name: typeObj.name,
    totalWords: typeObj.totalWords,
  };

  // 拉取全量进度，取当前类型的进度
  const allProgress = await wordProgressManager.getProgress();
  const typeIdNum = typeObj.typeId;
  currentProgress.value =
    (allProgress && allProgress[typeIdNum]) || {
      passedCount: 0,
      passedWords: [],
    };

  // 获取当前词汇类型自己的打卡计划（各类型计划互相独立）
  currentPlan.value = await wordProgressManager.getPlan(typeIdNum);

  // 记忆本单词（复习块统计：复习词来自后端 passed 单词行）
  try {
    const rawPassed = await wordProgressManager.getPassedWords();
    notebookWords.value = Array.isArray(rawPassed) ? rawPassed : [];
  } catch (error) {
    console.error("获取记忆本单词失败:", error);
    notebookWords.value = [];
  }

  // 今日已打卡单词（后端 checkin_records learn 流水）
  try {
    todayWords.value = await wordProgressManager.getTodayWords(typeIdNum);
  } catch (error) {
    console.error("获取今日已打卡单词失败:", error);
    todayWords.value = [];
  }

  // 连续打卡天数（只读接口）
  try {
    consecutiveDays.value =
      await wordProgressManager.getConsecutiveCheckInDays();
  } catch (error) {
    console.error("获取连续打卡天数失败:", error);
  }
}

/* ============ 日期工具（页面内） ============ */

function formatDate(d) {
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${m}-${day}`;
}

/** dateStr（YYYY-MM-DD）加 n 天 */
function addDays(dateStr, n) {
  const d = new Date(dateStr + "T00:00:00");
  d.setDate(d.getDate() + (Number(n) || 0));
  return formatDate(d);
}

/* ============ 交互 ============ */

function openCreatePlan() {
  planModalEdit.value = false;
  planModalVisible.value = true;
}

function openEditPlan() {
  planModalEdit.value = true;
  planModalVisible.value = true;
}

/**
 * PlanModal confirm(value) → createPlan（后端 checkin_plans）→ 刷新计划块
 */
async function onPlanConfirm(value) {
  const typeId = Number(currentType.value?.typeId);
  try {
    const plan = await wordProgressManager.createPlan(typeId, value);

    if (plan?.error) {
      console.error("创建打卡计划失败:", plan.error);
      alert(plan.error);
      return;
    }

    currentPlan.value = plan;

    planModalVisible.value = false;
  } catch (error) {
    console.error("创建打卡计划失败:", error);
    alert("创建计划失败，请稍后重试");
  }
}

/**
 * 开始打卡 → WordLearn。
 * 无会话概念：学习页每次进入都由后端数据重建队列（未打卡优先 → 今日已打卡 → 全部已打卡）
 * 并定位到第一个今日未打卡的词；完成当日计划后仍可继续超额打卡，每 50 个超额单词弹休息提示。
 */
async function startCheckIn() {
  const typeId = Number(currentType.value?.typeId);

  creating.value = true;
  try {
    // 单词队列：未打卡单词优先；该类型单词全部打卡完成后回填已打卡单词（超额复盘），
    // 保证完成当日计划后再次点击仍可继续超额打卡，不再提示切换词汇类型
    const groups = await buildCheckInQueue(typeId);

    if (!groups.length) {
      alert("该词汇类型暂无单词，可切换其他词汇类型继续学习");
      return;
    }

    router.push({ name: "WordLearn", params: { typeId } }).catch(() => {});
  } catch (error) {
    console.error("开始打卡失败:", error);
    alert("获取单词失败，请稍后重试");
  } finally {
    creating.value = false;
  }
}

/**
 * 复习与练习 → WordReview（含单词复习 / 单词练习两个 Tab）
 */
function startReview() {
  const typeId = currentType.value?.typeId;
  router.push({ name: "WordReview", params: { typeId } }).catch(() => {});
}

/**
 * 查看记忆本 → WordNotebook
 */
function gotoNotebook() {
  router.push({ name: "WordNotebook" }).catch(() => {});
}

/**
 * 切换词汇类型 → WordTypeSelection。
 * 已打卡进度在后端（checkin_records/user_word_progress），切换类型不影响；
 * 学习页无本地会话，重进任意类型都会由后端数据重建队列。
 */
function switchWordType() {
  router.push({ name: "WordTypeSelection" }).catch(() => {});
}

/**
 * 返回首页
 */
function goHome() {
  router.push({ name: "Home" }).catch(() => {});
}

/**
 * 跳转到设置页面
 */
function gotoSettings() {
  router.push({ name: "Settings" }).catch(() => {});
}
</script>
