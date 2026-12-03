<template>
  <section>
    <form class="search" @submit.prevent="load(1)">
      <el-input v-model="keyword" clearable :placeholder="config.searchLabel" /><el-button
        type="primary"
        native-type="submit"
        :loading="loading"
        >查询</el-button
      ><el-button
        @click="
          keyword = ''
          load(1)
        "
        >重置</el-button
      >
    </form>
    <div class="operation">
      <el-button v-if="config.create" type="primary" icon="el-icon-plus" @click="edit()"
        >新增{{ config.label }}</el-button
      ><el-button v-if="config.remove" :disabled="!selected.length || deleting" @click="remove(selected)"
        >批量删除</el-button
      ><span class="list-counter">共 {{ total }} 条</span>
    </div>
    <div class="table" v-loading="loading">
      <el-result v-if="error" icon="warning" title="加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load()">重试</el-button></el-result
      ><el-table
        v-else
        :data="rows"
        row-key="id"
        @selection-change="selected = $event"
        empty-text="暂无相关记录"
        ><el-table-column v-if="config.remove" type="selection" width="45" /><el-table-column
          v-for="c in config.columns"
          :key="c.key"
          :label="c.label"
          :min-width="c.width || 150"
          show-overflow-tooltip
          ><template slot-scope="{ row }"
            ><UserAvatar v-if="c.type === 'avatar'" :src="row[c.key]" :name="row.name" :size="36" /><el-image
              v-else-if="c.type === 'image' && row[c.key]"
              :src="row[c.key]"
              :preview-src-list="[row[c.key]]"
              fit="contain"
              style="width: 48px; height: 48px"
            /><span v-else>{{ format(c.key, row[c.key]) }}</span></template
          ></el-table-column
        ><el-table-column label="操作" width="140" fixed="right"
          ><template slot-scope="{ row }"
            ><el-button type="text" @click="edit(row)">{{ config.edit ? '编辑' : '查看' }}</el-button
            ><el-button v-if="config.remove" type="text" :disabled="deleting" @click="remove([row])"
              >删除</el-button
            ></template
          ></el-table-column
        ></el-table
      >
      <div class="pagination">
        <el-pagination
          background
          :page-size="10"
          :current-page="pageNum"
          :total="total"
          :pager-count="5"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </div>
    <el-dialog
      :title="(form.id ? (config.edit ? '编辑' : '查看') : '新增') + config.label"
      :visible.sync="visible"
      width="600px"
      :close-on-click-modal="false"
      ><el-form ref="form" :model="form" label-position="top"
        ><el-form-item v-for="f in formFields" :key="f.key" :label="f.label" :required="f.required"
          ><el-upload
            v-if="f.type === 'image'"
            :action="$baseUrl + '/files/upload'"
            :headers="{ token: user.token }"
            :show-file-list="false"
            :on-success="(r) => uploaded(f.key, r)"
            :before-upload="beforeUpload"
            ><el-image
              v-if="form[f.key]"
              :src="form[f.key]"
              fit="contain"
              style="width: 120px; height: 100px"
            /><el-button v-else>上传图片</el-button></el-upload
          ><el-input
            v-else
            v-model="form[f.key]"
            :type="f.type === 'textarea' ? 'textarea' : f.type === 'password' ? 'password' : 'text'"
            :rows="f.type === 'textarea' ? 5 : undefined"
            :show-password="f.type === 'password'"
            :maxlength="f.max || 255"
            :disabled="(!config.edit && !!form.id) || (f.key === 'username' && !!form.id)"
            :placeholder="f.label" /></el-form-item
      ></el-form>
      <div slot="footer">
        <el-button @click="visible = false">关闭</el-button
        ><el-button v-if="config.edit || !form.id" type="primary" :loading="saving" @click="save"
          >保存</el-button
        >
      </div></el-dialog
    >
  </section>
