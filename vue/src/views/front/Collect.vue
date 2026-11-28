<template>
  <main>
    <header class="market-heading">
      <h1>我的收藏</h1>
      <span class="muted">{{ total }} 件商品</span>
    </header>
    <div class="market-toolbar">
      <el-button :disabled="!ids.length" @click="delBatch">取消选中收藏 {{ ids.length || '' }}</el-button
      ><el-button type="text" @click="$router.push('/front/home')"
        >继续逛逛 <i class="el-icon-right"
      /></el-button>
    </div>
    <el-checkbox-group v-model="ids" class="product-grid"
      ><ProductCard
        v-for="row in tableData"
        :key="row.id"
        :product="{ id: row.fid, name: row.goodsName || '商品已不可用', img: row.goodsImg }"
        ><div class="collect-actions">
          <el-checkbox :label="row.id">选择</el-checkbox
          ><el-button type="text" @click="del(row.id)">取消收藏</el-button>
        </div></ProductCard
      ></el-checkbox-group
    ><el-empty v-if="!tableData.length" description="还没有收藏的商品" />
    <div v-if="total" class="market-pagination">
      <el-pagination
        background
        :current-page="pageNum"
        :page-size="pageSize"
        :pager-count="5"
        layout="prev, pager, next"
        :total="total"
        @current-change="handleCurrentChange"
      />
    </div>
  </main>
</template>
<script>
import ProductCard from '@/components/market/ProductCard'
export default {
  name: 'Collect',
  components: { ProductCard },
  data() {
    return {
      tableData: [], // 所有的数据
      pageNum: 1, // 当前的页码
      pageSize: 10, // 每页显示的个数
      total: 0,
      title: null,
      fromVisible: false,
      form: {},
      user: JSON.parse(localStorage.getItem('xm-user') || '{}'),
      rules: {
        title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
        content: [{ required: true, message: '请输入内容', trigger: 'blur' }],
      },
      ids: [],
    }
  },
  created() {
    this.load(1)
  },
  methods: {
    del(id) {
      // 单个删除
      this.$confirm('取消收藏这件商品？', '取消收藏', { type: 'warning' })
        .then((response) => {
          this.$request.delete('/collect/delete/' + id).then((res) => {
            if (res.code === '200') {
              // 表示操作成功
              this.$message.success('操作成功')
              this.load(1)
            } else {
              this.$message.error(res.msg) // 弹出错误的信息
            }
          })
        })
        .catch(() => {})
    },
    handleSelectionChange(rows) {
      // 当前选中的所有的行数据
      this.ids = rows.map((v) => v.id) //  [1,2]
    },
    delBatch() {
      // 批量删除
      if (!this.ids.length) {
        this.$message.warning('先选择要取消收藏的商品')
        return
      }
      this.$confirm('取消收藏选中的商品？', '取消收藏', { type: 'warning' })
        .then((response) => {
          this.$request.delete('/collect/delete/batch', { data: this.ids }).then((res) => {
            if (res.code === '200') {
              // 表示操作成功
              this.$message.success('操作成功')
              this.load(1)
            } else {
              this.$message.error(res.msg) // 弹出错误的信息
            }
          })
        })
        .catch(() => {})
    },
    load(pageNum) {
      // 分页查询
      if (pageNum) this.pageNum = pageNum
      this.$request
        .get('/collect/selectPage', {
          params: {
            pageNum: this.pageNum,
            pageSize: this.pageSize,
            title: this.title,
          },
        })
        .then((res) => {
          this.ids = []
          this.tableData = res.data?.list || []
          this.total = res.data?.total
        })
    },
    reset() {
      this.title = null
      this.load(1)
    },
    handleCurrentChange(pageNum) {
      this.load(pageNum)
    },
  },
}
</script>

<style scoped>
.collect-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-top: 1px solid #edf1e9;
  padding-top: 12px;
}
</style>
