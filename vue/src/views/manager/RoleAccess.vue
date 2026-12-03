<template>
  <section v-loading="loading">
    <el-result v-if="error" icon="warning" title="权限资料加载失败" :sub-title="error"
      ><el-button slot="extra" @click="load">重试</el-button></el-result
    >
    <el-tabs v-else v-model="tab">
      <el-tab-pane label="账号权限" name="accounts">
        <div class="search"><el-input v-model="keyword" placeholder="搜索姓名或账号" clearable /></div>
        <el-table :data="filtered" row-key="key">
          <el-table-column prop="name" label="姓名" min-width="130" />
          <el-table-column prop="username" label="账号" min-width="150" />
          <el-table-column label="身份" width="100"
            ><template slot-scope="{ row }">{{
              row.accountType === 'ADMIN' ? '管理员' : '用户'
            }}</template></el-table-column
          >
          <el-table-column label="状态" width="90"
            ><template slot-scope="{ row }"
              ><el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{
                row.enabled ? '启用' : '停用'
              }}</el-tag></template
            ></el-table-column
          >
          <el-table-column label="角色" min-width="180"
            ><template slot-scope="{ row }">{{ roleNames(row) }}</template></el-table-column
          >
          <el-table-column label="操作" width="100" fixed="right"
            ><template slot-scope="{ row }"
              ><el-button type="text" :disabled="isSelf(row)" @click="editAccount(row)"
                >设置</el-button
              ></template
            ></el-table-column
          >
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="角色管理" name="roles">
        <div class="operation">
          <el-button type="primary" icon="el-icon-plus" @click="editRole()">新增角色</el-button>
        </div>
        <el-table :data="roles">
          <el-table-column prop="name" label="角色名称" min-width="150" />
          <el-table-column label="权限范围" min-width="260"
            ><template slot-scope="{ row }">{{
              row.permissions === '*'
                ? '全部管理权限'
                : row.permissions
                    .split(',')
                    .map((p) => catalog[p])
                    .filter(Boolean)
                    .join('、') || '普通用户业务'
            }}</template></el-table-column
          >
          <el-table-column label="类型" width="90"
            ><template slot-scope="{ row }">{{ row.builtin ? '内置' : '自定义' }}</template></el-table-column
          >
          <el-table-column label="操作" width="120" fixed="right"
            ><template slot-scope="{ row }"
              ><el-button type="text" :disabled="!!row.builtin" @click="editRole(row)">编辑</el-button
              ><el-button type="text" :disabled="saving" v-if="!row.builtin" @click="remove(row)"
                >删除</el-button
              ><span v-if="row.builtin" class="muted">系统预置</span></template
            ></el-table-column
          >
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <el-dialog
      :title="accountMode ? '账号权限设置' : form.id ? '编辑角色' : '新增角色'"
      :visible.sync="visible"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form label-position="top">
        <template v-if="accountMode">
          <el-form-item label="账号">{{ form.name }}（{{ form.username }}）</el-form-item>
          <el-form-item label="启用状态"
            ><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用"
          /></el-form-item>
          <el-form-item label="分配角色"
            ><el-select v-model="form.roleIds" multiple placeholder="选择角色" style="width: 100%"
              ><el-option v-for="r in assignable" :key="r.id" :label="r.name" :value="r.id" /></el-select
          ></el-form-item>
          <p class="muted">修改后在下一次请求时生效。停用账号将无法登录或继续操作。</p>
        </template>
        <template v-else>
          <el-form-item label="角色名称" required
            ><el-input v-model="form.name" maxlength="60"
          /></el-form-item>
          <el-form-item label="管理权限"
            ><el-checkbox-group v-model="form.permissions" class="permission-grid"
              ><el-checkbox v-for="(label, key) in catalog" :key="key" :label="key">{{
                label
              }}</el-checkbox></el-checkbox-group
            ></el-form-item
          >
        </template>
      </el-form>
      <div slot="footer">
        <el-button @click="visible = false">取消</el-button
        ><el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </el-dialog>
  </section>
</template>
<script>
import { ADMIN_SESSION, getSession } from '@/utils/session'
export default {
  data: () => ({
    loading: false,
    error: '',
    saving: false,
    tab: 'accounts',
    keyword: '',
    accounts: [],
    roles: [],
    catalog: {},
    visible: false,
    accountMode: false,
    form: { permissions: [] },
    user: getSession(ADMIN_SESSION),
  }),
  computed: {
    filtered() {
      return this.accounts.filter((a) =>
        (a.username + ' ' + a.name).toLowerCase().includes(this.keyword.toLowerCase())
      )
    },
    assignable() {
      return this.roles.filter((r) => (r.code === 'MEMBER') === (this.form.accountType === 'USER'))
    },
  },
  created() {
    this.load()
  },
  methods: {
    isSelf(row) {
      return row.accountType === this.user.role && row.id === this.user.id
    },
    roleNames(row) {
      return (
        this.roles
          .filter((r) => row.roleIds.includes(r.id))
          .map((r) => r.name)
          .join('、') || '未分配'
      )
    },
    async load() {
      this.loading = true
      this.error = ''
      try {
        const results = await Promise.all(
          ['/me', '/roles', '/accounts'].map((p) => this.$request.get('/admin/access' + p))
        )
        for (const r of results) if (r.code !== '200') throw new Error(r.msg)
        this.catalog = results[0].data.catalog
        this.roles = results[1].data
        this.accounts = results[2].data.map((a) => ({ ...a, key: a.accountType + '-' + a.id }))
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
    editRole(row) {
      this.accountMode = false
      this.form = row
        ? { id: row.id, name: row.name, permissions: row.permissions.split(',').filter(Boolean) }
        : { name: '', permissions: [] }
      this.visible = true
    },
    editAccount(row) {
      this.accountMode = true
      this.form = { ...row, enabled: !!row.enabled, roleIds: [...row.roleIds] }
      this.visible = true
    },
    async save() {
      if (this.saving) return
      if (!this.accountMode && !this.form.name.trim()) return this.$message.warning('请填写角色名称')
      this.saving = true
      try {
        const r = await this.$request({
          method: this.accountMode ? 'PUT' : 'POST',
          url: '/admin/access/' + (this.accountMode ? 'accounts' : 'roles'),
          data: this.form,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.visible = false
        this.$message.success('设置已保存')
        await this.load()
      } catch (e) {
        this.$message.error(e.message)
      } finally {
        this.saving = false
      }
    },
    async remove(row) {
      try {
        await this.$confirm('确认删除角色“' + row.name + '”？', '删除角色', { type: 'warning' })
      } catch (_) {
        return
      }
      this.saving = true
      try {
        const r = await this.$request.delete('/admin/access/roles/' + row.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('角色已删除')
        await this.load()
      } catch (e) {
        this.$message.error(e.message)
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.permission-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}
.permission-grid .el-checkbox {
  margin: 0;
  white-space: normal;
}
.muted {
  color: #788495;
  line-height: 1.8;
}
@media (max-width: 560px) {
  .permission-grid {
    grid-template-columns: 1fr;
  }
}
</style>
