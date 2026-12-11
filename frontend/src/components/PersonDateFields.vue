<script setup lang="ts">
import type { DateParts } from '../utils/personDate'

defineProps<{ label: string }>()
const parts = defineModel<DateParts>({ required: true })
const fields = [
  { key: 'day', label: 'День', placeholder: 'ДД', limit: 2 },
  { key: 'month', label: 'Месяц', placeholder: 'ММ', limit: 2 },
  { key: 'year', label: 'Год', placeholder: 'ГГГГ', limit: undefined },
] as const

function update(key: keyof DateParts, event: Event) {
  parts.value = { ...parts.value, [key]: (event.target as HTMLInputElement).value }
}
</script>

<template>
  <fieldset>
    <legend>{{ label }}</legend>
    <div class="date-fields">
      <label v-for="field in fields" :key="field.key">
        {{ field.label }}
        <input type="text" inputmode="numeric" :maxlength="field.limit" :placeholder="field.placeholder"
          :value="parts[field.key]" @input="update(field.key, $event)" />
      </label>
    </div>
  </fieldset>
</template>

<style scoped>
fieldset { min-width: 0; margin: 0; border: 0; padding: 0; }
legend, label { color: #4b5563; font-size: 12px; }
legend { padding: 0; margin-bottom: 4px; }
.date-fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)) minmax(0, 1.4fr); gap: 6px; }
label { display: grid; gap: 4px; }
input { width: 100%; min-width: 0; padding: 6px 8px; border: 1px solid #d6dbe3; border-radius: 6px; font: inherit; font-size: 16px; }
@media (max-width: 600px) {
  input { min-height: 44px; }
}
</style>