</template>
<script>
import { ADMIN_SESSION, getSession } from '@/utils/session'
import UserAvatar from '@/components/market/UserAvatar'
const identity = [
  { key: 'username', label: '登录账号', required: true },
  { key: 'password', label: '初始密码', type: 'password', required: true, createOnly: true },
  { key: 'name', label: '姓名', required: true },
  { key: 'phone', label: '联系电话' },
  { key: 'email', label: '邮箱' },
  { key: 'avatar', label: '头像', type: 'image' },
]
const configs = {
  category: {
    label: '分类',
    search: 'name',
    searchLabel: '分类名称',
    create: true,
    edit: true,
    remove: true,
    columns: [{ key: 'name', label: '分类名称' }],
    fields: [{ key: 'name', label: '分类名称', required: true }],
  },
  circles: {
    label: '圈子',
    search: 'name',
    searchLabel: '圈子名称',
    create: true,
    edit: true,
    remove: true,
    columns: [
      { key: 'img', label: '图片', type: 'image', width: 90 },
      { key: 'name', label: '圈子名称' },
    ],
    fields: [
      { key: 'name', label: '圈子名称', required: true },
      { key: 'img', label: '圈子图片', type: 'image' },
    ],
  },
  user: {
    label: '用户',
    search: 'username',
    searchLabel: '登录账号',
    create: true,
    edit: true,
    remove: true,
    columns: [
      { key: 'avatar', label: '头像', type: 'avatar', width: 90 },
      { key: 'name', label: '姓名' },
      { key: 'username', label: '登录账号' },
      { key: 'phone', label: '联系电话' },
      { key: 'email', label: '邮箱' },
      { key: 'role', label: '身份', width: 100 },
    ],
    fields: identity,
  },
  admin: {
    label: '管理员',
    search: 'username',
    searchLabel: '登录账号',
    create: true,
    edit: true,
    remove: true,
    columns: [
      { key: 'avatar', label: '头像', type: 'avatar', width: 90 },
      { key: 'name', label: '姓名' },
      { key: 'username', label: '登录账号' },
      { key: 'email', label: '邮箱' },
    ],
    fields: identity,
  },
  notice: {
    label: '公告',
    search: 'title',
    searchLabel: '公告标题',
    create: true,
    edit: true,
    remove: true,
    columns: [
      { key: 'title', label: '标题', width: 260 },
      { key: 'user', label: '发布人' },
      { key: 'time', label: '发布时间', width: 180 },
    ],
    fields: [
      { key: 'title', label: '标题', required: true },
      { key: 'content', label: '内容', type: 'textarea', required: true, max: 8000 },
    ],
  },
  address: {
    label: '收货地址',
    search: 'name',
    searchLabel: '收货人姓名',
    create: false,
    edit: false,
    remove: false,
    columns: [
      { key: 'name', label: '收货人' },
      { key: 'phone', label: '联系电话' },
      { key: 'address', label: '地址', width: 320 },
      { key: 'userName', label: '所属用户' },
    ],
    fields: [
      { key: 'name', label: '收货人' },
      { key: 'phone', label: '联系电话' },
      { key: 'address', label: '地址', type: 'textarea' },
    ],
  },
  comment: {
    label: '评论',
    search: 'content',
    searchLabel: '评论关键词',
    create: false,
    edit: false,
    remove: true,
    columns: [
      { key: 'content', label: '内容', width: 340 },
      { key: 'userName', label: '发布人' },
      { key: 'module', label: '所属板块' },
      { key: 'time', label: '发布时间', width: 180 },
    ],
    fields: [
      { key: 'content', label: '内容', type: 'textarea' },
      { key: 'userName', label: '发布人' },
      { key: 'time', label: '发布时间' },
    ],
  },
}
export default {
  components: { UserAvatar },
  props: ['kind'],
  data: () => ({
    rows: [],
    keyword: '',
    pageNum: 1,
    total: 0,
    selected: [],
    loading: false,
    error: '',
    saving: false,
    deleting: false,
    visible: false,
    form: {},
    user: getSession(ADMIN_SESSION),
  }),
  computed: {
    config() {
      return configs[this.kind]
    },
    formFields() {
      return this.config.fields.filter((f) => !f.createOnly || !this.form.id)
    },
  },
  created() {
    this.load(1)
  },
  methods: {
    format(k, v) {
      if (k === 'role') return v === 'ADMIN' ? '管理员' : '普通用户'
      if (k === 'module') return { goods: '商品', posts: '社区', help: '求购' }[v] || v
      return v || '—'
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/' + this.kind + '/selectPage', {
          params: { pageNum: page, pageSize: 10, [this.config.search]: this.keyword || undefined },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
        this.selected = []
        if (!this.rows.length && page > 1) await this.load(page - 1)
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
    edit(row) {
      this.form = row ? { ...row } : {}
      this.visible = true
    },
    uploaded(key, r) {
      if (r.code === '200') this.$set(this.form, key, r.data)
      else this.$message.error(r.msg || '上传失败')
    },
    beforeUpload(file) {
      if (!file.type.startsWith('image/') || file.size > 5 * 1024 * 1024) {
        this.$message.warning('请选择5MB以内的图片')
        return false
      }
      return true
    },
    async save() {
      if (this.saving) return
      for (const f of this.formFields) {
        if (f.required && !String(this.form[f.key] || '').trim()) {
          this.$message.warning('请填写' + f.label)
          return
        }
      }
      if (
        !this.form.id &&
        ['user', 'admin'].includes(this.kind) &&
        String(this.form.password || '').length < 8
      ) {
        this.$message.warning('初始密码至少8位')
        return
      }
      this.saving = true
      try {
        const data = {}
        if (this.form.id) data.id = this.form.id
        for (const f of this.formFields) if (this.form[f.key] !== undefined) data[f.key] = this.form[f.key]
        const r = await this.$request({
          url: '/' + this.kind + '/' + (this.form.id ? 'update' : 'add'),
          method: this.form.id ? 'PUT' : 'POST',
          data,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.visible = false
        this.$message.success('保存成功')
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '保存失败，请重试')
      } finally {
        this.saving = false
      }
    },
    async remove(rows) {
      try {
        await this.$confirm('确认删除选中的' + rows.length + '条' + this.config.label + '？', '删除确认', {
          type: 'warning',
        })
      } catch (_) {
        return
      }
      this.deleting = true
      try {
        const r =
          rows.length === 1
            ? await this.$request.delete('/' + this.kind + '/delete/' + rows[0].id)
            : await this.$request.delete('/' + this.kind + '/delete/batch', { data: rows.map((r) => r.id) })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('删除成功')
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '删除失败')
      } finally {
        this.deleting = false
      }
    },
  },
}
</script>
<style scoped>
.list-counter {
  font-size: 12px;
  color: #8290a1;
  margin-left: 16px;
}
</style>
