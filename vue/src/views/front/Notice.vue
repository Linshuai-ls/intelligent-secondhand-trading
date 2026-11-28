<template>
  <main class="notice-page">
    <header class="market-heading"><h1>平台公告</h1></header>
    <section class="surface" v-loading="loading">
      <el-result v-if="error" icon="warning" title="公告加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load">重试</el-button></el-result
      ><el-empty v-else-if="!rows.length" description="暂无公告" /><el-collapse
        v-else
        v-model="active"
        accordion
        ><el-collapse-item v-for="row in rows" :key="row.id" :name="row.id"
          ><template slot="title"
            ><div class="notice-heading">
              <span>{{ row.title }}</span
              ><small>{{ row.time }}</small>
            </div></template
          >
          <div class="notice-content" v-html="row.content" /></el-collapse-item
      ></el-collapse>
    </section>
  </main>
</template>
<script>
export default {
  data: () => ({ rows: [], active: null, loading: false, error: '' }),
  created() {
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/notice/selectAll')
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data || []
        if (this.rows.length) this.active = this.rows[0].id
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
.notice-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  width: 100%;
  padding: 16px 10px 16px 0;
  line-height: 1.6;
}
.notice-heading span {
  font-size: 16px;
}
.notice-heading small {
  color: #8b95a4;
  font-weight: 400;
  white-space: nowrap;
}
.notice-content {
  line-height: 1.9;
  padding: 14px 0;
  overflow-wrap: anywhere;
}
.notice-content /deep/ img {
  max-width: 100%;
}
.notice-page /deep/ .el-collapse-item__header {
  height: auto;
  min-height: 60px;
}
@media (max-width: 600px) {
  .notice-heading {
    align-items: flex-start;
    flex-direction: column;
    gap: 4px;
  }
}
</style>
