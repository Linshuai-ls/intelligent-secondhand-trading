<template>
  <main class="payment-page" v-loading="loading">
    <header>
      <h2>订单支付</h2>
      <el-button @click="$router.push('/front/orders')">返回订单</el-button>
    </header>
    <el-result v-if="error" icon="warning" title="无法查看支付信息" :sub-title="error"
      ><el-button slot="extra" @click="load">重新加载</el-button></el-result
    >
    <section v-else-if="order" class="payment-card">
      <div class="summary">
        <i class="el-icon-wallet" />
        <div>
          <h3>订单信息</h3>
          <p>订单编号：{{ order.orderNo }}</p>
        </div>
        <el-tag>{{ order.status }}</el-tag>
      </div>
      <el-result v-if="resultVisible" :icon="resultIcon" :title="title" :sub-title="resultText" />
      <dl>
        <div>
          <dt>商品名称</dt>
          <dd>{{ order.goodsName }}</dd>
        </div>
        <div>
          <dt>下单时间</dt>
          <dd>{{ order.time }}</dd>
        </div>
        <div>
          <dt>收货人</dt>
          <dd>{{ order.userName }}</dd>
        </div>
        <div>
          <dt>收货地址</dt>
          <dd>{{ order.address }}</dd>
        </div>
        <div>
          <dt>支付方式</dt>
          <dd>
            <el-radio-group v-if="order.status === '待支付'" v-model="paymentMethod" :disabled="submitting"
              ><el-radio label="WECHAT">微信支付</el-radio
              ><el-radio label="ALIPAY">支付宝支付</el-radio></el-radio-group
            ><span v-else>{{ methodNames[recordedMethod] || '未记录' }}</span>
          </dd>
        </div>
        <div v-if="order.payNo">
          <dt>支付单号</dt>
          <dd>{{ order.payNo }}</dd>
        </div>
        <div v-if="order.payTime">
          <dt>支付时间</dt>
          <dd>{{ order.payTime }}</dd>
        </div>
      </dl>
      <div class="amount">
        <span>订单金额</span><strong>￥{{ amount }}</strong>
      </div>
      <p v-if="order.status === '待支付' && !outcome" class="hint">
        请核对收货信息。超时未支付将自动取消订单。
      </p>
      <footer>
        <el-button :disabled="submitting" @click="refreshOrder">刷新订单</el-button>
        <template v-if="order.status === '待支付'">
          <el-button v-if="!outcome" :disabled="submitting" @click="finish('CANCELLED')"
            >取消本次支付</el-button
          >
          <el-button v-if="outcome" type="primary" :loading="submitting" @click="retry">重新支付</el-button>
          <el-button v-else type="primary" :loading="submitting" @click="confirmPayment">确认支付</el-button>
        </template>
        <el-button v-else type="primary" @click="$router.push('/front/orders')">查看订单</el-button>
      </footer>
      <section v-if="records" class="records">
        <h3>支付与退款记录</h3>
        <el-empty
          v-if="!records.attempts.length && !records.refunds.length"
          description="暂无记录"
          :image-size="60"
        />
        <div v-for="(a, i) in records.attempts" :key="'a' + i" class="record">
          <span>{{ outcomeNames[a.status] || a.status }}</span
          ><span>￥{{ Number(a.amount).toFixed(2) }}</span
          ><small>{{ a.finished_at || a.created_at }}</small>
        </div>
        <div v-for="(r, i) in records.refundEvents" :key="'refund' + i" class="record refund">
          <div>{{ r.note }}</div>
          <span>{{ refundNames[r.action] }}</span
          ><small>{{ r.created_at }}</small>
        </div>
      </section>
    </section>
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
export default {
  name: 'Payment',
  data: () => ({
    order: null,
    records: null,
    loading: false,
    submitting: false,
    error: '',
    token: '',
    outcome: '',
    paymentMethod: 'ALIPAY',
    methodNames: { ALIPAY: '支付宝支付', WECHAT: '微信支付' },
    outcomeNames: { PENDING: '等待支付', SUCCESS: '支付成功', FAILED: '支付失败', CANCELLED: '已取消支付' },
    refundNames: {
      REQUESTED: '申请退款',
      PENDING: '待处理',
      APPROVED: '退款成功',
      REJECTED: '退款申请未通过',
    },
  }),
  computed: {
    recordedMethod() {
      return this.records && this.records.payments.length ? this.records.payments[0].payment_method : null
    },
    amount() {
      return this.order ? Number(this.order.total).toFixed(2) : '--'
    },
    resultVisible() {
      return this.outcome !== '' || this.order.status !== '待支付'
    },
    title() {
      if (!this.order) return '订单支付'
      if (this.order.status === '待支付')
        return { FAILED: '支付失败', CANCELLED: '本次支付已取消' }[this.outcome] || '请确认支付'
      return (
        {
          待发货: '支付成功',
          待收货: '卖家已发货',
          已完成: '交易完成',
          退款中: '退款处理中',
          已退款: '退款成功',
          已取消: '订单已取消',
        }[this.order.status] || '订单状态已更新'
      )
    },
    resultIcon() {
      return this.outcome === 'FAILED'
        ? 'error'
        : this.order.status === '待支付' || ['退款中', '已取消'].includes(this.order.status)
        ? 'info'
        : 'success'
    },
    resultText() {
      return (
        {
          待发货: '订单已支付，等待卖家发货。',
          待收货: '请在收到商品后确认收货。',
          已完成: '买家已确认收货，交易完成。',
          退款中: '退款申请已提交，等待卖家处理。',
          已退款: '退款已处理完成，可在下方查看记录。',
          已取消: '此订单已关闭。',
        }[this.order.status] ||
        (this.outcome === 'FAILED' ? '请核对订单状态后重新支付。' : '订单仍保留，可重新发起支付。')
      )
    },
  },
  watch: {
    '$route.query.id': {
      immediate: true,
      handler() {
        this.load()
      },
    },
  },
  methods: {
    async api(method, url, data) {
      const r = await this.$request({ method, url, data })
      if (r.code !== '200') throw new Error(r.msg)
      return r.data
    },
    async fetchOrder() {
      const id = String(this.$route.query.id || '')
      if (!/^[1-9]\d*$/.test(id)) throw new Error('请从我的订单进入支付页面')
      const o = await this.api('get', '/orders/selectById/' + id)
      const user = getSession(frontScope())
      if (!o || o.userId !== user.id || user.role !== 'USER') throw new Error('仅下单买家可以查看此支付页面')
      return o
    },
    async load() {
      this.loading = true
      this.error = ''
      this.order = null
      this.outcome = ''
      this.token = String(this.$route.query.paymentToken || '')
      try {
        this.order = await this.fetchOrder()
        if (this.order.status === '待支付' && !this.token) await this.openPayment()
        await this.loadRecords()
      } catch (e) {
        this.error = e.message || '订单加载失败，请重试'
      } finally {
        this.loading = false
      }
    },
    async openPayment() {
      const p = await this.api('post', `/orders/${this.order.id}/pay`)
      this.token = p.paymentToken
      this.outcome = ''
      await this.$router.replace(p.paymentUrl)
    },
    async loadRecords() {
      this.records = await this.api('get', `/orders/${this.order.id}/payment-records`)
    },
    async refreshOrder() {
      this.loading = true
      try {
        this.order = await this.fetchOrder()
        await this.loadRecords()
      } catch (e) {
        this.$message.error(e.message || '刷新失败')
      } finally {
        this.loading = false
      }
    },
    async confirmPayment() {
      try {
        await this.$confirm(
          `确认使用${this.methodNames[this.paymentMethod]}支付￥${this.amount}？`,
          '确认支付',
          { confirmButtonText: '确认支付', cancelButtonText: '返回核对' }
        )
        await this.finish('SUCCESS')
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.$message.error(e.message || '支付请求失败')
      }
    },
    async finish(outcome) {
      if (this.submitting) return
      this.submitting = true
      try {
        if (!this.token) await this.openPayment()
        const r = await this.api('post', `/orders/${this.order.id}/pay/confirm`, {
          paymentToken: this.token,
          outcome,
          paymentMethod: this.paymentMethod,
        })
        this.outcome = r.outcome
        this.order = await this.fetchOrder()
        await this.loadRecords()
      } catch (e) {
        this.$message.error(e.message || '请求失败，请刷新订单核对结果')
      } finally {
        this.submitting = false
      }
    },
    async retry() {
      this.submitting = true
      try {
        await this.openPayment()
        await this.loadRecords()
      } catch (e) {
        this.$message.error(e.message || '暂时无法重新支付')
      } finally {
        this.submitting = false
      }
    },
  },
}
</script>
<style scoped>
dd {
  min-width: 0;
  flex: 1;
}
.payment-card .el-radio-group {
  display: flex;
  flex-wrap: wrap;
  gap: 14px 20px;
}
.payment-card /deep/ .el-radio {
  margin-right: 0;
}
.payment-page {
  max-width: 880px;
  margin: 32px auto;
  padding: 0 20px;
  color: #263445;
}
header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24px;
  gap: 16px;
}
h2 {
  margin: 0;
  font-size: 24px;
}
.payment-card {
  padding: 32px;
  background: #fff;
  border: 1px solid #e5eaf0;
  border-radius: 6px;
}
.summary {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 24px;
  border-bottom: 1px solid #edf0f4;
}
.summary > i {
  font-size: 36px;
  color: #2459a9;
}
.summary > div {
  flex: 1;
  min-width: 0;
}
h3 {
  margin: 0 0 10px;
  font-size: 19px;
}
.summary p {
  margin: 0;
  color: #7a8592;
  font-size: 13px;
  overflow-wrap: anywhere;
}
dl {
  padding: 12px 0;
  margin: 0;
}
dl > div {
  display: flex;
  gap: 16px;
  margin: 20px 0;
  line-height: 1.7;
}
dt {
  color: #77818e;
  width: 90px;
  flex-shrink: 0;
}
dd {
  margin: 0;
  overflow-wrap: anywhere;
}
.amount {
  border-top: 1px solid #edf0f4;
  padding: 24px 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.amount strong {
  color: #df5c38;
  font-size: 30px;
}
.hint {
  background: #f3f6fb;
  color: #68798e;
  padding: 14px;
  border-radius: 8px;
  line-height: 1.8;
  font-size: 13px;
}
footer {
  margin-top: 24px;
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}
footer .el-button + .el-button {
  margin-left: 0;
}
.records {
  border-top: 1px solid #edf0f4;
  margin-top: 28px;
  padding-top: 24px;
}
.record {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 14px 0;
  border-bottom: 1px solid #edf0f4;
  font-size: 13px;
}
.record small {
  color: #89919d;
}
.refund p {
  margin: 8px 0 0;
  color: #77818e;
}
@media (max-width: 600px) {
  .payment-page {
    margin: 20px auto;
    padding: 0 12px;
  }
  .payment-card {
    padding: 20px;
  }
  .summary {
    flex-wrap: wrap;
  }
  h2 {
    font-size: 21px;
  }
  .amount strong {
    font-size: 26px;
  }
}
</style>
