<template>
  <main class="guide-page">
    <header class="market-heading">
      <h1>智能导购</h1>
      <el-button @click="$router.push('/front/supplements')">我的信息询问</el-button>
    </header>
    <div class="session-bar">
      <el-select
        v-if="sessions.length"
        :value="historySessionId"
        aria-label="历史选购需求"
        placeholder="查看历史需求"
        @change="selectHistory"
        ><el-option v-for="s in sessions" :key="s.id" :value="s.id" :label="s.title" /></el-select
      ><el-button @click="createSession">新建需求</el-button
      ><el-button v-if="version" @click="showHistory">推荐记录</el-button>
    </div>
    <el-alert
      v-if="!modelAvailable"
      title="模型暂不可用，可手动设置条件。"
      type="info"
      :closable="false"
      show-icon
    />
    <div
      ref="workspace"
      class="guide-layout"
      :style="workspaceHeight ? { '--guide-workspace-height': workspaceHeight + 'px' } : {}"
    >
      <section class="panel conversation">
        <div class="results-heading">
          <h3>说说你的需求</h3>
          <small v-if="modelBudget.DRAFT" class="hint">剩余 {{ modelBudget.DRAFT.remaining }} 次</small>
        </div>
        <el-alert v-if="draftError" class="draft-error" :title="draftError" type="error" :closable="false" />
        <div class="messages">
          <div v-if="!messages.length" class="empty-copy">
            <i class="el-icon-chat-line-round" />
            <p>想找什么商品？</p>
            <div class="prompt-examples">
              <el-button v-for="example in examples" :key="example" size="mini" @click="text = example">{{
                example
              }}</el-button>
            </div>
          </div>
          <div v-for="(m, i) in messages" :key="i" :class="['bubble', m.role]">
            <small>{{ m.role === 'user' ? '我' : '导购助手' }}</small>
            <div>{{ m.content }}</div>
          </div>
          <div v-if="draftReply" class="bubble assistant">
            <small>待确认</small>
            <div>{{ draftReply }}</div>
            <el-button type="text" @click="conditionsVisible = true">查看条件草稿</el-button>
          </div>
        </div>
        <el-input
          v-model="text"
          type="textarea"
          :rows="3"
          maxlength="2000"
          show-word-limit
          placeholder="输入预算、用途或想调整的条件"
        />
        <el-button
          class="send"
          type="primary"
          :disabled="!modelAvailable || !text.trim() || (modelBudget.DRAFT && !modelBudget.DRAFT.remaining)"
          :loading="drafting"
          @click="makeDraft"
          >整理需求</el-button
        >
        <p v-if="modelBudget.DRAFT && !modelBudget.DRAFT.remaining" class="hint quota-note">
          本次整理次数已用完，仍可手动编辑条件。
        </p>
      </section>
      <section class="results" v-loading="refreshing">
        <div class="panel condition-summary">
          <div class="results-heading">
            <h3>{{ version ? '已确认条件' : '选购条件' }}</h3>
            <el-button size="small" @click="conditionsVisible = true">编辑选购条件</el-button>
          </div>
          <div v-if="summary.length" class="condition-tags">
            <span v-for="(tag, i) in summary" :key="i">{{ tag }}</span>
          </div>
          <p v-else class="hint">描述需求，或手动设置选购条件。</p>
        </div>
        <div ref="candidateResults" class="results-heading candidate-heading">
          <h3>
            候选商品 <small v-if="version">{{ candidates.length }} 件</small>
          </h3>
          <el-button size="small" :disabled="!version" @click="refresh(false)">刷新结果</el-button>
        </div>
        <el-alert
          v-if="pendingUpdate"
          title="商品信息有变化，正在更新推荐"
          type="warning"
          :closable="false"
        />
        <div v-if="version" class="result-tools">
          <small v-if="checkedAt" class="hint"
            >更新于 {{ checkedAt
            }}<template v-if="total > candidates.length">
              · 共匹配{{ total }}件，按推荐顺序展示前{{ candidates.length }}件</template
            ></small
          ><el-button size="mini" :loading="loadingQuestions" @click="suggestQuestions"
            >生成询问建议</el-button
          >
        </div>
        <div ref="candidateList" class="candidate-scroll">
          <div v-if="visibleChanges.length && version" class="changes">
            <div>推荐变化</div>
            <ul>
              <li v-for="(change, i) in visibleChanges" :key="i">{{ change }}</li>
            </ul>
          </div>
          <div v-for="q in suggestions" :key="q.goodsId + q.field" class="suggestion">
            <span>{{ q.goodsName }} · {{ fields[q.field] }}</span
            ><el-button size="mini" @click="editQuestion(q)">编辑询问</el-button>
          </div>
          <div class="candidate-grid">
            <ProductCard
              v-for="c in pagedCandidates"
              :key="c.product.id"
              class="candidate"
              :product="c.product"
              compact
              ><RecommendationEvidence
                :reasons="c.reasons"
                :missing="c.missingFields"
                :fields="fields"
                @ask="ask(c.product, $event)"
              /><el-button type="text" :loading="explaining === c.product.id" @click="explain(c)"
                >查看导购说明</el-button
              >
              <p v-if="c.explanation" class="hint">{{ c.explanation }}</p>
              <small v-if="hasPreferences" class="hint"
                >偏好得分 {{ Math.round(c.score * 100) }}%</small
              ></ProductCard
            >
          </div>
          <el-empty
            v-if="!candidates.length"
            :description="version ? '暂无符合条件的商品' : '设置条件后查看商品'"
            ><el-button v-if="version" @click="conditionsVisible = true">调整条件</el-button></el-empty
          >
        </div>
        <nav
          v-if="candidates.length > candidatePageSize"
          class="candidate-pagination"
          aria-label="候选商品分页"
        >
          <span class="hint"
            >第{{ (candidatePage - 1) * candidatePageSize + 1 }}–{{
              Math.min(candidatePage * candidatePageSize, candidates.length)
            }}件，共{{ candidates.length }}件</span
          >
          <el-pagination
            background
            :current-page="candidatePage"
            :page-size="candidatePageSize"
            :pager-count="5"
            layout="prev, pager, next"
            :total="candidates.length"
            @current-change="changeCandidatePage"
          />
        </nav>
      </section>
    </div>
    <el-dialog
      title="选购条件"
      :visible.sync="conditionsVisible"
      width="min(560px,94vw)"
      :close-on-click-modal="false"
    >
      <section class="conditions">
        <el-form label-position="top" size="small">
          <el-form-item label="关键词"
            ><el-input v-model="demand.keyword" maxlength="80" placeholder="商品名称关键词"
          /></el-form-item>
          <el-form-item label="分类"
            ><el-select v-model="demand.category" clearable placeholder="不限分类"
              ><el-option v-for="c in categories" :key="c.id" :value="c.name" /></el-select
          ></el-form-item>
          <el-form-item label="预算上限（元）"
            ><el-input-number
              v-model="demand.maxPrice"
              :min="0.01"
              :precision="2"
              :controls="false"
              placeholder="不限预算"
          /></el-form-item>
          <el-form-item label="用途说明"
            ><el-input v-model="demand.purpose" maxlength="500" placeholder="例如：上课记笔记"
          /></el-form-item>
          <div v-for="(c, i) in demand.criteria" :key="i" class="criterion">
            <div class="criterion-top">
              <el-select v-model="c.field" placeholder="信息字段" @change="resetCriterion(c)"
                ><el-option
                  v-for="(label, k) in availableFields"
                  :key="k"
                  :value="k"
                  :label="label" /></el-select
              ><el-button type="text" @click="demand.criteria.splice(i, 1)">删除</el-button>
            </div>
            <el-select v-model="c.op"
              ><el-option v-for="o in operators(c.field)" :key="o.value" :value="o.value" :label="o.label"
            /></el-select>
            <el-select v-if="options[c.field]" v-model="c.value" placeholder="请选择"
              ><el-option v-for="v in options[c.field]" :key="v" :value="v"
            /></el-select>
            <el-input v-else v-model="c.value" maxlength="200" placeholder="要求值" />
            <div class="criterion-bottom">
              <el-checkbox v-model="c.required">必需条件</el-checkbox
              ><el-select v-if="!c.required" v-model="c.weight"
                ><el-option :value="1" label="普通偏好" /><el-option :value="2" label="优先偏好"
              /></el-select>
            </div>
          </div>
          <el-button size="small" :disabled="demand.criteria.length >= 16" @click="addCriterion"
            >添加条件</el-button
          >
        </el-form>
      </section>
      <span slot="footer"
        ><el-button class="confirm" type="primary" :loading="confirming" @click="confirm"
          >确认条件并查询商品</el-button
        ></span
      ></el-dialog
    >
    <el-dialog
      title="确认询问"
      :visible.sync="questionVisible"
      width="min(560px,92vw)"
      :close-on-click-modal="false"
      ><p class="dialog-context">{{ question.goodsName }} · {{ fields[question.field] }}</p>
      <el-input v-model="question.question" type="textarea" :rows="4" maxlength="1000" show-word-limit /><span
        slot="footer"
        ><el-button @click="questionVisible = false">取消</el-button
        ><el-button type="primary" :loading="sending" @click="sendQuestion">确认发送</el-button></span
      ></el-dialog
    >
    <el-dialog title="推荐记录" :visible.sync="historyVisible" width="min(800px,94vw)"
      ><el-empty v-if="!history.length" description="暂无记录" />
      <section v-for="h in history" :key="h.id" class="history-record">
        <header>
          <strong>{{ historyTitle(h) }}</strong
          ><small>{{ h.created_at }} · {{ h.result.candidates.length }} 件商品</small>
        </header>
        <div v-if="!h.result.candidates.length" class="hint">当时没有符合条件的商品</div>
        <div class="history-products">
          <ProductCard v-for="c in h.result.candidates" :key="c.product.id" :product="c.product" compact
            ><RecommendationEvidence :reasons="c.reasons" />
            <p v-if="c.missingFields.length" class="hint">
              当时待确认：{{ c.missingFields.map((f) => fields[f] || f).join('、') }}
            </p></ProductCard
          >
        </div>
        <details v-if="h.changes.length">
          <summary>查看变化</summary>
          <ul>
            <li v-for="(change, i) in h.changes" :key="i">{{ change }}</li>
          </ul>
        </details>
      </section></el-dialog
    >
  </main>
