<template>
  <main v-loading="loading">
    <header class="market-heading">
      <h1>我的收藏</h1>
      <span class="muted">{{ total }} 件商品</span>
    </header>
    <div class="market-toolbar">
      <el-button :disabled="!ids.length || removing" @click="remove(ids)"
        >取消选中收藏 {{ ids.length || '' }}</el-button
      ><el-button type="text" @click="$router.push('/front/home')"
        >继续逛逛 <i class="el-icon-right"
      /></el-button>
    </div>
    <el-result v-if="error" icon="warning" title="收藏加载失败" :sub-title="error"
      ><el-button slot="extra" @click="load()">重试</el-button></el-result
    ><el-checkbox-group v-else v-model="ids" class="product-grid"
      ><ProductCard
        v-for="row in rows"
        :key="row.id"
        :product="{ id: row.fid, name: row.goodsName || '商品已不可用', img: row.goodsImg }"
        ><div class="collect-actions">
          <el-checkbox :label="row.id">选择</el-checkbox
          ><el-button type="text" :disabled="removing" @click="remove([row.id])">取消收藏</el-button>
        </div></ProductCard
      ></el-checkbox-group
    ><el-empty v-if="!loading && !error && !rows.length" description="还没有收藏的商品" />
    <div v-if="total" class="market-pagination">
      <el-pagination
        background
        :current-page="pageNum"
        :page-size="12"
        :total="total"
        :pager-count="5"
        layout="prev,pager,next"
        @current-change="load"
      />
    </div>
  </main>
</template>
<script>
import ProductCard from '@/components/market/ProductCard'
export default {
  components: { ProductCard },
  data: () => ({ rows: [], ids: [], pageNum: 1, total: 0, loading: false, removing: false, error: '' }),
  created() {
    this.load(1)
  },
  methods: {
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/collect/selectPage', { params: { pageNum: page, pageSize: 12 } })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list || []
        this.total = r.data.total
        this.ids = []
        if (!this.rows.length && page > 1) await this.load(page - 1)
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
    async remove(ids) {
      if (!ids.length || this.removing) return
      try {
        await this.$confirm('取消收藏选中的' + ids.length + '件商品？', '取消收藏', { type: 'warning' })
      } catch (_) {
        return
      }
      this.removing = true
      try {
        const r =
          ids.length === 1
            ? await this.$request.delete('/collect/delete/' + ids[0])
            : await this.$request.delete('/collect/delete/batch', { data: ids })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('已取消收藏')
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      } finally {
        this.removing = false
      }
    },
  },
}
</script>
<style scoped>
.collect-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
</style>
