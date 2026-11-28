<template>
  <div class="guide-page">
    <div class="guide-title"><div><h2>智能导购</h2><p>说清选购需求，核对商品信息，再决定是否购买。</p></div>
      <el-button @click="$router.push('/front/supplements')">我的信息询问</el-button>
    </div>
    <div class="session-bar">
      <el-select v-model="sessionId" placeholder="选择历史选购需求" @change="openSession">
        <el-option v-for="s in sessions" :key="s.id" :value="s.id" :label="s.title" />
      </el-select>
      <el-button @click="createSession">新建需求</el-button>
      <el-button v-if="sessionId" @click="showHistory">查看推荐依据记录</el-button>
    </div>
    <el-alert v-if="!modelAvailable" title="模型服务尚未配置，可以直接填写并确认选购条件。" type="info" :closable="false" show-icon />
    <div v-if="sessionId" class="guide-layout">
      <section class="panel conversation">
        <h3>描述需求</h3><p class="hint" v-if="modelBudget.DRAFT">本会话还可整理需求 {{ modelBudget.DRAFT.remaining }} 次；用完后仍可手动编辑。</p>
        <div class="messages">
          <div v-if="!messages.length" class="empty-copy">例如：预算3000元，想买学习用的笔记本，必须未维修，优先考虑16GB及以上内存。</div>
          <div v-for="(m, i) in messages" :key="i" :class="['bubble', m.role]">
            <small>{{ m.role === 'user' ? '我' : '导购助手' }}</small><div>{{ m.content }}</div>
          </div>
          <div v-if="draftReply" class="bubble assistant"><small>需求草稿，确认后生效</small><div>{{ draftReply }}</div></div>
        </div>
        <el-input v-model="text" type="textarea" :rows="4" maxlength="2000" show-word-limit placeholder="描述用途、预算和偏好，或继续调整条件" />
        <el-button class="send" type="primary" :disabled="!modelAvailable || !text.trim() || (modelBudget.DRAFT && !modelBudget.DRAFT.remaining)" :loading="drafting" @click="makeDraft">整理需求</el-button>
      </section>
      <section class="panel conditions">
        <h3>确认选购条件</h3><p class="hint">此处可以手动修改。确认后才会查询商品。</p>
        <el-form label-position="top" size="small">
          <el-form-item label="关键词"><el-input v-model="demand.keyword" maxlength="80" placeholder="商品名称关键词" /></el-form-item>
          <el-form-item label="分类"><el-select v-model="demand.category" clearable placeholder="不限分类"><el-option v-for="c in categories" :key="c.id" :value="c.name" /></el-select></el-form-item>
          <el-form-item label="预算上限（元）"><el-input-number v-model="demand.maxPrice" :min="0.01" :precision="2" :controls="false" placeholder="不限预算" /></el-form-item>
          <el-form-item label="用途说明"><el-input v-model="demand.purpose" maxlength="500" placeholder="用途供需求整理参考" /></el-form-item>
          <div v-for="(c, i) in demand.criteria" :key="i" class="criterion">
            <div class="criterion-top"><el-select v-model="c.field" placeholder="信息字段" @change="resetCriterion(c)"><el-option v-for="(label,k) in availableFields" :key="k" :value="k" :label="label" /></el-select><el-button type="text" @click="demand.criteria.splice(i, 1)">删除</el-button></div>
            <el-select v-model="c.op"><el-option v-for="o in operators(c.field)" :key="o.value" :value="o.value" :label="o.label" /></el-select>
            <el-select v-if="options[c.field]" v-model="c.value" placeholder="请选择"><el-option v-for="v in options[c.field]" :key="v" :value="v" /></el-select>
            <el-input v-else v-model="c.value" maxlength="200" placeholder="要求值" />
            <div class="criterion-bottom"><el-checkbox v-model="c.required">必需条件</el-checkbox><el-select v-if="!c.required" v-model="c.weight"><el-option :value="1" label="普通偏好" /><el-option :value="2" label="优先偏好" /></el-select></div>
          </div>
          <el-button size="small" :disabled="demand.criteria.length >= 16" @click="addCriterion">添加条件</el-button>
        </el-form>
        <el-button class="confirm" type="primary" :loading="confirming" @click="confirm">确认条件并查询商品</el-button>
      </section>
      <section class="panel results" v-loading="refreshing">
        <div class="results-heading"><h3>候选商品</h3><el-button size="small" :disabled="!version" @click="refresh(false)">刷新结果</el-button></div>
        <el-button size="small" :loading="loadingQuestions" :disabled="!version" @click="suggestQuestions">生成询问建议</el-button>
        <div v-for="q in suggestions" :key="q.goodsId + q.field" class="missing"><p>{{ q.goodsName }} · {{ fields[q.field] }}{{ q.required ? '（必需条件）' : '' }}</p><el-button size="mini" @click="editQuestion(q)">编辑并发送询问</el-button></div>
        <el-alert v-if="pendingUpdate" title="商品信息已变化，推荐待更新" type="warning" :closable="false" /><p v-if="refreshing">正在核对最新商品信息并更新推荐…</p>
        <ul v-if="changes.length"><li v-for="(change,i) in changes" :key="'change'+i">{{ change }}</li></ul>
        <p class="hint" v-if="checkedAt">核对时间：{{ checkedAt }} · 共 {{ total }} 件，最多展示前50件</p>
        <el-empty v-if="!candidates.length" :description="version ? '暂未找到商品，可放宽条件或更换关键词' : '确认条件后展示商品'" />
        <article v-for="c in candidates" :key="c.product.id" class="candidate">
          <div class="product-heading"><el-image :src="c.product.img" fit="cover"><div slot="error" class="image-placeholder"><i class="el-icon-picture-outline" /></div></el-image><div><router-link :to="'/front/goodsDetail?id=' + c.product.id">{{ c.product.name }}</router-link><p class="price">￥{{ c.product.price }}</p><small v-if="hasPreferences">偏好得分 {{ Math.round(c.score * 100) }}%</small></div></div>
          <el-button size="mini" :loading="explaining === c.product.id" @click="explain(c)">整理推荐说明</el-button><p v-if="c.explanation" class="hint">{{ c.explanation }}</p><ul><li v-for="(r,i) in c.reasons" :key="i">{{ r }}</li></ul>
          <div v-if="!c.reasons.length" class="hint">根据当前在售商品和更新时间排序。</div>
          <div v-if="c.missingFields.length" class="missing"><p>以下信息需要向卖家确认：</p><el-button v-for="f in c.missingFields" :key="f" size="mini" @click="ask(c.product, f)">{{ fields[f] }} · 询问</el-button></div>
        </article>
      </section>
    </div>
    <el-dialog title="编辑询问后发送给卖家" :visible.sync="questionVisible" width="min(560px, 92vw)" :close-on-click-modal="false">
      <p>{{ question.goodsName }} · {{ fields[question.field] }}</p><el-input v-model="question.question" type="textarea" :rows="4" maxlength="1000" show-word-limit />
      <span slot="footer"><el-button @click="questionVisible = false">取消</el-button><el-button type="primary" :loading="sending" @click="sendQuestion">确认发送</el-button></span>
    </el-dialog>
    <el-dialog title="历史推荐依据（保留当时信息）" :visible.sync="historyVisible" width="min(760px, 94vw)">
      <el-empty v-if="!history.length" description="暂无推荐记录" />
      <el-collapse><el-collapse-item v-for="h in history" :key="h.id" :title="h.created_at + ' · 需求版本 ' + h.demand_version" :name="h.id">
        <ul><li v-for="(change,i) in h.changes" :key="i">{{ change }}</li></ul><p>预算：{{ h.result.demand.maxPrice || '不限' }}；关键词：{{ h.result.demand.keyword || '不限' }}</p>
        <div v-for="c in h.result.candidates" :key="c.product.id" class="history-item"><div>{{ c.product.name }} · ￥{{ c.product.price }} · 商品信息版本 {{ c.product.version }}</div><p v-for="(r,i) in c.reasons" :key="i">{{ r }}</p></div>
      </el-collapse-item></el-collapse>
    </el-dialog>
  </div>
