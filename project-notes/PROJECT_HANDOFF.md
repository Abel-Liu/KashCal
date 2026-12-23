# KashCal 项目交接记录

更新日期：2026-12-16（Asia/Shanghai）。本文件记录聊天中的重要背景，并非实时状态；继续工作时以实际代码、Git 和设备证据为准。长期操作规则见根目录 `AGENTS.md`。

## 项目与仓库

- 项目名 KashCal，应用显示名“开序历”，包名 `org.onekash.kashcal`。
- 用户仓库 origin：`https://github.com/Abel-Liu/KashCal.git`。
- 原作者仓库 source：`https://github.com/KashCal/KashCal.git`。
- 用户长期在 main 开发，希望以后向上游贡献功能，同时不带入个人 `build.yml` 修改。聊天曾讨论分支拆分，用户认为繁琐，尚未确定执行方案。

## 主要定制与回归检查清单

下列项目用于后续合并和相关修改时检查，不要求每次任务都运行全部检查。

- 农历是设置中的可选显示项，在日期数字下以较小、较浅文字显示；春节、中秋、除夕等节日当天优先显示节日名称。
- 中国放假和调休在日期右上角显示“休／班”，班用蓝色。用户希望未来国务院安排可以更新；实际更新机制需要检查现有实现，不能仅据聊天认为已完成自动更新。
- 联系人生日支持真我 GT8 的农历生日，含带年份和不带年份情况；中文标题避免出现“第第”。
- 月视图切换月份使用上下滑动；根据实际周数减少底部空白。月视图、月（完整）视图的年月标题点击后进入年视图。
- 点击事件直接进入编辑页。重复事件编辑时保留正确的起止时间与时长。
- 编辑／新建事件页：标题字体和元素上下间距缩小，移除标签及日程颜色选项；开始／结束位于日历与时间选择之间；地址或链接在备注上方、同一区域；底部固定删除和保存两个按钮，保存较宽。
- 提醒快捷项为 0m、5m、15m、1d；默认提醒曾改为 5 分钟，继续修改时核对代码和已有用户设置的区别。
- 月视图和日程视图下方事件卡片的上下内边距、卡片间距缩小。
- 移除多个页面左上角重复日历图标；移除右上菜单“最近”更改入口和顶部头像区域、左抽屉“计划本”入口，以及洞察、年度回顾入口。只移除入口的项目不要误删其底层功能。
- 原有“今天的日期”图标选项及原图标恢复保留。自定义桌面快捷方式作为独立选项，显示星期、日期和农历，桌面文字为“日历”，采用扁平风格。
- 默认应用图标采用用户参考的日历图形，不显示固定数字 31；应用图标及自定义快捷方式支持跟随系统深浅色。桌面快捷方式需尽量在跨日后刷新，保留此前增加的刷新机制；具体后台刷新时机需检查代码与设备限制。
- 会议链接识别需兼顾编辑页入口以及 Outlook／Teams 的 HTML 备注；不要让原始 HTML 直接占据备注显示，其他会议类型也需保留识别能力。

## 农历数据与联系人生日

代码入口：

- `app/src/main/kotlin/org/onekash/kashcal/ui/util/ChineseLunarDate.kt`
- `app/src/main/kotlin/org/onekash/kashcal/ui/util/ChineseLunarMonthStarts.kt`
- `app/src/main/kotlin/org/onekash/kashcal/data/contacts/ContactLunarBirthday.kt`

当前按月首日期表查找农历日期。月首表注释注明来源为香港天文台公历与农历日期对照表，接口支持公历 1901–2100 年；1900 年尾部有用于边界转换的推定记录。不要将此写成所有年份、所有边界绝对无误，也不要退回针对个别年份打补丁的方式。更换数据源时记录来源、覆盖范围、生成方式并做边界验证。来源：<https://www.hko.gov.hk/sc/gts/time/conversion1_text.htm>。

用户提供并确认过真我 GT8 联系人导出样例：

- 农历生日类型为 `1000`。
- 有年份时，生日值保存转换后的公历日期；已确认 `20000912` 对应农历 2000 年八月十五。
- 无年份时，`1900` 是占位年份，后面的月日已经是农历；例如 `19000906` 表示无年份农历九月初六。不能先按真实公历 1900 年解析转换；农历二月三十等也不能先交给公历日期校验。
- 当前生日策略：该年没有对应闰月则取普通月；没有三十则取该月最后一天。此为当前行为，修改需明确影响。

## 提醒修复与真我设备实测

用户曾反复遇到 iCloud 事件漏提醒，包含在 KashCal 内新建、提前 5 分钟提醒的事件，也可能涉及其他地方修改事件时间后同步。

已做过的代码修复包括：事件推后几小时／一天后的提醒恢复，以及同步中断或未返回变化列表时仍按数据库恢复提醒。相关提交可从 Git 历史定位：`df8dfeb9`（同步后的提醒恢复）。后续排查先检查现有逻辑，不要重复假定此前没有修复。

提醒刷新后台任务当前间隔为 1 小时，并保留 `requiresBatteryNotLow(true)`。用户明确要求恢复低电量限制、去掉额外增加的诊断日志；不要为排查长期留下大量日志。

2026-12-15 的真我 GT8（RMX6699）实测结论：

