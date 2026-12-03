<template>
  <main class="chat-page">
    <header class="market-heading">
      <h1>消息</h1>
      <div>
        <el-button
          @click="
            loadChatGroup()
            activeChatUserId && loadChatList(activeChatUserId)
          "
          icon="el-icon-refresh"
          >刷新</el-button
        ><el-button @click="$router.push('/front/supplements')">信息询问与答复</el-button>
      </div>
    </header>
    <el-alert v-if="chatError" :title="chatError" type="error" :closable="false" />
    <div class="chat-layout">
      <aside class="surface chat-conversations">
        <h2>最近联系</h2>
        <el-empty v-if="!chatGroupList.length" description="暂无会话" :image-size="60" />
        <div class="conversation-list">
          <div
            v-for="item in chatGroupList"
            :key="item.id"
            class="chat-group"
            :class="{ 'chat-group-active': item.chatUserId === activeChatUserId }"
            role="button"
            tabindex="0"
            @click="loadChatList(item.chatUserId)"
            @keydown.enter="loadChatList(item.chatUserId)"
          >
            <UserAvatar :src="item.chatUserAvatar" :name="item.chatUserName" :size="40" /><el-badge
              :value="item.chatNum"
              :hidden="!item.chatNum || item.chatUserId === activeChatUserId"
              ><span>{{ item.chatUserName }}</span></el-badge
            ><button class="close-conversation" aria-label="移除会话" @click.stop="closeGroup(item.id)">
              <i class="el-icon-close" />
            </button>
          </div>
        </div>
      </aside>
      <section class="surface chat-panel">
        <header class="chat-panel-heading">
          <h2>{{ activePeer.chatUserName || '选择联系人' }}</h2>
          <small>{{ connection }}</small
          ><el-button v-if="connection === '连接已断开'" type="text" @click="init">重新连接</el-button>
        </header>
        <router-link
          v-if="contextGoods && activeChatUserId === contextGoods.userId"
          class="chat-context"
          :to="'/front/goodsDetail?id=' + contextGoods.id"
          >咨询商品：{{ contextGoods.name }} <i class="el-icon-arrow-right"
        /></router-link>
        <div class="chat-text" ref="messages">
          <el-empty v-if="!activeChatUserId" description="从左侧选择联系人" :image-size="80" />
          <p v-else-if="!chatList.length" class="chat-empty">还没有消息，打个招呼吧</p>
          <div
            v-for="item in chatList"
            :key="item.id"
            class="message-row"
            :class="{ 'message-mine': item.userId === user.id }"
          >
            <UserAvatar :src="item.userAvatar" :name="item.userName" :size="36" />
            <div class="message-copy">
              <small>{{ item.userName }}</small>
              <div class="message-bubble">{{ item.text }}</div>
            </div>
          </div>
        </div>
        <div class="chat-compose">
          <el-input
            v-model="form.text"
            type="textarea"
            :rows="3"
            maxlength="2000"
            show-word-limit
            placeholder="输入消息，Ctrl+Enter 发送"
            :disabled="!activeChatUserId"
            @keydown.ctrl.enter.native.prevent="send"
          />
          <div>
            <el-button
              type="primary"
              :disabled="!activeChatUserId || !form.text || !form.text.trim()"
              :loading="sending"
              @click="send"
              >发送</el-button
            >
          </div>
        </div>
      </section>
    </div>
  </main>
</template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import UserAvatar from '@/components/market/UserAvatar'
let socket