</template>
<script>
const emptyDemand = () => ({ keyword: '', category: '', purpose: '', maxPrice: undefined, criteria: [] })
export default {
  name: 'Guide',
  data: () => ({ modelBudget: {}, numericFields: [], baseFields: {}, categoryFields: {}, explaining: null, pendingUpdate: false, suggestions: [], loadingQuestions: false, changes: [], sessions: [], sessionId: '', version: 0, messages: [], demand: emptyDemand(), text: '', draftReply: '', fields: {}, categories: [], modelAvailable: false, candidates: [], total: 0, checkedAt: '', drafting: false, confirming: false, refreshing: false, questionVisible: false, sending: false, question: {}, history: [], historyVisible: false, timer: null,
    options: { condition: ['全新', '九成新', '八成新', '七成及以下'], repairHistory: ['未维修', '维修过'] }
  }),
  computed: { availableFields() { const keys = this.categoryFields[this.demand.category]; if (!keys) return this.fields; const out = { ...this.baseFields }; keys.forEach(k => { out[k] = this.fields[k] }); return out }, hasPreferences() { return this.demand.criteria.some(c => !c.required) } },
  async created() {
    try {
      const [config, categories, sessions] = await Promise.all([this.api('get', '/guide/config'), this.api('get', '/category/selectAll'), this.api('get', '/guide/sessions')])
      this.fields = config.fields; this.baseFields = config.baseFields || config.fields; this.categoryFields = config.categoryFields || {}; this.numericFields = config.numericFields || ['usageMonths','memoryGb','storageGb','weightKg']; this.options = config.options || this.options; this.modelAvailable = config.modelAvailable; this.categories = categories; this.sessions = sessions
      if (sessions.length) { this.sessionId = sessions[0].id; await this.openSession() } else await this.createSession()
      this.timer = setInterval(() => { if (this.version && !document.hidden && !this.confirming) this.checkUpdates() }, 20000)
    } catch (e) { this.error(e) }
  },
  beforeDestroy() { clearInterval(this.timer) },
  methods: {
    async api(method, url, data) { const r = await this.$request({ method, url, data }); if (r.code !== '200') throw new Error(r.msg); return r.data },
    error(e) { this.$message.error(e.message || '请求失败，请重试') },
    async createSession() {
      try { const s = await this.api('post', '/guide/sessions', { text: '选购需求 ' + new Date().toLocaleString() }); this.sessions = await this.api('get', '/guide/sessions'); this.sessionId = s.id; await this.openSession() } catch (e) { this.error(e) }
    },
    async openSession() {
      try { const id = this.sessionId; const s = await this.api('get', `/guide/sessions/${id}`); if (id !== this.sessionId) return; this.modelBudget = s.modelBudget || {}; this.version = s.version; this.demand = s.demand; if (this.demand.maxPrice == null) this.demand.maxPrice = undefined; this.messages = s.messages; this.draftReply = ''; this.text = ''; this.candidates = []; this.changes = []; this.suggestions = []; this.total = 0; this.checkedAt = ''; if (this.version) await this.refresh(true) } catch (e) { this.error(e) }
    },
    operators(field) { return this.numericFields.includes(field) ? [{value:'GTE',label:'至少'}, {value:'LTE',label:'至多'}, {value:'EQ',label:'等于'}, {value:'NEQ',label:'避开'}] : [{value:'EQ',label:'等于'}, {value:'NEQ',label:'避开'}, {value:'CONTAINS',label:'包含'}] },
    resetCriterion(c) { c.op = this.operators(c.field)[0].value; c.value = '' },
    addCriterion() { this.demand.criteria.push({ field: 'repairHistory', op: 'EQ', value: '', required: false, weight: 1 }) },
    async makeDraft() {
      this.drafting = true
      try { const id = this.sessionId; const r = await this.api('post', `/guide/sessions/${id}/draft`, {text: this.text}); if (id !== this.sessionId) return; this.demand = r.draft; if (this.demand.maxPrice == null) this.demand.maxPrice = undefined; this.draftReply = r.reply } catch (e) { this.error(e) } finally { this.drafting = false; try { const s = await this.api('get', `/guide/sessions/${this.sessionId}`); this.modelBudget = s.modelBudget || {} } catch (e) { /* 下次打开会话时重新核对额度 */ } }
    },
    applyResult(r) { this.pendingUpdate = false; if (r.changed) { this.changes = r.changes || []; this.suggestions = []; } this.candidates = r.candidates; this.total = r.total; this.checkedAt = r.checkedAt },
    async confirm() {
      this.confirming = true
      try { const id = this.sessionId; const r = await this.api('post', `/guide/sessions/${id}/confirm`, {version:this.version, demand:this.demand, text:this.text}); if (id !== this.sessionId) return; this.version = r.version; this.applyResult(r); this.messages = (await this.api('get', `/guide/sessions/${id}`)).messages; this.text = ''; this.draftReply = ''; this.$message.success('已按确认条件查询') } catch (e) { this.error(e) } finally { this.confirming = false }
    },
    async checkUpdates() {
      if (this.refreshing || this.confirming || this.loadingQuestions) return
      try { const id = this.sessionId; const status = await this.api('get', `/guide/sessions/${id}/update-status`); if (id !== this.sessionId) return; if (status.version !== this.version) { this.$message.info('选购条件已在其他页面更新，请重新打开会话'); return } this.pendingUpdate = status.pending; if (status.pending) await this.refresh(true) } catch (e) { /* 保留当前结果，用户仍可手动重试 */ }
    },
    async refresh(silent) {
      if (this.refreshing || !this.version) return
      this.refreshing = true
      try { const id = this.sessionId; const r = await this.api('post', `/guide/sessions/${id}/recommend`); if (id !== this.sessionId) return; this.applyResult(r); if (r.changed && silent) this.$message.info('商品信息发生变化，已更新推荐结果') } catch (e) { if (!silent) this.error(e) } finally { this.refreshing = false }
    },
    async explain(c) { this.explaining = c.product.id; try { const id = this.sessionId; const r = await this.api('post', `/guide/sessions/${id}/explanation`, { goodsId: c.product.id }); if (id !== this.sessionId) return; if (r.productVersion !== c.product.version || r.demandVersion !== this.version) { this.$message.info('信息发生变化，请刷新后查看'); return } this.$set(c, 'explanation', r.text) } catch (e) { this.error(e) } finally { this.explaining = null } },
    async suggestQuestions() { this.loadingQuestions = true; try { const id = this.sessionId; const r = await this.api('post', `/guide/sessions/${id}/questions`); if (id === this.sessionId) { this.suggestions = r; if (!r.length) this.$message.info('暂无新的询问事项，已有询问可在信息补充页面查看') } } catch (e) { this.error(e) } finally { this.loadingQuestions = false } },
    editQuestion(q) { this.question = { ...q }; this.questionVisible = true },
    ask(product, field) { this.question = { sessionId:this.sessionId, goodsId:product.id, goodsName:product.name, field, question:`您好，请问这件商品的${this.fields[field]}具体是什么情况？` }; this.questionVisible = true },
    async sendQuestion() { this.sending = true; try { await this.api('post', '/guide/inquiries', this.question); this.questionVisible = false; this.$message.success('已发送，可在信息补充页面查看答复') } catch (e) { this.error(e) } finally { this.sending = false } },
    async showHistory() { try { this.history = await this.api('get', `/guide/sessions/${this.sessionId}/history`); this.historyVisible = true } catch (e) { this.error(e) } }
  }
}
</script>
<style scoped>
.guide-page { max-width: 1480px; margin: auto; padding: 24px; color: #263445; }
.guide-title, .session-bar, .results-heading, .criterion-top, .criterion-bottom { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
h2 { margin: 0 0 8px; } h3 { margin: 0 0 16px; font-size: 17px; } p { line-height: 1.7; }
.guide-title p, .hint, .empty-copy { color: #788493; font-size: 13px; } .session-bar { justify-content: flex-start; margin: 24px 0 16px; flex-wrap: wrap; }
.guide-layout { display: grid; grid-template-columns: minmax(260px, 1fr) minmax(280px, 0.9fr) minmax(360px, 1.35fr); gap: 18px; margin-top: 18px; align-items: start; }
.panel { background: #fff; border: 1px solid #e6ebf0; border-radius: 12px; padding: 20px; min-width: 0; }
.messages { height: 380px; overflow-y: auto; margin-bottom: 16px; } .bubble { padding: 14px; margin: 0 0 14px; border-radius: 8px; background: #f2f5f8; white-space: pre-wrap; line-height: 1.8; font-size: 14px; word-break: break-word; }
.bubble.user { background: #eaf4f2; } .bubble small { display: block; color: #718398; margin-bottom: 6px; }
.send, .confirm { margin-top: 18px; width: 100%; } .conditions .el-select, .conditions .el-input-number { width: 100%; }
.criterion { border: 1px solid #e5eaf0; border-radius: 8px; padding: 12px; margin-bottom: 14px; display: grid; gap: 10px; }
.criterion-bottom .el-select { width: 115px; } .candidate { border-top: 1px solid #e5eaf0; padding: 18px 0; }
.product-heading { display: flex; gap: 14px; } .product-heading .el-image { width: 86px; height: 86px; border-radius: 8px; flex-shrink: 0; }
.product-heading a { font-size: 16px; line-height: 1.6; color: #263445; } .price { color: #df5c38; font-size: 20px; margin: 8px 0; }
.image-placeholder { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; background: #f2f5f8; color: #aab5c0; font-size: 28px; }
li { font-size: 13px; line-height: 1.9; color: #586675; } ul { padding-left: 18px; } .missing { background: #fff8e9; border-radius: 8px; padding: 12px; font-size: 13px; }
.missing p { margin: 0 0 8px; } .missing .el-button { margin: 4px 6px 4px 0; } .history-item { padding: 12px 0; border-bottom: 1px solid #eee; } .history-item p { margin: 4px 0; color: #666; }
@media(max-width:1100px) { .guide-layout { grid-template-columns: 1fr 1fr; } .results { grid-column: 1 / -1; } }
@media(max-width:700px) { .guide-layout { display: block; } .panel { margin-bottom: 16px; } .guide-page { padding: 12px; } .guide-title { align-items: flex-start; } .messages { height: auto; min-height: 100px; max-height: 300px; } }
</style>
