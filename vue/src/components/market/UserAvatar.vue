<template>
  <img
    class="user-avatar"
    :src="failed || !src ? fallback : src"
    :alt="name ? name + '的头像' : '用户头像'"
    :style="{ width: size + 'px', height: size + 'px' }"
    @error="failed = true"
  />
</template>
<script>
import fallback from '@/assets/imgs/default-avatar.svg'
export default {
  props: { src: String, name: String, size: { type: Number, default: 40 } },
  data: () => ({ failed: false, fallback }),
  watch: {
    src() {
      this.failed = false
    },
  },
}
</script>
<style scoped>
.user-avatar {
  display: block;
  object-fit: cover;
  border-radius: 50%;
  flex-shrink: 0;
  background: #edf1f7;
}
</style>
