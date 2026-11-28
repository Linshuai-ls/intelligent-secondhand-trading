<template>
  <main class="address-page">
    <header class="market-heading">
      <h1>收货地址</h1>
      <el-button type="primary" icon="el-icon-plus" @click="edit()">新增地址</el-button>
    </header>
    <div class="market-toolbar">
      <span class="muted">共 {{ total }} 条地址</span
      ><el-button :disabled="!selected.length || deleting" @click="removeSelected">删除选中地址</el-button>
    </div>
    <section v-loading="loading">
      <el-result v-if="error" icon="warning" title="地址加载失败" :sub-title="error"
        ><el-button slot="extra" @click="load()">重试</el-button></el-result
      ><el-checkbox-group v-else v-model="selected" class="address-grid"
        ><article v-for="row in rows" :key="row.id" class="surface address-card">
          <div class="address-card-top">
            <el-checkbox :label="row.id"
              ><span class="address-name">{{ row.name }}</span></el-checkbox
            ><span>{{ row.phone }}</span>
          </div>
          <p>{{ row.address }}</p>
          <el-tag v-if="row.isDefault === 1" size="small" effect="plain">默认地址</el-tag>
          <footer>
            <el-button v-if="row.isDefault !== 1" type="text" :disabled="saving" @click="setDefault(row)"
              >设为默认</el-button
            >
            <el-button type="text" @click="edit(row)">编辑</el-button
            ><el-button type="text" :disabled="deleting" @click="remove([row.id])">删除</el-button>
          </footer>
        </article></el-checkbox-group
      ><el-empty v-if="!loading && !error && !rows.length" description="还没有收货地址" />
      <div v-if="total > 10" class="market-pagination">
        <el-pagination
          background
          :current-page="pageNum"
          :page-size="10"
          :total="total"
          :pager-count="5"
          layout="prev,pager,next"
          @current-change="load"
        />
      </div>
    </section>
    <el-dialog title="收货地址" :visible.sync="visible" width="560px" :close-on-click-modal="false"
      ><el-form label-position="top" :model="form" ref="form" :rules="rules"
        ><el-form-item label="收货人" prop="name"
          ><el-input v-model="form.name" maxlength="50" placeholder="填写收货人姓名" /></el-form-item
        ><el-form-item label="联系电话" prop="phone"
          ><el-input v-model="form.phone" maxlength="11" placeholder="填写11位手机号码" /></el-form-item
        ><el-form-item label="详细地址" prop="address"
          ><el-input
            v-model="form.address"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="省、市、区及街道门牌号" /></el-form-item
      ></el-form>
      <div slot="footer">
        <el-button @click="visible = false">取消</el-button
        ><el-button type="primary" :loading="saving" @click="save">保存地址</el-button>
      </div></el-dialog
    >
  </main>
</template>
<script>
export default {
  data: () => ({
    rows: [],
    total: 0,
    pageNum: 1,
    selected: [],
    loading: false,
    error: '',
    visible: false,
    saving: false,
    deleting: false,
    form: {},
    rules: {
      name: [{ required: true, message: '请填写收货人', trigger: 'blur' }],
      address: [{ required: true, message: '请填写详细地址', trigger: 'blur' }],
      phone: [
        { required: true, message: '请填写联系电话', trigger: 'blur' },
        { pattern: /^1\d{10}$/, message: '请填写11位手机号码', trigger: 'blur' },
      ],
    },
  }),
  created() {
    this.load(1)
  },
  methods: {
    async setDefault(row) {
      if (this.saving) return
      this.saving = true
      try {
        const r = await this.$request.put(`/address/${row.id}/default`)
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('默认地址已更新')
        await this.load()
      } catch (e) {
        this.$message.error(e.message)
      } finally {
        this.saving = false
      }
    },
    edit(row) {
      this.form = row
        ? { id: row.id, name: row.name, phone: row.phone, address: row.address }
        : { name: '', phone: '', address: '' }
      this.visible = true
      this.$nextTick(() => this.$refs.form && this.$refs.form.clearValidate())
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/address/selectPage', { params: { pageNum: page, pageSize: 10 } })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
        this.selected = []
        if (!this.rows.length && page > 1) await this.load(page - 1)
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },
    save() {
      if (this.saving) return
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          const data = { ...this.form, name: this.form.name.trim(), address: this.form.address.trim() }
          const r = await this.$request({
            url: '/address/' + (data.id ? 'update' : 'add'),
            method: data.id ? 'PUT' : 'POST',
            data,
          })
          if (r.code !== '200') throw new Error(r.msg)
          this.visible = false
          this.$message.success('地址已保存')
          await this.load()
        } catch (e) {
          this.$message.error(e.message || '保存失败')
        } finally {
          this.saving = false
        }
      })
    },
    removeSelected() {
      this.remove(this.selected)
    },
    async remove(ids) {
      try {
        await this.$confirm('确认删除选中的' + ids.length + '条收货地址？', '删除地址', { type: 'warning' })
      } catch (_) {
        return
      }
      this.deleting = true
      try {
        const r =
          ids.length === 1
            ? await this.$request.delete('/address/delete/' + ids[0])
            : await this.$request.delete('/address/delete/batch', { data: ids })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('地址已删除')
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
.address-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}
.address-card {
  font-size: 14px;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.address-card > .el-tag {
  align-self: flex-start;
}
.address-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  color: #788495;
}
.address-name {
  font-size: 16px;
  color: #2d3746;
}
.address-card p {
  margin: 24px 0;
  line-height: 1.8;
  overflow-wrap: anywhere;
  flex: 1;
}
.address-card footer {
  border-top: 1px solid #edf0f4;
  padding-top: 10px;
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
@media (max-width: 760px) {
  .address-grid {
    grid-template-columns: 1fr;
  }
}
</style>
