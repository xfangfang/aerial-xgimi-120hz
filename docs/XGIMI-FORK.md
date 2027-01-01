# XGIMI 120 Hz fork（`xgimi` 分支）

这个本地 fork 基于上游 `aerial-tv` 的 `main`（基线 `5080492f`），只增加极米投影的
120 Hz 启动能力，不修改 `main`。所有 fork 差异都在本地 `xgimi` 分支上按功能分提交。

## 功能

- **包名**：`com.xgimi.uirefreshratetest`，版本 `2.41-xgimi`（versionCode 206）。
  保留已验证过的极米 120 Hz 测试包名。
- **适配范围**：极米全部支持 120 Hz 刷新率的投影仪。当前真机验证设备为极米
  RS30 Pro 旗舰版（系统型号 XGIMI TV DOHKO，Android 14，armeabi-v7a）。
- **长按菜单 120HZ 高刷**：只对真实 App 显示，普通应用默认关闭，按应用持久化；开启后走
  BlackBox，关闭后继续走 Aerial 原有的直启路径。非极米或没有 120 Hz 显示模式的
  设备上不显示此选项。每次切换都会弹出提示：两种模式使用独立的应用数据，配置和登录
  状态不共享；120HZ 高刷模式下的配置会随 Aerial 卸载而消失，后一句在提示中单独换行。
  提示正文使用 20sp 字号和 1.5 倍行距，标题再放大 20%，便于在投影上远距离阅读。
  普通应用切换高刷时，说明弹窗点击“确定”会自动关闭长按菜单；系统默认高刷名单的只读
  提示仍只关闭弹窗。
  菜单图标是仪表盘（速度/高刷），
  与“开机时打开”的电源图标区分开。
- **系统默认高刷名单**：运行时读取 `/vendor/etc/xgimisys/sys_pkg_hfr.json` 的
  `hfrList`，把 `hfr` 为 120（当前固件为 `120fps`）的应用视为系统默认高刷。此类应用在
  长按菜单中固定显示“开”，点击不会写入或改变 Aerial 的开关，只弹出“系统默认高刷模式 /
  该应用由系统默认启用 120HZ 高刷模式，不支持调整。”；启动仍走系统直启，不进入
  BlackBox。读取失败时按空名单处理，不影响普通应用的开关。
- 未在高刷模式下运行过的应用首次打开时，提示“正在进入 120HZ 高刷模式：<应用名>…”；
  就绪、开启失败和启动失败等用户可见文案也统一使用“120HZ 高刷模式”，不再出现
  “虚拟环境”这一内部术语。
- **BlackBox Core**：内嵌 `Bcore`、`black-reflection`、`compiler` 源码模块，默认虚拟
  用户为 `0`。第一次高刷启动时自动把应用加入虚拟用户，再通过
  `BlackBoxCore.launchApk` 启动。之后每次高刷启动前比较原应用与虚拟副本的
  `versionCode`：相同则直接启动；只有版本不同时才覆盖安装，保留虚拟用户数据后再启动。
  按照当前要求，没有
  增加“所有文件访问权限”的申请或阻断逻辑。BlackBox 自带的
  `LauncherActivity` 白底启动页已关闭（`isEnableLauncherActivity() = false`），高刷启动
  直接进入虚拟应用，不再先显示应用图标页。
- **高刷副本跟随卸载**：源应用卸载时同步清除高刷新选择、卸载 BlackBox 虚拟副本，并显式
  删除虚拟数据目录（SharedPreferences、数据库、文件、外部数据），避免重新安装后复用旧
  数据。前台运行收到包移除广播时立即处理；Aerial 在后台或进程重启时，回到首页/启动
  时通过包变化检查和虚拟应用对账补齐。当前 Bcore 的卸载会残留 `data/user/<user>/<pkg>`，
  因此宿主在卸载后补删该目录。
- **桌面守护关闭**：`XgimiFork.HOME_GUARD_DISABLED = true` 时不自动开启或恢复守护、
  不启动守护服务，并隐藏守护/通知监听入口。`BootReceiver` 也不再执行原来的守护式
  抢占启动。
- **个性化里的默认桌面**：在“个性化 → 关于 Aerial”里显示“默认桌面”设置项。
  优先调用 Android 10+ 的 `RoleManager` 请求 `ROLE_HOME`（系统“设为默认主屏幕应用”
  弹窗）。若系统不提供该弹窗，则显示手动方案，包含本机已验证可用的 ADB 命令：
  `adb shell cmd package set-home-activity --user 0 com.xgimi.uirefreshratetest/.MainActivity`。
  Aerial 已是默认桌面时，同一行显示“关闭默认桌面”：点击后打开系统的
  “默认主屏幕应用”选择页，选择“极米桌面”即可把 HOME 角色交还给原桌面。Android
  没有让普通应用静默撤销 HOME 角色的公开 API，所以最后一步必须在系统页面选择；系统
  不提供该页面时显示等价的 ADB 移除角色命令。
