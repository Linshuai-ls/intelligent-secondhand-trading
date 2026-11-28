<template>
  <section>
    <form class="search" @submit.prevent="load(1)">
      <el-input v-model="keyword" clearable placeholder="反馈主题" /><el-select
        v-model="status"
        clearable
        placeholder="处理状态"
        ><el-option label="待回复" value="pending" /><el-option label="已回复" value="replied" /></el-select
      ><el-button type="primary" native-type="submit">查询</el-button
      ><el-button
        @click="
          keyword = ''
          status = ''
          load(1)
        "
        >重置</el-button
      >
    </form>
    <div class="table" v-loading="loading">
      <el-result v-if="error" title="加载失败" :sub-title="error" icon="warning"
        ><el-button slot="extra" @click="load()">重试</el-button></el-result
      ><el-table v-else :data="rows" empty-text="暂无相关反馈"
        ><el-table-column prop="title" label="主题" min-width="250" show-overflow-tooltip /><el-table-column
          prop="publisher"
          label="提交人"
          min-width="140"
        /><el-table-column prop="createtime" label="提交时间" min-width="180" /><el-table-column
          label="处理状态"
          width="110"
          ><template slot-scope="{ row }"
            ><el-tag :type="row.reply ? 'success' : 'warning'">{{
              row.reply ? '已回复' : '待回复'
            }}</el-tag></template
          ></el-table-column
        ><el-table-column label="操作" width="130" fixed="right"
          ><template slot-scope="{ row }"
            ><el-button type="text" @click="open(row)">{{
              row.reply ? '查看并回复' : '回复'
            }}</el-button></template
          ></el-table-column
        ></el-table
      >
      <div class="pagination">
        <el-pagination
          background
          :current-page="pageNum"
          :page-size="10"
          :total="total"
          :pager-count="5"
          layout="total,prev,pager,next"
          @current-change="load"
        />
      </div>
    </div>
    <el-drawer title="反馈详情" :visible.sync="visible" size="600px"
      ><div v-if="selected" class="admin-detail">
        <h2>{{ selected.title }}</h2>
        <el-descriptions :column="1" border
          ><el-descriptions-item label="提交人">{{ selected.publisher }}</el-descriptions-item
          ><el-descriptions-item label="时间">{{ selected.createtime }}</el-descriptions-item
          ><el-descriptions-item label="联系电话">{{ selected.phone || '—' }}</el-descriptions-item
          ><el-descriptions-item label="邮箱">{{
            selected.email || '—'
          }}</el-descriptions-item></el-descriptions
        >
        <div class="feedback-text">{{ selected.content }}</div>
        <div class="admin-review-panel">
          <h3>回复内容</h3>
          <el-input
            v-model="reply"
            type="textarea"
            :rows="6"
            maxlength="2000"
            show-word-limit
            placeholder="填写处理结果或需要补充的信息"
          />
          <div class="admin-form-actions">
            <el-button type="primary" :loading="saving" @click="save">保存回复</el-button>
          </div>
        </div>
      </div></el-drawer
    >
  </section>
</template>
<script>
export default {
  data: () => ({
    rows: [],
    pageNum: 1,
    total: 0,
    keyword: '',
    status: '',
    loading: false,
    error: '',
    selected: null,
    visible: false,
    reply: '',
    saving: false,
  }),
  created() {
    this.status = this.$route.query.status || ''
    this.load(1)
  },
  methods: {
    open(row) {
      this.selected = row
      this.reply = row.reply || ''
      this.visible = true
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/admin/ops/feedback', {
          params: { pageNum: page, pageSize: 10, keyword: this.keyword, status: this.status },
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
    async save() {
      if (this.saving) return
      if (!this.reply.trim()) {
        this.$message.warning('请填写回复内容')
        return
      }
      this.saving = true
      try {
        const r = await this.$request.put('/feedback/update', {
          id: this.selected.id,
          reply: this.reply.trim(),
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('回复已保存')
        this.visible = false
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '保存失败')
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.feedback-text {
  line-height: 1.9;
  white-space: pre-wrap;
  color: #4c596d;
  overflow-wrap: anywhere;
}
</style>
