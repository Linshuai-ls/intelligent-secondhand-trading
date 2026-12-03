<template><div class="content-editor" ref="root" /></template>
<script>
import { getSession } from '@/utils/session'
import { frontScope } from '@/utils/frontSession'
import E from 'wangeditor'
export default {
  props: ['value'],
  mounted() {
    const editor = new E(this.$refs.root)
    editor.config.height = 250
    editor.config.zIndex = 50
    editor.config.menus = [
      'head',
      'bold',
      'italic',
      'underline',
      'list',
      'justify',
      'quote',
      'link',
      'image',
      'undo',
      'redo',
    ]
    editor.config.uploadImgServer = this.$baseUrl + '/files/editor/upload'
    editor.config.uploadFileName = 'file'
    editor.config.uploadImgHeaders = { token: getSession(frontScope()).token }
    editor.config.uploadImgMaxSize = 5 * 1024 * 1024
    editor.config.onchange = (html) => this.$emit('input', html)
    editor.create()
    editor.txt.html(this.value || '')
    this.editor = editor
  },
  beforeDestroy() {
    if (this.editor) this.editor.destroy()
  },
}
</script>
<style scoped>
.content-editor {
  min-width: 0;
}
.content-editor /deep/ .w-e-toolbar {
  flex-wrap: wrap;
}
.content-editor /deep/ .w-e-text-container {
  max-height: 35vh;
}
</style>
