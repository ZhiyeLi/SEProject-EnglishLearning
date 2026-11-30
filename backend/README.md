# 📘 英语学习平台 · 后端（english_learning_platform）

> Spring Boot 3.2.12 + Java 17 后端服务，为 Vue 3 前端（`http://localhost:8081`）提供 `/api` 接口，默认监听 **9090** 端口。

- **ORM**：Spring Data JPA（会话、课程等实体）+ MyBatis（单词打卡写路径、分页查询）
- **数据库**：MySQL 8（`english_learning` 库，27 张表）
- **缓存**：Redis（db 1，词库缓存 + 用户统计数据缓存）
- **认证**：JWT（HS256，有效期 24h）+ BCrypt 密码
- **AI**：转发 Python RAG 服务（`http://localhost:8001`，DeepBricks LLM）

---

## 🧰 环境要求

| 软件 | 要求 | 本项目验证值（2026-11-30） |
|------|------|---------------------------|
| JDK | **17**（`JAVA_HOME` 必须指向 JDK 17） | `C:\Program Files\Java\jdk-17`（17.0.8） |
| Maven | 3.x | 3.9.6（`C:\Users\31662\AppData\Local\Maven\apache-maven-3.9.6`） |
| MySQL | 8.x，Windows 服务名 `MySQL80` | 已运行，监听 3306 |
| Redis | 任意版本，监听 6379、密码 `qwer1234` | Windows 移植版 3.2.100（`D:\redis\`），**需手动启动** |
| Node.js | 仅前端需要（后端不依赖） | v24.21.0 |

> ⚠️ **JAVA_HOME 陷阱**：本机 `JAVA_HOME` 曾为其他项目指向 JDK 8。若构建报 Java 版本错误，先确认 `echo %JAVA_HOME%` 指向 `C:\Program Files\Java\jdk-17`。

---

## 🚀 快速开始

### 1. 启动 MySQL 与 Redis

确保你已经将 MySQL 的 bin 目录加入 PATH，路径通常是：

`C:\Program Files\MySQL\MySQL Server 8.0\bin`

```bash
# MySQL：检查服务状态（服务名 MySQL80）
sc query MySQL80

# Redis：本项目未注册 Windows 服务，需手动启动
D:\redis\redis-server.exe D:\redis\redis.windows.conf
```

### 2. 一键初始化/更新数据库

```bash
cd backend\english_learning_platform
.\import_mysql.bat
```

输入 MySQL root 密码后，脚本依次执行 6 步：

| 步骤 | 内容 | 数据文件 |
|------|------|---------|
| 1 | 检查 `MySQL80` 服务状态 | — |
| 2 | 创建数据库 `english_learning`（utf8mb4） | — |
| 3 | 建 27 张表（幂等，DROP 后重建） | `src\main\resources\schema.sql` |
| 4 | 回灌其他模块数据（users/题库/好友/课程等） | `other_modules_data.sql` |
| 5 | 导入单词打卡词库（word_types 种子 → words 9513 → word_senses 19316） | `word_data.sql`（2026-11-13 定稿） |
| 6 | 清空 Redis 词库缓存（登录 `testuser` 后调 flush 接口） | — |

> 第 6 步需要**后端已在运行**（先启动后端再跑脚本，或脚本失败后按提示手动补调）。词库缓存键 `words:word:*` / `words:types` 为永久 TTL，重新导入词库后不清缓存会一直返回旧词条。

### 3. 修改配置

编辑 [src/main/resources/application.yml](english_learning_platform/src/main/resources/application.yml)，确认/修改：

```yaml
spring:
  datasource:
    password: qwer1234        # 你的 MySQL 密码
  data:
    redis:
      password: qwer1234      # Redis 密码（D:\redis\redis.windows.conf 中 requirepass）
      database: 1             # Redis 使用 db 1
```

#### application.yml 关键配置参考

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/english_learning?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true
    username: root
    password: your_password_here # ⚠️ 必须修改为你的 MySQL 密码
    driver-class-name: com.mysql.cj.jdbc.Driver
  jpa:
    hibernate:
      ddl-auto: update # 开发环境：update，生产环境：validate
    show-sql: true # 开发时显示 SQL
```

#### pom.xml 关键依赖

```xml
<!-- MySQL 驱动 -->
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
    <scope>runtime</scope>
</dependency>

<!-- Spring Data JPA -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
```

### 4. 启动后端

```bash
cd backend\english_learning_platform
mvn spring-boot:run
```

启动成功后：
- 服务地址：`http://localhost:9090`（可用环境变量 `SERVER_PORT` 覆盖端口，监听 `0.0.0.0` 可局域网访问）
- 健康检查：`GET http://localhost:9090/api/health`（公开）

