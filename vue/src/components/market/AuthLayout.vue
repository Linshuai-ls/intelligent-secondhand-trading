<template>
  <div class="auth-page">
    <header class="auth-header">
      <router-link class="auth-brand" to="/front/home"
        ><span class="auth-brand-mark"><i class="el-icon-goods" aria-hidden="true" /></span
        >智能二手交易</router-link
      >
    </header>
    <main class="auth-main">
      <section class="auth-visual" aria-label="二手好物插画">
        <h2>给闲置一个新去处</h2>
        <img :src="illustration" alt="相机、耳机、书籍与包裹组成的二手商品插画" class="auth-illustration" />
      </section>
      <section class="auth-card" :aria-labelledby="titleId">
        <h1 :id="titleId">{{ title }}</h1>
        <slot />
      </section>
    </main>
  </div>
</template>
<script>
import illustration from '@/assets/imgs/auth-market.svg'
export default {
  data: () => ({ illustration }),
  props: { title: { type: String, required: true } },
  computed: {
    titleId() {
      return 'auth-title-' + this._uid
    },
  },
}
</script>
<style scoped>
.auth-page {
  min-height: 100vh;
  background: radial-gradient(ellipse at 50% 36%, #eaf1e5 0, #f5f7f4 65%);
  color: #243e34;
  font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif;
  display: flex;
  flex-direction: column;
}
.auth-header {
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 28px 32px;
}
.auth-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #274c35;
  font-size: 20px;
  font-weight: 700;
}
.auth-brand-mark {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  background: #2d7153;
  color: #fff;
  border-radius: 12px;
  font-size: 24px;
}
.auth-card {
  width: 420px;
  max-width: 100%;
  padding: 36px;
  background: #fff;
  border: 1px solid #dfe8dd;
  border-radius: 20px;
  box-shadow: 0 16px 50px #294b3310;
}
.auth-card h1 {
  font-size: 26px;
  font-weight: 650;
  margin: 0 0 30px;
  line-height: 1.4;
}
.auth-page /deep/ .el-form-item {
  margin-bottom: 24px;
}
.auth-page /deep/ .el-form-item__label {
  line-height: 1.5;
  color: #526a57;
  padding: 0 0 9px;
  font-size: 13px;
}
.auth-page /deep/ .el-input__inner {
  height: 44px;
  line-height: 44px;
  border-radius: 9px;
  border-color: #dce4da;
  color: #304b36;
  background: #fff;
}
.auth-page /deep/ .el-input__inner:focus {
  border-color: #2d7153;
}
.auth-page /deep/ .el-input__prefix {
  color: #8da18c;
}
.auth-page /deep/ .el-input__icon {
  line-height: 44px;
}
.auth-page /deep/ .auth-submit {
  height: 44px;
  width: 100%;
  margin-top: 6px;
  border-radius: 9px;
  background: #2d7153;
  border-color: #2d7153;
  font-size: 15px;
}
.auth-page /deep/ .auth-submit:hover {
  background: #245b42;
  border-color: #245b42;
}
.auth-page /deep/ .auth-submit.is-disabled {
  background: #a5bcaa;
  border-color: #a5bcaa;
}
.auth-page /deep/ .auth-switch {
  text-align: center;
  margin: 24px 0 0;
  font-size: 13px;
  color: #82917e;
}
.auth-page /deep/ .auth-switch a {
  color: #2d7153;
  margin-left: 8px;
}
.auth-page /deep/ .auth-error {
  margin-bottom: 22px;
  border-radius: 9px;
  line-height: 1.6;
}
.auth-page /deep/ .el-radio-button__orig-radio:checked + .el-radio-button__inner {
  background: #2d7153;
  border-color: #2d7153;
  box-shadow: -1px 0 0 0 #2d7153;
}
.auth-page /deep/ .el-radio-button__inner:hover {
  color: #2d7153;
}
.auth-page /deep/ .el-radio-button__orig-radio:checked + .el-radio-button__inner:hover {
  color: #fff;
}
.auth-page /deep/ .auth-role {
  display: flex;
  width: 100%;
}
.auth-page /deep/ .auth-role .el-radio-button {
  flex: 1;
}
.auth-page /deep/ .auth-role .el-radio-button__inner {
  display: block;
  padding: 12px 16px;
}
.auth-page /deep/ .auth-role .el-radio-button:first-child .el-radio-button__inner {
  border-radius: 8px 0 0 8px;
}
.auth-page /deep/ .auth-role .el-radio-button:last-child .el-radio-button__inner {
  border-radius: 0 8px 8px 0;
}
.auth-page /deep/ a:focus-visible,
.auth-page /deep/ button:focus-visible {
  outline: 2px solid #2d7153;
  outline-offset: 3px;
}
@media (max-width: 600px) {
  .auth-header {
    padding: 20px;
  }
  .auth-brand {
    font-size: 18px;
  }
  .auth-main {
    align-items: flex-start;
    padding: 30px 16px 44px;
  }
  .auth-card {
    padding: 28px 24px;
    border-radius: 16px;
  }
  .auth-card h1 {
    font-size: 24px;
    margin-bottom: 26px;
  }
}
@media (max-height: 720px) {
  .auth-main {
    align-items: flex-start;
    padding-top: 12px;
    padding-bottom: 32px;
  }
}

.auth-main {
  display: grid;
  flex: 1;
  grid-template-columns: minmax(0, 1fr) 420px;
  gap: 64px;
  width: 100%;
  max-width: 1160px;
  margin: 0 auto;
  padding: 24px 32px 76px;
  align-items: center;
}
.auth-visual {
  min-width: 0;
  width: 100%;
}
.auth-visual h2 {
  font-size: 32px;
  letter-spacing: -0.5px;
  margin: 0 0 8px 32px;
  line-height: 1.5;
  color: #31583c;
  font-weight: 600;
}
.auth-illustration {
  display: block;
  width: 100%;
  height: auto;
  max-height: 460px;
  object-fit: contain;
}
@media (max-width: 900px) {
  .auth-main {
    grid-template-columns: minmax(0, 1fr);
    align-content: start;
    gap: 18px;
    justify-items: center;
    padding: 12px 24px 44px;
  }
  .auth-visual {
    max-width: 420px;
  }
  .auth-visual h2 {
    display: none;
  }
  .auth-illustration {
    height: 190px;
  }
  .auth-card {
    width: 100%;
    max-width: 420px;
    min-width: 0;
  }
}
@media (max-width: 600px) {
  .auth-main {
    padding: 8px 16px 32px;
    gap: 16px;
  }
  .auth-illustration {
    height: 150px;
  }
}
@media (max-width: 360px) {
  .auth-illustration {
    height: 120px;
  }
}
</style>
