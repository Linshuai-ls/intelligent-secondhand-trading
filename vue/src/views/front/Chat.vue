<template>
  <div style="width: 60%; margin: 10px auto">
    <div style="margin-bottom: 12px">
      <el-button size="small" @click="$router.push('/front/supplements')">信息询问与答复</el-button>
    </div>

    <div style="display: flex; grid-gap: 20px; flex-wrap: wrap">
      <!-- 聊天组开始 -->
      <div class="chat-card" style="width: 200px; min-height: 600px">
        <div
          v-if="chatGroupList.length > 0"
          @click="loadChatList(item.chatUserId)"
          v-for="item in chatGroupList"
          :key="item.id"
        >
          <div
            style="position: relative"
            v-if="item.userId === user.id"
            class="chat-group"
            :class="{ 'chat-group-active': item.chatUserId === activeChatUserId }"
          >
            <UserAvatar :src="item.chatUserAvatar" :name="item.chatUserName" :size="44" />
            <el-badge
              :value="item.chatNum"
              :max="99"
              v-if="item.chatNum > 0 && item.chatUserId !== activeChatUserId"
            >
              <span style="color: #333">{{ item.chatUserName }}</span>
            </el-badge>
            <span v-else style="color: #333">{{ item.chatUserName }}</span>

            <i
              class="el-icon-close"
              style="position: absolute; top: 10px; right: 10px"
              @click.stop="closeGroup(item.id)"
            ></i>
          </div>
        </div>
        <div v-if="chatGroupList.length === 0" style="color: #666; padding: 20px 0; text-align: center">
          暂无聊天
        </div>
      </div>
      <!-- 聊天组结束 -->

      <!-- 聊天消息开始 -->
      <div class="chat-card" style="flex: 1; height: 600px">
        <div class="chat-text" style="height: 400px; border-bottom: 1px solid #ddd; overflow-y: auto">
          <div v-for="item in chatList" :key="item.id" style="margin-bottom: 20px">
            <!-- 左边的聊天消息开始 -->
            <!-- item.chatUserId === user.id 表示对方在跟当前登录的人聊天 user表示对方  显示对方的名称和头像        -->
            <div v-if="item.chatUserId === user.id" style="display: flex; grid-gap: 10px">
              <UserAvatar :src="item.userAvatar" :name="item.userName" :size="40" />
              <div style="max-width: 75%; width: fit-content; overflow-wrap: anywhere">
                <div style="color: #666; margin-bottom: 5px">{{ item.userName }}</div>
                <div
                  style="background-color: #e9f1e6; padding: 10px; border-radius: 5px"
                  v-text="item.text"
                ></div>
              </div>
            </div>
            <!-- 左边的聊天消息结束 -->

            <!-- 右边的聊天消息开始 -->
            <div v-if="item.userId === user.id" style="display: flex; justify-content: right; grid-gap: 10px">
              <div style="max-width: 75%; width: fit-content; overflow-wrap: anywhere">
                <div style="color: #666; margin-bottom: 5px; text-align: right">{{ item.userName }}</div>
                <div
                  style="background-color: #a3eecb; padding: 10px; border-radius: 5px"
                  v-text="item.text"
                ></div>
              </div>
              <UserAvatar :src="item.userAvatar" :name="item.userName" :size="40" />
            </div>
            <!-- 右边的聊天消息结束 -->
          </div>
          <div style="height: 0">
            <a id="chat-text-end" name="1" href="#1" style="outline: none">&nbsp</a>
          </div>
        </div>
        <!-- 聊天消息结束 -->

        <!-- 聊天输入框开始 -->
        <div style="height: 200px">
          <textarea
            v-model="form.text"
            style="
              height: 160px;
              width: 100%;
              padding: 20px;
              border: none;
              border-bottom: 1px solid #ddd;
              outline: none;
            "
          ></textarea>
          <div style="text-align: right; padding-right: 10px">
            <el-button type="primary" size="mini" :loading="sending" @click="send">发送</el-button>
          </div>
        </div>
        <!-- 聊天输入框结束 -->
      </div>
    </div>
  </div>
</template>

<script>
import UserAvatar from '@/components/market/UserAvatar'
let socket

export default {
  name: 'Chat',
  components: { UserAvatar },
  data() {
    return {
      user: JSON.parse(localStorage.getItem('xm-user') || '{}'),
      chatGroupList: [],
      activeChatUserId: 0,
      sending: false,
      form: {},
      chatList: [],
    }
  },
  created() {
    this.init()
    this.loadChatGroup()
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
          const end = document.getElementById('chat-text-end')
          if (end) end.scrollIntoView({ block: 'nearest' })
        })
      })
    },
    loadChatGroup() {
      this.$request.get('/chatGroup/selectUserGroup').then((res) => {
        if (res.code === '200') {
          this.chatGroupList = res.data || []
        } else {
          this.$message.error(res.msg)
        }
      })
    },
    init() {
      let _this = this
      if (typeof WebSocket == 'undefined') {
        console.log('您的浏览器不支持WebSocket')
      } else {
        console.log('您的浏览器支持WebSocket')
        const base = new URL(this.$baseUrl || window.location.origin)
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
          console.log('websocket已打开')
        }
        //  浏览器端收消息，获得从服务端数据库里的最新的聊天消息
        socket.onmessage = function (msg) {
          _this.loadChatGroup()
          if (_this.activeChatUserId) _this.loadChatList(_this.activeChatUserId)
        }
        //关闭事件
        socket.onclose = function () {
          console.log('websocket已关闭')
        }
        //发生了错误事件
        socket.onerror = function () {
          console.log('websocket发生了错误')
        }
      }
    },
  },
}
</script>

<style scoped>
.chat-card {
  background-color: #fff;
  border-radius: 5px;
  box-shadow: 0 2px 5px 0 rgba(0, 0, 0, 0.1);
}
.chat-group {
  padding: 10px;
  cursor: pointer;
  display: flex;
  align-items: center;
  grid-gap: 10px;
  border-bottom: 1px solid #ddd;
}
.chat-group-active {
  background-color: #e9f1e6;
}
.chat-text {
  padding: 20px;
}
.chat-text::-webkit-scrollbar {
  width: 10px;
}
.chat-text::-webkit-scrollbar-thumb {
  border-radius: 8px;
  background-color: #e9f1e6;
}
/deep/.el-badge__content.is-fixed {
  right: 2px;
}
@media (max-width: 600px) {
  .chat-group {
    padding: 12px;
  }
  .chat-card:first-child {
    width: 100% !important;
    min-height: 0 !important;
    max-height: 160px;
    overflow-y: auto;
  }
  .chat-card:last-child {
    flex-basis: 100% !important;
    min-width: 0;
  }
  .chat-text {
    padding: 14px;
  }
}
</style>
