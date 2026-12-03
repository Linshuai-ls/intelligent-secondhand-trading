<template>
  <section class="admin-surface password-panel">
    <el-form label-position="top"
      ><el-form-item label="原密码" required><el-input v-model="form.password" show-password /></el-form-item
      ><el-form-item label="新密码" required
        ><el-input
          v-model="form.newPassword"
          show-password
          maxlength="128"
          placeholder="至少8位" /></el-form-item
      ><el-form-item label="确认新密码" required
        ><el-input v-model="form.confirmPassword" show-password maxlength="128" /></el-form-item
      ><el-button type="primary" :loading="saving" @click="save">确认修改</el-button></el-form
    >
  </section>
</template>
<script>
import { ADMIN_SESSION, getSession, clearSession } from '@/utils/session'
export default {
  data: () => ({ form: { password: '', newPassword: '', confirmPassword: '' }, saving: false }),
  methods: {
    async save() {
      if (this.saving) return
      const f = this.form
      if (!f.password || f.newPassword.length < 8) {
        this.$message.warning('请填写原密码，新密码至少8位')
        return
      }
      if (f.newPassword !== f.confirmPassword) {
        this.$message.warning('两次新密码不一致')
        return
      }
      this.saving = true
      try {
        const user = getSession(ADMIN_SESSION)
        const r = await this.$request.put('/updatePassword', {
          username: user.username,
          role: user.role,
          password: f.password,
          newPassword: f.newPassword,
        })
        if (r.code !== '200') throw new Error(r.msg)
        clearSession(ADMIN_SESSION)
        this.$message.success('密码已修改，请重新登录')
        this.$router.push('/login')
      } catch (e) {
        this.$message.error(e.message || '修改失败')
      } finally {
        this.saving = false
      }
    },
  },
}
</script>
<style scoped>
.password-panel {
  max-width: 620px;
}
</style>