> 项目不产出可执行 jar（`target/` 下只有 classes），日常启动一律用 `mvn spring-boot:run`（已配置 spring-boot-devtools 热重载）。

### 5. 启动前端（可选）

```bash
cd ..\..        # 回到仓库根目录
npm run serve   # http://localhost:8081，/api 自动代理到 9090
```

---

## 🗄️ 数据库（27 张表）

### 表结构分组

| 模块 | 表 |
|------|----|
| 用户 | `users` |
| 单词打卡（7 张，全新设计） | `word_types` `words` `word_senses` `user_word_progress` `checkin_records` `checkin_plans` `user_selected_types` |
| 时间表 | `plans` |
| 好友 | `friends` `friend_requests` |
| 消息 | `messages` |
| 课程 | `courses` `user_course_favorite` `user_course_progress` |
| 题库（新版） | `exam_papers` `questions` `question_sub_items` `user_exam_records` `user_answer_details` `user_favorites` |
| 题库（旧版遗留，表空保留） | `question_items` `user_question_records` |
| 生词本 | `user_vocabulary` |
| 设置 | `user_settings` |
| AI 对话 | `ai_chat_sessions` `ai_chat_messages` |

### 数据文件说明

| 文件 | 用途 | 备注 |
|------|------|------|
| `schema.sql` | 权威建表脚本（27 表） | 自带 `CREATE DATABASE` 与 `SET FOREIGN_KEY_CHECKS=0`，可独立幂等执行 |
| `other_modules_data.sql` | 回灌其他模块数据（users 11 / 课程 19 / 试卷 9 / 题目 63 等） | mysqldump 产物，含 `LOCK TABLES`，需对应权限；时间戳为 UTC |
| `word_data.sql` | 单词打卡词库 | 先 word_types（type_id 1~4）→ words → word_senses，**顺序不能乱**（乱序报 1452） |
| `questionbank_dataimport.sql` | 题库纯 INSERT 版（可安全重跑） | 已剥离全部 DDL，表结构一律由 schema.sql 掌控 |

词库规模：基础 2606 / 四级 3280 / 六级 2186 / 托福雅思 1441，共 **9513 词、19316 义项**；音频由 `uploads/audio/`（8859 个 mp3）经 `/api/files/audio/**` 静态路由提供。

### 手动导入（不跑 bat 时）

```bash
# 建库（schema.sql 自带建库语句，可直接导入）
mysql -uroot -p --default-character-set=utf8mb4 < src\main\resources\schema.sql
# 回灌数据
mysql -uroot -p --default-character-set=utf8mb4 english_learning < src\main\resources\other_modules_data.sql
# 词库
mysql -uroot -p --default-character-set=utf8mb4 english_learning < src\main\resources\word_data.sql
# 题库（可选，纯 INSERT）
mysql -uroot -p --default-character-set=utf8mb4 english_learning < src\main\resources\questionbank_dataimport.sql
```

验证：`SHOW TABLES;` 应为 27 张；`SELECT COUNT(*) FROM words;` 应为 9513。

### 彻底重建数据库

```bash
mysql -uroot -p -e "DROP DATABASE IF EXISTS english_learning;"
mysql -uroot -p --default-character-set=utf8mb4 < src\main\resources\schema.sql
mysql -uroot -p --default-character-set=utf8mb4 english_learning < src\main\resources\other_modules_data.sql
mysql -uroot -p --default-character-set=utf8mb4 english_learning < src\main\resources\word_data.sql
```

> 重建后记得清空 Redis 词库缓存（见下文「Redis 缓存」）。

---

## 🔑 认证说明

- 登录：`POST /api/auth/login`，请求体 `{"userName": "...", "userPassword": "..."}`，成功响应 `{"code":200,"message":"...","data":"<token>"}`
- 之后所有受保护接口携带请求头：`Authorization: Bearer <token>`
- JWT 有效期 **24h**，无 refresh 机制，过期需重新登录；secret 硬编码在 `JwtUtil.java`，重启后旧 token 仍有效
- 密码使用 BCrypt 存储

**公开接口（无需 token）**：

```
/api/auth/login  /api/auth/register  /api/auth/send-verify-code  /api/auth/reset-password
/api/health      /api/test/**        /api/rag/**                 /api/files/**
```

其余全部需要 JWT（含 `/api/auth/user`、改密等）。

**测试账号**（来自 `other_modules_data.sql`）：

