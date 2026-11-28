<template>
  <section>
    <form class="search" @submit.prevent="load(1)">
      <el-input
        v-model="filters.keyword"
        clearable
        :placeholder="kind === 'goods' ? '商品名称' : '标题关键词'"
      /><el-select v-model="filters.status" clearable placeholder="审核状态"
        ><el-option
          v-for="s in ['待审核', '通过', '拒绝']"
          :key="s"
          :value="s"
          :label="s === '拒绝' ? '已驳回' : s" /></el-select
      ><template v-if="kind === 'goods'"
        ><el-select v-model="filters.category" clearable placeholder="商品分类"
          ><el-option v-for="c in categories" :key="c.id" :value="c.name" /></el-select
        ><el-select v-model="filters.saleStatus" clearable placeholder="上下架状态"
          ><el-option value="上架" /><el-option value="下架" /></el-select></template
      ><el-button type="primary" native-type="submit" :loading="loading">查询</el-button
      ><el-button @click="reset">重置</el-button>
    </form>
    <div class="table" v-loading="loading">
      <div class="review-list-heading">
        <span>共 {{ total }} 条记录</span
        ><el-button
          type="text"
          @click="
            filters.status = '待审核'
            load(1)
          "
          >只看待审核</el-button
        >
      </div>
      <el-result v-if="error" icon="warning" title="加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load(pageNum)">重试</el-button></el-result
      ><el-table v-else :data="rows" row-key="id" empty-text="没有符合条件的记录">
        <el-table-column label="发布内容" min-width="280"
          ><template slot-scope="{ row }"
            ><div class="review-product">
              <el-image v-if="row.img" :src="row.img" fit="contain" />
              <div>
                <button class="title-button" @click="open(row)">{{ row.name || row.title }}</button>
                <p>{{ row.publisher || '用户' }} · {{ row.category || row.circle || '求购' }}</p>
              </div>
            </div></template
          ></el-table-column
        >
        <el-table-column v-if="kind === 'goods'" label="价格" width="110"
          ><template slot-scope="{ row }">¥{{ Number(row.price).toFixed(2) }}</template></el-table-column
        ><el-table-column label="发布时间" width="170"
          ><template slot-scope="{ row }">{{ row.date || row.time }}</template></el-table-column
        ><el-table-column label="审核状态" width="110"
          ><template slot-scope="{ row }"
            ><el-tag
              :type="row.status === '通过' ? 'success' : row.status === '拒绝' ? 'danger' : 'warning'"
              >{{ row.status === '拒绝' ? '已驳回' : row.status }}</el-tag
            ></template
          ></el-table-column
        ><el-table-column
          v-if="kind === 'goods'"
          prop="sale_status"
          label="上下架"
          width="90"
        /><el-table-column label="操作" fixed="right" width="150"
          ><template slot-scope="{ row }"
            ><el-button type="text" @click="open(row)">{{
              row.status === '待审核' ? '查看并审核' : '查看详情'
            }}</el-button></template
          ></el-table-column
        >
      </el-table>
      <div class="pagination">
        <el-pagination
          background
          :current-page="pageNum"
          :page-size="pageSize"
          :total="total"
          :pager-count="5"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>
    <el-drawer
      :title="kind === 'goods' ? '商品详情' : '内容详情'"
      :visible.sync="visible"
      size="660px"
      :wrapper-closable="!saving"
      ><div v-if="selected" class="admin-detail">
        <h2>{{ selected.name || selected.title }}</h2>
        <el-descriptions :column="2" border
          ><el-descriptions-item label="发布人">{{ selected.publisher }}</el-descriptions-item
          ><el-descriptions-item label="审核状态">{{ selected.status }}</el-descriptions-item
          ><el-descriptions-item label="分类">{{
            selected.category || selected.circle || '求购'
          }}</el-descriptions-item
          ><el-descriptions-item label="发布时间">{{ selected.date || selected.time }}</el-descriptions-item
          ><el-descriptions-item v-if="kind === 'goods'" label="价格"
            >¥{{ selected.price }}</el-descriptions-item
          ></el-descriptions
        ><el-image
          v-if="selected.img"
          style="width: 100%; height: 220px"
          fit="contain"
          :src="selected.img"
          :preview-src-list="[selected.img]"
        />
        <div class="admin-detail-content" v-html="selected.content" />
        <el-descriptions v-if="facts.length" :column="1" title="商品属性" border
          ><el-descriptions-item v-for="f in facts" :key="f.name" :label="f.name">{{
            f.value
          }}</el-descriptions-item></el-descriptions
        >
        <div class="admin-review-panel">
          <h3>审核处理</h3>
          <p v-if="selected.status !== '待审核'" class="review-hint">
            当前为{{ selected.status === '拒绝' ? '已驳回' : selected.status }}，可根据内容重新审核。
          </p>
          <el-input
            v-model="reason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="驳回时请说明需要修改的内容"
          />
          <div class="admin-form-actions">
            <el-button :disabled="saving || selected.status === '拒绝'" @click="submit('拒绝')"
              >驳回</el-button
            ><el-button
              type="primary"
              :loading="saving"
              :disabled="selected.status === '通过'"
              @click="submit('通过')"
              >审核通过</el-button
            >
          </div>
        </div>
        <div class="admin-review-panel">
          <h3>审核记录</h3>
          <el-empty v-if="!history.length" description="暂无审核记录" :image-size="70" /><el-timeline v-else
            ><el-timeline-item v-for="h in history" :key="h.id" :timestamp="h.created_at"
              ><p>{{ h.operator || '管理员' }} · {{ h.decision === '拒绝' ? '驳回' : h.decision }}</p>
              <p>{{ h.reason || '审核通过' }}</p></el-timeline-item
            ></el-timeline
          >
        </div>
      </div></el-drawer
    >
  </section>
