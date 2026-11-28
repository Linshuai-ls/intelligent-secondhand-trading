<template>
  <div class="community-page">
    <h1>社区</h1>
    <nav class="circle-list" aria-label="社区分类">
      <button
        type="button"
        class="circle"
        :class="{ 'circle-active': circle === '全部' }"
        @click="loadCircle('全部')"
      >
        全部
      </button>
      <button
        type="button"
        class="circle"
        :class="{ 'circle-active': circle === item.name }"
        v-for="item in circles"
        :key="item.id"
        @click="loadCircle(item.name)"
      >
        {{ item.name }}
      </button>
    </nav>
    <router-link
      :to="'/front/postsDetail?id=' + item.id"
      v-for="item in tableData"
      :key="item.id"
      class="card post-card"
    >
      <div class="post-copy">
        <div class="post-circle">{{ item.circle }}</div>
        <h2>{{ item.title }}</h2>
        <p>{{ item.descr }}</p>
        <div class="post-meta">
          <span>{{ item.userName }}</span
          ><span>{{ item.time }}</span
          ><span>{{ item.readCount || 0 }} 次浏览</span>
        </div>
      </div>
      <img v-if="item.img" :src="item.img" alt="帖子配图" class="post-cover" />
    </router-link>
    <el-empty v-if="!tableData.length" description="暂无相关帖子" />
    <div style="margin: 20px 0" v-if="total > 0">
      <el-pagination
        background
        @current-change="handleCurrentChange"
        :current-page="pageNum"
        :page-size="pageSize"
        layout="total, prev, pager, next"
        :total="total"
      />
    </div>
  </div>
</template>

<script>
export default {
  name: 'Posts',
  data() {
    return {
      circles: [],
      posts: [],
      circle: '全部',
      tableData: [],
      total: 0,
      pageNum: 1,
      pageSize: 4,
    }
  },
  created() {
    this.loadCircles()
    this.load(1)
  },
  methods: {
    loadCircle(circle) {
      // 分页查询
      this.circle = circle
      this.load(1)
    },
    load(pageNum) {
      // 分页查询
      if (pageNum) this.pageNum = pageNum
      this.$request
        .get('/posts/selectFrontPage', {
          params: {
            pageNum: this.pageNum,
            pageSize: this.pageSize,
            circle: this.circle === '全部' ? null : this.circle,
          },
        })
        .then((res) => {
          if (res.code === '200') {
            this.tableData = res.data?.list
            this.total = res.data?.total
          } else {
            this.$message.error(res.msg)
          }
        })
    },
    loadCircles() {
      this.$request.get('/circles/selectAll').then((res) => {
        this.circles = res.data || []
      })
    },
    handleCurrentChange(pageNum) {
      this.load(pageNum)
    },
  },
}
</script>

<style scoped>
.community-page {
  padding: 28px 0;
}
h1 {
  margin: 0 0 24px;
  font-size: 26px;
}
.circle-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 20px;
}
.circle {
  border: 1px solid #dce1e9;
  border-radius: 5px;
  background: white;
  padding: 9px 18px;
  color: #515b6b;
  cursor: pointer;
  font: inherit;
}
.circle:hover,
.circle-active {
  color: #2458a9;
  border-color: #a2bce2;
  background: #edf3fc;
}
.post-card {
  display: flex;
  gap: 24px;
  padding: 24px;
  margin-bottom: 16px;
  color: inherit;
  text-decoration: none;
}
.post-card:hover h2 {
  color: #2458a9;
}
.post-copy {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.post-circle {
  font-size: 12px;
  color: #657b98;
}
h2 {
  font-size: 19px;
  margin: 8px 0 12px;
  line-height: 1.5;
}
.post-copy p {
  color: #68717e;
  line-height: 1.7;
  margin: 0 0 16px;
}
.post-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  font-size: 12px;
  color: #85909e;
}
.post-cover {
  width: 128px;
  height: 112px;
  object-fit: contain;
  background: #f6f7f9;
  border-radius: 5px;
  align-self: center;
}
@media (max-width: 600px) {
  .post-card {
    padding: 16px;
    gap: 12px;
  }
  .post-cover {
    width: 72px;
    height: 80px;
  }
  h2 {
    font-size: 17px;
  }
  .post-copy p {
    font-size: 13px;
  }
  .circle {
    padding: 8px 12px;
  }
}
</style>
