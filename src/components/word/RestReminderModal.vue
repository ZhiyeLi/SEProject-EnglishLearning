<template>
  <!-- 遮罩层拦截点击（防止小窗打开时误触下层页面按钮），但不响应点击（必须明确选择） -->
  <div
    v-if="visible"
    class="fixed inset-0 bg-black/50 flex items-center justify-center z-[60] p-4"
  >
    <div
      class="bg-white rounded-2xl shadow-2xl w-full max-w-md p-8 animate-fadeIn z-50 pointer-events-auto"
      @click.stop
    >
      <!-- 图标 -->
      <div class="text-center mb-4">
        <div
          class="w-16 h-16 mx-auto rounded-full bg-amber-50 flex items-center justify-center"
        >
          <i class="fas fa-coffee text-4xl text-amber-500" />
        </div>
      </div>

      <h2 class="text-2xl font-bold text-gray-900 text-center mb-2">
        休息提示
      </h2>

      <p class="text-gray-600 text-center leading-relaxed mb-6">
        辛苦了，学习这么久，请休息一下再继续学习
      </p>

      <div class="flex gap-3">
        <button
          class="flex-1 px-4 py-3 border-2 border-emerald-500 text-emerald-600 rounded-lg font-semibold hover:bg-emerald-50 transition-all"
          @click="emit('continue')"
        >
          <i class="fas fa-dumbbell mr-2" />坚持学习
        </button>
        <button
          class="flex-1 px-4 py-3 bg-orange-500 text-white rounded-lg font-semibold hover:bg-orange-600 transition-all"
          @click="emit('rest')"
        >
          <i class="fas fa-bed mr-2" />休息一下
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  visible: Boolean,
});

const emit = defineEmits(["continue", "rest"]);
</script>

<style scoped>
@keyframes fadeIn {
  from {
    opacity: 0;
    transform: scale(0.95);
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
