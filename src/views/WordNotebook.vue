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
        <!-- 页面标题 -->
        <div class="flex flex-wrap items-center justify-between gap-3 mb-6">
          <div>
            <h1 class="text-2xl font-bold text-gray-800 flex items-center">
              <i class="fas fa-bookmark text-amber-500 mr-3" />
              记忆本
            </h1>
            <p class="text-sm text-gray-500 mt-1">
              全部已打卡单词都在这里，今日打卡的词排在最前
            </p>
          </div>
          <div class="flex items-center gap-3">
            <span
              v-if="!loading"
              class="px-3 py-1 bg-amber-50 text-amber-600 rounded-full text-sm font-semibold"
            >
              共 {{ total }} 词
            </span>
            <!-- 返回单词打卡页面 -->
            <button
              class="px-4 py-2 bg-white border border-gray-300 text-gray-700 rounded-lg hover:bg-amber-50 hover:border-amber-400 hover:text-amber-600 font-medium transition-colors inline-flex items-center gap-2"
              @click="goCheckIn"
            >
              <i class="fas fa-arrow-left" />
              返回单词打卡
            </button>
          </div>
        </div>

        <!-- 加载中（仅首次/空数据时全屏展示，翻页与筛选时保留旧内容避免闪烁） -->
        <div v-if="loading && total === 0" class="text-center py-16 text-gray-500">
          <i class="fas fa-spinner fa-spin text-2xl mr-2" />加载中...
        </div>

        <template v-else-if="total > 0 || hasActiveFilters">
          <!-- 分区一：筛选区 -->
          <div
            class="bg-white rounded-2xl shadow-sm border border-gray-200 p-6 mb-6 animate-fadeIn"
          >
            <div class="space-y-5">
              <!-- 词汇类型筛选 -->
              <div>
                <p class="text-sm font-semibold text-gray-700 mb-2 flex items-center">
                  <i class="fas fa-layer-group text-amber-500 mr-2" />词汇类型
                </p>
                <div class="flex flex-wrap gap-2">
                  <button
                    :class="typeAll ? chipOn : chipOff"
                    @click="selectTypeAll"
                  >
                    全部
                  </button>
                  <button
                    v-for="tn in typeNames"
                    :key="tn"
                    :class="
                      !typeAll && selectedTypes.includes(tn) ? chipOn : chipOff
                    "
                    @click="toggleType(tn)"
                  >
                    {{ tn }}
                  </button>
                </div>
              </div>

              <!-- 词性筛选 -->
              <div>
                <p class="text-sm font-semibold text-gray-700 mb-2 flex items-center">
                  <i class="fas fa-tag text-amber-500 mr-2" />词性
                </p>
                <div class="flex flex-wrap gap-2">
                  <button
                    :class="posAll ? chipOn : chipOff"
                    @click="selectPosAll"
                  >
                    全部
                  </button>
                  <button
                    v-for="pn in posNames"
                    :key="pn"
                    :class="
                      !posAll && selectedPos.includes(pn) ? chipOn : chipOff
                    "
                    @click="togglePos(pn)"
                  >
                    {{ pn }}
                  </button>
                </div>
              </div>

              <!-- 状态筛选：复习维度 + 收藏维度（维度内并集、维度间交集） -->
              <div>
                <p class="text-sm font-semibold text-gray-700 mb-2 flex items-center">
                  <i class="fas fa-filter text-amber-500 mr-2" />状态
                </p>
                <div class="flex flex-col md:flex-row md:items-center gap-3">
                  <div class="flex items-center gap-2">
                    <span class="text-sm text-gray-500 mr-1">复习：</span>
                    <button
                      :class="
                        reviewFilter.includes('unreviewed') ? chipOn : chipOff
                      "
                      @click="toggleReviewFilter('unreviewed')"
                    >
                      未复习
                    </button>
                    <button
                      :class="
                        reviewFilter.includes('reviewed') ? chipOn : chipOff
                      "
                      @click="toggleReviewFilter('reviewed')"
                    >
                      已复习
                    </button>
                  </div>
                  <div class="flex items-center gap-2">
                    <span class="text-sm text-gray-500 mr-1">收藏：</span>
                    <button
                      :class="
                        starFilter.includes('unstarred') ? chipOn : chipOff
                      "
                      @click="toggleStarFilter('unstarred')"
                    >
                      未收藏
                    </button>
                    <button
                      :class="starFilter.includes('starred') ? chipOn : chipOff"
                      @click="toggleStarFilter('starred')"
                    >
                      已收藏
                    </button>
                  </div>
                </div>
              </div>

              <!-- 重置筛选 -->
              <div class="pt-2 border-t border-gray-100 flex justify-end">
                <button
                  class="px-4 py-2 border border-gray-300 text-gray-600 rounded-lg hover:bg-gray-50 font-medium transition-colors flex items-center gap-2"
                  @click="resetFilters"
                >
                  <i class="fas fa-rotate-left" />重置筛选
                </button>
              </div>
            </div>
          </div>

          <!-- 分区二 + 分区三：表头行 + 单词列表 -->
          <div
            class="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden animate-fadeIn"
          >
            <!-- 表头行：单词 | 词汇类型 | 词性 | 状态（复习） | 状态（收藏） -->
            <div
              class="grid grid-cols-12 gap-4 px-6 py-3 bg-gray-100 border-b border-gray-200 text-xs font-bold text-gray-500"
            >
              <span class="col-span-2">单词</span>
              <span class="col-span-3">词汇类型</span>
              <span class="col-span-2">词性</span>
              <span class="col-span-3">状态（复习）</span>
              <span class="col-span-2">状态（收藏）</span>
            </div>

            <!-- 单词行 -->
            <div class="divide-y divide-gray-100">
              <div
                v-for="row in rows"
                :key="row.wordId"
                class="grid grid-cols-12 gap-4 px-6 py-4 items-center hover:bg-amber-50/60 transition-colors"
              >
                <!-- 单词拼写 + 音标 -->
                <div class="col-span-2 min-w-0">
                  <p class="text-xl font-bold text-gray-800 break-all leading-tight">
                    {{ row.word }}
                  </p>
                  <p class="text-xs text-gray-400 font-mono mt-0.5 truncate">
                    {{ row.phonetic || "" }}
                  </p>
                </div>

                <!-- 词汇类型 -->
                <div class="col-span-3 flex items-center min-w-0">
                  <span
                    class="inline-block px-2.5 py-1 bg-amber-50 text-amber-600 rounded-md text-xs font-semibold truncate"
                  >
                    {{ row.typeName || "—" }}
                  </span>
                </div>

                <!-- 词性 -->
                <div class="col-span-2 flex items-center min-w-0">
                  <span
                    class="inline-block px-2.5 py-1 bg-gray-100 text-gray-600 rounded-md text-xs font-semibold truncate"
                  >
                    {{ row.partOfSpeech || "—" }}
                  </span>
                </div>

                <!-- 复习状态（只读，次数模型） -->
                <div class="col-span-3 flex items-center min-w-0">
                  <span
                    v-if="row.reviewCount > 0"
                    class="text-sm font-medium text-emerald-600 flex items-center gap-1.5"
                  >
                    已复习{{ timesLabel(row.reviewCount) }}
                    <i class="fas fa-check text-blue-500 text-xs" />
                  </span>
                  <span v-else class="text-sm text-gray-400">未复习</span>
                </div>

                <!-- 收藏星标（可点击切换） -->
                <div class="col-span-2 flex items-center">
                  <button
                    class="w-9 h-9 rounded-lg flex items-center justify-center hover:bg-amber-100 transition-colors"
                    :aria-label="row.starred ? '取消收藏 ' + row.word : '收藏 ' + row.word"
                    @click="toggleStarRow(row)"
                  >
                    <i
                      v-if="row.starred"
                      class="fas fa-star text-yellow-500 text-xl"
                    />
                    <i
                      v-else
                      class="far fa-star text-gray-400 text-xl hover:text-yellow-400 transition-colors"
                    />
                  </button>
                </div>
              </div>
            </div>

            <!-- 筛选后无结果 -->
            <div
              v-if="rows.length === 0"
              class="px-6 py-16 text-center text-gray-400"
            >
              <i class="fas fa-search text-4xl mb-4" />
              <p class="mb-4">没有符合筛选条件的单词，试试调整或重置筛选</p>
              <button
                class="px-4 py-2 border border-amber-400 text-amber-500 rounded-lg hover:bg-amber-50 font-medium transition-colors"
                @click="resetFilters"
              >
                <i class="fas fa-rotate-left mr-2" />重置筛选
              </button>
            </div>
          </div>

          <!-- 分页控制 -->
          <div
            v-if="total > 0"
            class="flex flex-wrap items-center justify-between gap-3 px-6 py-4 border-t border-gray-200 bg-gray-50"
          >
            <span class="text-sm text-gray-500">
              第 {{ page }} / {{ totalPages || 1 }} 页 · 共 {{ total }} 词
            </span>
            <div class="flex items-center gap-2">
              <button
                class="px-4 py-2 bg-white border border-gray-300 text-gray-700 rounded-lg hover:bg-amber-50 hover:border-amber-400 hover:text-amber-600 font-medium transition-colors disabled:opacity-40 disabled:cursor-not-allowed disabled:hover:bg-white disabled:hover:border-gray-300 disabled:hover:text-gray-700"
                :disabled="page <= 1 || loading"
                @click="goPage(page - 1)"
              >
                <i class="fas fa-chevron-left mr-1" />上一页
              </button>
              <button
                class="px-4 py-2 bg-white border border-gray-300 text-gray-700 rounded-lg hover:bg-amber-50 hover:border-amber-400 hover:text-amber-600 font-medium transition-colors disabled:opacity-40 disabled:cursor-not-allowed disabled:hover:bg-white disabled:hover:border-gray-300 disabled:hover:text-gray-700"
                :disabled="page >= totalPages || loading"
                @click="goPage(page + 1)"
              >
                下一页<i class="fas fa-chevron-right ml-1" />
              </button>
            </div>
          </div>
        </template>

        <!-- 空态：还没有已打卡的单词 -->
        <div
          v-else
          class="bg-white rounded-2xl shadow-sm border border-gray-200 p-16 text-center animate-fadeIn"
        >
          <i class="fas fa-book-open text-7xl text-amber-300 mb-6" />
          <p class="text-xl font-bold text-gray-700 mb-2">
            还没有已打卡的单词
          </p>
          <p class="text-gray-500 mb-6">
            完成单词打卡后，单词会自动收录到记忆本
          </p>
          <button
            class="px-6 py-3 rounded-xl bg-gradient-to-r from-amber-400 to-orange-500 text-white font-semibold hover:from-amber-500 hover:to-orange-600 transition-all shadow-md inline-flex items-center gap-2"
            @click="goCheckIn"
          >
            <i class="fas fa-play" />
            去学习
          </button>
        </div>
      </div>
    </main>

    <!-- 底部导航栏 -->
    <EndBar />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import NavBar from "@/components/common/NavBar.vue";
