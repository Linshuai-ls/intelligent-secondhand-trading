<template>
  <section class="facts">
    <header>
      <h2>商品信息</h2>
      <small>由卖家填写</small>
    </header>
    <el-form v-if="editable" label-position="top"
      ><GoodsAttributeForm v-model="values" :fields="visibleFields" :options="options" /><el-button
        type="primary"
        :loading="saving"
        @click="save"
        >保存商品信息</el-button
      ></el-form
    ><template v-else
      ><div class="fact-list">
        <div v-for="field in filled" :key="field" class="fact-row">
          <span>{{ visibleFields[field] }}</span>
          <div>
            {{ facts[field].value }}<small>卖家声明 · {{ facts[field].updatedAt }}</small>
          </div>
        </div>
      </div>
      <div v-if="missing.length" class="unfilled">
        <span>待补充</span
        ><span v-for="field in missing" :key="field" class="unfilled-field">{{ visibleFields[field] }}</span>
      </div>
      <el-alert v-if="error" :title="error" type="warning" :closable="false"
    /></template>
  </section>
</template>
<script>
import GoodsAttributeForm from '@/components/market/GoodsAttributeForm'
import { relevantFields } from '@/utils/goodsFields'
export default {
  components: { GoodsAttributeForm },
  props: { goodsId: [String, Number], editable: Boolean, category: String },
  data: () => ({ fields: {}, options: {}, facts: {}, values: {}, version: 0, saving: false, error: '' }),
  computed: {
    visibleFields() {
      return relevantFields(this.fields, this.category)
    },
    filled() {
      return Object.keys(this.visibleFields).filter((k) => this.facts[k])
    },
    missing() {
      return Object.keys(this.visibleFields).filter((k) => !this.facts[k])
    },
  },
  watch: {
    goodsId: {
      immediate: true,
      handler() {
        this.load()
      },
    },
  },
  methods: {
    async load() {
      if (!this.goodsId) return
      this.error = ''
      try {
        const r = await this.$request.get(`/guide/goods/${this.goodsId}/facts`)
        if (r.code !== '200') throw new Error(r.msg)
        this.apply(r.data)
      } catch (e) {
        this.error = e.message || '商品信息加载失败'
      }
    },
    apply(data) {
      this.fields = data.fields || {}
      this.options = data.options || {}
      this.facts = data.facts
      this.version = data.version
      this.values = Object.fromEntries(
        Object.keys(this.fields).map((k) => [k, this.facts[k] ? this.facts[k].value : ''])
      )
    },
    async save() {
      if (this.saving) return
      this.saving = true
      try {
        const r = await this.$request.put(`/guide/goods/${this.goodsId}/facts`, {
          version: this.version,
          facts: this.values,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.apply(r.data)
        this.$message.success('商品信息已保存')
      } catch (e) {
        this.$message.error(e.message || '保存失败')
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.facts {
  padding: 12px 0 24px;
}
.facts header {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}
.facts h2 {
  font-size: 17px;
  margin: 0;
}
.facts small {
  font-size: 11px;
  color: #91a087;
}
.fact-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 30px;
}
.fact-row {
  display: flex;
  gap: 16px;
  padding: 14px 0;
  border-bottom: 1px solid #edf1e9;
  font-size: 13px;
  line-height: 1.7;
}
.fact-row > span {
  width: 100px;
  flex-shrink: 0;
  color: #8a9781;
}
.fact-row > div {
  min-width: 0;
  overflow-wrap: anywhere;
}
.fact-row small {
  display: block;
  margin-top: 4px;
}
.unfilled {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
  font-size: 12px;
  color: #89977f;
}
.unfilled-field {
  border-radius: 5px;
  padding: 4px 8px;
  background: #f4f6f0;
}
@media (max-width: 650px) {
  .fact-list {
    grid-template-columns: 1fr;
  }
  .fact-row > span {
    width: 90px;
  }
}
</style>