</template>
<script>
export default {
  props: { kind: { type: String, required: true } },
  data: () => ({
    filters: { keyword: '', status: '', category: '', saleStatus: '' },
    categories: [],
    rows: [],
    total: 0,
    pageNum: 1,
    pageSize: 10,
    loading: false,
    error: '',
    selected: null,
    visible: false,
    saving: false,
    reason: '',
    history: [],
    facts: [],
  }),
  created() {
    this.filters.status = this.$route.query.status || ''
    this.load(1)
    if (this.kind === 'goods')
      this.$request.get('/category/selectAll').then((r) => {
        this.categories = r.data || []
      })
  },
  methods: {
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/admin/ops/resources/' + this.kind, {
          params: { ...this.filters, pageNum: page, pageSize: this.pageSize },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
        if (!this.rows.length && page > 1) await this.load(page - 1)
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
    reset() {
      this.filters = { keyword: '', status: '', category: '', saleStatus: '' }
      this.load(1)
    },
    async open(row) {
      this.selected = row
      this.reason = ''
      this.history = []
      this.facts = []
      this.visible = true
      try {
        const r = await this.$request.get('/reviews/' + this.kind + '/' + row.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.history = r.data
        if (this.kind === 'goods') {
          const f = await this.$request.get('/guide/goods/' + row.id + '/facts')
          if (f.code !== '200') throw new Error(f.msg)
          this.facts = Object.entries(f.data.facts).map(([k, v]) => ({
            name: f.data.fields[k] || k,
            value: v.value,
          }))
        }
      } catch (e) {
        this.$message.error(e.message)
      }
    },
    async submit(decision) {
      if (decision === '拒绝' && !this.reason.trim()) {
        this.$message.warning('请填写驳回原因')
        return
      }
      try {
        await this.$confirm('确认将该内容' + (decision === '通过' ? '审核通过' : '驳回') + '？', '审核确认', {
          type: 'warning',
        })
      } catch (_) {
        return
      }
      this.saving = true
      try {
        const r = await this.$request.post(
          '/admin/ops/resources/' + this.kind + '/' + this.selected.id + '/review',
          { expectedStatus: this.selected.status, decision, reason: this.reason.trim() }
        )
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('审核结果已保存')
        this.visible = false
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '操作失败，请重试')
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.review-list-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  color: #8290a1;
  font-size: 13px;
}
.review-product {
  display: flex;
  gap: 12px;
  align-items: center;
}
.review-product .el-image {
  width: 48px;
  height: 48px;
  flex-shrink: 0;
  background: #f6f8fa;
  border-radius: 4px;
}
.review-product p {
  font-size: 12px;
  color: #8994a3;
  margin-top: 6px;
}
.title-button {
  border: 0;
  background: none;
  text-align: left;
  font: inherit;
  color: #303b4e;
  cursor: pointer;
}
.title-button:hover {
  color: #2459a9;
}
.review-hint {
  color: #7c8796;
  margin: 12px 0;
  line-height: 1.7;
}
</style>