import ActionButtons from "@/components/common/ActionButtons.vue";
import EndBar from "@/components/common/EndBar.vue";
import { wordProgressManager } from "@/utils/wordData.js";
import { timesLabel } from "@/utils/wordExercise.js";
import { buildWordNav } from "@/utils/wordNav.js";

const router = useRouter();

/* ============ 导航骨架 ============ */

const navItems = buildWordNav("单词打卡", router);

function goHome() {
  router.push({ name: "Home" }).catch(() => {});
}

function gotoSettings() {
  router.push({ name: "Settings" }).catch(() => {});
}

function goCheckIn() {
  router.push({ name: "WordCheckIn" }).catch(() => {});
}

/* ============ 数据加载（分页查询，服务端筛选 + PageHelper） ============ */

const loading = ref(false);
const rows = ref([]);
const typeList = ref([]);

const page = ref(1);
const pageSize = ref(20);
const total = ref(0);
const totalPages = ref(0);

/** typeId → 词汇类型名 */
function typeNameOf(typeId) {
  if (typeId === undefined || typeId === null) return "";
  const matched = typeList.value.find(
    (t) => Number(t.typeId) === Number(typeId)
  );
  return matched?.name || "";
}

/** Word Row → 行数据 */
function buildRow(src) {
  const wordId = src?.wordId;
  return {
    wordId,
    word: src?.word || "",
    phonetic: src?.phonetic || "",
    partOfSpeech: src?.partOfSpeech || "",
    typeId: src?.typeId,
    typeName: typeNameOf(src?.typeId),
    reviewCount: Number(src?.reviewCount) || 0,
    starred: !!src?.starred,
  };
}

