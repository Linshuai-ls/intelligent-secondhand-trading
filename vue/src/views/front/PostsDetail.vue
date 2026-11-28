<template>
  <main class="article-page" v-loading="loading">
    <el-button type="text" icon="el-icon-back" @click="$router.push('/front/posts')">返回社区</el-button
    ><el-result v-if="error" icon="warning" title="暂时无法查看帖子" :sub-title="error"
      ><el-button slot="extra" @click="load">重试</el-button></el-result
    ><template v-else-if="posts.id"
      ><article class="surface article-body">
        <div class="article-circle">{{ posts.circle }}</div>
        <h1>{{ posts.title }}</h1>
        <div class="article-meta">
          <UserAvatar :src="posts.avatar" :name="posts.userName" :size="32" /><span>{{ posts.userName }}</span
          ><span>{{ posts.time }}</span
          ><span>{{ posts.readCount || 0 }} 次浏览</span>
        </div>
        <el-image
          v-if="posts.img"
          :src="posts.img"
          fit="contain"
          class="article-cover"
          :preview-src-list="[posts.img]"
        />
        <div class="article-content" v-html="posts.content" />
      </article>
      <section class="surface article-comments"><Comment :fid="id" module="posts" /></section
    ></template>
  </main>
</template>
<script>
import Comment from '@/components/Comment'
import UserAvatar from '@/components/market/UserAvatar'
export default {
  components: { Comment, UserAvatar },
  data: () => ({ id: null, posts: {}, loading: false, error: '', counted: false }),
  created() {
    this.id = this.$route.query.id
    this.load()
  },
  methods: {
    async load() {
      this.loading = true
      this.error = ''
      try {
        const r = await this.$request.get('/posts/selectById/' + this.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.posts = r.data
        if (!this.counted) {
          const count = await this.$request.put('/posts/updateCount/' + this.id)
          if (count.code === '200') {
            this.counted = true
            this.posts.readCount = Number(this.posts.readCount || 0) + 1
          }
        }
      } catch (e) {
        this.error = e.message || '请稍后重试'
      } finally {
        this.loading = false
      }
    },
  },
}
</script>
<style scoped>
.article-page {
  max-width: 960px !important;
}
.article-body {
  margin: 12px 0 20px;
  padding: 32px;
}
.article-circle {
  font-size: 12px;
  color: #6882a6;
  margin-bottom: 12px;
}
.article-body h1 {
  line-height: 1.6;
}
.article-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  color: #8590a0;
  font-size: 12px;
  margin: 24px 0;
}
.article-cover {
  width: 100%;
  height: 220px;
  background: #f8f9fb;
  margin-bottom: 20px;
}
.article-content {
  font-size: 15px;
  line-height: 2;
  overflow-wrap: anywhere;
}
.article-content /deep/ p {
  margin: 14px 0;
}
.article-content /deep/ img {
  max-width: 100%;
  height: auto;
}
.article-comments {
  margin-bottom: 24px;
}
@media (max-width: 600px) {
  .article-body {
    padding: 20px;
  }
  .article-body h1 {
    font-size: 22px;
  }
  .article-cover {
    height: 180px;
  }
}
</style>