| 账号 | 密码 | 说明 |
|------|------|------|
| `testuser` | `test123456` | 唯一有明文密码记录的账号（`import_mysql.bat` 第 6 步即用它登录）；邮箱 test@test.com |
| 其余 10 个用户 | BCrypt 哈希 | 明文不可逆，注册新账号即可使用 |

---

## 📡 API 概览

| 模块 | Controller | 路径 | 说明 |
|------|-----------|------|------|
| 认证 | AuthController | `/api/auth` | 注册/登录（IP 频率防护+验证码）、用户信息、改密/验密、找回密码 |
| 单词打卡 | WordsController | `/api/words` | 词库类型、记忆本（passed/unpassed/today-words）、打卡、收藏、复习/撤销、练习、进度/统计/连续天数、缓存刷新 |
| 打卡计划 | PlanController | `/api/words/plan` | 打卡计划创建与详情（Redis 缓存 30min） |
| 学习计划 | StudyPlanController | `/api/plans` | 时间表增删改查、按日期查询、统计 |
| 题库（新） | QuestionBankController | `/api/questionbank` | 试卷/题目、提交答案、收藏、错题本、今日/累计统计 |
| 题目（旧） | QuestionController | `/api/questions` | 旧版题目 API、课程题目、用户生词本 |
| 课程 | CourseController | `/api/courses` | 课程列表/详情、学习进度、收藏、B 站封面解析 |
| 好友 | FriendController | `/api/friends` | 搜索/申请/接受/拒绝/删除、私信、未读数、**好友周单词榜** |
| AI 对话 | AiChatController | `/api/ai-chat` | 会话与消息 CRUD（历史持久化到 MySQL，AI 回复经 RAG 生成） |
| RAG 代理 | RagController | `/api/rag` | 转发 Python RAG 服务（`/api/rag/rag_chat`、`/api/rag/analyze_question`） |
| 设置 | SettingsController | `/api/settings` | 用户设置读取/更新/重置 |
| 选项字典 | OptionsController | `/api/options` | 设置页静态选项（难度/复习策略/语言等，写死在代码） |
| 文件上传 | FileUploadController | `/api/files` | 音频（≤50MB，mp3/wav/ogg/m4a）/图片（≤10MB，jpg/png/gif/webp）上传与删除 |
| 健康检查 | HealthController | `/api/health` | 公开 |
| 测试 | TestController | `/api/test` | 公开，仅 health 与 userCount 统计 |

**响应包装约定**：前端 `src/utils/request.js` 期望 `{code, message, data}` 且 `code === 200` 为成功；401/403 时前端会清除本地 token 并提示登录过期。后端并存两种包装（`Result<T>` 与 `ApiResponse<T>`），两者结构一致。

---

## 📁 文件上传与静态资源

