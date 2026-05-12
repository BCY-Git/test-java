# Java 版后端 backend-java

这是供应商轮候抽取系统当前交付使用的 Java 后端实现。Nginx `/api/` 默认反向代理到本服务。

## 技术栈

- Java 17
- Spring Boot 3
- JdbcTemplate
- SQLite
- JWT
- BCrypt

## 接口兼容

服务默认监听：

```text
0.0.0.0:8000
```

接口前缀：

```text
/api/v1
```

主要接口与现有 Node/NestJS 后端保持一致：

- `POST /api/v1/auth/login`
- `GET /api/v1/auth/me`
- `PUT /api/v1/auth/password`
- `GET/POST/PUT/DELETE /api/v1/suppliers`
- `GET/POST/PUT/DELETE /api/v1/punishments`
- `PATCH /api/v1/punishments/{id}/lift`
- `GET/POST /api/v1/projects`
- `GET /api/v1/projects/mine`
- `POST /api/v1/projects/{id}/rerun-requests`
- `POST /api/v1/projects/{id}/rerun`
- `GET/POST /api/v1/rerun-requests`
- `GET /api/v1/lottery-records`
- `GET/PUT /api/v1/notifications`
- `GET /api/v1/health`

## 本地启动

```bash
cd backend-java
mvn spring-boot:run
```

或先打包：

```bash
cd backend-java
mvn -DskipTests package
java -jar target/backend-api-0.1.0.jar
```

## 环境变量

```bash
SERVER_PORT=8000
SERVER_ADDRESS=0.0.0.0
DATABASE_URL=jdbc:sqlite:/var/lib/supplier-system/supplier_system_java.db
JWT_SECRET=please-change-this-to-a-long-random-secret
INIT_ADMIN_PASSWORD=123456
UPLOAD_DIR=/var/lib/supplier-system/uploads/rerun-requests
```

## 默认账号

首次启动会初始化：

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 超级管理员 | `admin` | `123456` |
| 管理员 | `dept_admin` | `123456` |
| 普通用户 | `unit1` | `123456` |

正式使用前应立即修改默认密码。

## 注意事项

- Java 版目前使用 SQLite，适合单机内网部署。
- 邮件发送当前与 Node 版一致，保留状态字段，默认返回 `smtp_not_configured`。
- 用户统一认证/单点登录属于后续现场对接项；当前版本保留本地账号体系用于部署验证和演示。
- 二次抽取仅支持上传 PDF 格式的项目验收材料，上传后无需审核即可发起二次抽取。
- 供应商未结题在研项目数由管理员维护，抽取时会按“候选中最多且大于 5”的规则临时暂停对应供应商。