/** 当前页查询参数（筛选状态 → 后端查询参数） */
function buildQueryParams() {
  const params = { page: page.value, pageSize: pageSize.value };

  if (!typeAll.value && selectedTypes.value.length > 0) {
    const ids = selectedTypes.value
      .map((name) => typeList.value.find((t) => t?.name === name)?.typeId)
      .filter((id) => id !== undefined && id !== null);
    if (ids.length > 0) {
      params.typeIds = ids.join(",");
    }
  }
  if (!posAll.value && selectedPos.value.length > 0) {
    params.pos = selectedPos.value.join(",");
  }
  if (reviewFilter.value.length === 1) {
    params.reviewed = reviewFilter.value[0];
  }
  if (starFilter.value.length === 1) {
    params.starred = starFilter.value[0];
  }
  return params;
}

/** 加载当前页（服务端分页 + 筛选；今日打卡词因 passed_at DESC 自然排最前） */
async function loadPage() {
  loading.value = true;
  try {
    const data = await wordProgressManager.getPassedWordsPage(
      buildQueryParams()
    );
    const list = Array.isArray(data?.list) ? data.list : [];
    total.value = Number(data?.total) || 0;
    totalPages.value = Number(data?.totalPages) || 0;

    // 按 wordId 去重（义项级扁平行 → 记忆本一词一行）
    const ordered = [];
    const seen = new Set();
    for (const w of list) {
      const id = String(w?.wordId);
      if (seen.has(id)) continue;
      seen.add(id);
      ordered.push(buildRow(w));
    }
    rows.value = ordered;
  } catch (error) {
    console.error("加载记忆本失败:", error);
    alert("加载记忆本失败");
    rows.value = [];
    total.value = 0;
    totalPages.value = 0;
  } finally {
    loading.value = false;
  }
}

