# ECS 从 GitHub 拉代码部署

适合个人站：服务器上 `git pull` + 本机构建，不用在本机打包上传。

## 一次性准备（SSH 登录 ECS）

### 1. 安装构建工具

已有 JDK / MySQL / Nginx，再补：

```bash
# 示例：Alibaba Cloud Linux / CentOS
sudo yum install -y git maven rsync
# Node 18+（前端构建）
curl -fsSL https://rpm.nodesource.com/setup_20.x | sudo bash -
sudo yum install -y nodejs
```

Ubuntu：

```bash
sudo apt update
sudo apt install -y git maven rsync
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
sudo apt install -y nodejs
```

确认：

```bash
java -version    # 17+
mvn -v
node -v          # 18+
npm -v
git --version
```

### 2. 克隆仓库

若仓库是 **私有**，先配 Deploy Key 或 HTTPS Token，再 clone。

```bash
sudo mkdir -p /opt/sihaoran /var/www/sihaoran-ai-web
sudo git clone https://github.com/lihaoran-0519/sihaoran-ai-server.git /opt/sihaoran/ai-server
sudo git clone https://github.com/lihaoran-0519/sihaoran-ai-web.git /opt/sihaoran/ai-web
```

### 3. MySQL 建库

```bash
sudo mysql -uroot -p < /opt/sihaoran/ai-server/src/main/resources/db/schema.sql
```

### 4. 生产环境变量（密钥只放服务器）

```bash
sudo cp /opt/sihaoran/ai-server/deploy/prod.env.example /opt/sihaoran/prod.env
sudo chmod 600 /opt/sihaoran/prod.env
sudo nano /opt/sihaoran/prod.env   # 填 DB / JWT_SECRET / LLM_API_KEY
```

### 5. 注册 systemd 服务

```bash
sudo cp /opt/sihaoran/ai-server/deploy/sihaoran-ai.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable sihaoran-ai
```

### 6. Nginx

把 `deploy/nginx-ai.conf.example` 合并进现有 `sihaoran.cn` 配置，注意 SSE 关缓冲。然后：

```bash
sudo nginx -t && sudo nginx -s reload
```

### 7. 首次部署

```bash
sudo bash /opt/sihaoran/ai-server/deploy/deploy.sh
```

访问：`https://sihaoran.cn/ai/`

---

## 以后更新（常用）

本地改完并 **push 到 GitHub** 后，SSH 到 ECS：

```bash
# 前后端都更新
sudo bash /opt/sihaoran/ai-server/deploy/deploy.sh

# 只更新后端 / 只更新前端
sudo bash /opt/sihaoran/ai-server/deploy/deploy.sh server
sudo bash /opt/sihaoran/ai-server/deploy/deploy.sh web
```

---

## 私有仓库鉴权（二选一）

**Deploy Key（推荐）**

1. 在 ECS：`ssh-keygen -t ed25519 -C "ecs-deploy" -f ~/.ssh/github_sihaoran -N ""`
2. 把 `~/.ssh/github_sihaoran.pub` 分别加到两个 GitHub 仓库 → Settings → Deploy keys（只读即可）
3. `~/.ssh/config`：

```
Host github.com
  HostName github.com
  User git
  IdentityFile ~/.ssh/github_sihaoran
  IdentitiesOnly yes
```

4. 用 SSH 地址 clone：

```bash
git clone git@github.com:lihaoran-0519/sihaoran-ai-server.git
git clone git@github.com:lihaoran-0519/sihaoran-ai-web.git
```

**HTTPS + PAT**：clone URL 用带 token 的 HTTPS（注意权限最小化，勿提交到仓库）。

---

## 注意

- 小规格 ECS 上 Maven 可能吃内存，不够时加 swap 或升级内存。
- `prod.env`、AccessKey、智谱 Key **永不进 Git**。
- 安全组只放行 80/443；8080、3306 不对公网开放。
