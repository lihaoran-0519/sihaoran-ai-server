#!/usr/bin/env bash
# 在 ECS 上执行：从 GitHub 拉代码 → 构建 → 发布
# 用法：
#   bash /opt/sihaoran/ai-server/deploy/deploy.sh          # 前后端都更新
#   bash /opt/sihaoran/ai-server/deploy/deploy.sh server   # 仅后端
#   bash /opt/sihaoran/ai-server/deploy/deploy.sh web      # 仅前端

set -euo pipefail

ROOT=/opt/sihaoran
SERVER_DIR="$ROOT/ai-server"
WEB_DIR="$ROOT/ai-web"
WEB_DIST=/var/www/sihaoran-ai-web
BRANCH="${DEPLOY_BRANCH:-master}"
TARGET="${1:-all}"

need_cmd() {
  command -v "$1" >/dev/null 2>&1 || {
    echo "缺少命令: $1"
    exit 1
  }
}

deploy_server() {
  need_cmd git
  need_cmd mvn
  need_cmd java

  echo "==> 更新后端 ($BRANCH)"
  cd "$SERVER_DIR"
  git fetch origin
  git checkout "$BRANCH"
  git pull --ff-only origin "$BRANCH"

  echo "==> Maven 打包"
  mvn -DskipTests package

  echo "==> 重启 systemd 服务"
  systemctl restart sihaoran-ai
  systemctl --no-pager --full status sihaoran-ai | sed -n '1,15p'

  echo "==> 健康检查"
  sleep 3
  curl -fsS "http://127.0.0.1:8080/ai/api/health" && echo
}

deploy_web() {
  need_cmd git
  need_cmd npm

  echo "==> 更新前端 ($BRANCH)"
  cd "$WEB_DIR"
  git fetch origin
  git checkout "$BRANCH"
  git pull --ff-only origin "$BRANCH"

  echo "==> 安装依赖并构建"
  npm ci
  npm run build

  echo "==> 发布静态资源到 $WEB_DIST"
  mkdir -p "$WEB_DIST"
  rsync -a --delete dist/ "$WEB_DIST/"

  echo "==> 前端发布完成"
}

case "$TARGET" in
  server) deploy_server ;;
  web) deploy_web ;;
  all)
    deploy_server
    deploy_web
    ;;
  *)
    echo "用法: $0 [all|server|web]"
    exit 1
    ;;
esac

echo "全部完成。"