/** 翻页（页码已在按钮层钳制；越界时后端 reasonable=true 会兜底返回尾页） */
function goPage(target) {
  if (target < 1) target = 1;
  if (totalPages.value > 0 && target > totalPages.value) {
    target = totalPages.value;
  }
  page.value = target;
  loadPage();
  window.scrollTo({ top: 0, behavior: "smooth" });
}

/** 筛选条件变化 → 回到第一页并重新查询 */
function applyFilters() {
  page.value = 1;
  loadPage();
}

onMounted(async () => {
  try {
    await wordProgressManager.init();
    typeList.value = await wordProgressManager.getWordTypeList();
  } catch (error) {
    console.error("加载词汇类型失败:", error);
  }
  loadPage();
});

/* ============ 筛选状态（实时 computed 过滤） ============ */

const typeAll = ref(true);
const selectedTypes = ref([]);

const posAll = ref(true);
const selectedPos = ref([]);

const reviewFilter = ref([]); // 'unreviewed' | 'reviewed'
const starFilter = ref([]); // 'unstarred' | 'starred'

// 词汇类型名列表（完整词库列表，与行数据无关）
const typeNames = computed(() => {
  const seen = new Set();
  const names = [];
  for (const t of typeList.value) {
    const name = t?.name;
    if (!name || seen.has(name)) continue;
    seen.add(name);
    names.push(name);
  }
  return names;
});

