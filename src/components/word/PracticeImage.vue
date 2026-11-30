<template>
  <div class="bg-white rounded-2xl shadow-xl p-8 md:p-10 animate-fadeIn">
    <p class="text-center text-sm text-gray-500 mb-4 flex items-center justify-center">
      <i class="fas fa-image text-violet-500 mr-2" />依据图片选取正确的单词
    </p>

    <!-- 图片区 -->
    <div class="flex justify-center mb-6">
      <div
        v-if="word.imageUrl"
        class="w-64 h-64 rounded-2xl overflow-hidden border-2 border-violet-200 shadow"
      >
        <img
          :src="word.imageUrl"
          :alt="word.word"
          class="w-full h-full object-cover"
        >
      </div>
      <div
        v-else
        class="w-64 h-64 rounded-2xl bg-violet-50 border-2 border-dashed border-violet-200 flex flex-col items-center justify-center text-violet-400"
      >
        <i class="fas fa-image text-5xl mb-3" />
        <p class="text-sm px-4 text-center">
          暂无图片，可点击发音联想
        </p>
        <button
          class="mt-3 px-4 py-2 bg-violet-100 text-violet-700 rounded-lg hover:bg-violet-200 transition-all flex items-center gap-2"
          @click="emit('play')"
        >
          <i class="fas fa-volume-up" />发音
        </button>
      </div>
    </div>

    <!-- 4 个单词选项（单选） -->
    <div class="grid grid-cols-2 gap-3">
      <button
        v-for="(opt, idx) in options"
        :key="opt.key"
        class="flex items-center gap-3 p-4 rounded-xl border-2 text-left transition-all"
        :class="optionClass(idx)"
        :disabled="revealed || answered"
        @click="emit('select', idx)"
      >
        <span
          class="w-8 h-8 rounded-full flex items-center justify-center font-bold text-sm shrink-0"
          :class="badgeClass(idx)"
        >
          {{ opt.key }}
        </span>
        <span class="text-lg font-semibold text-gray-800 break-all">
          {{ opt.text }}
        </span>
        <i
          v-if="revealed && opt.isCorrect"
          class="fas fa-check-circle ml-auto text-green-500 text-xl"
        />
      </button>
    </div>

    <!-- 反馈 -->
    <div v-if="revealed" class="mt-4 text-center">
      <p class="text-violet-600 font-semibold text-lg">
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
const props = defineProps({
  word: { type: Object, required: true },
  options: { type: Array, default: () => [] }, // [{key,text,isCorrect}]
  selected: { type: Number, default: null },
  revealed: Boolean,
  answered: Boolean,
  isCorrect: { type: Boolean, default: null },
});

const emit = defineEmits(["select", "submit", "reveal", "play"]);

function optionClass(idx) {
  const opt = props.options[idx];
  if (props.revealed) {
    return opt?.isCorrect
      ? "border-green-500 bg-green-50"
      : "border-gray-200 opacity-50";
  }
  if (props.answered) {
    if (opt?.isCorrect) return "border-green-500 bg-green-50";
    if (props.selected === idx) return "border-red-400 bg-red-50";
    return "border-gray-200 opacity-50";
  }
  return props.selected === idx
    ? "border-violet-500 bg-violet-50 shadow"
    : "border-gray-200 hover:border-violet-300 hover:bg-violet-50/50";
}

function badgeClass(idx) {
  const opt = props.options[idx];
  if (props.revealed && opt?.isCorrect) return "bg-green-500 text-white";
  if (props.answered) {
    if (opt?.isCorrect) return "bg-green-500 text-white";
    if (props.selected === idx) return "bg-red-400 text-white";
    return "bg-gray-100 text-gray-400";
  }
  return props.selected === idx
    ? "bg-violet-500 text-white"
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
