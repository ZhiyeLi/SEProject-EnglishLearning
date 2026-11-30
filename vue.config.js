const { defineConfig } = require('@vue/cli-service')

// 开发期代理：前端 8081，/api → Spring Boot 9090，/rag-sse → RAG 8001
// （request.js 的 baseURL 为空串，全靠这里的代理把 /api 转发到后端）
module.exports = defineConfig({
  transpileDependencies: true,
  lintOnSave: false,
  devServer: {
    port: 8081,
    proxy: {
      '/api': {
        target: 'http://localhost:9090',
        changeOrigin: true
      },
      '/rag-sse': {
        target: 'http://localhost:8001',
        changeOrigin: true
      }
    }
  }
})
