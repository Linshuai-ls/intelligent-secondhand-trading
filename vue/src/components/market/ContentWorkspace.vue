<template>
  <main class="my-content">
    <header class="market-heading">
      <h1>{{ title }}</h1>
      <el-button type="primary" @click="kind === 'feedback' ? $router.push('/front/feedback') : edit()">{{
        kind === 'posts' ? '发布帖子' : kind === 'help' ? '发布求购' : '提交反馈'
      }}</el-button>
    </header>
    <form class="surface content-search" @submit.prevent="load(1)">
      <el-input v-model="keyword" clearable placeholder="标题关键词" /><el-button
        type="primary"
        native-type="submit"
        >查询</el-button
      ><el-button
        @click="
          keyword = ''
          load(1)
        "
        >重置</el-button
      >
    </form>
    <section v-loading="loading">
      <el-result v-if="error" title="内容加载失败" :sub-title="error" icon="warning"
        ><el-button slot="extra" @click="load()">重试</el-button></el-result
      >
      <article v-for="row in rows" :key="row.id" class="surface own-content-card">
        <div class="own-content-heading">
          <h2>{{ row.title }}</h2>
          <el-tag
            :type="
              kind === 'feedback'
                ? row.reply
                  ? 'success'
                  : 'warning'
                : row.status === '通过'
                ? 'success'
                : row.status === '拒绝'
                ? 'danger'
                : 'warning'
            "
            >{{
              kind === 'feedback'
                ? row.reply
                  ? '已回复'
                  : '待回复'
                : row.status === '拒绝'
                ? '已驳回'
                : row.status
            }}</el-tag
          >
        </div>
        <div class="own-content-preview">
          <el-image v-if="row.img" :src="row.img" fit="contain" :preview-src-list="[row.img]" />
          <p>{{ plain(row.descr || row.content) }}</p>
        </div>
        <div v-if="kind === 'feedback' && row.reply" class="feedback-reply">
          <span>平台回复</span>
          <p>{{ row.reply }}</p>
        </div>
        <footer>
          <span class="muted"
            >{{ row.time || row.createtime
            }}<span v-if="kind === 'help'"> · {{ row.solved || '未解决' }}</span></span
          >
          <div>
            <ReviewHistory v-if="kind !== 'feedback'" :kind="kind" :id="row.id" /><el-button
              v-if="kind === 'posts' && row.status === '通过'"
              type="text"
              @click="$router.push('/front/postsDetail?id=' + row.id)"
              >查看帖子</el-button
            ><el-button v-if="kind !== 'feedback'" type="text" @click="edit(row)">编辑</el-button
            ><el-button type="text" :disabled="deleting" @click="remove(row)">删除</el-button>
          </div>
        </footer>
      </article>
      <el-empty v-if="!loading && !error && !rows.length" description="暂无相关内容" />
      <div v-if="total" class="market-pagination">
        <el-pagination
          background
          :page-size="6"
          :current-page="pageNum"
          :total="total"
          :pager-count="5"
          layout="prev,pager,next"
          @current-change="load"
        />
      </div>
    </section>
    <el-dialog
      :title="(form.id ? '编辑' : '发布') + (kind === 'posts' ? '帖子' : '求购')"
      :visible.sync="visible"
      width="760px"
      :close-on-click-modal="false"
      destroy-on-close
      ><el-form label-position="top"
        ><el-form-item label="标题" required><el-input v-model="form.title" maxlength="100" /></el-form-item
        ><el-form-item v-if="kind === 'posts'" label="圈子" required
          ><el-select v-model="form.circle" placeholder="选择圈子"
            ><el-option v-for="c in circles" :key="c.id" :value="c.name" /></el-select></el-form-item
        ><el-form-item v-if="kind === 'posts'" label="简介"
          ><el-input v-model="form.descr" type="textarea" maxlength="200" /></el-form-item
        ><el-form-item label="图片"
          ><el-upload
            :action="$baseUrl + '/files/upload'"
            :headers="{ token: user.token }"
            :show-file-list="false"
            :before-upload="beforeUpload"
            :on-success="uploaded"
            ><el-image
              v-if="form.img"
              :src="form.img"
              fit="contain"
              style="width: 140px; height: 100px"
            /><el-button v-else>上传图片</el-button></el-upload
          ></el-form-item
        ><el-form-item label="内容" required
          ><ContentEditor
            v-if="visible && kind === 'posts'"
            :key="editorKey"
            v-model="form.content" /><el-input
            v-else
            v-model="form.content"
            type="textarea"
            :rows="5"
            maxlength="200"
            show-word-limit
            placeholder="说明预算、用途和商品要求" /></el-form-item
        ><el-form-item v-if="kind === 'help'" label="求购进展"
          ><el-radio-group v-model="form.solved"
            ><el-radio label="未解决">继续寻找</el-radio
            ><el-radio label="已解决">已找到</el-radio></el-radio-group
          ></el-form-item
        ></el-form
      >
      <div slot="footer">
        <el-button @click="visible = false">取消</el-button
        ><el-button type="primary" :loading="saving" @click="save">{{
          form.id ? '保存修改' : '提交审核'
        }}</el-button>
      </div></el-dialog
    >
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import ReviewHistory from '@/components/market/ReviewHistory'
import ContentEditor from '@/components/market/ContentEditor'
export default {
  components: { ReviewHistory, ContentEditor },
  props: ['kind'],
  data: () => ({
    rows: [],
    keyword: '',
    pageNum: 1,
    total: 0,
    loading: false,
    error: '',
    visible: false,
    saving: false,
    deleting: false,
    form: {},
    circles: [],
    editorKey: 0,
    user: getSession(frontScope()),
  }),
  computed: {
    title() {
      return { posts: '我的帖子', help: '我的求购', feedback: '我的反馈' }[this.kind]
    },
  },
  created() {
    this.load(1)
    if (this.$route.query.publish === '1' && this.kind !== 'feedback') this.edit()
    if (this.kind === 'posts')
      this.$request.get('/circles/selectAll').then((r) => {
        if (r.code === '200') this.circles = r.data || []
      })
  },
  methods: {
    plain(html) {
      const div = document.createElement('div')
      div.innerHTML = html || ''
      return div.textContent || ''
    },
    edit(row) {
      this.form = row
        ? {
            id: row.id,
            title: row.title,
            content: this.kind === 'help' ? this.plain(row.content) : row.content,
            descr: row.descr,
            circle: row.circle,
            img: row.img,
            solved: row.solved || '未解决',
          }
        : { title: '', content: '', descr: '', circle: '', img: '', solved: '未解决' }
      this.editorKey++
      this.visible = true
    },
    async load(page = this.pageNum) {
      this.pageNum = page
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/' + this.kind + '/selectPage', {
          params: { pageNum: page, pageSize: 6, title: this.keyword || undefined },
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.rows = r.data.list
        this.total = r.data.total
        if (!this.rows.length && page > 1) await this.load(page - 1)
      } catch (e) {
        this.error = e.message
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
    uploaded(r) {
      if (r.code === '200') this.$set(this.form, 'img', r.data)
      else this.$message.error(r.msg || '上传失败')
    },
    async save() {
      if (this.saving) return
      if (!this.form.title.trim() || !this.plain(this.form.content).trim()) {
        this.$message.warning('请填写标题和内容')
        return
      }
      if (this.kind === 'posts' && !this.form.circle) {
        this.$message.warning('请选择圈子')
        return
      }
      const data = { ...this.form }
      if (this.kind === 'help') {
        const div = document.createElement('div')
        div.textContent = data.content
        data.content = div.innerHTML
        if (data.content.length > 255) {
          this.$message.warning('求购描述过长，请适当缩短')
          return
        }
      } else if (data.content.length > 20000) {
        this.$message.warning('正文过长，请适当缩短')
        return
      }
      this.saving = true
      try {
        const r = await this.$request({
          url: '/' + this.kind + '/' + (data.id ? 'update' : 'add'),
          method: data.id ? 'PUT' : 'POST',
          data,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.visible = false
        this.$message.success('已提交，审核后展示')
        await this.load()
      } catch (e) {
        this.$message.error(e.message || '提交失败')
      } finally {
        this.saving = false
      }
    },
    async remove(row) {
      try {
        await this.$confirm('确认删除“' + row.title + '”？', '删除确认', { type: 'warning' })
      } catch (_) {
        return
      }
      this.deleting = true
      try {
        const r = await this.$request.delete('/' + this.kind + '/delete/' + row.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('已删除')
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
.content-search {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}
.content-search .el-input {
  max-width: 400px;
}
.own-content-card {
  margin-bottom: 16px;
}
.own-content-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}
.own-content-heading h2 {
  font-size: 17px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.own-content-preview {
  display: flex;
  gap: 20px;
  margin: 20px 0;
  line-height: 1.8;
  color: #6e7a8c;
}
.own-content-preview .el-image {
  width: 100px;
  height: 85px;
  flex-shrink: 0;
}
.own-content-preview p {
  overflow-wrap: anywhere;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
}
.own-content-card footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  border-top: 1px solid #edf0f5;
  padding-top: 12px;
}
.own-content-card footer > div {
  display: flex;
  gap: 14px;
  align-items: center;
}
.feedback-reply {
  background: #f4f7fb;
  padding: 16px;
  margin-bottom: 20px;
  line-height: 1.8;
}
.feedback-reply > span {
  color: #8792a1;
  font-size: 12px;
}
.feedback-reply p {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.my-content /deep/ .el-select {
  width: 100%;
}
@media (max-width: 600px) {
  .content-search .el-input {
    max-width: none;
  }
  .own-content-preview {
    gap: 12px;
  }
  .own-content-preview .el-image {
    width: 75px;
    height: 75px;
  }
}
</style>
