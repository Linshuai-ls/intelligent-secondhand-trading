<template>
  <section>
    <form class="search" @submit.prevent="load(1)">
      <el-input v-model="orderNo" clearable placeholder="订单编号" /><el-input
        v-model="goodsName"
        clearable
        placeholder="商品名称"
      /><el-select v-model="status" clearable placeholder="全部订单状态"
        ><el-option v-for="s in statuses" :key="s" :value="s" /></el-select
      ><el-button type="primary" native-type="submit">查询</el-button
      ><el-button @click="reset">重置</el-button>
    </form>
    <div class="table" v-loading="loading">
      <el-result v-if="error" title="加载失败" :sub-title="error" icon="warning"
        ><el-button slot="extra" @click="load()">重试</el-button></el-result
      ><el-table v-else :data="rows" empty-text="暂无相关订单"
        ><el-table-column prop="orderNo" label="订单编号" min-width="210" /><el-table-column
          prop="goodsName"
          label="商品"
          min-width="220"
          show-overflow-tooltip
        /><el-table-column label="金额" width="120"
          ><template slot-scope="{ row }">¥{{ Number(row.total).toFixed(2) }}</template></el-table-column
        ><el-table-column label="交易双方" min-width="160"
          ><template slot-scope="{ row }"
            ><p>{{ row.user }}</p>
            <small class="order-seller">卖家：{{ row.saleName }}</small></template
          ></el-table-column
        ><el-table-column prop="time" label="下单时间" min-width="180" /><el-table-column
          label="状态"
          width="110"
          ><template slot-scope="{ row }"
            ><el-tag
              :type="row.status === '已完成' ? 'success' : row.status === '待支付' ? 'warning' : 'info'"
              >{{ row.status }}</el-tag
            ></template
          ></el-table-column
        ><el-table-column label="操作" width="110" fixed="right"
          ><template slot-scope="{ row }"
            ><el-button type="text" @click="open(row)">查看详情</el-button></template
          ></el-table-column
        ></el-table
      >
      <div class="pagination">
        <el-pagination
          background
          :page-size="10"
          :current-page="pageNum"
          :total="total"
          layout="total,prev,pager,next"
          :pager-count="5"
          @current-change="load"
        />
      </div>
    </div>
    <el-drawer title="订单详情" :visible.sync="visible" size="600px"
      ><div v-if="selected" class="admin-detail">
        <h2>{{ selected.goodsName }}</h2>
        <el-descriptions :column="1" border
          ><el-descriptions-item v-for="f in details" :key="f.key" :label="f.label">{{
            selected[f.key] || '—'
          }}</el-descriptions-item></el-descriptions
        ><el-image
          v-if="selected.goodsImg"
          :src="selected.goodsImg"
          style="width: 100%; height: 220px"
          fit="contain"
        />
        <div class="admin-review-panel">
          <h3>支付与退款记录</h3>
          <el-empty v-if="!records.length" description="暂无记录" :image-size="60" /><el-timeline v-else
            ><el-timeline-item v-for="(r, i) in records" :key="i" :timestamp="r.time"
              ><p>{{ r.title }}</p>
              <p>{{ r.detail }}</p></el-timeline-item
            ></el-timeline
          >
        </div>
      </div></el-drawer
    >
  </section>
</template>
<script>
export default {
  data: () => ({
    rows: [],
    total: 0,
    pageNum: 1,
    orderNo: '',
    goodsName: '',
    status: '',
    loading: false,
    error: '',
    selected: null,
    visible: false,
    records: [],
    statuses: ['待支付', '待发货', '待收货', '已完成', '已取消', '退款中', '已退款'],
    details: [
      { key: 'orderNo', label: '订单编号' },
      { key: 'status', label: '订单状态' },
      { key: 'total', label: '订单金额（元）' },
      { key: 'time', label: '下单时间' },
      { key: 'user', label: '买家' },
      { key: 'saleName', label: '卖家' },
      { key: 'userName', label: '收货人' },
      { key: 'phone', label: '联系电话' },
      { key: 'address', label: '收货地址' },
      { key: 'payNo', label: '支付单号' },
      { key: 'payTime', label: '支付时间' },
    ],
  }),
  created() {
    this.load(1)
  },
  methods: {
    async open(row) {
      this.selected = row
      this.visible = true
      this.records = []
      try {
        const r = await this.$request.get('/orders/' + row.id + '/payment-records')
        if (r.code !== '200') throw new Error(r.msg)
        this.records = [
          ...(r.data.payments || []).map((p) => ({
            time: p.paid_at,
            title:
              ({ ALIPAY: '支付宝支付', WECHAT: '微信支付' }[p.payment_method] || '支付') + ' ¥' + p.amount,
            detail: p.trade_no,
          })),
          ...(r.data.refundEvents || []).map((e) => ({
            time: e.created_at,
            title:
              { REQUESTED: '申请退款', APPROVED: '退款通过', REJECTED: '退款驳回' }[e.action] || '退款处理',
            detail: e.note,
          })),
        ]
      } catch (e) {
        this.$message.error(e.message || '记录加载失败')
      }
    },
    reset() {
      this.orderNo = ''
      this.goodsName = ''
      this.status = ''
      this.load(1)
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/orders/selectPage', {
          params: {
            pageNum: page,
            pageSize: 10,
            orderNo: this.orderNo || undefined,
            goodsName: this.goodsName || undefined,
            status: this.status || undefined,
          },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
  },
}
</script>
<style scoped>
.order-seller {
  color: #8a95a4;
}
</style>
