<template>
  <main class="orders-page">
    <header class="market-heading">
      <h1>我的订单</h1>
      <span class="muted">{{ total }} 笔订单</span>
    </header>
    <div class="surface order-filters">
      <el-radio-group v-model="url" @change="load(1)"
        ><el-radio-button label="selectPage">我购买的</el-radio-button
        ><el-radio-button label="selectSalePage">我出售的</el-radio-button></el-radio-group
      >
      <form @submit.prevent="load(1)">
        <el-input v-model="goodsName" clearable placeholder="商品名称" label="订单商品名称" /><el-input
          v-model="orderNo"
          clearable
          placeholder="订单编号"
          label="订单编号"
        /><el-select v-model="status" clearable placeholder="全部状态"
          ><el-option
            v-for="s in ['待支付', '待发货', '待收货', '已完成', '已取消', '退款中', '已退款']"
            :key="s"
            :value="s" /></el-select
        ><el-button native-type="submit" type="primary">查询</el-button
        ><el-button @click="reset">重置</el-button>
      </form>
    </div>
    <div v-loading="loading" class="order-results">
      <el-result v-if="loadError" icon="warning" title="订单加载失败" :sub-title="loadError"
        ><el-button slot="extra" @click="load(pageNum)">重试</el-button></el-result
      ><template v-else
        ><OrderCard v-for="order in tableData" :key="order.id" :order="order"
          ><el-button
            v-if="order.status === '待支付' && order.userId === user.id"
            type="primary"
            :loading="payingId === order.id"
            @click="pay(order)"
            >去支付</el-button
          ><el-button
            v-if="order.status === '待支付' && order.userId === user.id"
            @click="changeStatus(order, '已取消')"
            >取消订单</el-button
          ><el-button
            v-if="order.status !== '待支付' && order.userId === user.id"
            @click="$router.push('/front/payment?id=' + order.id)"
            >支付记录</el-button
          ><el-button
            v-if="order.status === '待发货' && order.userId === user.id"
            @click="requestRefund(order)"
            >申请退款</el-button
          ><el-button
            v-if="order.status === '退款中' && order.saleId === user.id"
            type="primary"
            @click="reviewRefund(order)"
            >处理退款</el-button
          ><el-button
            v-if="order.status === '待发货' && order.saleId === user.id"
            type="primary"
            @click="changeStatus(order, '待收货')"
            >确认发货</el-button
          ><el-button
            v-if="order.status === '待收货' && order.userId === user.id"
            type="primary"
            @click="changeStatus(order, '已完成')"
            >确认收货</el-button
          ></OrderCard
        ><el-empty v-if="!loading && !tableData.length" description="暂无订单" />
        <div v-if="total" class="market-pagination">
          <el-pagination
            background
            :current-page="pageNum"
            :page-size="pageSize"
            :pager-count="5"
            layout="prev, pager, next"
            :total="total"
            @current-change="handleCurrentChange"
          /></div
      ></template>
    </div>
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import OrderCard from '@/components/market/OrderCard'
export default {
  name: 'Orders',
  components: { OrderCard },
  data() {
    return {
      url: 'selectPage',
      loading: false,
      loadError: '',
      tableData: [], // 所有的数据
      payingId: null,
      pageNum: 1, // 当前的页码
      pageSize: 10, // 每页显示的个数
      total: 0,
      fromVisible: false,
      form: {},
      user: getSession(frontScope()),
      rules: {},
      ids: [],
      goodsName: null,
      orderNo: null,
      status: null,
    }
  },
  created() {
    this.load(1)
  },
  methods: {
    async requestRefund(row) {
      try {
        const { value } = await this.$prompt('请填写退款原因', '申请退款', {
          inputType: 'textarea',
          inputValidator: (v) => (v && v.trim() && v.length <= 500 ? true : '请输入500字以内的退款原因'),
        })
        const r = await this.$request.post(`/orders/${row.id}/refund/request`, { reason: value })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('退款申请已提交')
        this.load(1)
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.$message.error(e.message || '申请失败')
      }
    },
    async reviewRefund(row) {
      try {
        const r = await this.$request.get(`/orders/${row.id}/payment-records`)
        if (r.code !== '200') throw new Error(r.msg)
        const request = r.data.refunds.find((x) => x.status === 'PENDING')
        if (!request) throw new Error('没有待处理的退款申请')
        const action = await this.$confirm('买家退款原因：' + request.reason, '处理退款', {
          confirmButtonText: '同意退款',
          cancelButtonText: '拒绝退款',
          distinguishCancelAndClose: true,
        }).then(
          () => true,
          (e) => {
            if (e === 'cancel') return false
            throw e
          }
        )
        let decision = '同意退款'
        if (!action) {
          const input = await this.$prompt('请填写拒绝原因', '退款处理', {
            inputValidator: (v) => (v && v.trim() && v.length <= 500 ? true : '请输入500字以内的处理说明'),
          })
          decision = input.value
        }
        const result = await this.$request.post(`/orders/${row.id}/refund/decision`, {
          approved: action,
          decision,
        })
        if (result.code !== '200') throw new Error(result.msg)
        this.$message.success(action ? '退款已完成' : '退款申请已拒绝')
        this.load(1)
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.$message.error(e.message || '处理失败')
      }
    },
    async pay(row) {
      if (this.payingId !== null) return
      this.payingId = row.id
      try {
        const r = await this.$request.post(`/orders/${row.id}/pay`)
        if (r.code !== '200') throw new Error(r.msg)
        await this.$router.push(r.data.paymentUrl)
      } catch (e) {
        this.$message.error(e.message || '支付页面暂时无法打开，请重试')
      } finally {
        this.payingId = null
      }
    },
    changeStatus(row, status) {
      this.$confirm(
        { 已取消: '取消这笔订单？', 待收货: '确认已发出商品？', 已完成: '确认已经收到商品？' }[status],
        '确认操作',
        { type: 'warning' }
      )
        .then((response) => {
          this.form = JSON.parse(JSON.stringify(row))
          this.form.status = status
          this.$request.put('/orders/update', this.form).then((res) => {
            if (res.code === '200') {
              // 表示成功保存
              this.$message.success('操作成功')
              this.load(1)
            } else {
              this.$message.error(res.msg) // 弹出错误的信息
            }
          })
        })
        .catch((e) => {})
    },
    async load(pageNum) {
      if (pageNum) this.pageNum = pageNum
      this.loading = true
      this.loadError = ''
      try {
        const r = await this.$request.get('/orders/' + this.url, {
          params: {
            pageNum: this.pageNum,
            pageSize: this.pageSize,
            goodsName: this.goodsName,
            status: this.status,
            orderNo: this.orderNo,
          },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.tableData = r.data.list || []
        this.total = r.data.total || 0
      } catch (e) {
        this.loadError = e.message || '订单加载失败'
      } finally {
        this.loading = false
      }
    },
    reset() {
      this.goodsName = null
      this.orderNo = null
      this.status = null
      this.load(1)
    },
    handleCurrentChange(pageNum) {
      this.load(pageNum)
    },
  },
}
</script>

<style scoped>
.order-filters {
  margin-bottom: 24px;
}
.order-filters form {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 20px;
}
.order-filters .el-input {
  flex: 1;
  min-width: 160px;
}
.order-filters .el-select {
  width: 150px;
}
.order-filters .el-button {
  margin: 0;
}
.order-results {
  min-height: 200px;
}
@media (max-width: 600px) {
  .order-filters .el-input {
    min-width: 100%;
    width: 100%;
  }
  .order-filters .el-select {
    flex: 1;
    width: 100%;
  }
}
</style>
