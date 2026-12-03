<template>
  <main class="profile-page">
    <header v-if="!admin" class="market-heading">
      <h1>个人中心</h1>
      <el-button
        @click="
          password = { password: '', newPassword: '', confirmPassword: '' }
          dialogVisible = true
        "
        >修改密码</el-button
      >
    </header>
    <div class="profile-layout">
      <aside class="surface profile-sidebar">
        <UserAvatar :src="user.avatar" :name="user.name" :size="80" />
        <h2>{{ user.name || user.username }}</h2>
        <p>{{ user.username }}</p>
        <nav>
          <router-link v-for="link in links" :key="link.path" :to="link.path"
            ><i :class="link.icon" />{{ link.title }}<i class="el-icon-arrow-right"
          /></router-link>
        </nav>
      </aside>
      <section class="surface" v-loading="loading">
        <div class="profile-section-heading">
          <h2>{{ admin ? '管理员资料' : '个人资料' }}</h2>
          <el-button v-if="admin" @click="$router.push('/password')">修改密码</el-button>
        </div>
        <el-form label-position="top" ref="profile" :model="user" :rules="rules" class="profile-form"
          ><el-form-item label="头像"
            ><el-upload
              :action="$baseUrl + '/files/upload'"
              :headers="{ token: user.token }"
              :show-file-list="false"
              :on-success="avatarSuccess"
              :before-upload="beforeUpload"
              ><UserAvatar :src="user.avatar" :name="user.name" :size="70" /><el-button type="text"
                >更换头像</el-button
              ></el-upload
            ></el-form-item
          ><el-form-item label="登录账号"><el-input :value="user.username" disabled /></el-form-item
          ><el-form-item label="姓名" prop="name"
            ><el-input v-model="user.name" maxlength="50" /></el-form-item
          ><el-form-item label="电话" prop="phone"
            ><el-input v-model="user.phone" maxlength="20" placeholder="填写联系电话" /></el-form-item
          ><el-form-item label="邮箱" prop="email"
            ><el-input v-model="user.email" maxlength="100" placeholder="填写邮箱" /></el-form-item
          ><el-button type="primary" :loading="saving" @click="update">保存资料</el-button></el-form
        >
      </section>
    </div>
    <el-dialog title="修改密码" :visible.sync="dialogVisible" width="480px" :close-on-click-modal="false"
      ><el-form label-position="top"
        ><el-form-item label="原密码"><el-input v-model="password.password" show-password /></el-form-item
        ><el-form-item label="新密码"
          ><el-input
            v-model="password.newPassword"
            show-password
            maxlength="128"
            placeholder="至少8位" /></el-form-item
        ><el-form-item label="确认新密码"
          ><el-input v-model="password.confirmPassword" show-password maxlength="128" /></el-form-item
      ></el-form>
      <div slot="footer">
        <el-button @click="dialogVisible = false">取消</el-button
        ><el-button type="primary" :loading="changing" @click="changePassword">确认修改</el-button>
      </div></el-dialog
    >
  </main>
