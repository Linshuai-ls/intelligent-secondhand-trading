const { defineConfig } = require('@vue/cli-service')
module.exports = defineConfig({
  transpileDependencies: true,
  devServer: {
    port: 8080
  },
  chainWebpack: config =>{
    // Vue 2 的样式加载器使用默认导出，与 css-loader 的 CommonJS 输出保持一致。
    ['css', 'postcss', 'scss', 'sass', 'less', 'stylus'].forEach(type => {
      ['vue-modules', 'vue', 'normal-modules', 'normal'].forEach(oneOf => {
        config.module.rule(type).oneOf(oneOf).use('css-loader').tap(options => ({ ...options, esModule: false }))
      })
    })
    config.plugin('html')
        .tap(args => {
          args[0].title = "智能二手交易系统";
          return args;
        })
  }
})
