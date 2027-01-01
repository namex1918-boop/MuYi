# 正式签名与构建

日常 CI 生成未签名 APK，以 main 为目标的 PR 会运行构建、Lint、JVM 测试与源码回归检查。Gradle 默认要求正式签名配置，缺少配置时 Release 构建失败。明确传入 `-PunsignedRelease` 可以生成未签名的测试构建。

## GitHub 配置

1. 保护 `main`，要求通过 Pull Request 合并，禁止强制推送与删除。独立开发者可以保留 PR 最低批准人数为 0。
2. 在仓库设置中创建 `release-signing` Environment。将部署分支限制为 `main`，设置必需审核人，并关闭管理员绕过。独立开发者可以保留本人审批，签名仍须在运行页面手动批准。
3. 将 `KEY_ALIAS`、`KEY_PASSWORD`、`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD` 配置在该 Environment 中。核对配置后删除同名 Repository Secrets。仓库级 Secret 的使用无法通过单个工作流的触发条件限制。
4. 以上设置完成后，在该 Environment 设置变量 `RELEASE_SIGNING_ENABLED=true`。
5. 工作流经审核合入 `main` 后，在 Actions 中为 `main` 手动运行 **Sign MuYi ARM64 APK**。审核人批准部署后，才会进入签名构建。APK 通过证书校验后作为本次运行的 Artifact 提供下载。

## 证书校验

`apksigner verify --print-certs` 验证 APK 签名。校验脚本要求恰好一个签名证书，SHA-256 必须为 `77:0E:F9:90:A7:93:37:89:40:C6:AE:8C:97:A7:C6:2F:D0:B5:64:76:6A:0C:6A:CA:F9:ED:CE:05:AB:74:AF:54`。验证失败时不会上传构建产物。

本地签名读取进程环境中的 `KEYSTORE_PATH`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。CI 仅在签名步骤中解码密钥库，使用 runner 临时目录，退出步骤时清理。

旧公开版换签名时，请先按 [签名迁移指南](SIGNING-MIGRATION.md) 备份和迁移数据。
