<template>
  <div>
    <div style="height: calc(100vh - 80px); overflow: hidden; display: flex; align-items: center; justify-content: center">
      <div style="font-size: 40px">403 无访问权限
        <a v-if="user.role==='USER'" href="#" @click="navTo('/front/home')">返回首页</a>
        <a v-else  href="#" @click="navTo('/home')">返回首页</a>
      </div>
    </div>

  </div>
</template>

<script>
import { ADMIN_SESSION, getSession } from '@/utils/session'
export default {
  name: "403",
  data() {
    return {
      user: getSession(ADMIN_SESSION),
    }
  },
  created() {

  },
  methods: {
    navTo(url) {
      location.href = url
    },
  }
}
</script>

<style scoped>
a {
  color: blue;
}

a:hover {
  color: red;
}
</style>