// 固定 10 个词性类别及其映射键
const POS_CATEGORIES = [
  { name: "名词", keys: ["n", "noun"] },
  { name: "动词", keys: ["v", "vt", "vi", "verb"] },
  { name: "形容词", keys: ["adj", "a"] },
  { name: "副词", keys: ["adv", "ad"] },
  { name: "代词", keys: ["pron"] },
  { name: "介词", keys: ["prep"] },
  { name: "连词", keys: ["conj"] },
  { name: "数词", keys: ["num"] },
  { name: "冠词", keys: ["art"] },
  { name: "感叹词", keys: ["int", "interj"] },
];

/** 词性归一化（trim、去点号、小写）后映射为固定类别；无法映射返回空串 */
function posCategoryOf(pos) {
  const p = String(pos ?? "").trim().toLowerCase().replace(/\./g, "");
  if (!p) return "";
  for (const c of POS_CATEGORIES) {
    if (c.keys.includes(p)) return c.name;
  }
  return "";
}

// 词性筛选选项：固定 10 类；当前页存在无法映射的行或"其他"处于选中态时追加"其他"
const posNames = computed(() => {
  const names = POS_CATEGORIES.map((c) => c.name);
  const hasOther =
    selectedPos.value.includes("其他") ||
    rows.value.some((r) => !posCategoryOf(r.partOfSpeech));
  if (hasOther) names.push("其他");
  return names;
});

// chips 样式（显式 class 映射，不动态拼接）
const chipOn =
  "px-3 py-1.5 rounded-full text-sm font-medium bg-amber-500 text-white shadow-sm transition-colors";
const chipOff =
  "px-3 py-1.5 rounded-full text-sm font-medium bg-gray-100 text-gray-600 hover:bg-amber-100 hover:text-amber-600 transition-colors";

// 是否有激活中的筛选条件（用于「筛选结果为空」时仍显示筛选区，便于重置）
const hasActiveFilters = computed(
  () =>
    !typeAll.value ||
    !posAll.value ||
    reviewFilter.value.length > 0 ||
    starFilter.value.length > 0
);

function selectTypeAll() {
  typeAll.value = true;
  selectedTypes.value = [];
  applyFilters();
}

function toggleType(name) {
  typeAll.value = false;
  const i = selectedTypes.value.indexOf(name);
  if (i >= 0) selectedTypes.value.splice(i, 1);
  else selectedTypes.value.push(name);
  if (selectedTypes.value.length === 0) typeAll.value = true;
  applyFilters();
}

function selectPosAll() {
  posAll.value = true;
  selectedPos.value = [];
  applyFilters();
}

function togglePos(name) {
  posAll.value = false;
  const i = selectedPos.value.indexOf(name);
  if (i >= 0) selectedPos.value.splice(i, 1);
  else selectedPos.value.push(name);
  if (selectedPos.value.length === 0) posAll.value = true;
  applyFilters();
}

function toggleReviewFilter(key) {
  const i = reviewFilter.value.indexOf(key);
  if (i >= 0) reviewFilter.value.splice(i, 1);
  else reviewFilter.value.push(key);
  applyFilters();
}

function toggleStarFilter(key) {
  const i = starFilter.value.indexOf(key);
  if (i >= 0) starFilter.value.splice(i, 1);
  else starFilter.value.push(key);
  applyFilters();
}

function resetFilters() {
  typeAll.value = true;
  selectedTypes.value = [];
  posAll.value = true;
  selectedPos.value = [];
  reviewFilter.value = [];
  starFilter.value = [];
  applyFilters();
}

/* ============ 收藏切换（仅该行刷新） ============ */

async function toggleStarRow(row) {
  const next = !row.starred;
  const result = next
    ? await wordProgressManager.starWord(row.wordId, row.typeId)
    : await wordProgressManager.unstarWord(row.wordId);
  if (result && result.success) {
    row.starred = next;
  } else {
    alert(next ? "收藏失败，请重试" : "取消收藏失败，请重试");
  }
}
</script>
