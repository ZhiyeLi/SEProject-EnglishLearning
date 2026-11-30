<template>
  <div class="bg-white rounded-2xl shadow-xl p-8 animate-fadeIn">
    <!-- 单词与音标 -->
    <div class="text-center mb-6">
      <p
        class="font-bold mb-2 break-all"
        :class="[bigTextClass, mainColorText]"
      >
        {{ word.word }}
      </p>
      <p class="text-lg text-gray-500 mb-4 font-mono">
        {{ word.phonetic || "无音标" }}
      </p>
      <div class="flex justify-center gap-3">
        <button
          class="px-5 py-2 rounded-lg transition-all flex items-center gap-2"
          :class="speakerClass"
          @click="play"
        >
          <i class="fas fa-volume-up" />
          发音
        </button>
        <slot name="header-extra" />
      </div>
    </div>

    <!-- 分隔线 -->
    <div class="border-t-2 border-gray-100 my-6" />

    <!-- 词性与翻译：按词性分组，同一词性标签只显示一次，其下紧跟该词性的全部释义 -->
    <div class="space-y-4">
      <div
        v-for="(group, gIdx) in groupedSenses"
        :key="gIdx"
        class="flex items-start gap-3"
      >
        <span
          class="inline-block px-3 py-1 rounded-lg font-semibold text-sm min-w-fit"
          :class="posClass"
        >
          {{ group.partOfSpeech }}
        </span>
        <div class="flex-1 space-y-1 pt-0.5">
          <p
            v-for="(def, dIdx) in group.definitions"
            :key="dIdx"
            class="text-lg text-gray-800 leading-relaxed"
          >
            <span class="font-semibold mr-1.5" :class="mainColorText">{{ dIdx + 1 }}.</span>{{ def }}
          </p>
        </div>
      </div>

      <!-- 例句（有则展示） -->
      <div
        v-if="example"
        class="bg-gray-50 rounded-xl p-4 border border-gray-100"
      >
        <p class="text-sm text-gray-500 mb-1 flex items-center">
          <i class="fas fa-quote-left mr-2" />例句
        </p>
        <p class="text-base text-gray-700 italic leading-relaxed">
          {{ example }}
        </p>
      </div>

      <slot />
    </div>
  </div>
</template>

<script setup>
import { computed } from "vue";
import { playWordAudio, cleanDefinition } from "@/utils/wordExercise.js";

const props = defineProps({
  word: { type: Object, required: true },
  color: { type: String, default: "emerald" }, // emerald | blue
});

const emit = defineEmits(["play"]);

// 多词性义项：优先 senses 数组，回退单行
const senses = computed(() => {
  if (Array.isArray(props.word?.senses) && props.word.senses.length) {
    return props.word.senses.filter(
      (s) => (s?.definition ?? "").trim() || (s?.partOfSpeech ?? "").trim()
    );
  }
  const def = String(props.word?.definition ?? "").trim();
  if (!def && !(props.word?.partOfSpeech ?? "").trim()) return [];
  return [{ partOfSpeech: props.word?.partOfSpeech, definition: props.word?.definition }];
});

// 按词性分组：同一词性标签只出现一次（保持首次出现顺序），其下紧跟该词性的全部释义
const groupedSenses = computed(() => {
  const groups = [];
  const indexByPos = new Map();
  for (const sense of senses.value) {
    const pos = String(sense?.partOfSpeech ?? "").trim() || "词";
    const def = cleanDefinition(sense);
    if (!def) continue;
    let group = indexByPos.get(pos);
    if (!group) {
      group = { partOfSpeech: pos, definitions: [] };
      indexByPos.set(pos, group);
      groups.push(group);
    }
    group.definitions.push(def);
  }
  return groups;
});

const example = computed(() => (props.word?.example ?? "").trim());

const theme = computed(() => {
  const map = {
    emerald: {
      big: "text-5xl md:text-6xl",
      text: "text-emerald-600",
      speaker: "bg-emerald-100 text-emerald-700 hover:bg-emerald-200",
      pos: "bg-emerald-100 text-emerald-700",
    },
    blue: {
      big: "text-5xl md:text-6xl",
      text: "text-blue-600",
      speaker: "bg-blue-100 text-blue-700 hover:bg-blue-200",
      pos: "bg-blue-100 text-blue-700",
    },
  };
  return map[props.color] || map.emerald;
});

const bigTextClass = computed(() => theme.value.big);
const mainColorText = computed(() => theme.value.text);
const speakerClass = computed(() => theme.value.speaker);
const posClass = computed(() => theme.value.pos);

function play() {
  // 优先播放后端 audioUrl 音频（word_senses.audio_url），缺失/失败回退 TTS
  playWordAudio(props.word);
  emit("play");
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
