<template>
  <!-- 遮罩层拦截点击（防止小窗打开时误触下层页面按钮），但不响应点击（必须点确定） -->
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
          class="w-16 h-16 mx-auto rounded-full bg-emerald-50 flex items-center justify-center"
        >
          <i class="fas fa-check-circle text-4xl text-emerald-500" />
        </div>
      </div>

      <h2 class="text-2xl font-bold text-gray-900 text-center mb-2">
        完成单词打卡
      </h2>

      <p class="text-gray-600 text-center leading-relaxed mb-6">
        恭喜！今日打卡计划已全部完成 🎉<br />
        超额打卡不受限制，回到打卡页面后仍可继续学习。
      </p>

      <div class="flex justify-center">
        <button
          class="px-8 py-3 bg-gradient-to-r from-emerald-500 to-teal-600 text-white rounded-xl font-bold hover:shadow-lg transition-all"
          @click="emit('confirm')"
        >
          <i class="fas fa-check mr-2" />确定
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  visible: Boolean,
});

const emit = defineEmits(["confirm"]);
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
