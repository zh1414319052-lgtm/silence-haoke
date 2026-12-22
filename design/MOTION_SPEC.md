# 未知来电静音（Silence）方案 E（工业精密 · 瑞士网格）动态交互规格

> 运动性格：**精密仪表机械质感（Crisp Mechanical Precision）**——阻尼干脆、零多余过冲、状态变更立即清晰反馈。业务状态始终驱动动画，动画回调不充当提交依据；遵循系统减弱动态效果（Animator duration scale = 0）。

| 动效 ID | 页面/对象 ID | 目的 | 触发与前置状态 | 起始 → 目标状态 | 变化属性/方向/锚点 | 时长与缓动/弹簧 | 中断/反向/取消 | 业务提交与恢复 | 减少动态效果替代 | 实现/验证位置 |
|---|---|---|---|---|---|---|---|---|---|---|
| `M01` | `nav_screen_transition` (`App.kt`) | 清晰传达主控台与规则详情页的层级推进 | 点击任意模块卡片或设置按钮 / 系统返回 | 进入：右偏 18% + 透明 → 0% + 不透明；退出：0% → 左偏 10% + 透明；返回反向 | `translationX`, `alpha` | 220ms `FastOutSlowInEasing`（进）/ 160ms `FastOutLinearInEasing`（退） | 连续点击或手势返回中随时可反转至合法路由栈状态 | 导航状态由 `NavController` 即时提交 | 直接切换无位移 | `App.kt`、`Animation.kt` |
| `M02` | `hero_status_module` (`MainScreen.kt`) | 明确传达防护核心状态切换（开启 / 暂停 / 全部拦截 / 定时 / 缺角色） | 切换底部主控按键、DND 开关、临时暂停或授权返回 | 碳黑主控模块表面色、左侧 LED 色与光晕强度、标题/操作按钮平滑切换 | `containerColor`, `borderColor`, `ledColor`, `AnimatedContent` 淡入淡出（160ms） | 180ms `FastOutSlowInEasing` | 多次连点直接以最新 `effectiveMode` 覆盖目标色值与文案 | 状态先写入 `Preferences` 再驱动 UI | 直接切换颜色与状态文字 | `MainScreen.kt` |
| `M03` | `precision_led_pulse` (`PrecisionStatusLed`) | 传达“设备处于运行待命”微弱生命力而不分散注意力 | 主控开启且未处于减弱动态效果时 | 外环光晕透明度 `0.18 ↔ 0.42` 缓慢呼吸 | `alpha`（`graphicsLayer` 零重排） | 2400ms `LinearEasing` 往返；仅在活跃态启用 | 暂停或离屏自动销毁协程，零后台耗电 | 纯展示状态，不影响业务 | 静态固定 `alpha = 0.28` 外环 | `ui/theme/PrecisionComponents.kt` |
| `M04` | `precision_hardware_switch` (`PrecisionHardwareSwitch`) | 模拟 Braun 物理拨动开关的干脆阻尼手感 | 点击模块卡片开关或设置项开关 | 滑块 `x` 偏移左 ↔ 右；轨道色 `#CFD5DA` ↔ `#E84E1B` | `translationX`（`offset {}` 延迟读取）, `trackColor` | 160ms `FastOutSlowInEasing`（无回弹过冲） | 快速连点立即平滑转向最新布尔值 | 点击即同步写入 `Preferences` | 即时切换位置与轨道色 | `ui/theme/PrecisionComponents.kt` |
| `M05` | `primary_dock_key` (`ToggleableButton`) | 提供底部主控大键的按压触感与启停切换反馈 | 按下 / 释放底部「关闭防护 / 开启防护」按键 | 按下 `scale 1.0 → 0.985`；切换态碳黑 `#16191D` ↔ 哑光白 `#FFFFFF` | `scaleX/Y`（`graphicsLayer`）, `containerColor`, `contentColor` | 按压 90ms；状态色 180ms `FastOutSlowInEasing` | 手指移出取消按压并立即回弹 `1.0` | 角色校验通过后立即提交开关状态 | 保留颜色切换，取消缩放 | `ui/common/ToggleableButton.kt` |
| `M06` | `lists_tab_switch` (`ListsScreen.kt`) | 保持白名单 / 黑名单 / 号段预设切换利落、不串页 | 点击顶部精密分段页签 | 选中指示条滑动 + 内容区轻量淡入 | `indicatorOffset`, `alpha` | 180ms `FastOutSlowInEasing` | 快速切 Tab 立即对齐最新 `selectedTab` | 仅切换筛选视图，不丢搜索框内容 | 直接切换高亮与列表 | `ListsScreen.kt` |
| `M07` | `precision_dialog` (`PrecisionDialog` / `UpdateAvailableDialog`) | 让临时暂停、新增规则、清空确认、更新提示弹窗与底层界面建立稳定层级 | 打开或关闭任意应用内弹窗 | 缩放 `0.96 → 1.0` + 透明 `0 → 1` | `Dialog` 系统标准容器过渡 + 内部按钮按压反馈 | 160ms | 点外部或系统返回键均安全关闭且不提交未确认更改 | 仅点击明确确认键时写库/跳转 | 即时显隐 | `ui/theme/PrecisionComponents.kt`, `UpdateAvailableDialog.kt` |
