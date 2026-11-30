<template>
  <div class="bg-white rounded-2xl shadow-xl p-8 md:p-10 animate-fadeIn">
    <!-- 单词本身 + 音标 + 发音 -->
    <div class="text-center mb-6">
      <p class="text-sm text-gray-500 mb-3 flex items-center justify-center">
        <i class="fas fa-language text-blue-500 mr-2" />依据单词选取对应的中文翻译
      </p>
      <p class="text-5xl md:text-6xl font-bold text-blue-600 mb-2 break-all">
        {{ word.word }}
      </p>
      <p class="text-lg text-gray-500 mb-4 font-mono">
        {{ word.phonetic || "无音标" }}
      </p>
      <button
        class="px-5 py-2 bg-blue-100 text-blue-700 rounded-lg hover:bg-blue-200 transition-all flex items-center gap-2 mx-auto"
        @click="emit('play')"
      >
        <i class="fas fa-volume-up" />
        发音
      </button>
    </div>

    <!-- 翻译选项（含词性；单选/多选由正确项个数决定） -->
    <p class="text-center text-gray-600 mb-4">
      {{ multi ? "选出正确的释义（多选）" : "选出正确的释义" }}
    </p>
    <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 mb-2">
      <button
        v-for="(opt, idx) in options"
        :key="opt.key"
        class="flex items-start gap-3 p-4 rounded-xl border-2 text-left transition-all"
        :class="optionClass(idx)"
        :disabled="revealed || answered"
        @click="emit('toggle', idx)"
      >
        <span
          class="w-8 h-8 rounded-full flex items-center justify-center font-bold text-sm shrink-0 mt-0.5"
          :class="badgeClass(idx)"
        >
          <i v-if="isSelected(idx)" class="fas fa-check" />
          <template v-else>{{ opt.key }}</template>
        </span>
        <span class="flex items-start gap-2">
          <span class="inline-block px-2 py-0.5 bg-blue-50 text-blue-600 rounded font-semibold text-xs min-w-fit">
            {{ opt.pos || "词" }}
          </span>
          <span class="text-base text-gray-700 leading-relaxed">
            {{ opt.text }}
          </span>
        </span>
        <i
          v-if="revealed && opt.isCorrect"
          class="fas fa-check-circle ml-auto text-green-500 text-xl self-center"
        />
      </button>
    </div>

    <!-- 反馈 -->
    <div v-if="revealed" class="mt-4 text-center">
      <p class="text-blue-600 font-semibold text-lg">
        <i class="fas fa-lightbulb mr-1" />已给出正确答案
      </p>
    </div>
    <div v-else-if="answered" class="mt-4 text-center">
      <p v-if="isCorrect" class="text-green-600 font-semibold text-lg">
        <i class="fas fa-check-circle mr-1" />选择正确！
      </p>
      <p v-else class="text-red-600 font-semibold text-lg">
        <i class="fas fa-times-circle mr-1" />选择错误，请重试
      </p>
    </div>
  </div>
</template>

<script setup>
import { computed } from "vue";

const props = defineProps({
  word: { type: Object, required: true },
  options: { type: Array, default: () => [] }, // [{key,pos,text,isCorrect}]
  selected: { type: Array, default: () => [] }, // 已选下标数组（多选）
  revealed: Boolean,
  answered: Boolean,
  isCorrect: { type: Boolean, default: null },
});

const emit = defineEmits(["toggle", "submit", "reveal", "play"]);

const multi = computed(() => props.options.filter((o) => o.isCorrect).length > 1);

function isSelected(idx) {
  return (props.selected || []).includes(idx);
}

function optionClass(idx) {
  const opt = props.options[idx];
  if (props.revealed) {
    return opt?.isCorrect
      ? "border-green-500 bg-green-50"
      : "border-gray-200 opacity-50";
  }
  if (props.answered) {
    if (opt?.isCorrect) return "border-green-500 bg-green-50";
    if (isSelected(idx)) return "border-red-400 bg-red-50";
    return "border-gray-200 opacity-50";
  }
  return isSelected(idx)
    ? "border-blue-500 bg-blue-50 shadow"
    : "border-gray-200 hover:border-blue-300 hover:bg-blue-50/50";
}

function badgeClass(idx) {
  const opt = props.options[idx];
  if (props.revealed && opt?.isCorrect) return "bg-green-500 text-white";
  if (props.answered) {
    if (opt?.isCorrect) return "bg-green-500 text-white";
    if (isSelected(idx)) return "bg-red-400 text-white";
    return "bg-gray-100 text-gray-400";
  }
  return isSelected(idx)
    ? "bg-blue-500 text-white"
    : "bg-gray-100 text-gray-600";
}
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
