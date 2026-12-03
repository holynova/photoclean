@echo off
chcp 65001 >nul
cd /d "%~dp0"

where node >nul 2>nul
if %errorlevel% neq 0 (
  echo [错误] 未检测到 Node.js，请先安装 Node.js 22 或更高版本: https://nodejs.org
  pause
  exit /b 1
)

if not exist "server\node_modules" (
  echo 首次运行，正在安装依赖...
  call npm run install:all
)
if not exist "web\node_modules" (
  echo 正在安装前端依赖...
  call npm install --prefix web
)

if not exist "server\dist" (
  echo 正在构建 PhotoClean...
  call npm run build
)
if not exist "web\dist" (
  echo 正在构建前端页面...
  call npm run build --prefix web
)

echo 正在启动 PhotoClean 本地服务 (http://127.0.0.1:3456)...
call npm start
pause
