<template>
  <main class="supplements">
    <header class="market-heading">
      <h1>信息补充</h1>
      <el-button @click="$router.push('/front/guide')">智能导购 <i class="el-icon-right" /></el-button>
    </header>
    <div class="surface inquiry-filters">
      <el-radio-group v-model="seller" @change="load"
        ><el-radio-button :label="false">我发出的询问</el-radio-button
        ><el-radio-button :label="true">买家向我询问</el-radio-button></el-radio-group
      >
      <div>
        <el-select v-model="filter" aria-label="询问状态"
          ><el-option value="ALL" label="全部状态" /><el-option value="OPEN" label="待答复" /><el-option
            value="ANSWERED"
            label="已补充" /><el-option value="UNKNOWN" label="暂无法确认" /></el-select
        ><el-button :loading="loading" icon="el-icon-refresh" @click="load">刷新</el-button>
      </div>
    </div>
    <div v-loading="loading" class="inquiry-results">
      <el-alert v-if="error" :title="error" type="error" :closable="false" /><el-empty
        v-if="!groups.length && !loading && !error"
        description="暂无询问"
      />
      <section v-for="group in groups" :key="group.id" class="surface inquiry-group">
        <header class="inquiry-group-title">
          <router-link :to="'/front/goodsDetail?id=' + group.id">{{ group.name }}</router-link
          ><span>{{ group.items.length }} 条询问</span>
        </header>
        <InquiryCard
          v-for="item in group.items"
          :key="item.id"
          :item="item"
          :field="fields[item.field_name]"
          :seller="seller"
          @answer="openAnswer"
          @result="viewResult"
        />
      </section>
    </div>
    <el-dialog
      title="补充商品信息"
      :visible.sync="visible"
      width="min(560px,94vw)"
      :close-on-click-modal="false"
      ><p class="answer-product">{{ current.goods_name }} · {{ fields[current.field_name] }}</p>
      <p class="answer-question">{{ current.question }}</p>
      <el-alert v-if="existing" :title="'原记录：' + existing" type="info" :closable="false" /><el-checkbox
        v-model="unknown"
        class="unknown-choice"
        >暂时无法确认</el-checkbox
      ><el-select
        v-if="options[current.field_name]"
        v-model="value"
        :disabled="unknown"
        placeholder="选择实际情况"
        ><el-option v-for="v in options[current.field_name]" :key="v" :value="v" /></el-select
      ><el-input
        v-else
        v-model="value"
        :disabled="unknown"
        maxlength="200"
        placeholder="填写实际情况，数值字段只填数字"
      />
      <p class="answer-note">答复将更新商品信息，并保留来源和时间。</p>
      <span slot="footer"
        ><el-button @click="visible = false">取消</el-button
        ><el-button type="primary" :loading="saving" @click="answer">确认提交</el-button></span
      ></el-dialog
    >
  </main>
</template>
<script>
import InquiryCard from '@/components/market/InquiryCard'
export default {
  components: { InquiryCard },
  data: () => ({
    seller: false,
    filter: 'ALL',
    items: [],
    fields: {},
    options: {},
    loading: false,
    error: '',
    saving: false,
    visible: false,
    current: {},
    value: '',
    unknown: false,
    version: 0,
    existing: '',
  }),
  computed: {
    groups() {
      const map = new Map()
      this.items
        .filter((i) => this.filter === 'ALL' || i.status === this.filter)
        .forEach((i) => {
          if (!map.has(i.goods_id))
            map.set(i.goods_id, { id: i.goods_id, name: i.goods_name || '商品已不可用', items: [] })
          map.get(i.goods_id).items.push(i)
        })
      return [...map.values()]
    },
  },
  async created() {
    try {
      const r = await this.$request.get('/guide/config')
      if (r.code !== '200') throw new Error(r.msg)
      this.fields = r.data.fields
      this.options = r.data.options || {}
    } catch (e) {
      this.$message.error('字段加载失败')
    }
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/guide/inquiries', { params: { seller: this.seller } })
        if (r.code !== '200') throw new Error(r.msg)
        this.items = r.data || []
      } catch (e) {
        this.error = e.message || '询问加载失败，请重试'
      } finally {
        this.loading = false
      }
    },
    viewResult(i) {
      this.$router.push({ path: '/front/guide', query: { session: i.session_id } })
    },
    async openAnswer(i) {
      try {
        const r = await this.$request.get(`/guide/goods/${i.goods_id}/facts`)
        if (r.code !== '200') throw new Error(r.msg)
        this.current = i
        this.version = r.data.version
        this.value = ''
        this.unknown = false
        this.existing = r.data.facts[i.field_name] ? r.data.facts[i.field_name].value : ''
        this.visible = true
      } catch (e) {
        this.$message.error(e.message || '读取失败')
      }
    },
    async answer() {
      if (this.saving) return
      this.saving = true
      try {
        const r = await this.$request.post(`/guide/inquiries/${this.current.id}/answer`, {
          value: this.value,
          unknown: this.unknown,
          version: this.version,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.visible = false
        this.$message.success('答复已保存')
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '提交失败')
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.inquiry-filters {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 24px;
}
.inquiry-filters > div:last-child {
  display: flex;
  gap: 10px;
}
.inquiry-filters .el-select {
  width: 150px;
}
.inquiry-group {
  margin-bottom: 18px;
}
.inquiry-group-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding-bottom: 16px;
}
.inquiry-group-title a {
  color: #365b3d;
  font-weight: 600;
  font-size: 16px;
  overflow-wrap: anywhere;
}
.inquiry-group-title > span {
  font-size: 12px;
  color: #8c9b86;
  white-space: nowrap;
}
.inquiry-results {
  min-height: 220px;
}
.answer-product {
  color: #7f8d78;
  font-size: 12px;
  margin: 0 0 12px;
}
.answer-question {
  font-size: 14px;
  line-height: 1.8;
  margin: 0 0 18px;
}
.unknown-choice {
  display: block;
  margin: 20px 0;
}
.el-dialog .el-select {
  width: 100%;
}
.answer-note {
  font-size: 12px;
  color: #8d9c84;
  margin-top: 14px;
  line-height: 1.6;
}
@media (max-width: 600px) {
  .inquiry-filters {
    padding: 14px;
  }
  .inquiry-filters > div:last-child {
    width: 100%;
  }
  .inquiry-filters .el-select {
    flex: 1;
  }
  .inquiry-filters /deep/ .el-radio-button__inner {
    padding: 10px;
    font-size: 12px;
  }
  .inquiry-group-title a {
    font-size: 14px;
  }
}
</style>
