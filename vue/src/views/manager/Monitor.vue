<template>
  <section class="admin-surface" v-loading="loading">
    <form class="monitor-filter" @submit.prevent="load(1)">
      <el-select v-model="status" clearable placeholder="全部状态"
        ><el-option v-for="s in statuses" :key="s.value" :value="s.value" :label="s.label" /></el-select
      ><el-button native-type="submit" type="primary">查询</el-button
      ><el-button
        @click="
          status = ''
          load(1)
        "
        >重置</el-button
      >
    </form>
    <el-result v-if="error" icon="warning" title="加载失败" :sub-title="error"
      ><el-button slot="extra" @click="load(pageNum)">重试</el-button></el-result
    ><el-table v-else :data="rows" empty-text="暂无记录"
      ><el-table-column
        v-for="c in columns"
        :key="c.key"
        :label="c.label"
        :min-width="c.width || 140"
        show-overflow-tooltip
        ><template slot-scope="{ row }">{{ display(c.key, row[c.key]) }}</template></el-table-column
      ></el-table
    >
    <div class="pagination">
      <el-pagination
        background
        :page-size="10"
        :current-page="pageNum"
        :total="total"
        :pager-count="5"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </section>
</template>
<script>
export default {
  props: ['kind'],
  data: () => ({ rows: [], status: '', total: 0, pageNum: 1, loading: false, error: '' }),
  computed: {
    columns() {
      return this.kind === 'operations'
        ? [
            { key: 'created_at', label: '操作时间', width: 180 },
            { key: 'operator', label: '操作人' },
            { key: 'method', label: '方法', width: 90 },
            { key: 'path', label: '操作接口', width: 280 },
            { key: 'result_code', label: '处理结果' },
          ]
        : this.kind === 'model'
        ? [
            { key: 'created_at', label: '调用时间', width: 180 },
            { key: 'operation', label: '用途' },
            { key: 'status', label: '结果' },
            { key: 'elapsed_ms', label: '耗时（毫秒）' },
            { key: 'error_code', label: '原因码', width: 200 },
          ]
        : [
            { key: 'created_at', label: '发起时间', width: 180 },
            { key: 'goods_name', label: '商品', width: 200 },
            { key: 'buyer', label: '询问人' },
            { key: 'seller', label: '答复人' },
            { key: 'question', label: '询问内容', width: 280 },
            { key: 'status', label: '处理状态' },
            { key: 'answer', label: '答复', width: 180 },
          ]
    },
    statuses() {
      return this.kind === 'operations'
        ? [
            { value: '200', label: '成功' },
            { value: '409', label: '状态冲突' },
            { value: '400', label: '参数错误' },
          ]
        : this.kind === 'model'
        ? [
            { value: 'SUCCESS', label: '成功' },
            { value: 'FAILED', label: '失败' },
            { value: 'FALLBACK', label: '采用基础说明' },
          ]
        : [
            { value: 'OPEN', label: '待答复' },
            { value: 'ANSWERED', label: '已答复' },
            { value: 'UNKNOWN', label: '无法确认' },
          ]
    },
  },
  created() {
    this.load(1)
  },
  methods: {
    display(k, v) {
      if (v === null || v === undefined || v === '') return '—'
      if (k === 'status')
        return (
          {
            SUCCESS: '成功',
            FAILED: '失败',
            FALLBACK: '采用基础说明',
            OPEN: '待答复',
            ANSWERED: '已答复',
            UNKNOWN: '无法确认',
          }[v] || v
        )
      if (k === 'operation') return { DRAFT: '需求整理', QUESTION: '询问建议', EXPLAIN: '推荐说明' }[v] || v
      if (k === 'result_code') return v === '200' ? '成功' : v
      return v
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/admin/ops/monitor/' + this.kind, {
          params: { pageNum: page, pageSize: 10, status: this.status },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
  },
}
</script>
<style scoped>
.monitor-filter {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 24px;
}
</style>
