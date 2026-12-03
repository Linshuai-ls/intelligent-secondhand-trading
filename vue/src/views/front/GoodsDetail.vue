<template>
  <main class="detail-page" v-loading="loading">
    <div class="detail-back">
      <el-button type="text" icon="el-icon-back" @click="$router.push('/front/home')">继续逛逛</el-button>
    </div>
    <el-result v-if="loadError" icon="warning" title="暂时无法查看商品" :sub-title="loadError"
      ><el-button slot="extra" @click="load">重新加载</el-button></el-result
    >
    <template v-else-if="goods.id"
      ><section class="detail-overview">
        <div class="detail-gallery">
          <el-image :src="goods.img" fit="contain" :preview-src-list="goods.img ? [goods.img] : []"
            ><div slot="error" class="detail-image-error">
              <i class="el-icon-picture-outline" /><span>暂无图片</span>
            </div></el-image
          >
        </div>
        <div class="detail-summary">
          <div class="detail-category">
            {{ goods.category }} <span v-if="goods.saleStatus !== '上架'"> · {{ goods.saleStatus }}</span>
          </div>
          <h1>{{ goods.name }}</h1>
          <p class="detail-stats">{{ goods.readCount || 0 }} 次浏览 · {{ goods.collectCount || 0 }} 人收藏</p>
          <div class="detail-price">¥{{ Number(goods.price).toFixed(2) }}</div>
          <div class="seller-line">
            <UserAvatar :size="36" :name="goods.userName" />
            <div>
              {{ goods.userName }}<small>{{ goods.address || '未填写发货地' }}</small>
            </div>
            <el-button
              v-if="user.role === 'USER' && goods.userId !== user.id"
              icon="el-icon-chat-dot-round"
              aria-label="联系卖家"
              @click="chat(goods.userId)"
              >联系卖家</el-button
            >
          </div>
          <p class="detail-date">发布于 {{ goods.date }}</p>
          <div v-if="user.role !== 'ADMIN'" class="buy-actions">
            <el-button type="primary" :disabled="!canBuy" @click="handleBuy">{{
              goods.userId === user.id ? '我的商品' : canBuy ? '立即下单' : '暂不可购买'
            }}</el-button
            ><el-button
              :disabled="!!actionPending"
              :loading="actionPending === 'collect'"
              :aria-label="goods.userCollect ? '已收藏' : '收藏'"
              :icon="goods.userCollect ? 'el-icon-star-on' : 'el-icon-star-off'"
              @click="addCollect"
              >{{ goods.userCollect ? '已收藏' : '收藏' }}</el-button
            ><el-button
              type="text"
              :disabled="!!actionPending"
              :loading="actionPending === 'likes'"
              :aria-label="goods.userLikes ? '已点赞' : '点赞'"
              :icon="goods.userLikes ? 'el-icon-thumb' : 'el-icon-thumb'"
              @click="addLikes"
              >{{ goods.userLikes ? '已点赞' : '点赞' }}</el-button
            >
          </div>
        </div>
      </section>
      <section class="surface detail-information">
        <el-tabs v-model="current"
          ><el-tab-pane label="商品详情" name="商品详情"
            ><GoodsFacts :goods-id="id" :category="goods.category" />
            <div class="rich-description" v-html="goods.content" /></el-tab-pane
          ><el-tab-pane label="商品评论" name="商品评论"><Comment :fid="id" module="goods" /></el-tab-pane
        ></el-tabs></section
    ></template>
    <el-dialog
      title="选择收货地址"
      :visible.sync="fromVisible"
      width="min(560px,94vw)"
      :close-on-click-modal="false"
      destroy-on-close
      ><el-radio-group v-model="form.addressId" class="address-options"
        ><el-radio v-for="item in addressList" :key="item.id" :label="item.id"
          ><strong>{{ item.name }} · {{ item.phone }}</strong
          ><span>{{ item.address }}</span></el-radio
        ></el-radio-group
      >
      <div class="address-actions">
        <router-link to="/front/address" target="_blank">新增地址</router-link
        ><el-button type="text" @click="loadAddress">刷新地址</el-button>
      </div>
      <span slot="footer"
        ><el-button @click="fromVisible = false">取消</el-button
        ><el-button type="primary" :loading="submitting" @click="addOrder">确认下单</el-button></span
      ></el-dialog
    >
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import UserAvatar from '@/components/market/UserAvatar'
import Comment from '@/components/Comment'
import GoodsFacts from '@/components/GoodsFacts'
export default {
  name: 'GoodsDetail',
  components: { UserAvatar, Comment, GoodsFacts },
  data() {
    return {
      user: getSession(frontScope()),
      id: this.$route.query.id,
      fromVisible: false,
      form: {},
      addressList: [],
      submitting: false,
      actionPending: '',
      loading: true,
      loadError: '',
      goods: {},
      current: '商品详情',
    }
  },
  created() {
    this.$request
      .put('/goods/updateReadCount/' + this.id)
      .then((res) => {
        this.load()
      })
      .catch(() => this.load())
    this.loadAddress()
  },
  computed: {
    canBuy() {
      return (
        this.user.role === 'USER' &&
        this.goods.status === '通过' &&
        this.goods.saleStatus === '上架' &&
        this.goods.userId !== this.user.id
      )
    },
  },
  methods: {
    chat(userId) {
      this.$request.post('/chatGroup/add', { chatUserId: userId, userId: this.user.id }).then((res) => {
        if (res.code === '200') {
          this.$router.push({ path: '/front/chat', query: { userId, goodsId: this.id } })
        } else {
          this.$message.error(res.msg)
        }
      })
    },
    async addOrder() {
      if (this.submitting) return
      if (!this.form.addressId) {
        this.$message.warning('选择收货地址')
        return
      }
      this.submitting = true
      try {
        const r = await this.$request.post('/orders/add', {
          goodsId: this.id,
          addressId: this.form.addressId,
        })
        if (r.code !== '200') throw new Error(r.msg)
        this.$message.success('下单成功')
        this.$router.push('/front/orders')
      } catch (e) {
        this.$message.error(e.message || '下单失败')
      } finally {
        this.submitting = false
      }
    },
    loadAddress() {
      this.$request
        .get('/address/selectAll')
        .then((res) => {
          this.addressList = res.data || []
          const selected = this.addressList.find((a) => a.isDefault === 1)
          if (!this.form.addressId && selected) this.$set(this.form, 'addressId', selected.id)
        })
        .catch(() => this.$message.error('地址加载失败'))
    },
    handleBuy() {
      this.form = {}
      this.loadAddress()
      this.fromVisible = true
    },
    addCollect() {
      this.toggleReaction('collect')
    },
    addLikes() {
      this.toggleReaction('likes')
    },
    async toggleReaction(kind) {
      if (this.actionPending) return
      this.actionPending = kind
      try {
        const r = await this.$request.post('/' + kind + '/add', { fid: this.goods.id, module: 'goods' })
        if (r.code !== '200') throw new Error(r.msg)
        await this.load()
        this.$message.success(
          kind === 'collect'
            ? this.goods.userCollect
              ? '已收藏'
              : '已取消收藏'
            : this.goods.userLikes
            ? '已点赞'
            : '已取消点赞'
        )
      } catch (e) {
        this.$message.error(e.message || '操作失败，请重试')
      } finally {
        this.actionPending = ''
      }
    },
    changeItem(current) {
      this.current = current
    },
    async load() {
      this.loading = true
      this.loadError = ''
      try {
        const r = await this.$request.get('/goods/selectById/' + this.id)
        if (r.code !== '200') throw new Error(r.msg)
        this.goods = r.data
      } catch (e) {
        this.loadError = e.message || '商品加载失败'
      } finally {
        this.loading = false
      }
    },
  },
}
</script>

