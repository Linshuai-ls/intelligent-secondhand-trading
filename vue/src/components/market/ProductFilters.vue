<template>
  <form class="product-filters" :class="{ 'filters-expanded': expanded }" @submit.prevent="$emit('search')">
    <el-input
      :value="value.name"
      label="商品关键词"
      placeholder="搜索商品"
      clearable
      @input="set('name', $event)"
      ><i slot="prefix" class="el-input__icon el-icon-search"
    /></el-input>
    <el-select
      :value="value.category"
      aria-label="商品分类"
      placeholder="全部分类"
      clearable
      @input="set('category', $event)"
      ><el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.name"
    /></el-select>
    <div class="price-filter">
      <el-input-number
        :value="value.minPrice"
        label="最低价格"
        placeholder="最低价"
        :min="0"
        :precision="2"
        :controls="false"
        @input="set('minPrice', $event)"
      /><span>—</span
      ><el-input-number
        :value="value.maxPrice"
        label="最高价格"
        placeholder="最高价"
        :min="0"
        :precision="2"
        :controls="false"
        @input="set('maxPrice', $event)"
      />
    </div>
    <el-select :value="value.sort" aria-label="排序" @input="set('sort', $event)"
      ><el-option value="最新" label="最新发布" /><el-option value="最热" label="最多浏览" /><el-option
        value="价格升序"
        label="价格从低到高" /><el-option value="价格降序" label="价格从高到低"
    /></el-select>
    <div class="filter-actions">
      <el-button
        class="filter-toggle"
        :aria-label="expanded ? '收起' : '筛选'"
        :aria-expanded="String(expanded)"
        @click="expanded = !expanded"
        >{{ expanded ? '收起' : '筛选' }}
        <i aria-hidden="true" :class="expanded ? 'el-icon-arrow-up' : 'el-icon-arrow-down'"
      /></el-button>
      <el-button type="primary" native-type="submit">搜索</el-button
      ><el-button @click="$emit('reset')">重置</el-button>
    </div>
  </form>
</template>
<script>
export default {
  data: () => ({ expanded: false }),
  props: { value: { type: Object, required: true }, categories: { type: Array, default: () => [] } },
  methods: {
    set(key, value) {
      this.$emit('input', { ...this.value, [key]: value })
    },
  },
}
</script>
<style scoped>
.product-filters {
  display: grid;
  grid-template-columns: minmax(180px, 1.4fr) minmax(140px, 1fr) minmax(210px, 1.2fr) minmax(140px, 0.8fr) auto;
  gap: 12px;
  align-items: center;
}
.price-filter {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  color: #84918b;
}
.price-filter .el-input-number {
  width: 50%;
  min-width: 0;
}
.filter-actions {
  display: flex;
  gap: 8px;
}
.filter-actions .el-button {
  margin: 0;
}
.filter-toggle {
  display: none;
}
@media (max-width: 1000px) {
  .product-filters {
    grid-template-columns: 1fr 1fr;
  }
  .filter-actions {
    justify-content: flex-end;
  }
}
@media (max-width: 560px) {
  .filter-toggle {
    display: inline-block;
  }
  .product-filters:not(.filters-expanded) > .el-select,
  .product-filters:not(.filters-expanded) > .price-filter {
    display: none;
  }
  .product-filters {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }
  .product-filters > .el-input,
  .price-filter {
    grid-column: 1/-1;
  }
  .filter-actions {
    grid-column: 1/-1;
  }
  .filter-actions .el-button {
    flex: 1;
  }
}
</style>