- **首次进入询问**：每个安装首次进入且 Aerial 尚不是默认桌面时，询问是否设为默认桌面；
  “暂不设置”后不再自动询问。清除 Aerial 数据可重置。
- **不支持设备提示**：进入时若设备不是极米、或显示模式没有 120 Hz，则每次冷启动
  提示一次，并说明长按菜单里的 120HZ 高刷已隐藏。提示优先于首次默认桌面询问。
- **上游更新关闭**：隐藏“关于”里的上游更新按钮，并停止请求上游版本/更新说明地址。

## 构建

本 fork 需要 JDK 21（内嵌 BlackBox 的 Java 编译目标为 21），且 Aerial 使用
compileSdk 36、BlackBox 原生库使用 NDK `29.0.13846066`：

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:assembleStandardRelease
```

目标是支持 HOME 的极米设备，使用 `standard` flavor。本机没有 `local/signing.properties`，
所以本地 Release 使用调试签名；正式分发前应配置自己的签名。本 fork 的 Release 关闭了
R8 minify 和资源压缩：开启时 BlackBox 的 `:black` 进程无法启动，关闭后 Release 真机
验证正常；代价是 APK 体积增大（约 13 MB）。

```bash
adb install -r app/build/outputs/apk/standard/release/app-standard-release.apk
```

## 实现备注

- `app/orchard/tv/xgimi/` 集中放 fork 代码，尽量减少与上游的 diff。
- `com.xgimi.uirefreshratetest.MainActivity` 是 `app.orchard.tv.MainActivity` 的真实
  Activity 子类，负责充当 HOME/启动器组件；Aerial 内部依赖原类名的显式 Intent 保持
  不变。极米的 RoleManager 和 `cmd package set-home-activity .../.MainActivity`
  都针对这个真实组件验证过；仅用 `activity-alias` 时极米解析器不会把它当作可用的
  “始终”桌面。
- Aerial 的 `targetSdk` 是 34。BlackBox 在 `Application.onCreate` 阶段启动前台服务
  `:black` 会被 Android 14 拒绝，因此 BlackBox 初始化延后到
  `MainActivity.resumeWork()`（首页已 resumed）执行；高刷启动会等待核心就绪。
- BlackBox 的 `BPackageManager` 仍保留以下修复：首次调用先连接包管理服务，避免
  `isInstalled()` 在服务尚未连接时把宿主里已安装的应用误判为已在虚拟用户；高刷启动
  用虚拟用户的真实应用列表确认首次安装。
- 没有文件权限回调返回 `true`，所以 BlackBox 在缺少“所有文件访问权限”时记录警告并
  继续启动，不弹权限窗。

## 真机验证（2027-01-01，极米 RS30 Pro 旗舰版，系统型号 XGIMI TV DOHKO，Android 14，armeabi-v7a）

已验证：

- standard Release 安装后，真实 `com.xgimi.uirefreshratetest/.MainActivity` 启动正常。
- 从干净数据首次启动弹出“将 Aerial 设为默认桌面？”；确认后 RoleManager 弹窗可完成，
  系统首选记录为 `mAlways=true`，按 Home 直接回到 Aerial。
- `adb shell cmd package set-home-activity --user 0 com.xgimi.uirefreshratetest/.MainActivity`
  返回 Success，并在干净状态下写入 `mAlways=true` 的首选记录。
- “个性化 → 关于 Aerial”在非默认桌面时显示可点击的“设为默认桌面”，点击后可完成角色
  请求并重新把 Aerial 设为默认；为默认桌面时显示“关闭默认桌面”，按确认键会打开系统
  的“默认主屏幕应用”选择页。用遥控器选择“极米桌面”后，HOME 角色持有人变为
  `com.xgimi.home` 并直接回到极米桌面；从极米桌面重新打开 Aerial 时入口变回“设为
  默认桌面”，再次确认可恢复 Aerial 默认。上游更新按钮不显示。
- 长按 App 出现“120HZ高刷”，使用仪表盘图标（与“开机时打开”的电源图标区分），初始为
  “关”；开启后为“开”，偏好跨进程保留。
- 普通应用切换高刷后，点击说明弹窗的“确定”，弹窗和长按菜单会同时关闭，焦点回到
  桌面磁贴；开→关与关→开两个方向均已验证。`wiliwili` 测试前为“开”，测试后已恢复。
- 设备上的 `/vendor/etc/xgimisys/sys_pkg_hfr.json` 可读，当前含 14 个包。`应用中心`
  （`com.xgimi.newappmarket`）在该名单中，长按菜单固定显示“开”；点击后仅弹出“系统默认
  高刷模式 / 该应用由系统默认启用 120HZ 高刷模式，不支持调整。”，弹窗关闭后仍为“开”。
  启动后顶层是真实的 `com.xgimi.newappmarket/.module_appmarket.view.AppMarketActivity`，
  不是 BlackBox 的 `ProxyActivity`。芒果TV 的普通开关仍可正常切换，开启后仍经 BlackBox
  启动。
- 开启时 `芒果TV` 经 BlackBox 启动，顶层为
  `com.xgimi.uirefreshratetest/top.niunaijun.blackbox.proxy.ProxyActivity$P0`，
  虚拟应用正常渲染；关闭后再次启动为真实应用自己的 `ChannelHomeActivity`。
- BlackBox 自带的白底 `LauncherActivity` 启动页已关闭：`芒果TV` 热启动和
  `网易云音乐` 首次加入虚拟用户后的冷启动，录屏和顶层 Activity 采样中均未出现
  BlackBox 白底图标页；Aerial 直接进入 `ProxyActivity`，随后应用界面正常显示。
- 用临时自建测试 APK 验证副本更新：首次高刷启动显示 `version 1.0 / launches 1`；把原
  应用升级到 `2.0` 后，再次高刷启动显示 `version 2.0 / launches 2`，副本已更新且虚拟
  数据保留；同版本再次启动不重新安装。
- 卸载同步验证：Aerial 前台卸载源应用时立即清除高刷新选择并移除虚拟副本；从 debuggable
  构建直接确认虚拟数据目录已删除。Aerial 在后台时卸载、返回首页后也会完成清理；重新
  安装源应用后高刷新开关为“关”，重新开启后首次高刷启动从 `launches 1` 开始。
- BlackBox 的 `:black` 进程运行；设备已启用无障碍服务列表中没有 Aerial 的
  `HomeGuardService`。
- 默认桌面解析器、首次提示、角色弹窗和 App 菜单均可在遥控器方向键/OK/返回下操作。
- standard Debug 单元测试全套通过：468 个测试、0 失败、34 个跳过。跳过的都是本 fork
  有意关闭的 Home Guard 复活/绑定测试（`RevivalListenerTest`、`CecHomeDirectBootTest`
  的守护绑定用例）和上游自更新会话测试（`UpdateSessionTest`）。

说明：

- 本机是已受支持的极米 120 Hz 设备，所以“不支持设备”的弹窗不会在它上面自然触发；
  文案选择分支由 `XgimiStartupPromptsTest` 单测覆盖，通用 AlertDialog/冷启动提示流程由
  首次默认桌面提示验证。
- Release 使用调试签名；此 fork 适配极米全部支持 120 Hz 刷新率的投影仪，不保证其它厂商行为。

## 已知边界

- 按需求关闭了桌面守护，因此儿童/长辈模式里依赖守护的“拦住其他 App”会失去守护支持；
  桌面本身的限制仍存在。其它电视上原版的守护恢复/复活流程也被本 fork 关闭。
- 关闭了上游 Aerial 的在线更新：包名和签名与上游不同，不能直接应用上游 Release。
- 极米自定义系统设置没有标准的应用“所有文件访问权限”设置页；本阶段按需求未处理。
  高刷启动不依赖该权限，缺少时 BlackBox 会继续启动。
- 虚拟应用的首次加入、覆盖更新和卸载由 BlackBox Core 负责；fork 增加了版本比较与源应用
  卸载同步。未实现多用户实例，也未提供单独管理某个虚拟应用的界面。
- 若清除 Aerial 应用数据后系统仍保留其 HOME 角色但已重置首选记录，默认桌面入口会直接
  显示 ADB 手动方案（此时再次请求角色不会生效）；执行该命令即可恢复。
- 关闭默认桌面必须经过系统“默认主屏幕应用”页面选择另一个桌面，无法在应用内一键静默
  完成；这是 Android 对普通应用的权限限制，不是界面遗漏。
- 系统默认高刷名单只读取 `/vendor/etc/xgimisys/sys_pkg_hfr.json`；文件缺失、不可读或
  格式变化时按空名单处理，对应应用恢复普通可切换行为。
