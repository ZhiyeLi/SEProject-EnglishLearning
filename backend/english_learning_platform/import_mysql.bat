@echo off
chcp 65001 >nul
echo ========================================
echo MySQL 数据库导入脚本
echo ========================================
echo.

:: 设置变量
set DB_NAME=english_learning
set DB_USER=root
set SCRIPT_DIR=%~dp0
set SQL_DIR=%SCRIPT_DIR%src\main\resources
:: 统一使用正斜杠，避免 mysql source 在 Windows 下把反斜杠解析异常
set SQL_DIR=%SQL_DIR:\=/%

echo 请输入 MySQL root 密码:
set /p DB_PASS=

echo.
echo [1/5] 检查 MySQL 服务状态...
sc query MySQL80 >nul 2>&1
if %errorlevel% neq 0 (
    echo ❌ MySQL 服务未运行，请先启动 MySQL 服务
    pause
    exit /b 1
)
echo ✅ MySQL 服务正在运行

echo.
echo [2/5] 创建数据库...
mysql -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 -e "CREATE DATABASE IF NOT EXISTS %DB_NAME% CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
if %errorlevel% equ 0 (
    echo ✅ 数据库 %DB_NAME% 创建成功
) else (
    echo ❌ 数据库创建失败，请检查密码是否正确
    pause
    exit /b 1
)

echo.
echo [3/5] 导入表结构（关闭外键约束）...
mysql -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 %DB_NAME% -e "SET FOREIGN_KEY_CHECKS=0; source %SQL_DIR%/schema.sql;"
if %errorlevel% equ 0 (
    echo ✅ 表结构导入成功
) else (
    echo ❌ 表结构导入失败
    pause
    exit /b 1
)

echo.
echo [4/5] 导入其他模块数据（users/题库/好友/课程等）...
mysql -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 %DB_NAME% -e "source %SQL_DIR%/other_modules_data.sql;"
if %errorlevel% equ 0 (
    echo ✅ 其他模块数据导入成功
) else (
    echo ❌ 其他模块数据导入失败
    pause
    exit /b 1
)

echo.
echo [5/5] 导入单词打卡词库（word_types 种子 -> words 9513 -> word_senses 19316）...
mysql -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 %DB_NAME% -e "source %SQL_DIR%/word_data.sql;"
if %errorlevel% equ 0 (
    echo ✅ 词库数据导入成功
) else (
    echo ❌ 词库数据导入失败
    pause
    exit /b 1
)
rem 导入资产统一在 src\main\resources\：
rem schema.sql 建 27 表 / other_modules_data.sql 回灌其他模块 /
rem questionbank_dataimport.sql 题库数据 / word_data.sql 单词打卡词库（2026-11-13 定稿）

rem 词库重新导入后必须清 Redis 词条缓存：words:word:* 与 words:types 都是永久 TTL，
rem 唯一失效入口是 POST /api/words/cache/flush-word-library（后端须在运行中）。
rem 后端未启动时该调用会失败——永久 TTL 旧键仍在，接口会无限期返回旧词条，
rem 需随后登录任意账号手动调用该接口补清。Redis 未安装/未启动时该步骤可忽略。
echo.
echo [6/6] 清空 Redis 词库缓存（登录后调用；失败则按提示手动补调）
rem flush 端点需要 JWT 认证（SecurityConfig anyRequest().authenticated()），
rem 先登录拿 token 再带 Authorization 调用；curl 加 -f 让 4xx/5xx 真实反映到 errorlevel，
rem 避免「401 却误报成功」。
set "LOGIN_JSON="
for /f "delims=" %%a in ('curl -s -m 10 -X POST http://localhost:9090/api/auth/login -H "Content-Type: application/json" -d "{\"userName\":\"testuser\",\"userPassword\":\"test123456\"}"') do set "LOGIN_JSON=%%a"
rem 从登录响应 {"code":200,"message":"...","data":"<token>"} 中截取 token
set TOKEN=%LOGIN_JSON:*"data":"=%
set TOKEN=%TOKEN:"}=%
if defined TOKEN (
    curl -s -f -m 10 -X POST http://localhost:9090/api/words/cache/flush-word-library -H "Authorization: Bearer %TOKEN%" >nul 2>&1
    if %errorlevel% equ 0 (
        echo ✅ 词库缓存已清空
    ) else (
        echo ⚠️ 缓存清理接口调用失败——请登录任意账号后手动调用：
        echo    POST http://localhost:9090/api/words/cache/flush-word-library
    )
) else (
    echo ⚠️ 后端未启动或登录失败——请在后端启动后登录任意账号并手动调用：
    echo    POST http://localhost:9090/api/words/cache/flush-word-library
)

echo.
echo ========================================
echo ✨ 数据库导入完成！
echo ========================================
echo.
echo 下一步操作：
echo 1. 打开 application.yml 修改 MySQL 密码
echo 2. 运行 mvn spring-boot:run 启动项目
echo.
pause
