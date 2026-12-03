<template>
  <main class="catalog-page">
    <header class="catalog-heading">
      <h1>{{ home ? '闲置市场' : '搜索商品' }}</h1>
      <div v-if="!adminViewer" class="catalog-links">
        <router-link to="/front/userHelp">发布求购</router-link
        ><router-link to="/front/guide">按预算和用途选购 <i class="el-icon-arrow-right" /></router-link>
      </div>
    </header>
    <section class="surface catalog-controls">
      <div class="category-shortcuts" aria-label="商品分类">
        <span class="category-label">分类</span>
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
      <ProductFilters v-model="filters" :categories="categories" @search="search" @reset="reset" />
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
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import ProductCard from './ProductCard'
import ProductFilters from './ProductFilters'
const blank = () => ({ name: '', category: '', sort: '最新', minPrice: undefined, maxPrice: undefined })
export default {
  components: { ProductCard, ProductFilters },
  props: { home: Boolean },
  data: () => ({
    adminViewer: getSession(frontScope()).role === 'ADMIN',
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
.catalog-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}
.catalog-heading h1 {
  font-size: 24px;
  font-weight: 600;
}
.catalog-links {
  display: flex;
  gap: 24px;
  font-size: 13px;
}
.catalog-links a {
  color: var(--market-primary);
}
.catalog-links a:hover {
  text-decoration: underline;
}
.catalog-controls {
  margin-bottom: 24px;
  padding: 0 20px 20px;
}
.category-shortcuts {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 8px;
  padding: 14px 0;
  margin-bottom: 18px;
  border-bottom: 1px solid var(--market-line);
}
.category-label {
  font-size: 13px;
  color: var(--market-muted);
  margin-right: 12px;
}
.category-shortcuts button {
  font: inherit;
  font-size: 13px;
  border: 0;
  border-radius: 3px;
  background: transparent;
  color: #40444b;
  padding: 8px 10px;
  cursor: pointer;
}
.category-shortcuts button:hover {
  background: #f3f5f7;
  color: var(--market-primary);
}
.category-shortcuts button.active {
  background: #edf3fc;
  color: var(--market-primary);
  font-weight: 600;
}
.market-toolbar {
  border-bottom: 1px solid var(--market-line);
  padding-bottom: 14px;
}
.market-toolbar h2 {
  font-size: 18px;
  margin: 0;
  font-weight: 600;
}
.market-toolbar small {
  font-size: 13px;
  color: var(--market-muted);
  font-weight: 400;
  margin-left: 8px;
}
.catalog-results {
  min-height: 180px;
}
@media (max-width: 650px) {
  .catalog-heading {
    align-items: flex-start;
  }
  .catalog-heading h1 {
    font-size: 21px;
  }
  .catalog-links {
    gap: 12px;
    font-size: 12px;
    flex-wrap: wrap;
    justify-content: flex-end;
    max-width: 180px;
  }
  .catalog-controls {
    padding: 0 14px 14px;
  }
  .category-shortcuts {
    flex-wrap: nowrap;
    overflow-x: auto;
    gap: 4px;
    padding: 12px 0;
    margin-bottom: 14px;
  }
  .category-shortcuts button,
  .category-label {
    white-space: nowrap;
    flex-shrink: 0;
  }
}
</style>
