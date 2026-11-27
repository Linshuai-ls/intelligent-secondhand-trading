<template>
  <div class="facts">
    <div class="facts-heading">商品补充信息</div>
    <p class="hint">由卖家填写；暂不清楚的信息可以留空，后续通过询问补充。</p>
    <el-form v-if="editable" label-width="115px" size="small">
      <el-form-item v-for="(label, field) in fields" :key="field" :label="label">
        <el-select v-if="options[field]" v-model="values[field]" clearable placeholder="尚未填写">
          <el-option v-for="v in options[field]" :key="v" :label="v" :value="v" />
        </el-select>
        <el-input v-else v-model="values[field]" maxlength="200" placeholder="尚未填写" />
      </el-form-item>
    </el-form>
    <div v-else class="fact-list">
      <div v-for="(label, field) in fields" :key="field" class="fact-row">
        <span>{{ label }}</span>
        <div>{{ facts[field] ? facts[field].value : '尚未填写' }}
          <small v-if="facts[field]">卖家声明 · {{ facts[field].updatedAt }}</small>
        </div>
      </div>
    </div>
    <el-button v-if="editable && goodsId" type="primary" size="small" :loading="saving" @click="save">保存补充信息</el-button>
  </div>
</template>
<script>
export default {
  props: { goodsId: [String, Number], editable: Boolean },
  data: () => ({
    fields: { condition: '成色', repairHistory: '维修情况', accessories: '配件', usageMonths: '使用月数', brand: '品牌', memoryGb: '内存（GB）', storageGb: '存储容量（GB）', weightKg: '重量（kg）' },
    options: { condition: ['全新', '九成新', '八成新', '七成及以下'], repairHistory: ['未维修', '维修过'] },
    facts: {}, values: {}, version: 0, saving: false
  }),
  watch: { goodsId: { immediate: true, handler() { this.load() } } },
  methods: {
    async load() {
      if (!this.goodsId) return
      try {
        const r = await this.$request.get(`/guide/goods/${this.goodsId}/facts`)
        if (r.code !== '200') throw new Error(r.msg)
        this.fields = r.data.fields || this.fields; this.options = r.data.options || this.options; this.facts = r.data.facts; this.version = r.data.version
        this.values = Object.fromEntries(Object.keys(this.fields).map(k => [k, this.facts[k] ? this.facts[k].value : '']))
      } catch (e) { this.$message.error(e.message || '商品信息加载失败') }
    },
    async save() {
      this.saving = true
      try {
        const r = await this.$request.put(`/guide/goods/${this.goodsId}/facts`, { version: this.version, facts: this.values })
        if (r.code !== '200') throw new Error(r.msg)
        this.fields = r.data.fields || this.fields; this.options = r.data.options || this.options; this.facts = r.data.facts; this.version = r.data.version; this.$message.success('补充信息已保存')
      } catch (e) { this.$message.error(e.message || '保存失败，请重试') }
      finally { this.saving = false }
    }
  }
}
</script>
<style scoped>
.facts { padding: 20px 0; } .facts-heading { font-size: 18px; margin-bottom: 12px; }
.hint, small { color: #777; font-size: 12px; } .fact-row { display: flex; padding: 10px 0; border-bottom: 1px solid #eee; gap: 16px; }
.fact-row > span { width: 110px; flex-shrink: 0; color: #666; } small { display: block; margin-top: 4px; }
</style>
