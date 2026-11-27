<template>
  <div class="supplements card">
    <div class="heading"><h2>信息补充</h2><el-button @click="$router.push('/front/guide')">返回智能导购</el-button></div>
    <el-radio-group v-model="seller" @change="load"><el-radio-button :label="false">我发出的询问</el-radio-button><el-radio-button :label="true">买家向我询问</el-radio-button></el-radio-group>
    <el-button style="margin-left: 12px" :loading="loading" @click="load">刷新</el-button>
    <el-empty v-if="!items.length && !loading" description="暂无询问" />
    <article v-for="i in items" :key="i.id">
      <div class="heading"><router-link :to="'/front/goodsDetail?id=' + i.goods_id">{{ i.goods_name || '商品已删除' }}</router-link><el-tag size="small" :type="i.status === 'OPEN' ? 'warning' : 'info'">{{ status[i.status] }}</el-tag></div>
      <p>{{ fields[i.field_name] }}：{{ i.question }}</p><small>询问时间 {{ i.created_at }}</small>
      <p v-if="i.status !== 'OPEN'">卖家答复：{{ i.answer }} <small> · {{ i.answered_at }}</small></p>
      <el-button v-if="seller && i.status === 'OPEN'" type="primary" size="small" @click="openAnswer(i)">填写答复</el-button>
      <el-button v-if="!seller" size="small" @click="$router.push('/front/guide')">查看最新推荐</el-button>
    </article>
    <el-dialog title="补充商品信息" :visible.sync="visible" width="min(560px,92vw)" :close-on-click-modal="false">
      <p>{{ current.goods_name }} · {{ fields[current.field_name] }}</p><p>{{ current.question }}</p>
      <el-alert v-if="existing" :title="'目前填写的内容：' + existing" type="info" :closable="false" />
      <el-checkbox v-model="unknown" style="margin: 18px 0">目前无法确认</el-checkbox>
      <el-select v-if="options[current.field_name]" v-model="value" :disabled="unknown" placeholder="选择实际情况"><el-option v-for="v in options[current.field_name]" :key="v" :value="v" /></el-select>
      <el-input v-else v-model="value" :disabled="unknown" maxlength="200" placeholder="按实际情况填写；数值字段只填数字" />
      <p class="hint">确认的内容将更新到商品信息中，并记录声明来源和时间。</p>
      <span slot="footer"><el-button @click="visible=false">取消</el-button><el-button type="primary" :loading="saving" @click="answer">确认提交</el-button></span>
    </el-dialog>
  </div>
</template>
<script>
export default {
  data: () => ({ seller:false, items:[], fields:{}, loading:false, saving:false, visible:false, current:{}, value:'', unknown:false, version:0, existing:'',
    status:{OPEN:'等待卖家答复',ANSWERED:'已补充',UNKNOWN:'卖家暂无法确认'}, options:{condition:['全新','九成新','八成新','七成及以下'],repairHistory:['未维修','维修过']} }),
  async created() { try { const r = await this.$request.get('/guide/config'); if (r.code === '200') { this.fields = r.data.fields; this.options = r.data.options || this.options } } catch (e) { this.$message.error('加载失败') } this.load() },
  methods: {
    async load() { this.loading=true; try { const r = await this.$request.get('/guide/inquiries', {params:{seller:this.seller}}); if(r.code!=='200') throw new Error(r.msg); this.items=r.data } catch(e){this.$message.error(e.message||'加载失败')} finally{this.loading=false} },
    async openAnswer(i) { try {const r = await this.$request.get(`/guide/goods/${i.goods_id}/facts`); if(r.code!=='200') throw new Error(r.msg); this.current=i; this.version=r.data.version; this.value=''; this.unknown=false; this.existing=r.data.facts[i.field_name] ? r.data.facts[i.field_name].value : ''; this.visible=true } catch(e){this.$message.error(e.message||'读取失败')} },
    async answer(){this.saving=true;try {const r=await this.$request.post(`/guide/inquiries/${this.current.id}/answer`,{value:this.value,unknown:this.unknown,version:this.version});if(r.code!=='200') throw new Error(r.msg);this.visible=false;this.$message.success('答复已保存，买家可查看最新结果');await this.load()}catch(e){this.$message.error(e.message||'提交失败')}finally{this.saving=false}}
  }
}
</script>
<style scoped>
.supplements { max-width: 960px; margin: 24px auto; padding: 24px; } .heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; } article { border-bottom: 1px solid #eee; padding: 22px 0; } h2 { margin: 0 0 24px; } p { line-height: 1.8; } small,.hint { color: #89909a; font-size: 12px; } article .el-button { margin-top: 12px; }
</style>
