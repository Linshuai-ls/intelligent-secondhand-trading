<template>
  <section class="comments" v-loading="loading">
    <header>
      <h2>
        留言 <span>{{ commentCount }}</span>
      </h2>
    </header>
    <div v-if="user.role === 'USER'" class="comment-compose">
      <el-input
        v-model="content"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        placeholder="写下你的问题或看法"
      />
      <div><el-button type="primary" :loading="sending" @click="addComment()">发表留言</el-button></div>
    </div>
    <el-result v-if="error" icon="warning" title="留言加载失败" :sub-title="error"
      ><el-button slot="extra" @click="loadComment">重试</el-button></el-result
    ><el-empty v-else-if="!commentList.length && !loading" description="还没有留言" :image-size="70" />
    <article v-for="item in commentList" :key="item.id" class="comment-thread">
      <div class="comment-row">
        <UserAvatar :src="item.avatar" :name="item.userName" :size="36" />
        <div class="comment-copy">
          <span class="comment-author">{{ item.userName }}</span>
          <p>{{ item.content }}</p>
          <div class="comment-meta">
            <time>{{ item.time }}</time
            ><el-button v-if="user.role === 'USER'" type="text" @click="replyTo(item)">回复</el-button
            ><el-button v-if="canDelete(item)" type="text" :disabled="deleting" @click="delComment(item.id)"
              >删除</el-button
            >
          </div>
          <div v-if="replyTarget === item.id" class="reply-form">
            <el-input v-model="replyText" type="textarea" :rows="2" maxlength="500" placeholder="填写回复" />
            <div>
              <el-button type="text" @click="replyTarget = null">取消</el-button
              ><el-button type="primary" :loading="sending" @click="addComment(item)">发送回复</el-button>
            </div>
          </div>
        </div>
      </div>
      <div class="comment-children">
        <div v-for="sub in item.children" :key="sub.id" class="comment-row">
          <UserAvatar :src="sub.avatar" :name="sub.userName" :size="30" />
          <div class="comment-copy">
            <span class="comment-author"
              >{{ sub.userName
              }}<small v-if="sub.parentUserName && sub.parentUserName !== item.userName">
                回复 {{ sub.parentUserName }}</small
              ></span
            >
            <p>{{ sub.content }}</p>
            <div class="comment-meta">
              <time>{{ sub.time }}</time
              ><el-button v-if="user.role === 'USER'" type="text" @click="replyTo(sub)">回复</el-button
              ><el-button v-if="canDelete(sub)" type="text" :disabled="deleting" @click="delComment(sub.id)"
                >删除</el-button
              >
            </div>
            <div v-if="replyTarget === sub.id" class="reply-form">
              <el-input
                v-model="replyText"
                type="textarea"
                :rows="2"
                maxlength="500"
                placeholder="填写回复"
              />
              <div>
                <el-button type="text" @click="replyTarget = null">取消</el-button
                ><el-button type="primary" :loading="sending" @click="addComment(sub)">发送回复</el-button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </article>
    <div v-if="total > 5" class="market-pagination">
      <el-pagination
        background
        small
        :current-page="pageNum"
        :page-size="5"
        :total="total"
        :pager-count="5"
        layout="prev,pager,next"
        @current-change="handleCurrentChange"
      />
    </div>
  </section>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import UserAvatar from '@/components/market/UserAvatar'
export default {
  components: { UserAvatar },
  props: ['fid', 'module'],
  data: () => ({
    user: getSession(frontScope()),
    commentCount: 0,
    commentList: [],
    content: '',
    replyText: '',
    replyTarget: null,
    pageNum: 1,
    total: 0,
    loading: false,
    sending: false,
    deleting: false,
    error: '',
  }),
  created() {
    this.loadComment()
  },
  methods: {
    canDelete(item) {
      return this.user.role === 'ADMIN' || item.userId === this.user.id
    },
    replyTo(item) {
      this.replyTarget = this.replyTarget === item.id ? null : item.id
      this.replyText = ''
    },
    async loadComment() {
      this.loading = true
      this.error = ''
      try {
        const [tree, count] = await Promise.all([
          this.$request.get('/comment/selectTree/' + this.fid + '/' + this.module, {
            params: { pageNum: this.pageNum, pageSize: 5 },
          }),
          this.$request.get('/comment/selectCount/' + this.fid + '/' + this.module),
        ])
        if (tree.code !== '200' || count.code !== '200') throw new Error(tree.msg || count.msg)
        this.commentList = tree.data.list || []
        this.total = tree.data.total
        this.commentCount = count.data
        if (!this.commentList.length && this.pageNum > 1) {
          this.pageNum--
          await this.loadComment()
        }
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
    async addComment(parent) {
      if (this.sending) return
      const text = (parent ? this.replyText : this.content).trim()
      if (!text) {
        this.$message.warning('请填写留言内容')
        return
      }
      this.sending = true
      try {
        const r = await this.$request.post('/comment/add', {
          fid: this.fid,
          module: this.module,
          content: text,
          ...(parent ? { pid: parent.id } : {}),
        })
        if (r.code !== '200') throw new Error(r.msg)
        if (parent) {
          this.replyTarget = null
          this.replyText = ''
        } else {
          this.content = ''
          this.pageNum = 1
        }
        this.$message.success('留言已发布')
        await this.loadComment()
      } catch (e) {
        this.$message.error(e.message || '发表失败，请重试')
      } finally {
        this.sending = false
      }
    },
    async delComment(id) {
      try {
        await this.$confirm('删除这条留言及其回复？', '删除留言', { type: 'warning' })
      } catch (_) {
        return
      }
      this.deleting = true
      try {
        const r = await this.$request.delete('/comment/deleteDeep/' + id)
        if (r.code !== '200') throw new Error(r.msg)
        await this.loadComment()
        this.$message.success('留言已删除')
      } catch (e) {
        this.$message.error(e.message || '删除失败')
      } finally {
        this.deleting = false
      }
    },
    handleCurrentChange(page) {
      this.pageNum = page
      this.loadComment()
    },
  },
}
</script>
<style scoped>
.comments header {
  margin-bottom: 20px;
}
.comments h2 {
  font-size: 18px;
  font-weight: 600;
}
.comments h2 span {
  color: #97a1ae;
  font-size: 13px;
  margin-left: 6px;
  font-weight: 400;
}
.comment-compose {
  margin-bottom: 28px;
}
.comment-compose > div:last-child,
.reply-form > div:last-child {
  text-align: right;
  margin-top: 10px;
}
.comment-thread {
  border-top: 1px solid #edf0f4;
  padding: 20px 0 0;
}
.comment-row {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}
.comment-copy {
  flex: 1;
  min-width: 0;
}
.comment-author {
  font-size: 13px;
  color: #63728a;
}
.comment-author small {
  color: #9aa3af;
}
.comment-copy > p {
  margin: 9px 0;
  line-height: 1.85;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.comment-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}
.comment-meta time {
  font-size: 11px;
  color: #9aa3af;
}
.comment-meta .el-button {
  padding: 0;
  font-size: 12px;
  margin: 0;
}
.comment-children {
  padding-left: 46px;
}
.reply-form {
  margin-top: 16px;
}
@media (max-width: 600px) {
  .comment-row {
    gap: 10px;
  }
  .comment-children {
    padding-left: 24px;
  }
  .comment-meta {
    gap: 10px;
  }
}
</style>
