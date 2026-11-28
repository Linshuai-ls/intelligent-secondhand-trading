<template>
  <div class="wanted-page">
    <h1>求购</h1>
    <div class="wanted-search">
      <el-input
        v-model="title"
        placeholder="请输入标题关键字查询"
        class="wanted-input"
        @keyup.enter.native="load(1)"
        clearable
      ></el-input>
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>
    <div v-for="item in tableData" :key="item.id" class="card wanted-card">
      <UserAvatar :src="item.avatar" :size="50" />
      <div class="wanted-content">
        <div style="margin-bottom: 5px">
          <strong style="margin-right: 5px">{{ item.title }}</strong>
          <el-tag type="danger" v-if="item.solved === '未解决'">未解决</el-tag>
          <el-tag type="success" v-if="item.solved === '已解决'">已解决</el-tag>
        </div>
        <div style="color: #888">
          <span style="margin-right: 20px">{{ item.userName }}</span> <span>{{ item.time }}</span>
        </div>

        <div v-if="item.img" class="wanted-image">
          <el-image
            :preview-src-list="[item.img]"
            :src="item.img"
            alt=""
            style="width: 160px; height: 120px"
            fit="contain"
          ></el-image>
        </div>
        <div v-html="item.content" class="wanted-description"></div>
        <div style="margin-bottom: 15px">
          <el-button plain size="small" @click="handleCommentShow(item)">{{
            item.showComment ? '收起留言' : '查看留言'
          }}</el-button>
        </div>
        <div v-if="item.showComment">
          <Comment :fid="item.id" module="help" />
        </div>
      </div>
    </div>

    <el-empty v-if="!tableData.length" description="暂无相关求购" />
    <div style="margin: 15px auto" v-if="total > 0">
      <el-pagination
        background
        @current-change="handleCurrentChange"
        :current-page="pageNum"
        :page-sizes="[5, 10, 20]"
        :page-size="pageSize"
        layout="total, prev, pager, next"
        :total="total"
      >
      </el-pagination>
    </div>
  </div>
</template>

<script>
import UserAvatar from '@/components/market/UserAvatar'
import Comment from '@/components/Comment'
export default {
  name: 'Help',
  components: { UserAvatar, Comment },
  data() {
    return {
      tableData: [], // 所有的数据
      pageNum: 1, // 当前的页码
      pageSize: 5, // 每页显示的个数
      total: 0,
      title: '',
    }
  },
  created() {
    this.load(1)
  },
  methods: {
    handleCommentShow(help) {
      this.$set(help, 'showComment', !help.showComment)
    },
    load(pageNum) {
      // 分页查询
      if (pageNum) this.pageNum = pageNum
      this.$request
        .get('/help/selectFrontPage', {
          params: {
            pageNum: this.pageNum,
            pageSize: this.pageSize,
            title: this.title,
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
    handleCurrentChange(pageNum) {
      this.load(pageNum)
    },
  },
}
</script>

<style scoped>
.wanted-page {
  padding: 28px 0;
}
h1 {
  margin: 0 0 24px;
  font-size: 26px;
}
.wanted-search {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}
.wanted-input {
  max-width: 420px;
}
.wanted-card {
  display: flex;
  gap: 16px;
  margin-bottom: 16px;
  padding: 24px;
}
.wanted-content {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.wanted-image {
  float: right;
  margin: 16px 0 16px 20px;
}
.wanted-description {
  line-height: 1.9;
  margin: 16px 0;
  min-height: 100px;
}
.wanted-content /deep/ .el-textarea {
  max-width: 100%;
}
@media (max-width: 600px) {
  .wanted-card {
    padding: 16px;
    gap: 10px;
  }
  .wanted-card > .user-avatar {
    display: none;
  }
  .wanted-image {
    float: none;
    margin: 12px 0;
  }
  .wanted-description {
    min-height: 0;
  }
  .wanted-content /deep/ .el-button {
    margin-left: 0;
  }
}
</style>
