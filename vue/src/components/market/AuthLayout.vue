<template>
  <div class="auth-page">
    <header class="auth-header">
      <router-link class="auth-brand" to="/front/home"
        ><span class="auth-brand-mark"><i class="el-icon-goods" aria-hidden="true" /></span
        >智能二手交易</router-link
      >
    </header>
    <main class="auth-main">
      <section class="auth-visual" aria-label="闲置物品">
        <img :src="illustration" alt="桌面上的电脑、耳机与相机" class="auth-illustration" />
        <div class="auth-visual-caption">
          <span>智能二手交易</span>
          <h2>买卖闲置，按需选购</h2>
          <router-link to="/front/home">先逛逛商品 <i class="el-icon-arrow-right" /></router-link>
        </div>
      </section>
      <section class="auth-card" :aria-labelledby="titleId">
        <h1 :id="titleId">{{ title }}</h1>
        <slot />
      </section>
    </main>
  </div>
</template>
<script>
import illustration from '@/assets/imgs/bg1.jpg'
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
  background: #f5f6f8;
  color: #22262e;
  font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif;
  display: flex;
  flex-direction: column;
}
.auth-header {
  background: #fff;
  width: 100%;
  padding: 24px max(24px, calc((100vw - 1120px) / 2));
  border-bottom: 1px solid #e5e7eb;
}
.auth-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #22262e;
  font-size: 20px;
  font-weight: 700;
  white-space: nowrap;
}
.auth-brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  background: #2459a9;
  color: #fff;
  border-radius: 5px;
  font-size: 22px;
}
.auth-main {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 400px;
  gap: 0;
  width: calc(100% - 64px);
  max-width: 1060px;
  margin: auto;
  padding: 40px 0;
  align-items: stretch;
  flex: 0 0 auto;
}
.auth-visual {
  min-width: 0;
  position: relative;
  overflow: hidden;
  background: #1b2737;
  border-radius: 8px 0 0 8px;
}
.auth-illustration {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 560px;
  object-fit: cover;
  object-position: 45% center;
  filter: brightness(0.78);
}
.auth-visual-caption {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 64px 36px 36px;
  background: linear-gradient(transparent, #122033e6);
  color: #fff;
}
.auth-visual-caption > span {
  font-size: 13px;
  color: #d2dce7;
}
.auth-visual h2 {
  font-size: 28px;
  font-weight: 500;
  line-height: 1.5;
  margin: 12px 0 20px;
}
.auth-visual a {
  font-size: 13px;
  color: #fff;
  border-bottom: 1px solid #ffffff80;
  padding-bottom: 5px;
}
.auth-card {
  min-width: 0;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-left: 0;
  border-radius: 0 8px 8px 0;
  padding: 36px 32px;
  width: 400px;
  max-width: 100%;
  align-content: center;
}
.auth-card h1 {
  font-size: 24px;
  font-weight: 600;
  margin: 0 0 28px;
  line-height: 1.4;
}
.auth-page /deep/ .el-form-item {
  margin-bottom: 24px;
}
.auth-page /deep/ .el-form-item__label {
  line-height: 1.5;
  color: #4d535d;
  padding: 0 0 8px;
  font-size: 13px;
}
.auth-page /deep/ .el-input__inner {
  height: 44px;
  line-height: 44px;
  border-radius: 4px;
  border-color: #d6dbe2;
  color: #22262e;
  background: #fff;
}
.auth-page /deep/ .el-input__inner:focus {
  border-color: #2459a9;
}
.auth-page /deep/ .el-input__prefix {
  color: #8a929e;
}
.auth-page /deep/ .el-input__icon {
  line-height: 44px;
}
.auth-page /deep/ .auth-submit {
  height: 44px;
  width: 100%;
  margin-top: 6px;
  border-radius: 4px;
  background: #2459a9;
  border-color: #2459a9;
  font-size: 15px;
}
.auth-page /deep/ .auth-submit:hover {
  background: #194986;
  border-color: #194986;
}
.auth-page /deep/ .auth-submit.is-disabled {
  background: #a8bddb;
  border-color: #a8bddb;
}
.auth-page /deep/ .auth-switch {
  text-align: center;
  margin: 24px 0 0;
  font-size: 13px;
  color: #737b88;
}
.auth-page /deep/ .auth-switch a {
  color: #2459a9;
  margin-left: 8px;
}
.auth-page /deep/ .auth-error {
  margin-bottom: 22px;
  border-radius: 4px;
  line-height: 1.6;
}
.auth-page /deep/ .el-radio-button__orig-radio:checked + .el-radio-button__inner {
  background: #edf3fc;
  color: #2459a9;
  border-color: #2459a9;
  box-shadow: -1px 0 0 0 #2459a9;
}
.auth-page /deep/ .el-radio-button__inner:hover {
  color: #2459a9;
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
  border-radius: 4px 0 0 4px;
}
.auth-page /deep/ .auth-role .el-radio-button:last-child .el-radio-button__inner {
  border-radius: 0 4px 4px 0;
}
.auth-page /deep/ a:focus-visible,
.auth-page /deep/ button:focus-visible {
  outline: 2px solid #2459a9;
  outline-offset: 3px;
}
@media (max-width: 900px) {
  .auth-main {
    grid-template-columns: minmax(0, 1fr);
    width: calc(100% - 40px);
    max-width: 440px;
    padding: 24px 0;
    margin: 0 auto;
  }
  .auth-visual {
    height: 160px;
    border-radius: 8px 8px 0 0;
  }
  .auth-illustration {
    min-height: 0;
    height: 160px;
    object-position: center 45%;
  }
  .auth-visual-caption {
    padding: 24px;
    background: #12203380;
    height: 100%;
    display: flex;
    flex-direction: column;
    justify-content: center;
  }
  .auth-visual-caption > span {
    display: none;
  }
  .auth-visual h2 {
    font-size: 22px;
    margin: 0 0 12px;
  }
  .auth-visual a {
    align-self: flex-start;
  }
  .auth-card {
    width: 100%;
    border: 1px solid #e5e7eb;
    border-top: 0;
    border-radius: 0 0 8px 8px;
    padding: 28px;
  }
}
@media (max-width: 400px) {
  .auth-header {
    padding: 18px 16px;
  }
  .auth-main {
    width: calc(100% - 24px);
    padding: 16px 0;
  }
  .auth-visual,
  .auth-illustration {
    height: 120px;
  }
  .auth-visual-caption {
    padding: 20px;
  }
  .auth-visual h2 {
    font-size: 20px;
  }
  .auth-card {
    padding: 24px 20px;
  }
}
</style>