- 通知权限、精确闹钟权限和后台电池设置正常，仍可能被厂商自启动限制拦截。
- 进程结束后，系统日志曾明确显示 Oplus 启动管理阻止 `ReminderAlarmReceiver` 启动；数据库提醒保持 PENDING。
- 用户随后亲自在手机上开启了“开序历”的自启动。再次测试进程结束后的闹钟，系统成功冷启动接收器并发送通知，提醒记录进入 FIRED。
- 用户于 2026-12-16 更新现状：允许应用自启动后，漏通知问题暂时解决，尚未反馈再次遗漏。后续按此现状继续，不要把历史遗漏描述为仍在持续。
- 历史成功测试仍比预定时间延迟约 95 秒，这是此前的实测记录，并不代表用户当前仍遇到延迟；不要据此声称已保证所有设备准点。
- 区分应用调度错误、同步恢复问题、厂商禁止启动以及系统延迟。检查真实 AlarmManager、提醒记录、接收器与通知证据，不能仅凭已打开过 app 判定调度正常。

不要保存联系人、日历数据库、完整私人日志或设备标识作为长期记忆。后续手机操作仍按具体任务授权执行。

## 本机构建环境

2026-12-16 已成功本机构建 `assembleDebug`：

- macOS Apple Silicon；JDK 21 为 Amazon Corretto，路径 `/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home`。
- Android SDK 根目录 `/opt/homebrew/share/android-commandlinetools`。
- 已安装 SDK 平台 `platforms/android-36`、`platforms/android-37.0`。API 37 的实际安装包名带 `.0`，不能使用此前失败的 `platforms/android-37` 安装命令。
- 本次构建使用 Gradle wrapper 9.9.1、AGP 9.4.0、compileSdk／targetSdk 37、Build Tools 36.0.0、Java 21；后续以项目文件为准，不要为了本机环境随意降低项目版本。
- 同机还有 nx2android 使用的 Java／NDK 等依赖，可共用 SDK 根目录。KashCal 本次构建不需要额外 NDK 或模拟器。每个项目显式选择所需版本，避免全局切换破坏另一项目。
- Codex 进程继承的 JAVA_HOME 可能仍指向旧版，即使终端已更新；构建时显式指定 JDK 21。

基本构建命令：

```sh
JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home \
ANDROID_HOME=/opt/homebrew/share/android-commandlinetools \
./gradlew assembleDebug --no-daemon
```

本次首次依赖下载需要显式让 Gradle 使用电脑已有代理：

```sh
JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home \
ANDROID_HOME=/opt/homebrew/share/android-commandlinetools \
GRADLE_USER_HOME=/private/tmp/kashcal-sync-reminder-gradle \
./gradlew assembleDebug --no-daemon \
  -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=10808 \
  -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=10808
```

代理地址仅是本次机器配置，使用前确认代理仍在运行；不要写死到共享构建配置。`/private/tmp` 的 Gradle 缓存可能被清理，不能视为长期安装位置。正常情况下使用默认 Gradle 缓存即可。

输出原路径为 `app/build/outputs/apk/debug/app-debug.apk`，交付命名为同目录 `KashCal.apk`。构建后用 Build Tools 的 `aapt dump badging` 和 `apksigner verify --print-certs` 检查包信息与签名。

## 签名与交接时状态

- 2026-12-23 本机使用 `zsh .gradle/local-tools/sign-kashcal.zsh` 从项目根目录的 `kashcal-signing.properties` 逐行读取 DEBUG_KEY_ALIAS、DEBUG_KEYSTORE_PASSWORD、DEBUG_KEY_PASSWORD。等号后直接填写原值，不加引号，私钥密码留空则使用密钥库密码。文件明文保存，权限 600，Git 忽略。脚本仅在本机，执行 assembleDebug、签名验证及复制 KashCal.apk。版本号仍需在脚本外按发布任务提升一次。

- GitHub 构建使用 DEBUG_KEYSTORE_BASE64、DEBUG_KEYSTORE_PASSWORD、DEBUG_KEY_ALIAS、DEBUG_KEY_PASSWORD 四个 Actions secrets；Gradle 接收解码后的 DEBUG_KEYSTORE_FILE 及其余三个环境变量。
- 用户已提供 GitHub 打包使用的签名文件路径：`/Users/abel/Library/CloudStorage/OneDrive-个人/worksync/filesync/github-build-key/kashcal.keystore`。以后本机构建使用此文件，对应 `DEBUG_KEYSTORE_FILE`；包含中文的路径在 shell 中需正确引用。此为本机路径，不要写死到共享 CI 配置中。
- 2026-12-23 已配置本机签名，853 版 APK 使用指定文件构建并通过签名校验，未与 GitHub APK 进行证书比对。
- 2026-12-16 历史记录：当时密码和别名尚未配置；路径是用户提供的信息，尚未验证文件可用性或与 GitHub APK 的证书一致。OneDrive 文件使用前需确认已下载到本机。本次本机构建时没有配置这些签名环境变量，APK 使用自动生成的 Android Debug 签名，不能保证覆盖 GitHub 版本；后续本机构建应配置同一密钥并核对证书。不应引导用户卸载应用来掩盖签名不一致。
- 本次本机调试 APK 的签名 SHA-256 为 `9a7e2fa03288d163771b4b5890d292ee685485c16f55032feaae4dbcecebb1f9`（公开证书指纹，不是私钥）。
- 交接时本机 APK 构建成功、签名校验成功。本次没有运行完整测试套件，也没有安装到手机。

