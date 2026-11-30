const { defineConfig } = require('@vue/cli-service')

// 开发期代理：前端 8081，/api → Spring Boot 9090，/rag-sse → RAG 8001
// （request.js 的 baseURL 为空串，全靠这里的代理把 /api 转发到后端；
//   /rag-sse 前缀会被 pathRewrite 去掉：前端请求 /rag-sse/api/rag_chat，
//   RAG 服务的实际路由是 /api/rag_chat，不带 /rag-sse 前缀）
module.exports = defineConfig({
  transpileDependencies: true,
  lintOnSave: false,
  devServer: {
    host: '0.0.0.0', // 监听所有网卡
    port: 8081,
    proxy: {
      '/api': {
        target: 'http://localhost:9090',
        changeOrigin: true,
        ws: true
      },
      '/rag-sse': {
        target: 'http://localhost:8001',
        changeOrigin: true,
        pathRewrite: { '^/rag-sse': '' }
      }
    }
  }
})
