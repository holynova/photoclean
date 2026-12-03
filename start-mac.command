#!/bin/bash
set -e
cd "$(dirname "$0")"

if ! command -v node >/dev/null 2>&1; then
  echo "❌ 未检测到 Node.js，请先安装 Node.js 22 或更高版本：https://nodejs.org"
  read -n 1 -s -r -p "按任意键退出..."
  exit 1
fi

if [ ! -d "server/node_modules" ] || [ ! -d "web/node_modules" ]; then
  echo "📦 首次运行，正在安装依赖..."
  npm run install:all
fi

if [ ! -d "server/dist" ] || [ ! -d "web/dist" ]; then
  echo "🔨 正在构建 PhotoClean..."
  npm run build
fi

echo "📖 正在启动 PhotoClean 本地服务 (http://127.0.0.1:3456)..."
npm start