</template>
<script>
import ProductCard from '@/components/market/ProductCard'
import RecommendationEvidence from '@/components/market/RecommendationEvidence'
import { relevantFields } from '@/utils/goodsFields'
const emptyDemand = () => ({ keyword: '', category: '', purpose: '', maxPrice: undefined, criteria: [] })
export default {
  name: 'Guide',
  components: { ProductCard, RecommendationEvidence },
  data: () => ({
    conditionsVisible: false,
    draftError: '',
    creatingSession: null,
    confirmedDemand: null,
    examples: ['预算100元，找一本无缺页的教材', '预算2000元，想买未维修的手机'],
    modelBudget: {},
    numericFields: [],
    baseFields: {},
    categoryFields: {},
    explaining: null,
    pendingUpdate: false,
    suggestions: [],
    loadingQuestions: false,
    changes: [],
    sessions: [],
    sessionId: '',
    version: 0,
    messages: [],
    demand: emptyDemand(),
    text: '',
    draftReply: '',
    fields: {},
    categories: [],
    modelAvailable: false,
    candidates: [],
    candidatePage: 1,
    candidatePageSize: 4,
    workspaceHeight: null,
    workspaceObserver: null,
    total: 0,
    checkedAt: '',
    drafting: false,
    confirming: false,
    refreshing: false,
    questionVisible: false,
    sending: false,
    question: {},
    history: [],
    historyVisible: false,
    timer: null,
    options: { condition: ['全新', '九成新', '八成新', '七成及以下'], repairHistory: ['未维修', '维修过'] },
  }),
  computed: {
    pagedCandidates() {
      const start = (this.candidatePage - 1) * this.candidatePageSize
      return this.candidates.slice(start, start + this.candidatePageSize)
    },
    historySessionId() {
      return this.sessions.some((s) => s.id === this.sessionId) ? this.sessionId : ''
    },
    visibleChanges() {
      return this.changes.filter((c) => c !== '首次记录推荐依据')
    },
    availableFields() {
      const keys = this.categoryFields[this.demand.category]
      if (!keys) return this.fields
      const out = relevantFields(this.baseFields, this.demand.category)
      keys.forEach((k) => {
        out[k] = this.fields[k]
      })
      return out
    },
    summary() {
      const d = this.confirmedDemand
      if (!d) return []
      return [
        d.category,
        d.keyword,
        d.maxPrice ? '预算 ¥' + d.maxPrice : undefined,
        ...(d.criteria || []).map(
          (c) =>
            (c.required ? '必须 ' : '偏好 ') +
            (this.fields[c.field] || c.field) +
            ' ' +
            ({ EQ: '', NEQ: '排除 ', GTE: '至少 ', LTE: '至多 ', CONTAINS: '含 ' }[c.op] || '') +
            c.value
        ),
      ].filter(Boolean)
    },
    hasPreferences() {
      return (this.confirmedDemand ? this.confirmedDemand.criteria : []).some((c) => !c.required)
    },
  },
  async created() {
    try {
      const [config, categories, sessions] = await Promise.all([
        this.api('get', '/guide/config'),
        this.api('get', '/category/selectAll'),
        this.api('get', '/guide/sessions'),
      ])
      this.fields = config.fields
      this.baseFields = config.baseFields || config.fields
      this.categoryFields = config.categoryFields || {}
      this.numericFields = config.numericFields || ['usageMonths', 'memoryGb', 'storageGb', 'weightKg']
      this.options = config.options || this.options
      this.modelAvailable = config.modelAvailable
      this.categories = categories
      this.sessions = sessions
      if (this.$route.query.session) {
        this.sessionId = this.$route.query.session
        await this.openSession()
      }
      this.timer = setInterval(() => {
        if (this.version && !document.hidden && !this.confirming) this.checkUpdates()
      }, 20000)
    } catch (e) {
      this.error(e)
    }
  },
  mounted() {
    this.$nextTick(() => {
      this.updateWorkspaceHeight()
      window.addEventListener('resize', this.updateWorkspaceHeight)
      if (typeof ResizeObserver !== 'undefined') {
        this.workspaceObserver = new ResizeObserver(this.updateWorkspaceHeight)
        for (const node of [
          document.querySelector('.site-header'),
          this.$el.querySelector('.market-heading'),
          this.$el.querySelector('.session-bar'),
        ]) {
          if (node) this.workspaceObserver.observe(node)
        }
      }
    })
  },
  beforeDestroy() {
    clearInterval(this.timer)
    window.removeEventListener('resize', this.updateWorkspaceHeight)
    if (this.workspaceObserver) this.workspaceObserver.disconnect()
  },
  methods: {
    updateWorkspaceHeight() {
      if (!this.$refs.workspace || window.innerWidth <= 760) {
        this.workspaceHeight = null
        return
      }
      const top = this.$refs.workspace.getBoundingClientRect().top
      this.workspaceHeight = Math.max(360, window.innerHeight - Math.max(top, 16) - 24)
    },
    changeCandidatePage(page) {
      this.candidatePage = page
      this.$nextTick(() => {
        if (window.innerWidth > 760 && this.$refs.candidateList) {
          this.$refs.candidateList.scrollTop = 0
          return
        }
        const target = this.$refs.candidateResults
        if (target)
          target.scrollIntoView({
            block: 'start',
            behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth',
          })
      })
    },
    selectHistory(id) {
      this.sessionId = id
      this.openSession()
    },
    historyTitle(h) {
      const d = h.result.demand || {}
      return (
        [d.keyword || d.category, d.maxPrice ? '预算 ¥' + d.maxPrice : ''].filter(Boolean).join(' · ') ||
        '本次推荐'
      )
    },
    async api(method, url, data) {
      const r = await this.$request({
        method,
        url,
        data,
        timeout: /\/(draft|questions|explain)$/.test(url) ? 45000 : 30000,
      })
      if (r.code !== '200') throw new Error(r.msg)
      return r.data
    },
    error(e) {
      this.$message.error(e.message || '请求失败，请重试')
    },
    createSession() {
      this.candidatePage = 1
      this.sessionId = ''
      this.version = 0
      this.demand = emptyDemand()
      this.confirmedDemand = null
      this.messages = []
      this.candidates = []
      this.changes = []
      this.suggestions = []
      this.total = 0
      this.checkedAt = ''
      this.text = ''
      this.draftReply = ''
      this.draftError = ''
      this.modelBudget = {}
      this.pendingUpdate = false
      this.history = []
      this.historyVisible = false
    },
    async ensureSession() {
      if (this.sessionId) return this.sessionId
      if (!this.creatingSession)
        this.creatingSession = this.api('post', '/guide/sessions', { text: '新的选购需求' })
      try {
        const s = await this.creatingSession
        this.sessionId = s.id
        this.modelBudget = s.modelBudget || {}
        return s.id
      } finally {
        this.creatingSession = null
      }
    },
    async openSession() {
      this.candidatePage = 1
      try {
        const id = this.sessionId
        const s = await this.api('get', `/guide/sessions/${id}`)
        if (id !== this.sessionId) return
        this.modelBudget = s.modelBudget || {}
        this.version = s.version
        this.demand = s.demand
        this.confirmedDemand = s.version ? JSON.parse(JSON.stringify(s.demand)) : null
        if (this.demand.maxPrice == null) this.demand.maxPrice = undefined
        this.messages = s.messages
        this.draftReply = ''
        this.draftError = ''
        this.text = ''
        this.candidates = []
        this.changes = []
        this.suggestions = []
        this.total = 0
        this.checkedAt = ''
        if (this.version) await this.refresh(true)
      } catch (e) {
        this.error(e)
      }
    },
    operators(field) {
      return this.numericFields.includes(field)
        ? [
            { value: 'GTE', label: '至少' },
            { value: 'LTE', label: '至多' },
            { value: 'EQ', label: '等于' },
            { value: 'NEQ', label: '避开' },
          ]
        : [
            { value: 'EQ', label: '等于' },
            { value: 'NEQ', label: '避开' },
            { value: 'CONTAINS', label: '包含' },
          ]
    },
    resetCriterion(c) {
      c.op = this.operators(c.field)[0].value
      c.value = ''
    },
    addCriterion() {
      this.demand.criteria.push({
        field: Object.keys(this.availableFields)[0] || 'condition',
        op: 'EQ',
        value: '',
        required: false,
        weight: 1,
      })
    },
    async makeDraft() {
      if (this.drafting || this.confirming) return
      this.draftError = ''
      this.drafting = true
      try {
        const id = await this.ensureSession()
        const r = await this.api('post', `/guide/sessions/${id}/draft`, { text: this.text })
        if (id !== this.sessionId) return
        this.demand = r.draft
        if (this.demand.maxPrice == null) this.demand.maxPrice = undefined
        this.draftReply = r.reply
        this.conditionsVisible = true
      } catch (e) {
        this.draftError =
          (e.response && e.response.data && e.response.data.msg) ||
          (e.code === 'ECONNABORTED' ? '整理超时，请重试或手动编辑条件' : e.message || '整理失败，请重试')
        this.error(new Error(this.draftError))
      } finally {
        this.drafting = false
        try {
          if (!this.sessionId) return
          const s = await this.api('get', `/guide/sessions/${this.sessionId}`)
          this.modelBudget = s.modelBudget || {}
        } catch (e) {
          /* 下次打开会话时重新核对额度 */
        }
      }
    },
    applyResult(r) {
      this.candidatePage = 1
      this.$nextTick(() => {
        if (this.$refs.candidateList) this.$refs.candidateList.scrollTop = 0
      })
      this.pendingUpdate = false
      if (r.changed) {
        this.changes = r.changes || []
        this.suggestions = []
      }
      this.candidates = r.candidates
      this.total = r.total
      this.checkedAt = r.checkedAt
    },
    async confirm() {
      this.confirming = true
      try {
        const id = await this.ensureSession()
        const r = await this.api('post', `/guide/sessions/${id}/confirm`, {
          version: this.version,
          demand: this.demand,
          text: this.text,
        })
        if (id !== this.sessionId) return
        this.version = r.version
        this.confirmedDemand = JSON.parse(JSON.stringify(this.demand))
        this.conditionsVisible = false
        this.applyResult(r)
        this.messages = (await this.api('get', `/guide/sessions/${id}`)).messages
        this.sessions = await this.api('get', '/guide/sessions')
        this.text = ''
        this.draftReply = ''
        this.$message.success('已更新商品结果')
      } catch (e) {
        this.error(e)
      } finally {
        this.confirming = false
      }
    },
    async checkUpdates() {
      if (this.refreshing || this.confirming || this.loadingQuestions) return
      try {
        const id = this.sessionId
        const status = await this.api('get', `/guide/sessions/${id}/update-status`)
        if (id !== this.sessionId) return
        if (status.version !== this.version) {
          this.$message.info('选购条件已在其他页面更新，请重新打开会话')
          return
        }
        this.pendingUpdate = status.pending
        if (status.pending) await this.refresh(true)
      } catch (e) {
        /* 保留当前结果，用户仍可手动重试 */
      }
    },
    async refresh(silent) {
      if (this.refreshing || !this.version) return
      this.refreshing = true
      try {
        const id = this.sessionId
        const r = await this.api('post', `/guide/sessions/${id}/recommend`)
        if (id !== this.sessionId) return
        this.applyResult(r)
        if (r.changed && silent) this.$message.info('商品信息发生变化，已更新推荐结果')
      } catch (e) {
        if (!silent) this.error(e)
      } finally {
        this.refreshing = false
      }
    },
    async explain(c) {
      this.explaining = c.product.id
      try {
        const id = this.sessionId
        const r = await this.api('post', `/guide/sessions/${id}/explanation`, { goodsId: c.product.id })
        if (id !== this.sessionId) return
        if (r.productVersion !== c.product.version || r.demandVersion !== this.version) {
          this.$message.info('信息发生变化，请刷新后查看')
          return
        }
        this.$set(c, 'explanation', r.text)
      } catch (e) {
        this.error(e)
      } finally {
        this.explaining = null
      }
    },
    async suggestQuestions() {
      this.loadingQuestions = true
      try {
        const id = this.sessionId
        const r = await this.api('post', `/guide/sessions/${id}/questions`)
        if (id === this.sessionId) {
          this.suggestions = r
          if (!r.length) this.$message.info('暂无新的待询问信息')
        }
      } catch (e) {
        this.error(e)
      } finally {
        this.loadingQuestions = false
      }
    },
    editQuestion(q) {
      this.question = { ...q }
      this.questionVisible = true
    },
    ask(product, field) {
      this.question = {
        sessionId: this.sessionId,
        goodsId: product.id,
        goodsName: product.name,
        field,
        question: `您好，请问这件商品的${this.fields[field]}具体是什么情况？`,
      }
      this.questionVisible = true
    },
    async sendQuestion() {
      this.sending = true
      try {
        await this.api('post', '/guide/inquiries', this.question)
        this.questionVisible = false
        this.$message.success('询问已发送')
      } catch (e) {
        this.error(e)
      } finally {
        this.sending = false
      }
    },
    async showHistory() {
      try {
        this.history = await this.api('get', `/guide/sessions/${this.sessionId}/history`)
        this.historyVisible = true
      } catch (e) {
        this.error(e)
      }
    },
  },
}
</script>
<style scoped>
.guide-page {
  padding: 0;
}
.session-bar {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}
.session-bar .el-select {
  max-width: 100%;
}
.guide-layout {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 20px;
  align-items: stretch;
  height: var(--guide-workspace-height, calc(100dvh - 270px));
  min-height: 360px;
}
.panel {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 22px;
  min-width: 0;
}
.conversation {
  height: 100%;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.conversation .results-heading,
.conversation > .el-input,
.conversation > .el-textarea,
.conversation > .send,
.conversation > .draft-error {
  flex-shrink: 0;
}
.conversation .messages {
  min-height: 48px;
  flex: 1 1 0;
  height: auto;
  overscroll-behavior: contain;
}
.results {
  min-width: 0;
  min-height: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.results > .condition-summary,
.results > .results-heading,
.results > .result-tools,
.results > .el-alert,
.results > .candidate-pagination {
  flex-shrink: 0;
}
.results > .condition-summary {
  max-height: 35%;
  overflow-y: auto;
  margin-bottom: 16px;
}
.candidate-scroll {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  padding-right: 4px;
}
.results-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.results-heading h3 {
  font-size: 17px;
  margin: 0;
}
.results-heading small {
  font-size: 12px;
  font-weight: 400;
  color: #737b88;
  margin-left: 6px;
}
.messages {
  height: 280px;
  overflow-y: auto;
  margin: 20px 0;
}
.empty-copy {
  padding: 30px 0;
  text-align: center;
  font-size: 13px;
  color: #737b88;
  line-height: 1.8;
}
.empty-copy > i {
  font-size: 30px;
  color: #6f8bb3;
}
.empty-copy p {
  font-size: 17px;
  color: #4d535d;
  margin: 16px 0 8px;
}
.prompt-examples {
  display: grid;
  gap: 10px;
  margin-top: 26px;
}
.prompt-examples .el-button {
  margin: 0;
  font-size: 12px;
  text-align: left;
  padding: 10px;
  white-space: normal;
  line-height: 1.6;
  background: #f7f8fa;
  border-color: #e5e7eb;
  color: #586879;
}
.bubble {
  padding: 14px;
  margin: 0 0 12px;
  border-radius: 6px;
  background: #f5f6f8;
  font-size: 13px;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.bubble.user {
  background: #edf3fc;
}
.bubble small {
  display: block;
  color: #737b88;
  margin-bottom: 6px;
}
.send,
.confirm {
  margin-top: 16px;
  width: 100%;
}
.hint {
  font-size: 12px;
  color: #737b88;
  line-height: 1.7;
}
.quota-note {
  margin: 10px 0 0;
}
.condition-summary {
  margin-bottom: 20px;
}
.condition-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}
.condition-tags > span {
  font-size: 12px;
  background: #f0f3f8;
  color: #4d535d;
  border-radius: 6px;
  padding: 6px 10px;
}
.candidate-heading {
  margin-bottom: 16px;
  scroll-margin-top: 16px;
}
.candidate-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.candidate-grid /deep/ .compact .product-photo {
  width: 88px;
  height: 88px;
}
.candidate-pagination {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #e5e7eb;
}
.result-tools {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin: 16px 0;
}
.changes {
  padding: 14px 18px;
  margin: 16px 0;
  background: #edf3fc;
  border-radius: 6px;
  font-size: 12px;
  color: #526579;
  line-height: 1.8;
}
.changes > div {
  font-weight: 600;
}
.changes ul {
  padding-left: 16px;
}
.suggestion {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 14px;
  background: #faf5e9;
  border-radius: 6px;
  margin-bottom: 12px;
  font-size: 12px;
  overflow-wrap: anywhere;
}
.history-item {
  padding: 16px 0;
  border-bottom: 1px solid #eee;
}
.dialog-context {
  margin: 0 0 16px;
  color: #737b88;
  font-size: 13px;
}
.conditions .el-select,
.conditions .el-input-number {
  width: 100%;
}
.criterion {
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 14px;
  margin-bottom: 14px;
  display: grid;
  gap: 10px;
}
.criterion-top,
.criterion-bottom {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
}
.criterion-bottom .el-select {
  width: 120px;
}
.conditions /deep/ .el-form-item {
  margin-bottom: 18px;
}
@media (max-width: 1100px) {
  .guide-layout {
    grid-template-columns: 280px minmax(0, 1fr);
  }
}
@media (max-width: 959px) {
  .candidate-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 760px) {
  .guide-layout {
    grid-template-columns: 1fr;
    gap: 16px;
    height: auto;
    min-height: 0;
  }
  .conversation {
    position: static;
    max-height: none;
    height: auto;
    overflow: visible;
  }
  .results {
    height: auto;
    display: block;
    overflow: visible;
  }
  .results > .condition-summary {
    max-height: none;
    overflow: visible;
  }
  .candidate-scroll {
    overflow: visible;
    padding-right: 0;
  }
  .messages {
    height: auto;
    max-height: 260px;
    min-height: 100px;
  }
  .conversation .messages {
    flex: 0 1 auto;
  }
  .empty-copy {
    padding: 12px 0;
  }
  .prompt-examples {
    margin-top: 16px;
  }
  .panel {
    padding: 18px;
  }
  .guide-layout .results {
    grid-column: auto;
  }
  .session-bar .el-select {
    flex: 1;
    min-width: 150px;
  }
  .candidate-grid {
    grid-template-columns: 1fr;
  }
}
.history-record {
  padding: 16px 0;
  border-bottom: 1px solid #e5e7eb;
}
.history-record header {
  display: flex;
  gap: 12px;
  justify-content: space-between;
  align-items: baseline;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.history-record small {
  color: #737b88;
  font-size: 12px;
}
.history-products {
  display: grid;
  gap: 14px;
}
.history-record details {
  font-size: 12px;
  color: #737b88;
  margin-top: 14px;
}
.history-record li {
  line-height: 1.8;
}
.draft-error {
  margin-top: 14px;
}
</style>
