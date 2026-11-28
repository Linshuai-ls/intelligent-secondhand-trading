<template>
  <span
    ><el-button type="text" @click="open">审核记录</el-button
    ><el-dialog title="审核记录" :visible.sync="visible" width="580px" append-to-body
      ><div v-loading="loading">
        <el-result v-if="error" icon="warning" title="加载失败" :sub-title="error"
          ><el-button slot="extra" @click="open">重试</el-button></el-result
        ><el-empty v-else-if="!rows.length" description="暂无审核记录" /><el-timeline v-else
          ><el-timeline-item v-for="r in rows" :key="r.id" :timestamp="r.created_at"
            ><div>{{ r.decision === '拒绝' ? '已驳回' : r.decision }}</div>
            <p style="margin-top: 8px; line-height: 1.8; overflow-wrap: anywhere">
              {{ r.reason || '审核通过' }}
            </p></el-timeline-item
          ></el-timeline
        >
      </div></el-dialog
    ></span
  >
</template>
<script>
export default {
  props: ['kind', 'id'],
  data: () => ({ visible: false, loading: false, error: '', rows: [] }),
  methods: {
    async open() {
      this.visible = true
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/reviews/' + this.kind + '/' + this.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
  },
}
</script>