export default {
  name: 'Chat',
  components: { UserAvatar },
  data() {
    return {
      user: getSession(frontScope()),
      chatGroupList: [],
      activeChatUserId: 0,
      sending: false,
      connection: '连接中',
      chatError: '',
      contextGoods: null,
      form: {},
      chatList: [],
    }
  },
  computed: {
    activePeer() {
      return this.chatGroupList.find((g) => g.chatUserId === this.activeChatUserId) || {}
    },
  },
  created() {
    this.init()
    this.loadChatGroup()
    if (this.$route.query.goodsId)
      this.$request.get('/goods/selectById/' + this.$route.query.goodsId).then((r) => {
        if (r.code === '200') this.contextGoods = r.data
      })
  },
  beforeDestroy() {
    if (socket) {
      socket.close()
      socket = null
    }
  },
  methods: {
    closeGroup(id) {
      const group = this.chatGroupList.find((item) => item.id === id)
      this.$request.delete('/chatGroup/delete/' + id).then((res) => {
        if (res.code !== '200') {
          this.$message.error(res.msg)
          return
        }
        if (group && this.activeChatUserId === group.chatUserId) {
          this.activeChatUserId = 0
          this.chatList = []
          this.form = {}
        }
        this.loadChatGroup()
      })
    },
    send() {
      if (this.sending) return
      if (!this.activeChatUserId) {
        this.$message.warning('请选择聊天对象')
        return
      }
      if (!this.form.text || !this.form.text.trim()) {
        this.$message.warning('请输入消息内容')
        return
      }
      const chatUserId = this.activeChatUserId
      const text = this.form.text
      this.sending = true
      this.$request
        .post('/chatInfo/add', { chatUserId, text })
        .then((res) => {
          if (res.code !== '200') {
            this.$message.error(res.msg)
            return
          }
          if (this.activeChatUserId === chatUserId) {
            if (this.form.text === text) this.form = {}
            this.loadChatList(chatUserId)
          }
          this.loadChatGroup()
          if (socket && socket.readyState === WebSocket.OPEN) {
            socket.send('聊天消息')
          }
        })
        .catch(() => {
          this.$message.error('发送失败，请重试')
        })
        .finally(() => {
          this.sending = false
        })
    },
    loadChatList(chatUserId) {
      if (!chatUserId) return
      if (this.activeChatUserId !== chatUserId) this.form = {}
      this.activeChatUserId = chatUserId

      // 更新消息读取状态
      this.$request.put('/chatInfo/updateRead/' + chatUserId).then((res) => {
        if (res.code === '200') {
          this.loadChatGroup()
        } else {
          this.$message.error(res.msg)
        }
      })
      this.$request.get('/chatInfo/selectUserChat/' + chatUserId).then((res) => {
        if (this.activeChatUserId !== chatUserId) return
        if (res.code !== '200') {
          this.$message.error(res.msg)
          return
        }
        this.chatList = res.data || []
        this.$nextTick(() => {
          const list = this.$refs.messages
          if (list) list.scrollTop = list.scrollHeight
        })
      })
    },
    loadChatGroup() {
      this.$request
        .get('/chatGroup/selectUserGroup')
        .then((res) => {
          if (res.code === '200') {
            this.chatError = ''
            this.chatGroupList = res.data || []
            if (!this.activeChatUserId && this.chatGroupList.length) {
              const wanted = Number(this.$route.query.userId)
              const group = this.chatGroupList.find((g) => g.chatUserId === wanted) || this.chatGroupList[0]
              this.loadChatList(group.chatUserId)
            }
          } else {
            this.chatError = res.msg
          }
        })
        .catch(() => {
          this.chatError = '消息加载失败，请刷新重试'
        })
    },
    init() {
      let _this = this
      if (typeof WebSocket == 'undefined') {
        console.log('您的浏览器不支持WebSocket')
      } else {
        console.log('您的浏览器支持WebSocket')
        const base = new URL(this.$baseUrl || window.location.origin, window.location.origin)
        let socketUrl =
          (base.protocol === 'https:' ? 'wss://' : 'ws://') +
          base.host +
          '/chatServer/' +
          this.user.id +
          '?token=' +
          encodeURIComponent(this.user.token)
        if (socket != null) {
          socket.close()
          socket = null
        }
        // 开启一个websocket服务
        socket = new WebSocket(socketUrl)
        //打开事件
        socket.onopen = function () {
          _this.connection = '已连接'
        }
        //  浏览器端收消息，获得从服务端数据库里的最新的聊天消息
        socket.onmessage = function (msg) {
          _this.loadChatGroup()
          if (_this.activeChatUserId) _this.loadChatList(_this.activeChatUserId)
        }
        //关闭事件
        socket.onclose = function () {
          _this.connection = '连接已断开'
        }
        //发生了错误事件
        socket.onerror = function () {
          _this.connection = '连接已断开'
        }
      }
    },
  },
}
</script>

