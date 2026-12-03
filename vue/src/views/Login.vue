<template>
  <AuthLayout title="登录">
    <el-alert
      v-if="error"
      class="auth-error"
      :title="error"
      type="error"
      show-icon
      :closable="false"
      role="alert"
    />
    <el-form
      ref="formRef"
      class="auth-form"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.native.prevent="login"
    >
      <el-form-item label="账号" prop="username" for="login-username"
        ><el-input
          id="login-username"
          v-model.trim="form.username"
          label="账号"
          placeholder="输入账号"
          prefix-icon="el-icon-user"
          autocomplete="username"
          autocapitalize="none"
          :disabled="submitting"
      /></el-form-item>
      <el-form-item label="密码" prop="password" for="login-password"
        ><AuthPassword v-model="form.password" input-id="login-password" :disabled="submitting"
      /></el-form-item>
      <el-form-item label="登录身份" prop="role"
        ><el-radio-group v-model="form.role" class="auth-role" :disabled="submitting" aria-label="登录身份"
          ><el-radio-button label="USER">用户</el-radio-button
          ><el-radio-button label="ADMIN">管理员</el-radio-button></el-radio-group
        ></el-form-item
      >
      <el-button class="auth-submit" type="primary" native-type="submit" :loading="submitting"
        >登录</el-button
      >
    </el-form>
    <p class="auth-switch">还没有账号？<router-link to="/register">注册</router-link></p>
  </AuthLayout>
</template>
<script>
import { ADMIN_SESSION, FRONT_SESSION, setSession } from '@/utils/session'
import AuthLayout from '@/components/market/AuthLayout'
import AuthPassword from '@/components/market/AuthPassword'
export default {
  name: 'Login',
  components: { AuthLayout, AuthPassword },
  data: () => ({
    form: { username: '', password: '', role: 'USER' },
    submitting: false,
    error: '',
    rules: {
      username: [{ required: true, message: '输入账号', trigger: 'blur' }],
      password: [{ required: true, message: '输入密码', trigger: 'blur' }],
    },
  }),
  methods: {
    async login() {
      if (this.submitting) return
      this.submitting = true
      this.error = ''
      try {
        const valid = await this.$refs.formRef.validate().catch(() => false)
        if (!valid) return
        const r = await this.$request.post('/login', { ...this.form })
        if (r.code !== '200') {
          this.error = r.msg || '登录失败，请检查账号、密码和身份'
          return
        }
        setSession(r.data.role === 'ADMIN' ? ADMIN_SESSION : FRONT_SESSION, r.data)
        await this.$router.push(r.data.role === 'USER' ? '/front/home' : '/home')
      } catch (e) {
        this.error =
          e.code === 'ECONNABORTED'
            ? '请求超时，请重试'
            : (e.response && e.response.data && e.response.data.msg) || '暂时无法登录，请稍后重试'
      } finally {
        this.submitting = false
      }
    },
  },
}
</script>