<style scoped>
.detail-back {
  margin-bottom: 16px;
}
.detail-overview {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  overflow: hidden;
}
.detail-gallery {
  background: #f0f3ef;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}
.detail-gallery > .el-image {
  width: 100%;
  height: 460px;
}
.detail-image-error {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  color: #9bafa1;
}
.detail-image-error i {
  font-size: 40px;
}
.detail-summary {
  padding: 40px;
  min-width: 0;
}
.detail-category {
  font-size: 12px;
  color: #7b8b7b;
  margin-bottom: 14px;
}
.detail-summary h1 {
  font-size: 28px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.detail-stats,
.detail-date {
  font-size: 12px;
  color: #8b978b;
  margin: 14px 0;
}
.detail-price {
  font-size: 38px;
  font-weight: 700;
  color: #af553b;
  margin: 26px 0 30px;
}
.seller-line {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 20px 0;
  border-top: 1px solid #edf1eb;
  border-bottom: 1px solid #edf1eb;
  font-size: 14px;
}
.seller-line > div {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.seller-line small {
  display: block;
  margin-top: 6px;
  font-size: 12px;
  color: #829080;
}
.seller-line .el-avatar {
  background: #e5eee0;
  color: #5c7c50;
  flex-shrink: 0;
}
.buy-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 28px;
}
.buy-actions .el-button {
  margin: 0;
}
.buy-actions > .el-button--primary {
  min-width: 150px;
}
.detail-information {
  margin-top: 24px;
}
.rich-description {
  font-size: 14px;
  line-height: 1.9;
  color: #52634f;
  overflow-wrap: anywhere;
}
.rich-description /deep/ img {
  max-width: 100%;
  height: auto;
}
.address-options {
  display: grid;
  gap: 12px;
  width: 100%;
}
.address-options .el-radio {
  white-space: normal;
  margin: 0;
  padding: 16px;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  display: flex;
}
.address-options /deep/ .el-radio__label {
  white-space: normal;
  line-height: 1.8;
}
.address-options strong {
  display: block;
  font-weight: 500;
}
.address-options span {
  font-size: 13px;
}
.address-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 16px;
}
.address-actions a {
  font-size: 13px;
  color: #2459a9;
}
@media (max-width: 850px) {
  .detail-summary {
    padding: 28px;
  }
  .detail-gallery > .el-image {
    height: 380px;
  }
  .detail-summary h1 {
    font-size: 24px;
  }
}
@media (max-width: 650px) {
  .detail-overview {
    grid-template-columns: 1fr;
  }
  .detail-gallery {
    padding: 16px;
  }
  .detail-gallery > .el-image {
    height: 300px;
  }
  .detail-summary {
    padding: 22px;
  }
  .detail-price {
    font-size: 32px;
    margin: 20px 0;
  }
  .buy-actions > .el-button--primary {
    flex: 1;
  }
  .detail-information {
    margin-top: 16px;
  }
}
</style>