- 存储路径：`backend\english_learning_platform\uploads\`（`application.yml` 的 `file.upload.base-path: ./uploads`）
  - `audio\` — 8859 个单词发音 mp3 + CET 听力音频
  - `images\` — 题库图片（CET/IELTS 真题图）
- 访问路径（WebConfig 静态映射，缓存 1h）：`/api/files/audio/**`、`/api/files/images/**`
- 词条音频 `word_senses.audio_url` 指向 `/api/files/audio/*.mp3`

---

## ⚡ Redis 缓存

连接配置（`application.yml`）：`localhost:6379`，密码 `qwer1234`，**db 1**，Lettuce 连接池（max-active 16）。

| 缓存键 | TTL | 说明 |
|--------|-----|------|
| `words:word:{id}` | **永久** | 词条缓存（RedisTemplate 直写，无 TTL） |
| `words:types` | **永久** | 词库类型列表（`@Cacheable`，key `'all'`） |
| `user:selected-type` / `user:plan` | 30 min | 用户选择词库 / 打卡计划 |
| `user:progress` | 5 min | 打卡进度 |
| `user:today-status` | 1 min | 今日状态（1min/90s/2min 错峰防雪崩） |
| `user:statistics` | 90 s | 统计 |
| `user:consecutive-days` | 2 min | 连续天数 |

**词库缓存刷新**：`words:word:*` 与 `words:types` 为永久 TTL，重新导入词库后必须调用：

```
POST /api/words/cache/flush-word-library   （需 JWT，任意登录用户可触发）
```

`import_mysql.bat` 第 6 步会自动做这件事；手动重导词库时记得补调，否则接口会一直返回旧词条。

**降级策略**：Redis 未启动或出错时，读路径直接落库、写路径仅记日志，服务仍可运行（`WordsServiceImpl` 为 cache-aside 实现，所有 Redis 操作失败降级 DB）。

---

## 🤖 RAG 集成（AI 智能助教）

后端不直接调 LLM，由 Python 服务 `rag_service/`（FastAPI + LangGraph，端口 8001）负责检索增强生成：

- `RagController` 将 `/api/rag/rag_chat`、`/api/rag/analyze_question` 转发到 `http://localhost:8001/api/rag_chat`（JSON 路径，RestTemplate 连接 5s/读取 60s）
- 前端 SSE 流式路径由 dev 代理 `/rag-sse` 直连 8001，不经过 Spring Boot

**当前状态（2026-11-30）**：代码已完全接线，但 RAG 服务**尚未配置**——仓库内没有 `.env`、没有 FAISS 索引，直接启动后 `/api/rag_chat` 恒返回 500「RAG 系统未初始化」。

要启用 RAG（详见 `rag_service/README.md`，注意其中部分内容已过时）：

```bash
cd rag_service
python -m venv venv
venv\Scripts\activate
pip install -r requirements.txt

# 自建 .env（仓库无 .env.example，必须手动创建）：
#   DEEPBRICKS_API_KEY=sk-xxx
#   DEEPBRICKS_BASE_URL=https://api.deepbricks.ai/v1   # 可选

python build_knowledge_base.py   # 构建知识库（BAAI/bge-m3 嵌入模型，约 2.2GB）
python app.py                    # http://localhost:8001
```

> 注意：`rag_service/README.md` 写的 `GEMINI_API_KEY`、`bge-small-zh-v1.5`、`cp .env.example`、`127.0.0.0:8001` 均已过时，以 `app.py` 实际代码为准（DeepBricks + gpt-4o-mini + bge-m3）。后端不启动 RAG 不影响除 AI 对话外的任何功能。

---

## 🖥️ 与前端协作

- 前端 dev server 端口 **8081**，`vue.config.js` 代理：`/api` → `http://localhost:9090`，`/rag-sse` → `http://localhost:8001`
- 后端 `context-path` 为空，接口路径保持 `/api/...` 不带前缀
- 若用 `SERVER_PORT` 改了后端端口，需同步修改 `vue.config.js` 的代理 target
- CORS 全开（SecurityConfig + WebConfig 双层 `*`），即使不走代理跨域也可用
- ⚠️ 已知前端遗留：`src/views/ExamPractice.vue` 约 1333 行把题库资源 URL 硬编码为 `:8080` 端口，与 9090 后端不符——遇题库图片/音频 404 先查这里

---

## ❓ 常见问题（FAQ）

| 问题 | 原因与解决 |
|------|-----------|
| `mvn` 报 Java 版本错误 | `JAVA_HOME` 未指向 JDK 17，设为 `C:\Program Files\Java\jdk-17` |
| 后端启动报 Redis 连接失败 | Redis 未注册为 Windows 服务，需手动启动：`D:\redis\redis-server.exe D:\redis\redis.windows.conf`；密码 `qwer1234`、db 1 |
| 连续输错 5 次密码后登录一直要求验证码且无法通过 | `recaptcha.secret` 为空（验证码未配置），IP 会被锁在 5 分钟窗口内直到过期；要么等窗口过期，要么配置真实 reCAPTCHA 密钥 |
| 重导词库后前端还是旧单词 | 词库缓存永久 TTL，调用 `POST /api/words/cache/flush-word-library` |
| 导 `word_data.sql` 报外键 1452 | 顺序错误，必须先 word_types → words → word_senses |
| 导 SQL 中文乱码 | 加 `--default-character-set=utf8mb4`（bat 已处理） |
| 导 `other_modules_data.sql` 报 LOCK TABLES 错误 | 该文件是 mysqldump 产物，需要 `LOCK TABLES` 权限 |
| token 失效/401 | JWT 有效期 24h 且无 refresh，重新登录即可 |
| `café` 与 `cafe` 被当成同一个词 | `words` 唯一键 `(type_id, word_normalized)` 使用 `utf8mb4_unicode_ci`（重音不敏感），属设计行为 |
| 题库图片 404 | 见「与前端协作」中 ExamPractice.vue 硬编码 8080 的问题 |

## ⚠️ 已知问题与限制（开发环境）

- 找回密码链路不完整：`send-verify-code` 只打日志不真正发码，`reset-password` 仅校验验证码长度为 6 位——公开接口可直接改任意账号密码，**生产部署前必须修复**
- JWT secret 硬编码在源码中；登录 IP 限流为单机内存实现（重启清零）
- `count_words.py`（词库统计小工具）词数正则与 IPA 音标编码有 bug，结果仅供参考
- `import_mysql.bat` 第 6 步依赖后端已启动；首次初始化（后端还没跑）时该步会提示手动补调，属预期行为
