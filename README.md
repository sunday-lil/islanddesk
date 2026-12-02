# 小岛桌面 IslandDesk

把「桌面 + 灵动岛 + 假来电」合成一个 App，KISS 风格的极简启动器。

```
com.dog51.islanddesk    minSdk 24（Android 7.0）  884 KB
产物：islanddesk.apk（debug 签名）
```

## 一、它能干什么

| 功能 | 说明 |
|---|---|
| 启动器 | 顶部搜索框，输入即过滤；点结果直接打开。按中文拼音排序 |
| 灵动岛 | 顶部黑色胶囊：`● 21:36 79%`，点击展开成卡片（时间/日期/电量/充电状态） |
| 假来电 | 底部「假来电」按钮 → 填备注名+号码+延迟 → 系统界面或全屏模拟 |
| 状态栏信息 | 头部一行显示当前时间、日期、灵动岛开关状态 |

## 二、⚠️ 安装前必须开的底层开关

这个 App 是**桌面 + 悬浮窗**，装完不配置会表现成「点了没反应」。按顺序做：

### ① vivo 权限管理（最关键）

```powershell
adb shell "am start -n com.vivo.permissionmanager/.activity.PurviewTabActivity"
```

进去后找到「小岛桌面」，打开这三项：

```
悬浮窗          ← 灵动岛必需
后台弹出界面     ← 假来电 / 灵动岛后台运行必需
锁屏显示        ← 想在锁屏上看到灵动岛就开
```

> vivo 有自己的权限库，Android 标准的 `appops set ... SYSTEM_ALERT_WINDOW allow`
> 会被它**撤销**，必须在这里开。

### ② 设为默认桌面（替换 KISS）

装完按 Home 键，系统会弹「选择桌面」，选「小岛桌面」并勾「始终」。
如果没弹：

```
设置 → 应用 → 默认应用 → 桌面 → 小岛桌面
```

想换回 KISS：同样位置选回 KISS 启动器即可，不用卸载。

### ③ 通话账户（只有模式 ① 需要）

```powershell
adb shell "telecom set-phone-account-enabled com.dog51.islanddesk/com.dog51.islanddesk.FakeCallConnectionService fake_call_account 0"
```

验证：

```powershell
adb shell "dumpsys telecom | grep islanddesk"
# 看到 [V] 就是启用了，[X] 是没启用
```

> Android 7.x 不允许 App 自己启用通话账户，vivo 又把设置里的「通话账户」入口删了，
> 所以只能用这条命令。重启手机后可能需要重新执行一次。

## 三、装上之后的用法

```
桌面顶部     搜索框，输入「微」→ 出现微信
点灵动岛按钮  顶部出现胶囊，点一下展开
点假来电按钮  填备注名 / 号码 / 延迟 → 选 ① 或 ②
```

## 四、自动化/调试接口

```powershell
# 触发假来电（0 秒立刻响）
adb shell "am broadcast -a com.dog51.islanddesk.TEST_RING \
  --es name 张老师 --es number 13800000000 --ei delay 0"

# 开关灵动岛
adb shell "am broadcast -a com.dog51.islanddesk.TOGGLE_ISLAND"
```

> 新装的应用处于 stopped 状态，广播收不到——**先手动打开一次 App**。

## 五、代码结构

```
LauncherActivity.java          桌面：搜索 + 应用列表 + 底部两个入口
IslandView.java                灵动岛自绘（胶囊 ↔ 卡片，动画/拖拽/长按）
IslandService.java             悬浮窗宿主（TYPE_PHONE，API 26+ 换 APPLICATION_OVERLAY）
FakeCallActivity.java          假来电设置页
FakeCallService.java           延迟触发
IncomingCallActivity.java      全屏模拟来电
TelecomHelper.java             模式①：PhoneAccount + addNewIncomingCall
FakeCallConnectionService.java 模式①：接听/挂断回调
TestReceiver.java              adb 广播入口
```

## 六、已知限制

- 灵动岛是悬浮窗，**不能覆盖状态栏本身**（Android 7.1 没有刘海屏 API）；
- 模式 ① 的来电页由系统绘制，备注名会被号码+归属地覆盖（vivo InCallUI 行为）；
- 桌面只做了「搜索 + 列表」，没有图标网格和小组件；
- 重启后通话账户的启用状态可能需要重新设置（见二③）。

## 七、构建

```bat
双击 build_apk.bat
```

工程在中文路径下会被 AGP 拒绝，脚本会先同步到 `%TEMP%\islanddesk_android` 再编译。
