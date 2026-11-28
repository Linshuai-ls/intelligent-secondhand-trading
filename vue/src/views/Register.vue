<template>
  <AuthLayout title="创建账号">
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
      @submit.native.prevent="register"
    >
      <el-form-item label="账号" prop="username" for="register-username"
        ><el-input
          id="register-username"
          v-model.trim="form.username"
          label="账号"
          placeholder="设置账号"
          prefix-icon="el-icon-user"
          autocomplete="username"
          autocapitalize="none"
          :disabled="submitting"
      /></el-form-item>
      <el-form-item label="密码" prop="password" for="register-password"
        ><AuthPassword
          v-model="form.password"
          input-id="register-password"
          placeholder="设置密码"
          autocomplete="new-password"
          :disabled="submitting"
      /></el-form-item>
      <el-form-item label="确认密码" prop="confirmPassword" for="register-confirm"
        ><AuthPassword
          v-model="form.confirmPassword"
          input-id="register-confirm"
          label="确认密码"
          placeholder="再次输入密码"
          autocomplete="new-password"
          :disabled="submitting"
      /></el-form-item>
      <el-button class="auth-submit" type="primary" native-type="submit" :loading="submitting"
        >注册</el-button
      >
    </el-form>
    <p class="auth-switch">已有账号？<router-link to="/login">登录</router-link></p>
  </AuthLayout>
</template>
<script>
import AuthLayout from '@/components/market/AuthLayout'
import AuthPassword from '@/components/market/AuthPassword'
export default {
  name: 'Register',
  components: { AuthLayout, AuthPassword },
  data() {
    const confirm = (rule, value, done) => {
      if (!value) return done(new Error('再次输入密码'))
      if (value !== this.form.password) return done(new Error('两次输入的密码不一致'))
      done()
    }
    return {
      form: { username: '', password: '', confirmPassword: '' },
      submitting: false,
      error: '',
      rules: {
        username: [{ required: true, message: '设置账号', trigger: 'blur' }],
        password: [{ required: true, message: '设置密码', trigger: 'blur' }],
        confirmPassword: [{ required: true, validator: confirm, trigger: 'blur' }],
      },
    }
  },
  watch: {
    'form.password'() {
      if (this.form.confirmPassword) this.$nextTick(() => this.$refs.formRef.validateField('confirmPassword'))
    },
  },
  methods: {
    async register() {
      if (this.submitting) return
      this.submitting = true
      this.error = ''
      try {
        const valid = await this.$refs.formRef.validate().catch(() => false)
        if (!valid) return
        const r = await this.$request.post('/register', {
          username: this.form.username,
          password: this.form.password,
          role: 'USER',
        })
        if (r.code !== '200') {
          this.error = r.msg || '注册失败，请重试'
          return
        }
        this.$message.success('注册成功，请登录')
        await this.$router.push('/login')
      } catch (e) {
        this.error =
          e.code === 'ECONNABORTED'
            ? '请求超时，请重试'
            : (e.response && e.response.data && e.response.data.msg) || '暂时无法注册，请稍后重试'
      } finally {
        this.submitting = false
      }
    },
  },
}
</script>
