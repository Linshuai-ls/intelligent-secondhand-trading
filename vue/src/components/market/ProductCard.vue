<template>
  <article class="product-card" :class="{ compact }">
    <router-link class="product-link" :to="'/front/goodsDetail?id=' + (product.id || product.fid)">
      <el-image
        v-if="product.img || product.goodsImg"
        class="product-photo"
        :src="product.img || product.goodsImg"
        fit="cover"
        lazy
      >
        <div slot="error" class="photo-empty"><i class="el-icon-picture-outline" /></div>
      </el-image>
      <div v-else class="product-photo photo-empty"><i class="el-icon-picture-outline" /></div>
      <div class="product-copy">
        <span v-if="product.category" class="product-category">{{ product.category }}</span>
        <h3>{{ product.name || product.goodsName }}</h3>
        <div v-if="condition" class="product-condition">{{ condition }}</div>
        <div v-if="product.price != null" class="product-price">¥{{ Number(product.price).toFixed(2) }}</div>
        <div class="product-meta">
          <span>{{ product.userName || product.address || '' }}</span
          ><span v-if="product.readCount != null">{{ product.readCount }} 次浏览</span>
        </div>
      </div>
    </router-link>
    <div v-if="$slots.default" class="product-extra"><slot /></div>
  </article>
</template>
<script>
export default {
  props: { product: { type: Object, required: true }, compact: Boolean },
  computed: {
    condition() {
      return this.product.facts && this.product.facts.condition ? this.product.facts.condition.value : ''
    },
  },
}
</script>
<style scoped>
.product-card {
  min-width: 0;
  background: #fff;
  border: 1px solid var(--market-line, #e5e7eb);
  border-radius: 6px;
  overflow: hidden;
  transition: border-color 0.15s;
}
.product-card:hover {
  border-color: #aebcd0;
}
.product-link {
  display: block;
  color: inherit;
}
.product-photo {
  width: 100%;
  aspect-ratio: 4/3;
  display: block;
  background: #f3f4f6;
}
.product-photo /deep/ img {
  object-position: center;
}
.photo-empty {
  height: 100%;
  display: grid;
  place-items: center;
  color: #a8b8b4;
  font-size: 34px;
}
.product-copy {
  padding: 14px;
}
.product-category {
  font-size: 12px;
  color: #737b88;
}
h3 {
  font-size: 16px;
  font-weight: 600;
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 50px;
  margin: 6px 0 10px;
  overflow-wrap: anywhere;
}
.product-condition {
  font-size: 12px;
  color: #586879;
  margin-bottom: 8px;
}
.product-price {
  font-size: 23px;
  font-weight: 700;
  color: #d7462a;
  font-variant-numeric: tabular-nums;
}
.product-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: #7a8581;
  font-size: 12px;
  margin-top: 12px;
}
.product-meta span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-extra {
  padding: 0 16px 16px;
}
.compact .product-link {
  display: flex;
  align-items: center;
}
.compact .product-photo {
  width: 104px;
  height: 104px;
  aspect-ratio: 1;
  flex-shrink: 0;
  margin: 16px 0 16px 16px;
  border-radius: 6px;
}
.compact .product-copy {
  flex: 1;
  min-width: 0;
}
.compact h3 {
  min-height: 0;
}
.compact .product-meta {
  margin-top: 6px;
}
@media (max-width: 600px) {
  .product-copy {
    padding: 12px;
  }
  h3 {
    font-size: 14px;
    min-height: 44px;
  }
  .product-price {
    font-size: 20px;
  }
  .product-meta {
    flex-wrap: wrap;
  }
  .compact .product-photo {
    width: 80px;
    height: 80px;
    margin-left: 12px;
  }
}
</style>
