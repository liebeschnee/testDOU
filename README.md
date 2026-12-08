# XR Flash 专项测试（TestU / BSP 分支）

Android 端存储器专项测试 App：用例来自 `XR_flash专项测试报告_V2.1.xlsx` 的
`AutoTestTool测试工具` 分类，App 内勾选执行、逐项设置轮数、导出 HTML 报告；
其中「突然掉电测试」参考 Reboot 项目，在写入大文件过程中触发系统重启，
开机后自动校验并续跑剩余轮次。

- 应用名：XR Flash 专项测试
- 包名 / applicationId：`com.memorytest.monitor`
- 最低版本：Android 6.0（API 23）；targetSdk 34
- 签名：平台签名（仓库根目录 `platform.jks`，别名 `platform`，口令 `android`）
  ——掉电测试需要 `android.uid.system` + `REBOOT` 权限，普通签名无法安装/重启

---

## 1. 功能

| 模块 | 做什么 |
| --- | --- |
| 用例清单 | 17 条用例（12 自动 / 5 手工），来自 Excel 的 AutoTestTool 区块；点标题看目的/步骤/预期 |
| 参数与轮数 | 顶部设置文件数/线程/秒数；每个用例行单独设置「轮次」 |
| 自动执行 | 文件创建删除、文件夹删除、随机/顺序读写、文件夹跳变、多线程写、读写混合、寿命、睡眠唤醒、新版寿命、文件系统同步、MD5 校验 |
| 掉电重启测试 | 单独勾选运行：写入 64MB 大文件 → 写入过程中 `PowerManager.reboot()` → 开机校验 → 自动下一轮，直到设定位数 |
| HTML 报告 | 导出 PASS/FAIL/步骤/实际结果到应用外部私有目录 |

手工项（依赖现场操作，App 内展示步骤、不自动执行）：突然掉电测试以外的
文件损坏校验、FLASH专项自检的 内存填充 / 手机模块操作 / 自动关开机并检测。
其中「突然掉电测试」已实现为自动重启流程（见下）。

---

## 2. 掉电重启测试

流程（状态经 `SharedPreferences` 跨重启持久化）：

1. 勾选「突然掉电测试（单独测试）」并设置轮次 → 开始。
2. `PowerCutService`（前台服务）逐 8MB 写入确定性内容的大文件，
   写到 **64MB（写入过程中）** 时调用 `PowerManager.reboot("flash_powercut_test")`。
3. 设备重启；`FlashBootReceiver` 收到 `BOOT_COMPLETED`，拉起主页。
4. `PowerCutHelper.onBootResume()` 校验前 32MB 内容是否与写入 pattern 一致，
   记录该轮 PASS/FAIL；未到总轮数则自动开始下一轮，循环。
5. 全部完成后写入最终 PASS/FAIL 与日志，导出报告时合并该结果。

> 因会触发真实重启，掉电测试**必须单独运行**（与其他用例同时勾选会提示）。
> 需平台签名 + REBOOT 权限，否则 `reboot()` 失败并在日志/报告中记录原因。

---

## 3. 目录结构

```
TestU/
├─ XR_flash专项测试报告_V2.1.xlsx      # 用例来源
├─ gen_flash_cases.py                  # 解析 Excel → 生成 FlashCases.java
├─ platform.jks                        # 平台签名（必须）
└─ app/src/main/
   ├─ AndroidManifest.xml              # sharedUserId / REBOOT / 开机广播 / 前台服务
   ├─ java/com/xr/flash/
   │  ├─ FlashCases.java               # 由 gen_flash_cases.py 生成，勿手工改
   │  ├─ FlashTestActivity.java        # 入口：清单/参数/执行/结果/报告
   │  ├─ FlashTestEngine.java          # 各自动用例的执行实现
   │  ├─ FlashReport.java              # HTML 报告导出
   │  ├─ FlashState.java               # 掉电测试持久化状态
   │  ├─ PowerCutHelper.java           # 写入 pattern / 校验 / 续跑
   │  ├─ PowerCutService.java          # 前台服务：写大文件并触发重启
   │  └─ FlashBootReceiver.java        # 开机广播：续跑掉电测试
   └─ res/
      ├─ layout/activity_flash_test.xml
      ├─ drawable/flash_case_row.xml
      └─ values/ (strings / themes)
```

---

## 4. 编译

```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:assembleRelease
```

debug/release 均使用 `platform.jks` 签名，产物：

- `app\build\outputs\apk\debug\app-debug.apk`
- `app\build\outputs\apk\release\app-release.apk`

换设备时用 `-Pks=<keystore> -PksAlias=<alias> -PksPass=<pass> -PksKeyPass=<keypass>` 覆盖签名。

---

## 5. 调整用例

1. 修改 `XR_flash专项测试报告_V2.1.xlsx` 或 `gen_flash_cases.py` 的
   `EXEC_MAP`（标题 → 执行键 / 是否自动 / 默认轮数）。
2. 重新生成：`python gen_flash_cases.py`
3. 重新编译 APK。
