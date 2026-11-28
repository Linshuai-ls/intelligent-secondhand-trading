<template>
  <div class="attribute-grid">
    <el-form-item v-for="(label, field) in fields" :key="field" :label="label">
      <el-select
        v-if="options[field]"
        :value="value[field]"
        clearable
        placeholder="暂不填写"
        @input="update(field, $event)"
        ><el-option v-for="option in options[field]" :key="option" :label="option" :value="option"
      /></el-select>
      <el-input-number
        v-else-if="numeric.includes(field)"
        :value="number(value[field])"
        :min="0"
        :max="field === 'batteryHealth' ? 100 : 1000000"
        :precision="2"
        :controls="false"
        placeholder="暂不填写"
        @input="update(field, $event == null ? '' : String($event))"
      />
      <el-input
        v-else
        :value="value[field]"
        maxlength="200"
        placeholder="暂不填写"
        @input="update(field, $event)"
      />
    </el-form-item>
  </div>
</template>
<script>
export default {
  props: {
    value: { type: Object, default: () => ({}) },
    fields: { type: Object, default: () => ({}) },
    options: { type: Object, default: () => ({}) },
    numeric: {
      type: Array,
      default: () => [
        'usageMonths',
        'memoryGb',
        'storageGb',
        'weightKg',
        'batteryHealth',
        'warrantyMonths',
        'voltage',
        'quantity',
      ],
    },
  },
  methods: {
    update(field, value) {
      this.$emit('input', { ...this.value, [field]: value })
    },
    number(v) {
      return v === '' || v == null ? undefined : Number(v)
    },
  },
}
</script>
<style scoped>
.attribute-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 24px;
}
.attribute-grid .el-select,
.attribute-grid .el-input-number {
  width: 100%;
}
@media (max-width: 600px) {
  .attribute-grid {
    grid-template-columns: 1fr;
  }
}
</style>
