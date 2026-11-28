<template>
  <el-input
    :id="inputId"
    :value="value"
    :type="visible ? 'text' : 'password'"
    :label="label"
    :placeholder="placeholder"
    :autocomplete="autocomplete"
    :disabled="disabled"
    class="auth-password"
    prefix-icon="el-icon-lock"
    @input="$emit('input', $event)"
  >
    <el-button
      slot="suffix"
      type="text"
      native-type="button"
      :aria-label="visible ? '隐藏' + label : '显示' + label"
      :title="visible ? '隐藏' + label : '显示' + label"
      :aria-pressed="String(visible)"
      :disabled="disabled"
      @click="visible = !visible"
      ><i class="el-icon-view" :style="{ opacity: visible ? 1 : 0.65 }" aria-hidden="true"
    /></el-button>
  </el-input>
</template>
<script>
export default {
  props: {
    value: { type: String, default: '' },
    inputId: String,
    label: { type: String, default: '密码' },
    placeholder: { type: String, default: '输入密码' },
    autocomplete: { type: String, default: 'current-password' },
    disabled: Boolean,
  },
  data: () => ({ visible: false }),
}
</script>
<style scoped>
.auth-password /deep/ .el-input__inner {
  padding-right: 45px;
}
.auth-password /deep/ .el-input__suffix {
  right: 4px;
}
.auth-password .el-button {
  width: 36px;
  height: 42px;
  padding: 0;
  margin: 0;
  color: #728d73;
  font-size: 16px;
}
</style>
