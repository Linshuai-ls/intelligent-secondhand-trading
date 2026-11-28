<template>
  <article class="inquiry-card">
    <header>
      <span class="field-label">{{ field }}</span
      ><el-tag size="mini" :type="item.status === 'OPEN' ? 'warning' : 'info'">{{
        status[item.status]
      }}</el-tag>
    </header>
    <p class="inquiry-question">{{ item.question }}</p>
    <p v-if="item.status !== 'OPEN'" class="inquiry-answer">卖家答复：{{ item.answer }}</p>
    <footer>
      <small>{{ item.answered_at || item.created_at }}</small
      ><el-button
        v-if="seller && item.status === 'OPEN'"
        type="primary"
        size="small"
        @click="$emit('answer', item)"
        >填写答复</el-button
      ><el-button v-if="!seller" size="small" @click="$emit('result', item)">查看推荐</el-button>
    </footer>
  </article>
</template>
<script>
export default {
  props: { item: { type: Object, required: true }, field: String, seller: Boolean },
  data: () => ({ status: { OPEN: '待答复', ANSWERED: '已补充', UNKNOWN: '暂无法确认' } }),
}
</script>
<style scoped>
.inquiry-card {
  padding: 18px 0;
  border-top: 1px solid #edf1e9;
}
.inquiry-card header,
.inquiry-card footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.field-label {
  font-size: 13px;
  color: #587259;
  font-weight: 600;
}
.inquiry-question {
  font-size: 14px;
  line-height: 1.8;
  margin: 14px 0;
  color: #405741;
  overflow-wrap: anywhere;
}
.inquiry-answer {
  background: #f2f6ef;
  padding: 12px 14px;
  border-radius: 10px;
  color: #617b5d;
  font-size: 13px;
  line-height: 1.8;
  margin: 12px 0;
  overflow-wrap: anywhere;
}
.inquiry-card footer {
  margin-top: 12px;
}
.inquiry-card small {
  font-size: 11px;
  color: #8b9c88;
}
</style>
