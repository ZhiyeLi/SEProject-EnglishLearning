<template>
  <div
    v-if="visible"
    class="fixed inset-0 bg-black/50 flex items-center justify-center z-[60] p-4"
    @click="emit('close')"
  >
    <div
      class="bg-white rounded-2xl shadow-2xl w-full max-w-md p-8 animate-fadeIn z-50 pointer-events-auto"
      @click.stop
    >
      <div class="flex justify-between items-center mb-2">
        <h2 class="text-2xl font-bold text-gray-800 flex items-center">
          <i class="fas fa-calendar-check text-emerald-500 mr-3" />
          {{ editMode ? "修改打卡计划" : "制订打卡计划" }}
        </h2>
        <button
          class="text-gray-400 hover:text-gray-600 transition-colors"
          @click="emit('close')"
        >
          <i class="fas fa-times text-2xl" />
        </button>
      </div>
      <p class="text-gray-600 mb-6">
        每天打卡的单词数量（20 ~ 200）
      </p>

      <!-- 错误提示 -->
      <div
        v-if="error"
        class="mb-4 p-3 bg-red-50 border border-red-200 rounded-lg"
      >
        <p class="text-red-700 text-sm flex items-center">
          <i class="fas fa-exclamation-circle mr-2" />{{ error }}
        </p>
      </div>

      <!-- 数量输入框 + 上下箭头（上=减少10，下=增加10） -->
      <div class="mb-6">
        <label
          for="planWordsInput"
          class="block text-sm font-semibold text-gray-700 mb-2"
        >
          每日打卡数量（单词/天）
        </label>
        <div class="flex items-stretch gap-2">
          <input
            id="planWordsInput"
            v-model.number="value"
            type="number"
            min="20"
            max="200"
            placeholder="请输入 20-200"
            class="flex-1 px-4 py-3 border-2 border-gray-300 rounded-lg focus:outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-200 transition-all text-lg font-semibold"
            @keyup.enter="confirm"
          >
          <div class="flex flex-col gap-1 justify-center">
            <button
              class="w-10 h-7 bg-gray-100 hover:bg-emerald-100 rounded-md text-gray-600 hover:text-emerald-600 transition-colors flex items-center justify-center"
              title="减少 10"
              @click="step(-10)"
            >
              <i class="fas fa-caret-up" />
            </button>
            <button
              class="w-10 h-7 bg-gray-100 hover:bg-emerald-100 rounded-md text-gray-600 hover:text-emerald-600 transition-colors flex items-center justify-center"
              title="增加 10"
              @click="step(10)"
            >
              <i class="fas fa-caret-down" />
            </button>
          </div>
        </div>
        <p class="text-xs text-gray-500 mt-2">
          💡 一个单词完成学习随即进入下一个，连续学习不设单次上限；完成计划后可继续超额打卡
        </p>
      </div>

      <div class="flex gap-3">
        <button
          class="flex-1 px-4 py-2 border-2 border-gray-300 text-gray-700 rounded-lg hover:bg-gray-50 font-semibold transition-all"
          @click="emit('close')"
        >
          取消
        </button>
        <button
          class="flex-1 px-4 py-3 bg-emerald-500 text-white rounded-lg hover:bg-emerald-600 font-semibold transition-all"
          @click="confirm"
        >
          <i class="fas fa-check mr-2" />确认
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from "vue";
import { WORD_PLAN_MIN, WORD_PLAN_MAX } from "@/utils/wordData.js";

const props = defineProps({
  visible: Boolean,
  initialValue: { type: Number, default: WORD_PLAN_MIN },
  editMode: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "confirm"]);

const value = ref(WORD_PLAN_MIN);
const error = ref("");

// 打开时重置
watch(
  () => props.visible,
  (v) => {
    if (v) {
      value.value = Number(props.initialValue) || WORD_PLAN_MIN;
      error.value = "";
    }
  }
);

function step(delta) {
  let next = (Number(value.value) || 0) + delta;
  if (next < WORD_PLAN_MIN) next = WORD_PLAN_MIN;
  if (next > WORD_PLAN_MAX) next = WORD_PLAN_MAX;
  value.value = next;
  error.value = "";
}

function confirm() {
  const v = Number(value.value);
  if (!v || v < WORD_PLAN_MIN || v > WORD_PLAN_MAX) {
    error.value = `每日打卡数量必须在 ${WORD_PLAN_MIN} ~ ${WORD_PLAN_MAX} 之间`;
    return;
  }
  emit("confirm", v);
}
</script>
