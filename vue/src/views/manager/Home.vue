<template>
  <section class="admin-dashboard" v-loading="loading">
    <el-result v-if="error" icon="warning" title="工作台加载失败" :sub-title="error"
      ><el-button slot="extra" @click="load">重试</el-button></el-result
    ><template v-else
      ><div class="dashboard-todos">
        <router-link v-for="item in todos" :key="item.path" :to="item.path" class="admin-surface todo-card"
          ><div>
            <span>{{ item.title }}</span
            ><i :class="item.icon" />
          </div>
          <strong>{{ data[item.key] || 0 }}</strong>
          <p>查看待处理事项 <i class="el-icon-right" /></p
        ></router-link>
      </div>
      <div class="dashboard-body">
        <section class="admin-surface">
          <h2>交易概览</h2>
          <div class="overview-totals">
            <div>
              <strong>{{ data.goodsLive || 0 }}</strong
              ><span>在售商品</span>
            </div>
            <div>
              <strong>{{ data.users || 0 }}</strong
              ><span>平台用户</span>
            </div>
          </div>
          <div v-for="s in statuses" :key="s" class="order-summary">
            <span>{{ s }}</span
            ><strong>{{ orderCount(s) }}</strong>
          </div>
        </section>
        <section class="admin-surface">
          <h2>最近审核</h2>
          <el-empty v-if="!data.reviews || !data.reviews.length" description="暂无审核记录" /><el-timeline
            v-else
            ><el-timeline-item v-for="r in data.reviews" :key="r.id" :timestamp="r.created_at"
              ><router-link :to="'/' + r.resource_type">{{ r.resource_title }}</router-link>
              <p>
                {{ r.operator }} · {{ r.decision === '拒绝' ? '驳回' : r.decision
                }}<span v-if="r.reason"> · {{ r.reason }}</span>
              </p></el-timeline-item
            ></el-timeline
          >
        </section>
      </div></template
    >
  </section>
</template>
<script>
export default {
  data: () => ({
    loading: false,
    error: '',
    data: {},
    statuses: ['待支付', '待发货', '待收货', '已完成', '已取消', '退款中', '已退款'],
    todos: [
      { key: 'goodsPending', title: '待审核商品', path: '/goods?status=待审核', icon: 'el-icon-goods' },
      { key: 'postsPending', title: '待审核帖子', path: '/posts?status=待审核', icon: 'el-icon-document' },
      { key: 'helpPending', title: '待审核求购', path: '/help?status=待审核', icon: 'el-icon-search' },
      {
        key: 'feedbackPending',
        title: '待回复反馈',
        path: '/feedback?status=pending',
        icon: 'el-icon-chat-line-square',
      },
    ],
  }),
  created() {
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/admin/ops/overview')
        if (r.code !== '200') throw new Error(r.msg)
        this.data = r.data
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
    orderCount(s) {
      return (this.data.orders || []).filter((o) => o.status === s).reduce((n, o) => n + Number(o.count), 0)
    },
  },
}
</script>
<style scoped>
.dashboard-todos {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 20px;
  margin-bottom: 24px;
}
.todo-card {
  color: inherit;
  transition: border-color 0.15s;
}
.todo-card:hover {
  border-color: #96b2db;
}
.todo-card > div {
  display: flex;
  justify-content: space-between;
  color: #738195;
}
.todo-card i {
  color: #527cba;
}
.todo-card strong {
  display: block;
  font-size: 32px;
  font-weight: 600;
  margin: 18px 0;
}
.todo-card p {
  font-size: 12px;
  color: #8792a2;
}
.dashboard-body {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 24px;
}
.dashboard-body h2 {
  font-size: 16px;
  margin-bottom: 24px;
}
.overview-totals {
  display: flex;
  border-bottom: 1px solid #e8ecf2;
  margin-bottom: 16px;
  padding-bottom: 24px;
  gap: 50px;
}
.overview-totals strong {
  display: block;
  font-size: 26px;
}
.overview-totals span {
  font-size: 12px;
  color: #8792a2;
}
.order-summary {
  display: flex;
  justify-content: space-between;
  padding: 10px 0;
  color: #637187;
}
.el-timeline-item p {
  font-size: 12px;
  color: #8792a2;
  margin-top: 6px;
  line-height: 1.7;
}
.el-timeline-item a {
  color: #3b5479;
}
@media (max-width: 1100px) {
  .dashboard-todos {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 760px) {
  .dashboard-body {
    grid-template-columns: 1fr;
  }
  .dashboard-todos {
    gap: 12px;
  }
  .todo-card {
    padding: 16px;
  }
}
</style>
