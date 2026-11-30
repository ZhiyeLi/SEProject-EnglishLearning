<template>
  <div class="bg-white rounded-2xl shadow-xl p-8 md:p-10 animate-fadeIn">
    <!-- 单词信息：只给词性、音标与发音（不显示拼写） -->
    <div class="text-center mb-6">
      <p class="text-sm text-gray-500 mb-3 flex items-center justify-center">
        <i class="fas fa-lightbulb text-yellow-500 mr-2" />依据读音补全拼写，请输入完整单词（包含灰色提示字母）
      </p>
      <div class="flex items-center justify-center gap-3 mb-2">
        <span
          v-if="word.partOfSpeech"
          class="inline-block px-3 py-1 bg-emerald-100 text-emerald-700 rounded-lg font-semibold text-sm"
        >
          {{ word.partOfSpeech }}
        </span>
        <p class="text-xl text-gray-600 font-mono">
          {{ word.phonetic || "无音标" }}
        </p>
        <button
          class="w-9 h-9 rounded-full bg-emerald-100 text-emerald-700 hover:bg-emerald-200 flex items-center justify-center transition-all"
          title="播放发音"
          @click="emit('play')"
        >
          <i class="fas fa-volume-up text-sm" />
        </button>
      </div>

      <!-- 字母格子（点击补写区重新聚焦隐藏输入框，保证随时可继续输入） -->
      <div
        class="flex justify-center flex-wrap gap-2 my-6 cursor-text"
        @click="focusInput"
      >
        <div
          v-for="(ch, i) in word.word.split('')"
          :key="i"
          class="w-11 h-12 md:w-12 md:h-14 border-b-4 rounded-t-lg flex items-center justify-center text-2xl font-bold transition-all"
          :class="letterClass(i, ch)"
        >
          {{ letterAt(i, ch) }}
        </div>
      </div>

      <!-- 隐藏输入框（承接键盘输入） -->
      <input
        ref="inputRef"
        v-model="typedModel"
        type="text"
        :disabled="revealed || answered"
        :maxlength="word.word.length"
        autocomplete="off"
        autocapitalize="off"
        spellcheck="false"
        class="opacity-0 absolute w-px h-px"
        @keyup.enter="emit('submit')"
      >

      <!-- 反馈 -->
      <div v-if="revealed" class="mb-4">
        <p class="text-blue-600 font-semibold text-lg">
          <i class="fas fa-lightbulb mr-1" />正确答案：
          <span class="text-2xl font-bold text-emerald-600">{{ word.word }}</span>
        </p>
      </div>
      <div v-else-if="answered" class="mb-4">
        <p v-if="isCorrect" class="text-green-600 font-semibold text-lg">
          <i class="fas fa-check-circle mr-1" />拼写正确！
        </p>
        <p v-else class="text-red-600 font-semibold text-lg">
          <i class="fas fa-times-circle mr-1" />拼写错误，请重试
        </p>
      </div>

      <p v-if="!revealed && !answered" class="text-sm text-gray-400">
        需输入完整单词：灰色字母为提示字母，请按顺序一并输入；提示字母输入正确时其下横线会变为绿色。点击上方字母区后键盘输入，按回车确认
      </p>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, nextTick, watch } from "vue";

const props = defineProps({
  word: { type: Object, required: true },
  typed: String,
  hintPositions: { type: Array, default: () => [] },
  revealed: Boolean, // 小灯泡：补全正确答案
  answered: Boolean, // 已提交（锁定）
  isCorrect: { type: Boolean, default: null },
});

const emit = defineEmits(["update:typed", "submit", "reveal", "play"]);

const inputRef = ref(null);

const typedModel = computed({
  get: () => props.typed,
  set: (v) => emit("update:typed", v),
});

const hintSet = computed(() => new Set((props.hintPositions || []).map(Number)));

function letterAt(i, ch) {
  if (props.revealed) return ch; // 小灯泡后全部显示
  const typed = String(props.typed || "");
  const typedChar = typed[i];
  if (hintSet.value.has(i)) {
    if (typedChar === undefined) return ch; // 未输入：显示灰色提示字母
    if (String(typedChar).toLowerCase() === String(ch).toLowerCase()) {
      return ch; // 已按顺序输入提示字母：仍显示提示字母（下横线变绿）
    }
    return typedChar.toUpperCase(); // 此处输入与提示字母不符：显示用户输入，便于纠错
  }
  return typedChar !== undefined ? typedChar.toUpperCase() : "";
}

function letterClass(i, ch) {
  const typed = String(props.typed || "");
  const typedChar = typed[i];
  const isHint = hintSet.value.has(i);
  if (props.revealed) return "border-emerald-400 text-emerald-600 bg-emerald-50";
  if (isHint) {
    if (
      typedChar !== undefined &&
      String(typedChar).toLowerCase() === String(ch).toLowerCase()
    ) {
      // 提示字母已按顺序输入正确：下横线变绿
      return "border-emerald-500 text-emerald-600 bg-emerald-50";
    }
    if (typedChar !== undefined) {
      // 提示字母位置输入了不符的字母：红色警示
      return "border-red-400 text-red-500 bg-red-50";
    }
    return "border-gray-400 text-gray-500 bg-gray-100";
  }
  if (typedChar !== undefined) return "border-emerald-400 text-gray-800";
  if (props.answered && props.isCorrect === false) return "border-red-300 text-red-500";
  return "border-gray-300 text-gray-700";
}

// 点击字母格子（横线/填空处）重新聚焦隐藏输入框：
// 隐藏输入框只在组件挂载时自动聚焦，点击“发音”等按钮失去焦点后无法再输入，
// 这里在点击补写区时重新聚焦，保证补全单词可随时继续
function focusInput() {
  if (props.revealed || props.answered) return;
  inputRef.value?.focus();
}

// 新题聚焦隐藏输入框
watch(
  () => [props.word?.wordId, props.revealed],
  () => {
    nextTick(() => {
      if (!props.revealed && !props.answered) inputRef.value?.focus();
    });
  },
  { immediate: true }
);
</script>

<style scoped>
@keyframes fadeIn {
  from {
    opacity: 0;
    transform: scale(0.97);
  }
  to {
    opacity: 1;
    transform: scale(1);
  }
}

.animate-fadeIn {
  animation: fadeIn 0.3s ease-out;
}
</style>
