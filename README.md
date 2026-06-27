# 赛博仙支付宝通知监听 APK

把一台旧安卓手机变成"对账机器人"，监听支付宝到账通知，自动 POST 到你的 `saiboxian.com/api/payment-webhook`。

## 一、获取 APK（你不需要装 Android Studio）

1. 在 GitHub 新建一个仓库，例如 `saibo-notify-android`（可设为 private）
2. 把本目录里所有文件 push 上去：
   ```bash
   cd I:\saiboxian\saibo-notify-android
   git init
   git add .
   git commit -m "init"
   git branch -M main
   git remote add origin git@github.com:你的用户名/saibo-notify-android.git
   git push -u origin main
   ```
3. push 之后到仓库的 **Actions** 标签页，等几分钟看到绿勾
4. 进 **Releases** → 找 `latest` → 下载 `saibo-notify-xxx.apk`

每次往 main 分支 push，Actions 会自动重新构建并覆盖 `latest` release，永远拿到最新版。

## 二、装机配置（华为 Mate 20 Pro / HarmonyOS 4）

1. 用浏览器/微信传到旧手机，打开 APK 安装（可能提示"未知来源"，允许即可）
2. 打开"赛博仙通知"
3. 填两项：
   - Webhook URL：`https://api.saiboxian.com/api/payment-webhook`（默认已填）
   - Bearer Token：和后端 `PAYMENT_WEBHOOK_TOKEN` 保持一致
4. 点"开启通知使用权"→ 系统设置里勾选"赛博仙支付宝通知监听"
5. 点"关闭电池优化"→ 选"赛博仙通知"→ 允许
6. 打开"启用监听"开关 → 保存
7. 点"发送测试"，看到"测试成功"即通路打通

## 三、华为系统保活清单（这台机器必做）

- 设置 → 应用 → 应用启动管理 → 赛博仙通知 → 关闭"自动管理"，手动允许「自启动 / 关联启动 / 后台活动」
- 设置 → 电池 → 启动应用管理 → 同上
- 多任务列表里下拉"赛博仙通知"卡片，锁定
- 关闭系统的"省电模式"和"超级省电"

## 四、支付宝 App 配置

- 我 → 设置 → 通用 → 新消息通知 → 全部打开
- 我 → 收钱 → 设置 → 到账语音/通知提醒：开启

## 五、自检

- 让朋友给你支付宝转账 0.01 元
- 几秒内 APK 列表会出现一条 `[SENT]` 记录
- 后端 `store.paymentLogs` 也会有对应条目

## 故障排查

- 列表里全是 `[FAILED]`：检查 token 是否和服务器一致、域名是否能访问
- 没有任何记录：通知使用权没给，或者支付宝没开到账提醒
- 跑几天就停：电池优化或自启动没设好，回到第三节重新检查
