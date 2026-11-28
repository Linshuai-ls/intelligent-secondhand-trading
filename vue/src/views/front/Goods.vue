<template>
  <main>
    <header class="market-heading">
      <h1>我的商品</h1>
      <el-button type="primary" icon="el-icon-plus" @click="$router.push('/front/addGoods')"
        >发布闲置</el-button
      >
    </header>
    <div v-loading="loading">
      <el-result v-if="error" icon="warning" title="商品加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load(pageNum)">重试</el-button></el-result
      >
      <div v-else class="product-grid">
        <ProductCard v-for="item in tableData" :key="item.id" :product="item"
          ><div class="goods-status">
            <el-tag size="mini" :type="item.status === '通过' ? 'success' : 'info'">{{ item.status }}</el-tag
            ><span>{{ item.saleStatus }}</span>
          </div>
          <div class="goods-actions">
            <ReviewHistory kind="goods" :id="item.id" />
            <el-button @click="$router.push('/front/addGoods?id=' + item.id)">编辑商品</el-button
            ><el-button type="text" @click="remove(item)">删除</el-button>
          </div></ProductCard
        >
      </div>
      <el-empty v-if="!loading && !error && !tableData.length" description="还没有发布商品" />
      <div v-if="total" class="market-pagination">
        <el-pagination
          background
          :current-page="pageNum"
          :page-size="12"
          :pager-count="5"
          layout="prev, pager, next"
          :total="total"
          @current-change="load"
        />
      </div>
    </div>
  </main>
</template>
<script>
import ProductCard from '@/components/market/ProductCard'
import ReviewHistory from '@/components/market/ReviewHistory'
export default {
  components: { ProductCard, ReviewHistory },
  data: () => ({ tableData: [], pageNum: 1, total: 0, loading: false, error: '' }),
  created() {
    this.load(1)
  },
  methods: {
    async load(page = 1) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/goods/selectPage', { params: { pageNum: page, pageSize: 12 } })
        if (r.code !== '200') throw new Error(r.msg)
        this.tableData = r.data.list || []
        this.total = r.data.total || 0
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
    async remove(item) {
      try {
        await this.$confirm('删除“' + item.name + '”？', '删除商品', { type: 'warning' })
        const r = await this.$request.delete('/goods/delete/' + item.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('商品已删除')
        this.load(1)
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.$message.error(e.message || '删除失败')
      }
    },
  },
}
</script>
<style scoped>
.goods-status {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #7a8a7b;
  margin: 0 0 14px;
  padding-top: 12px;
  border-top: 1px solid #edf1e9;
}
.goods-actions {
  display: flex;
  gap: 12px;
}
.goods-actions .el-button:first-child {
  flex: 1;
}
.goods-actions .el-button {
  margin: 0;
}
</style>
