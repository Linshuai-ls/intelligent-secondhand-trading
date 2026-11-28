<template>
  <main class="feedback-page">
    <header class="market-heading">
      <h1>意见反馈</h1>
      <el-button @click="$router.push('/front/userFeedback')">我的反馈</el-button>
    </header>
    <section class="surface">
      <el-form :model="form" ref="form" :rules="rules" label-position="top"
        ><el-form-item label="主题" prop="title"
          ><el-input v-model="form.title" maxlength="100" placeholder="简要说明遇到的问题" /></el-form-item
        ><el-form-item label="问题描述" prop="content"
          ><el-input
            v-model="form.content"
            type="textarea"
            :rows="6"
            maxlength="2000"
            show-word-limit
            placeholder="说明操作步骤、实际情况和期望结果"
        /></el-form-item>
        <div class="feedback-contacts">
          <el-form-item label="联系电话" prop="phone"
            ><el-input v-model="form.phone" maxlength="20" /></el-form-item
          ><el-form-item label="邮箱" prop="email"
            ><el-input v-model="form.email" maxlength="100"
          /></el-form-item>
        </div>
        <el-button type="primary" :loading="saving" @click="save">提交反馈</el-button></el-form
      >
    </section>
  </main>
</template>
<script>
export default {
  data: () => ({
    form: { title: '', content: '', phone: '', email: '' },
    saving: false,
    rules: {
      title: [{ required: true, message: '请填写主题', trigger: 'blur' }],
      content: [{ required: true, message: '请填写问题描述', trigger: 'blur' }],
      phone: [{ required: true, message: '请填写联系电话', trigger: 'blur' }],
      email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
    },
  }),
  methods: {
    save() {
      if (this.saving) return
      this.$refs.form.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          const r = await this.$request.post('/feedback/add', this.form)
          if (r.code !== '200') throw new Error(r.msg)
          this.$message.success('反馈已提交')
          this.$router.push('/front/userFeedback')
        } catch (e) {
          this.$message.error(e.message || '提交失败，请重试')
        } finally {
          this.saving = false
        }
      })
    },
  },
}
</script>
<style scoped>
.feedback-page > .surface {
  max-width: 900px;
}
.feedback-contacts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
}
@media (max-width: 600px) {
  .feedback-contacts {
    grid-template-columns: 1fr;
    gap: 0;
  }
}
</style>
