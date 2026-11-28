<template>
  <article class="order-card">
    <header>
      <div>
        <span>{{ order.time }}</span
        ><span class="order-number">订单 {{ order.orderNo }}</span>
      </div>
      <el-tag :type="statusType">{{ order.status }}</el-tag>
    </header>
    <div class="order-body">
      <el-image :src="order.goodsImg" fit="cover" :preview-src-list="order.goodsImg ? [order.goodsImg] : []"
        ><i slot="error" class="el-icon-picture-outline"
      /></el-image>
      <div class="order-copy">
        <h3>{{ order.goodsName }}</h3>
        <p>买家 {{ order.user || order.userName }} · 卖家 {{ order.saleName }}</p>
        <el-collapse
          ><el-collapse-item title="订单详情" :name="order.id"
            ><p>收货人：{{ order.userName }} · {{ order.phone }}</p>
            <p>收货地址：{{ order.address }}</p>
            <p v-if="order.payNo">支付单号：{{ order.payNo }}</p>
            <p v-if="order.payTime">支付时间：{{ order.payTime }}</p></el-collapse-item
          ></el-collapse
        >
      </div>
      <strong>¥{{ Number(order.total).toFixed(2) }}</strong>
    </div>
    <footer v-if="hasActions"><slot /></footer>
  </article>
</template>
<script>
export default {
  props: { order: { type: Object, required: true } },
  computed: {
    hasActions() {
      return (this.$slots.default || []).some((node) => node.tag)
    },
    statusType() {
      return (
        { 待支付: 'warning', 已完成: 'success', 已取消: 'info', 已退款: 'info', 退款中: 'warning' }[
          this.order.status
        ] || ''
      )
    },
  },
}
</script>
<style scoped>
.order-card {
  background: #fff;
  border: 1px solid #e1e8e4;
  border-radius: 16px;
  overflow: hidden;
  margin-bottom: 16px;
}
.order-card header {
  padding: 16px 24px;
  display: flex;
  justify-content: space-between;
  gap: 16px;
  background: #fafcfb;
  align-items: center;
  font-size: 12px;
  color: #6c7c73;
}
.order-card header > div {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
}
.order-number {
  overflow-wrap: anywhere;
}
.order-body {
  padding: 24px;
  display: flex;
  gap: 20px;
  align-items: flex-start;
}
.order-body > .el-image {
  width: 90px;
  height: 90px;
  flex-shrink: 0;
  border-radius: 10px;
  background: #f0f4f1;
  display: grid;
  place-items: center;
}
.order-copy {
  flex: 1;
  min-width: 0;
}
h3 {
  font-size: 17px;
  margin: 0 0 10px;
  overflow-wrap: anywhere;
}
p {
  color: #6f7c74;
  font-size: 13px;
  line-height: 1.8;
  margin: 0 0 6px;
  overflow-wrap: anywhere;
}
strong {
  font-size: 22px;
  color: #a84f39;
  white-space: nowrap;
}
.el-collapse {
  border: none;
}
.order-card /deep/ .el-collapse-item__header {
  height: 36px;
  line-height: 36px;
  border: 0;
  color: #547563;
}
.order-card /deep/ .el-collapse-item__wrap {
  border: none;
}
.order-card /deep/ .el-collapse-item__content {
  padding-bottom: 0;
}
footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
  border-top: 1px solid #edf1ee;
  padding: 14px 24px;
}
footer /deep/ .el-button {
  margin: 0;
}
@media (max-width: 600px) {
  .order-card header {
    padding: 14px;
  }
  .order-card header > div {
    gap: 6px;
  }
  .order-body {
    padding: 16px;
    gap: 12px;
    flex-wrap: wrap;
  }
  .order-body > .el-image {
    width: 64px;
    height: 64px;
  }
  .order-copy {
    flex-basis: calc(100% - 80px);
  }
  strong {
    margin-left: auto;
  }
  footer {
    padding: 14px;
  }
  h3 {
    font-size: 15px;
  }
}
</style>
