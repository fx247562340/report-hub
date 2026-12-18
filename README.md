# Report Hub

可配置的多源关联报表系统：配置上游 HTTP 接口 → 字段映射为数据集 → Join 关联 → 投影成报表。

- **配置元数据**落 PostgreSQL
- **业务数据**实时聚合上游，不落库
- 本服务 **不含** 演示/模拟 ERP、MES 接口

## 端口

| 服务 | 端口 |
|------|------|
| 前端 | **15173** |
| 后端 API | **18080** |
| PostgreSQL | **15433** |

## 技术栈

Java 21 + Spring Boot 3 · React 18 + Vite · PostgreSQL 16 · Docker Compose

## 启动

### 生产部署（必须 git pull）

线上 `/opt/report_hub` 只接受 **git pull** 更新，禁止 scp/rsync 覆盖代码。

```bash
# 本地：改动提交并推到 main
git add -A && git commit -m "..." && git push origin main

# 线上：拉取并重建（不删 pgdata）
ssh root@服务器
cd /opt/report_hub
./scripts/deploy.sh
```

`scripts/deploy.sh` 会校验工作区干净 → `git pull --ff-only` → `docker compose up -d --build` → 健康检查。

| 服务 | 地址 |
|------|------|
| 前端 Nginx | http://服务器IP:15173 |
| API | 经 Nginx 反代 `/api`（不对公网映射） |
| PostgreSQL | 仅 compose 内网 |

包含三个容器：`report-hub-web`（前端+反代）· `report-hub-api`（Spring Boot）· `report-hub-pg`（PostgreSQL）。

```bash
docker compose ps
docker compose logs -f api
docker compose down          # 停止（数据在 pgdata 卷）
docker compose down -v       # 停止并清库（生产禁用）
```

环境变量（可选）：`WEB_PORT` `DB_PASSWORD` `JWT_SECRET` `CORS_ORIGINS`

### 本地开发

```bash
docker compose up -d db          # 仅起 PostgreSQL :15433

cd backend
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
mvn spring-boot:run              # API :18080

cd ../frontend
npm install && npm run dev       # http://127.0.0.1:15173（代理到 18080）
```

## 账号

空库首次启动会自动创建管理员（见 `SeedConfig`）：

| 账号 | 初始密码 | 角色 |
|------|----------|------|
| admin | **123456** | 管理员（配置 + 查询） |

登录后请立刻在「个人中心」改掉初始密码。其他账号用管理员在「用户管理」创建。

## 登录会话 / U9C OAuth

- form/JSON 登录、MD5 签名（模板+盐）、Cookie、access_token、401 自动重登  
- **U9C OpenAPI**：`authType=U9C OAuth`，`AuthLogin` 换 token（5 分钟）自动续期  
- RM-MES 字段示例：`sample/datasource-session-ruima.json`  
- **U9C 标准文档**：https://openapi.yyu9c.com/doc.html#/home  
- 新增 U9C 报表流程见 **[docs/u9c-openapi.md](docs/u9c-openapi.md)**

## 关联取数

`dual_list` 双侧列表 · `child_batch` 批量 IN · `child_lookup` 逐条单查

## 迭代记录与待办

近期需求实现详情、口径说明与待办事项见 **[TODO.md](TODO.md)**。
