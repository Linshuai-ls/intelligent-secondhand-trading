<template>
  <main class="publish-page">
    <header class="market-heading">
      <div>
        <h1>{{ form.id ? '编辑商品' : '发布闲置' }}</h1>
      </div>
      <el-button @click="$router.push('/front/goods')">我的商品</el-button>
    </header>
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      class="publish-form"
      v-loading="loading"
    >
      <section class="surface">
        <h2>基本信息</h2>
        <div class="publish-grid">
          <el-form-item label="商品名称" prop="name"
            ><el-input v-model="form.name" maxlength="100" placeholder="品牌、型号或商品名称" /></el-form-item
          ><el-form-item label="商品分类" prop="category"
            ><el-select v-model="form.category" placeholder="选择分类"
              ><el-option v-for="c in categories" :key="c.id" :value="c.name" /></el-select></el-form-item
          ><el-form-item label="售价（元）" prop="price"
            ><el-input-number
              v-model="form.price"
              :min="0.01"
              :max="99999999"
              :precision="2"
              :controls="false" /></el-form-item
          ><el-form-item label="发货地" prop="address"
            ><el-input v-model="form.address" maxlength="200" placeholder="填写城市或地区"
          /></el-form-item>
        </div>
      </section>
      <section class="surface">
        <h2>商品情况</h2>
        <p class="section-note">按实际情况填写，不清楚的可留空。</p>
        <GoodsAttributeForm
          v-if="form.category"
          v-model="attributes"
          :fields="attributeFields"
          :options="config.options"
          :numeric="config.numericFields"
        /><el-empty v-else description="先选择商品分类" :image-size="60" />
      </section>
      <section class="surface">
        <h2>图片与说明</h2>
        <el-form-item label="商品主图" prop="img"
          ><div class="upload-row">
            <el-image
              v-if="form.img"
              class="upload-preview"
              :src="form.img"
              fit="cover"
              :preview-src-list="[form.img]"
            /><el-upload
              :action="$baseUrl + '/files/upload'"
              :headers="{ token: user.token }"
              accept="image/jpeg,image/png,image/webp,image/gif"
              :show-file-list="false"
              :before-upload="beforeUpload"
              :on-success="uploaded"
              :on-error="uploadFailed"
              ><el-button icon="el-icon-upload2">{{ form.img ? '更换图片' : '上传实物照片' }}</el-button
              ><small slot="tip">JPG、PNG、WebP 或 GIF，10 MB 以内</small></el-upload
            >
          </div></el-form-item
        ><el-form-item label="商品说明"><div id="goods-editor" /></el-form-item
        ><el-form-item label="上架设置"
          ><el-radio-group v-model="form.saleStatus"
            ><el-radio label="上架">审核通过后上架</el-radio
            ><el-radio label="下架">暂不上架</el-radio></el-radio-group
          ></el-form-item
        >
      </section>
      <div class="publish-actions">
        <el-button @click="$router.push('/front/goods')">返回</el-button
        ><el-button type="primary" :loading="saving" :disabled="loading" @click="save">保存商品</el-button>
      </div>
    </el-form>
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import E from 'wangeditor'
import GoodsAttributeForm from '@/components/market/GoodsAttributeForm'
import { relevantFields } from '@/utils/goodsFields'
export default {
  components: { GoodsAttributeForm },
  data: () => ({
    user: getSession(frontScope()),
    form: { saleStatus: '上架', price: undefined, category: '', img: '' },
    attributes: {},
    categories: [],
    config: { fields: {}, baseFields: {}, categoryFields: {}, options: {}, numericFields: [] },
    editor: null,
    saving: false,
    loading: true,
    rules: {
      name: [{ required: true, message: '填写商品名称', trigger: 'blur' }],
      category: [{ required: true, message: '选择商品分类', trigger: 'change' }],
      price: [{ required: true, message: '填写售价', trigger: 'blur' }],
      address: [{ required: true, message: '填写发货地', trigger: 'blur' }],
      img: [{ required: true, message: '上传商品主图', trigger: 'change' }],
    },
  }),
  computed: {
    attributeFields() {
      const fields = relevantFields(this.config.baseFields || {}, this.form.category)
      ;(this.config.categoryFields[this.form.category] || []).forEach((k) => {
        fields[k] = this.config.fields[k]
      })
      return fields
    },
  },
  async mounted() {
    try {
      const [cats, config] = await Promise.all([
        this.api('get', '/category/selectAll'),
        this.api('get', '/guide/config'),
      ])
      this.categories = cats
      this.config = config
      const id = this.$route.query.id
      if (id) {
        this.form = await this.api('get', '/goods/selectById/' + id)
        this.form.price = Number(this.form.price)
        const profile = await this.api('get', '/guide/goods/' + id + '/facts')
        this.attributes = Object.fromEntries(Object.entries(profile.facts).map(([k, v]) => [k, v.value]))
      }
      this.initEditor(this.form.content || '')
    } catch (e) {
      this.$message.error(e.message || '加载失败')
    } finally {
      this.loading = false
    }
  },
  beforeDestroy() {
    if (this.editor) this.editor.destroy()
  },
  methods: {
    async api(method, url, data) {
      const r = await this.$request({ method, url, data })
      if (r.code !== '200') throw new Error(r.msg)
      return r.data
    },
    initEditor(html) {
      this.editor = new E('#goods-editor')
      this.editor.config.uploadImgServer = this.$baseUrl + '/files/editor/upload'
      this.editor.config.uploadFileName = 'file'
      this.editor.config.uploadImgHeaders = { token: this.user.token }
      this.editor.config.uploadImgParams = { type: 'img' }
      this.editor.config.zIndex = 10
      this.editor.config.menus = [
        'head',
        'bold',
        'italic',
        'underline',
        'list',
        'justify',
        'image',
        'undo',
        'redo',
      ]
      this.editor.create()
      this.editor.txt.html(html)
    },
    beforeUpload(file) {
      const valid =
        ['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type) &&
        file.size <= 10 * 1024 * 1024
      if (!valid) this.$message.warning('选择10 MB以内的图片')
      return valid
    },
    uploaded(r) {
      if (r.code === '200') {
        this.$set(this.form, 'img', r.data)
        this.$refs.formRef.clearValidate('img')
      } else this.$message.error(r.msg || '上传失败')
    },
    uploadFailed() {
      this.$message.error('图片上传失败，请重试')
    },
    async save() {
      if (this.saving) return
      const valid = await this.$refs.formRef.validate().catch(() => false)
      if (!valid) return
      this.saving = true
      let baseSaved = false
      try {
        this.form.content = this.editor.txt.html()
        const saved = await this.api(
          this.form.id ? 'put' : 'post',
          this.form.id ? '/goods/update' : '/goods/add',
          this.form
        )
        if (!this.form.id) this.$set(this.form, 'id', saved.id)
        baseSaved = true
        const profile = await this.api('get', '/guide/goods/' + this.form.id + '/facts')
        const values = {}
        Object.keys(this.attributeFields).forEach((k) => {
          values[k] = this.attributes[k] || ''
        })
        await this.api('put', '/guide/goods/' + this.form.id + '/facts', {
          version: profile.version,
          facts: values,
        })
        this.$message.success('商品已保存，等待审核')
        this.$router.push('/front/goods')
      } catch (e) {
        this.$message.error((baseSaved ? '商品已保存，补充信息未保存：' : '') + (e.message || '请重试'))
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.publish-page {
  max-width: 900px !important;
}
.publish-form .surface {
  margin-bottom: 20px;
}
.publish-form h2 {
  font-size: 18px;
  margin: 0 0 24px;
}
.publish-form h2 > span {
  font-size: 12px;
  color: #8b9f89;
  margin-right: 10px;
  font-weight: 400;
}
.publish-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 24px;
}
.publish-form .el-select,
.publish-form .el-input-number {
  width: 100%;
}
.section-note {
  color: #7c8c7d;
  font-size: 12px;
  margin: -10px 0 22px;
}
.upload-row {
  display: flex;
  align-items: center;
  gap: 20px;
}
.upload-preview {
  width: 110px;
  height: 110px;
  border-radius: 6px;
  flex-shrink: 0;
}
.upload-row small {
  display: block;
  color: #8a968b;
  font-size: 12px;
  margin-top: 8px;
  line-height: 1.6;
}
.publish-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
.publish-form /deep/ .w-e-toolbar {
  flex-wrap: wrap;
}
.publish-form /deep/ .w-e-menu {
  flex-shrink: 0;
}
.publish-form /deep/ .w-e-text-container {
  height: 230px !important;
}
.publish-form /deep/ .w-e-text img {
  max-width: 100%;
}
@media (max-width: 600px) {
  .publish-grid {
    grid-template-columns: 1fr;
  }
  .publish-form .el-radio {
    margin: 0 18px 10px 0;
  }
  .upload-row {
    align-items: flex-start;
    gap: 12px;
  }
  .publish-actions .el-button {
    flex: 1;
  }
}
</style>
