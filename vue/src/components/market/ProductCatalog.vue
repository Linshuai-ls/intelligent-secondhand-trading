<template>
  <main class="catalog-page">
    <section v-if="home" class="catalog-hero">
      <div>
        <h1>给闲置找到下一位主人</h1>
        <el-button type="primary" @click="$router.push('/front/addGoods')"
          ><i class="el-icon-plus" /> 发布闲置</el-button
        ><el-button @click="$router.push('/front/userHelp')">发布求购</el-button>
      </div>
      <router-link class="guide-entry" to="/front/guide"
        ><i class="el-icon-magic-stick" />
        <div>
          <h2>智能导购</h2>
          <p>说出预算和用途，查看商品与推荐依据。</p>
          <span>开始选购 <i class="el-icon-right" /></span></div
      ></router-link>
    </section>
    <header v-else class="market-heading">
      <h1>搜索商品</h1>
      <el-button @click="$router.push('/front/guide')">试试智能导购 <i class="el-icon-right" /></el-button>
    </header>
    <section class="surface catalog-controls">
      <ProductFilters v-model="filters" :categories="categories" @search="search" @reset="reset" />
      <div class="category-shortcuts">
        <button :class="{ active: !filters.category }" @click="category('')">全部</button
        ><button
          v-for="c in categories"
          :key="c.id"
          :class="{ active: filters.category === c.name }"
          @click="category(c.name)"
        >
          {{ c.name }}
        </button>
      </div>
    </section>
    <div class="market-toolbar">
      <h2>
        {{ home ? '发现好物' : '搜索结果' }} <small>{{ total }} 件</small>
      </h2>
      <span class="muted"
        >{{ applied.category || '全部分类'
        }}<template v-if="applied.name"> · “{{ applied.name }}”</template></span
      >
    </div>
    <div v-if="error" class="surface">
      <el-result icon="warning" title="商品加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load(pageNum)">重新加载</el-button></el-result
      >
    </div>
    <div v-else v-loading="loading" class="catalog-results">
      <div class="product-grid"><ProductCard v-for="item in goods" :key="item.id" :product="item" /></div>
      <el-empty v-if="!loading && !goods.length" description="暂无符合条件的商品"
        ><el-button @click="reset">清除筛选</el-button></el-empty
      >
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
import ProductCard from './ProductCard'
import ProductFilters from './ProductFilters'
const blank = () => ({ name: '', category: '', sort: '最新', minPrice: undefined, maxPrice: undefined })
export default {
  components: { ProductCard, ProductFilters },
  props: { home: Boolean },
  data: () => ({
    filters: blank(),
    applied: blank(),
    categories: [],
    goods: [],
    total: 0,
    pageNum: 1,
    loading: false,
    error: '',
    requestId: 0,
  }),
  watch: {
    '$route.query': {
      handler() {
        this.readQuery()
        this.load(1)
      },
    },
  },
  created() {
    this.readQuery()
    this.load(1)
    this.$request
      .get('/category/selectAll')
      .then((r) => {
        if (r.code === '200') this.categories = r.data || []
      })
      .catch(() => this.$message.error('分类加载失败'))
  },
  methods: {
    readQuery() {
      const q = this.$route.query
      this.filters = {
        name: q.name || '',
        category: q.category || '',
        sort: q.sort || '最新',
        minPrice: q.minPrice == null ? undefined : Number(q.minPrice),
        maxPrice: q.maxPrice == null ? undefined : Number(q.maxPrice),
      }
    },
    search() {
      if (
        this.filters.minPrice != null &&
        this.filters.maxPrice != null &&
        this.filters.minPrice > this.filters.maxPrice
      ) {
        this.$message.warning('最低价不能高于最高价')
        return
      }
      const query = {}
      Object.entries(this.filters).forEach(([k, v]) => {
        if (v !== '' && v != null) query[k] = String(v)
      })
      if (JSON.stringify(query) === JSON.stringify(this.$route.query)) {
        this.load(1)
        return
      }
      this.$router.replace({ path: this.$route.path, query }).catch((e) => {
        if (e.name !== 'NavigationDuplicated') this.$message.error('搜索失败')
      })
    },
    category(name) {
      this.filters.category = name
      this.search()
    },
    reset() {
      this.filters = blank()
      this.search()
    },
    async load(page = 1) {
      const id = ++this.requestId
      this.loading = true
      this.error = ''
      this.pageNum = page
      this.applied = { ...this.filters }
      try {
        const r = await this.$request.get('/goods/selectFrontPage', {
          params: {
            ...this.filters,
            category: this.filters.category || undefined,
            name: this.filters.name || undefined,
            pageNum: page,
            pageSize: 12,
          },
        })
        if (id !== this.requestId) return
        if (r.code !== '200') throw new Error(r.msg)
        this.goods = r.data.list || []
        this.total = r.data.total || 0
      } catch (e) {
        if (id === this.requestId) this.error = e.message || '请稍后重试'
      } finally {
        if (id === this.requestId) this.loading = false
      }
    },
  },
}
</script>
<style scoped>
.catalog-hero {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 40px;
  align-items: center;
  background: #eaf1e7;
  border: 1px solid #dae5d8;
  border-radius: 22px;
  padding: 40px;
  margin-bottom: 28px;
}
.eyebrow {
  display: block;
  color: #5a795e;
  font-size: 12px;
  margin-bottom: 12px;
  letter-spacing: 2px;
}
.catalog-hero h1 {
  font-size: 34px;
  letter-spacing: -1px;
  margin-bottom: 28px;
}
.catalog-hero p {
  color: #60745f;
  line-height: 1.8;
  margin: 14px 0 24px;
}
.guide-entry {
  padding: 28px;
  border: 1px solid #c8d9c7;
  border-radius: 16px;
  display: flex;
  gap: 18px;
  background: #ffffffa3;
  color: #294d35;
}
.guide-entry > i {
  font-size: 30px;
  margin-top: 4px;
}
.guide-entry h2 {
  font-size: 20px;
  margin: 0;
}
.guide-entry p {
  margin: 10px 0 14px;
  font-size: 13px;
}
.guide-entry span {
  font-size: 13px;
  font-weight: 600;
}
.catalog-controls {
  margin-bottom: 28px;
}
.category-shortcuts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid #edf0eb;
}
.category-shortcuts button {
  font: inherit;
  font-size: 12px;
  border: 0;
  border-radius: 30px;
  background: #f5f7f4;
  color: #64736a;
  padding: 8px 14px;
  cursor: pointer;
}
.category-shortcuts button.active {
  background: #e2eee4;
  color: #245c3a;
}
.market-toolbar h2 {
  font-size: 20px;
  margin: 0;
}
.market-toolbar small {
  font-size: 13px;
  color: #7b887f;
  font-weight: 400;
  margin-left: 8px;
}
.catalog-results {
  min-height: 180px;
}
@media (max-width: 900px) {
  .catalog-hero {
    gap: 24px;
    padding: 28px;
  }
  .catalog-hero h1 {
    font-size: 28px;
  }
  .guide-entry {
    padding: 20px;
  }
}
@media (max-width: 650px) {
  .catalog-hero {
    grid-template-columns: 1fr;
    gap: 22px;
    padding: 24px;
  }
  .catalog-hero h1 {
    font-size: 26px;
  }
  .guide-entry {
    padding: 18px;
  }
  .catalog-hero p {
    margin-bottom: 18px;
  }
  .guide-entry p {
    margin: 8px 0 12px;
  }
  .category-shortcuts {
    flex-wrap: nowrap;
    overflow-x: auto;
    padding-bottom: 4px;
  }
  .category-shortcuts button {
    white-space: nowrap;
    flex-shrink: 0;
  }
  .catalog-hero .el-button {
    padding: 10px 16px;
  }
}
</style>
