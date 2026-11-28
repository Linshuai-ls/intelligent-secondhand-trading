<template>
  <div class="evidence-panel">
    <div v-if="reasons.length" class="evidence-title">推荐依据</div>
    <ul>
      <li v-for="(r, i) in reasons" :key="i">{{ r }}</li>
    </ul>
    <div v-if="missing.length" class="missing">
      <span>待卖家确认</span>
      <div>
        <el-button v-for="f in missing" :key="f" size="mini" @click="$emit('ask', f)"
          >{{ fields[f] || f }} · 询问</el-button
        >
      </div>
    </div>
  </div>
</template>
<script>
export default {
  props: {
    reasons: { type: Array, default: () => [] },
    missing: { type: Array, default: () => [] },
    fields: { type: Object, default: () => ({}) },
  },
}
</script>
<style scoped>
.evidence-panel {
  padding-top: 12px;
}
.evidence-title {
  font-size: 12px;
  font-weight: 600;
  color: #56745e;
}
.evidence-panel ul {
  padding-left: 17px;
  margin: 8px 0;
  color: #687b6d;
  font-size: 12px;
  line-height: 1.85;
  overflow-wrap: anywhere;
}
.missing {
  margin-top: 12px;
  background: #faf5e9;
  border: 1px solid #eee3c8;
  border-radius: 10px;
  padding: 12px;
  color: #8b723d;
  font-size: 12px;
}
.missing > div {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}
.missing .el-button {
  margin: 0;
  background: #fffdf7;
  color: #7a673b;
  border-color: #e4d8bb;
}
</style>