<style scoped>
.chat-layout {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 20px;
  height: calc(100dvh - 260px);
  min-height: 440px;
  max-height: 780px;
}
.chat-conversations {
  padding: 0;
  overflow: auto;
}
.chat-conversations h2 {
  padding: 20px;
  font-size: 14px;
  color: #8490a1;
}
.chat-group {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  cursor: pointer;
  border-bottom: 1px solid #edf0f4;
  position: relative;
}
.chat-group-active {
  background: #edf3fc;
}
.chat-group .el-badge {
  min-width: 0;
}
.chat-group span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 115px;
  display: block;
}
.close-conversation {
  margin-left: auto;
  background: none;
  border: 0;
  color: #a0a8b4;
  cursor: pointer;
}
.chat-panel {
  padding: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-width: 0;
  min-height: 0;
}
.chat-panel-heading {
  padding: 18px 22px;
  display: flex;
  gap: 14px;
  align-items: center;
  border-bottom: 1px solid #e7ebf1;
  flex-shrink: 0;
}
.chat-panel-heading h2 {
  font-size: 16px;
}
.chat-panel-heading small {
  font-size: 11px;
  color: #8b97a7;
  margin-left: auto;
}
.chat-text {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  padding: 24px;
  overscroll-behavior: contain;
}
.chat-compose {
  padding: 16px 20px;
  border-top: 1px solid #e7ebf1;
  flex-shrink: 0;
}
.chat-compose > div:last-child {
  text-align: right;
  margin-top: 12px;
}
.message-row {
  display: flex;
  gap: 12px;
  margin-bottom: 24px;
  align-items: flex-start;
}
.message-copy {
  max-width: 75%;
  min-width: 0;
}
.message-copy small {
  display: block;
  font-size: 11px;
  color: #8e99a8;
  margin-bottom: 7px;
}
.message-bubble {
  background: #f2f4f7;
  padding: 12px 16px;
  line-height: 1.8;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  border-radius: 5px;
}
.message-mine {
  flex-direction: row-reverse;
}
.message-mine small {
  text-align: right;
}
.message-mine .message-bubble {
  background: #eaf1fc;
}
.chat-empty {
  text-align: center;
  color: #99a1ad;
  margin: 30px 0;
}
.chat-context {
  display: block;
  padding: 10px 22px;
  background: #fafbfd;
  color: #687b98;
  font-size: 12px;
  flex-shrink: 0;
  overflow-wrap: anywhere;
}
@media (max-width: 760px) {
  .chat-layout {
    grid-template-columns: 1fr;
    height: auto;
    max-height: none;
    gap: 12px;
  }
  .chat-conversations h2 {
    display: none;
  }
  .conversation-list {
    display: flex;
    overflow-x: auto;
  }
  .chat-group {
    min-width: 190px;
    border: 0;
  }
  .chat-panel {
    height: 580px;
  }
  .chat-text {
    padding: 16px;
  }
  .chat-compose {
    padding: 14px;
  }
  .chat-panel-heading {
    padding: 16px;
  }
  .chat-page .market-heading > div {
    display: flex;
    flex-wrap: wrap;
    justify-content: flex-end;
    gap: 6px;
  }
  .chat-page .market-heading .el-button {
    margin-left: 0;
  }
}
</style>