</template>
<script>
import { getSession, clearSession, setSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import UserAvatar from '@/components/market/UserAvatar'
export default {
  components: { UserAvatar },
  props: { admin: { type: Boolean, default: false } },
  data: () => ({
    user: getSession(frontScope()),
    loading: false,
    saving: false,
    changing: false,
    dialogVisible: false,
    password: { password: '', newPassword: '', confirmPassword: '' },
    rules: {
      name: [{ required: true, message: '请填写姓名', trigger: 'blur' }],
      email: [{ type: 'email', message: '请填写正确的邮箱', trigger: 'blur' }],
    },
    links: [
      { path: '/front/goods', title: '我的商品', icon: 'el-icon-goods' },
      { path: '/front/orders', title: '我的订单', icon: 'el-icon-tickets' },
      { path: '/front/collect', title: '我的收藏', icon: 'el-icon-star-off' },
      { path: '/front/address', title: '收货地址', icon: 'el-icon-location-outline' },
      { path: '/front/userPosts', title: '我的帖子', icon: 'el-icon-document' },
      { path: '/front/userHelp', title: '我的求购', icon: 'el-icon-search' },
      { path: '/front/userFeedback', title: '我的反馈', icon: 'el-icon-chat-line-square' },
    ],
  }),
  created() {
    if (this.admin)
      this.links = [
        { path: '/home', title: '工作台', icon: 'el-icon-data-board' },
        { path: '/goods', title: '商品审核', icon: 'el-icon-goods' },
        { path: '/feedback', title: '用户反馈', icon: 'el-icon-chat-line-square' },
        { path: '/operationLogs', title: '操作日志', icon: 'el-icon-document' },
      ]
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      try {
        const r = await this.$request.get((this.admin ? '/admin' : '/user') + '/selectById/' + this.user.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.user = { ...this.user, ...r.data, token: this.user.token }
        delete this.user.password
        delete this.user.newPassword
        delete this.user.confirmPassword
      } catch (e) {
        this.$message.error(e.message || '资料加载失败')
      } finally {
        this.loading = false
      }
    },
    beforeUpload(file) {
      if (!file.type.startsWith('image/') || file.size > 5 * 1024 * 1024) {
        this.$message.warning('请选择5MB以内的图片')
        return false
      }
      return true
    },
    avatarSuccess(r) {
      if (r.code === '200') this.$set(this.user, 'avatar', r.data)
      else this.$message.error(r.msg || '上传失败')
    },
    update() {
      if (this.saving) return
      this.$refs.profile.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          const { id, name, phone, email, avatar } = this.user
          const r = await this.$request.put((this.admin ? '/admin' : '/user') + '/update', {
            id,
            name: name.trim(),
            phone,
            email,
            avatar,
          })
          if (r.code !== '200') throw new Error(r.msg)
          delete this.user.password
          delete this.user.newPassword
          delete this.user.confirmPassword
          setSession(frontScope(), this.user)
          this.$emit('update:user')
          this.$message.success('资料已保存')
        } catch (e) {
          this.$message.error(e.message || '保存失败')
        } finally {
          this.saving = false
        }
      })
    },
    async changePassword() {
      if (this.changing) return
      const p = this.password
      if (!p.password || p.newPassword.length < 8) {
        this.$message.warning('请填写原密码，新密码至少8位')
        return
      }
      if (p.newPassword !== p.confirmPassword) {
        this.$message.warning('两次新密码不一致')
        return
      }
      this.changing = true
      try {
        const r = await this.$request.put('/updatePassword', {
          username: this.user.username,
          role: this.user.role,
          password: p.password,
          newPassword: p.newPassword,
        })
        if (r.code !== '200') throw new Error(r.msg)
        clearSession(frontScope())
        this.$message.success('密码已修改，请重新登录')
        this.$router.push('/login')
      } catch (e) {
        this.$message.error(e.message || '修改失败')
      } finally {
        this.changing = false
      }
    },
  },
}
</script>
<style scoped>
.profile-section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.profile-page .surface {
  background: white;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 20px;
}
.profile-layout {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 24px;
}
.profile-sidebar {
  text-align: center;
  align-self: start;
}
.profile-sidebar > .user-avatar {
  margin: 0 auto;
}
.profile-sidebar h2 {
  margin: 16px 0 8px;
  font-size: 18px;
}
.profile-sidebar > p {
  color: #8a95a4;
  font-size: 12px;
}
.profile-sidebar nav {
  text-align: left;
  border-top: 1px solid #e8ecf2;
  margin-top: 24px;
  padding-top: 12px;
}
.profile-sidebar nav a {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 0;
  color: #526079;
}
.profile-sidebar nav a i:last-child {
  margin-left: auto;
  font-size: 12px;
}
.profile-form {
  max-width: 600px;
  margin-top: 28px;
}
.profile-page h2 {
  font-size: 17px;
}
.profile-form .el-upload {
  display: flex;
  align-items: center;
  gap: 16px;
}
@media (max-width: 760px) {
  .profile-layout {
    grid-template-columns: 1fr;
  }
  .profile-sidebar nav {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0 20px;
  }
}
</style>
