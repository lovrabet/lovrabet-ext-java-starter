# Lovrabet Java 扩展开发脚手架（Demo）

本仓库为 Lovrabet Java 扩展服务的客户侧开发样板工程（JDK 21 + Maven），提供 `@Api` 自定义接口、数据集读写、Custom SQL 查询以及跨数据集编程式事务的完整示例。

## 1. 环境要求

- **JDK 21**
- **Maven 3.9+**

## 2. 安装本地 SDK 依赖包

从本仓库的 [GitHub Releases](https://github.com/lovrabet/lovrabet-ext-java-starter/releases) 下载最新版本的 `lovrabet-ext-sdk-bundle.zip`，然后执行安装脚本将其解压到本地 Maven 仓库（`~/.m2/repository/com/lovrabet/runtime/`）：

```bash
chmod +x install-sdk.sh
./install-sdk.sh ~/Downloads/lovrabet-ext-sdk-bundle.zip
```

> 说明：离线包包含 `lovrabet-ext-sdk`（编译期 `provided`）和 `lovrabet-ext-agent`（本地调试 `test`，已内置 `LocalDevServer` / `LocalDevConfig`）。两者请通过 `pom.xml` 中的 `<lovrabet.ext.version>` 保持版本强一致，本地调试启动时会自动校验。

## 3. 本地 IDEA 调试

配置按以下优先级叠加覆盖（后者覆盖前者）：
1. `src/test/resources/ext-dev.yaml`（归 Git 管理，存放团队共享配置）：

   ```yaml
   appCode: <your-app-code>
   port: 9090
   remoteRuntimeUrl: https://<your-runtime-host>/api/runtime
   ```

2. 复制 `src/test/resources/ext-dev.local.yaml.example` 为 `src/test/resources/ext-dev.local.yaml`（已加入 `.gitignore`，仅存个人 `ak` 或本地临时覆盖项）：

   ```yaml
   ak: "<your-ak>"
   ```

3. 也可不建本地文件，直接通过环境变量 `LOVRABET_EXT_DEV_AK` 或 JVM 参数 `-Dlovrabet.ext.dev.ak=<your-ak>` 注入（最高优先级）。

4. 运行 `src/test/java/com/customer/crm/LocalDevMain.java`，控制台输出 `Registered 3 @Api routes` 后即可通过本地 `http://127.0.0.1:9090/api/runtime/ext/v1/apps/<appCode>/_catalog` 调试所有接口。

## 4. 打包与发布到 Runtime

1. 编译打包：

   ```bash
   mvn clean package -DskipTests
   ```

   产物路径：`target/ext-crm-demo.jar`。

2. 上传发布（平台会自动分配单调递增版本号并热切换 Worker）：

   ```bash
   SHA256=$(shasum -a 256 target/ext-crm-demo.jar | awk '{print $1}')

   curl -X POST "https://<your-runtime-host>/api/runtime/ext/admin/apps/<appCode>/releases" \
     -H "X-User-AK: <your-ak>" \
     -F "file=@target/ext-crm-demo.jar" \
     -F "sha256=$SHA256" \
     -F "autoActivate=true"
   ```

3. 常用运维接口：
   - 查看运行版本：`GET /api/runtime/ext/admin/apps/<appCode>/status`
   - 查询历史可回滚版本（含每个版本构建时依赖的 `sdkVersion`）：`GET /api/runtime/ext/admin/apps/<appCode>/releases/history`
   - 秒级回滚：`POST /api/runtime/ext/admin/apps/<appCode>/rollback?version=v1`

## 5. 依赖与打包约束

- 扩展 JAR 仅用于编写轻量业务逻辑；如有少量三方纯工具库（如导出、签名等）可通过 `maven-shade-plugin` 打入 JAR，但**严禁**打入 Spring / Spring Boot、JDBC 驱动/连接池/ORM、Web 容器、日志实现及 `lovrabet-ext-sdk` 自身（单包上限 **50 MB**，服务端上传时会自动校验拦截）。
