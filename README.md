# 未知来电静音（Silence · 浩科社区优化版）

基于上游开源项目 [x13a/Silence](https://github.com/x13a/Silence)（`v1.13.1`，许可证 **`GNU GPL v3.0-only`**）深度优化的 Android 本地来电筛选应用。所有来电判定、自定义黑白名单、国内骚扰号段预设、定时排程与拦截记录均完全在设备本地离线执行。

- **浩科软件详情与下载页**：[https://haoke.org/software/2c954b64cc07c82c](https://haoke.org/software/2c954b64cc07c82c)
- **当前版本**：`1.13.1-haoke.3`（`versionCode 57`）
- **开源许可证**：`GNU GPL v3.0-only`（详见仓库根目录 [LICENSE](LICENSE)）

---

## 核心优化与新增功能

1. **中英双语系统首语言精准适配**
   - 完整提供简体中文与英文界面、通知渠道及桌面快捷方式，严格以系统语言优先级列表第一项为准（任意中文变体显示简体中文，其余回退英文）。
   - 修复语言上下文包装可能冻结系统深浅色 `uiMode` 的问题，确保深色模式实时跟随系统。
2. **全新方案 E「工业精密 · 瑞士网格」原生界面与自适应图标**
   - 采用 Jetpack Compose 原生重绘全部 11 个界面及应用内弹窗：哑光银铝底色、1dp 精密细线边框卡片、碳黑状态主控模块、信号橙硬件拨动开关与 LED 状态灯，提供完整浅色 / 深色双主题。
   - 全新设计配套 Android 自适应应用图标（前景/背景/单色三层 + 全密度传统图标），通过圆形/超椭圆/圆角矩形三遮罩裁切验证。
3. **7 项纯本地离线来电筛选增强**
   - **自定义白名单 / 黑名单与国内骚扰号段预设**：支持精确匹配与前缀匹配、通讯录选号及一键拦截 95 营销长号（保留 5 位客服短号）、400/800、虚拟运营商（170/171/165/167/162）、境外国际来电。
   - **本地拦截记录**：记录拦截/静音/放行时间、原因与 SIM 卡槽，支持一键回拨、临时放行 2 小时、加入永久黑白名单。
   - **定时排程与临时暂停**：支持按星期与跨夜时段切换全部拦截/仅筛选/自动暂停，并支持首页一键临时暂停（15 分钟至明早 08:00）。
   - **全部拦截紧急例外**：开启全部拦截时可勾选放行星标联系人与自定义白名单。
   - **讯息临时名单管理**：可查看当前生效的短信/通知临时放行号码与剩余时长，支持一键转永久白名单或移除。
   - **正则即时测试与重复来电规则预览**：支持实时验证来电匹配结果与参数合法性校验。
   - **本地 JSON 规则备份与恢复**：通过系统 SAF 导出/导入全部规则与开关配置（不含通话隐私）。
4. **关键稳定性修复与签名更新核验**
   - 修复 Android 10/11 多卡 SIM 检测 `NewApi` 隐患、默认筛选角色校验、正则分隔与空配置兼容、Room 数据库 v3 → v4 无损迁移等核心问题。
   - 集成浩科 v2 Ed25519 签名更新客户端（仅向 `https://haoke.org/api/client-updates/v2/Android/me.lucky.silence/<channel>` 发起只读 HTTPS 版本核验，不上传任何通话或通讯录数据）。

---

## Silence (Haoke Community Enhanced Edition)

Community-enhanced Android call-screening app based on [x13a/Silence](https://github.com/x13a/Silence) (`1.13.1`, licensed under **`GNU GPL v3.0-only`**).

- **Download & Release Page**: [https://haoke.org/software/2c954b64cc07c82c](https://haoke.org/software/2c954b64cc07c82c)
- **Highlights**: Simplified Chinese & English primary-locale support, Braun Precision Grid UI & adaptive launcher icon (light + dark), custom allow/block lists & spam presets, local screening history, temporary pause & overnight weekly schedules, Block-all emergency bypasses, temporary SMS/notification number manager, live regex tester, local SAF JSON backup/restore, and Ed25519-signed Haoke release update checks.

## Permissions

- `CALL_SCREENING` — Screen incoming calls locally on-device.
- `READ_CALL_LOG` — Verify contacted numbers and repeated-call thresholds.
- `READ_SMS` / `RECEIVE_SMS` — Match previously messaged numbers or extract temporary allowed numbers from incoming SMS.
- `NOTIFICATION_LISTENER` — Optionally extract temporary allowed numbers from notifications.
- `READ_PHONE_STATE` — Distinguish SIM 1 / SIM 2 on dual-SIM devices (Android 12+).
- `READ_CONTACTS` — Check contacts on Android 10, block contacts in Block-all mode, or allow starred contacts bypass.
- `RECEIVE_BOOT_COMPLETED` — Reschedule expired temporary-number cleanup after reboot.
- `POST_NOTIFICATIONS` — Show blocked-call notifications when enabled.
- `INTERNET` — Strictly used for read-only HTTPS Ed25519-signed update checks against `haoke.org`; call screening runs 100% offline.

## Building from Source

```bash
./gradlew testDebugUnitTest testReleaseUnitTest lintRelease assembleRelease
```

To produce a signed release APK, supply PKCS#12 signing credentials through environment variables (`HAOKE_RELEASE_STORE_FILE`, `HAOKE_RELEASE_STORE_PASSWORD`, `HAOKE_RELEASE_KEY_ALIAS`, `HAOKE_RELEASE_KEY_PASSWORD`).

## Upstream & License

- Original upstream repository: [https://github.com/x13a/Silence](https://github.com/x13a/Silence)
- License: **GNU General Public License v3.0 only** ([LICENSE](LICENSE))
