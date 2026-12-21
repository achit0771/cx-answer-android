# 识屏刷题（CxAnswer）

学习通「自动识屏 + 自动刷题」安卓端 App。基于无障碍服务读取答题页面语义树，结合本地题库缓存与 DeepSeek 大模型自动作答。

> **免责声明**：本项目仅用于个人日常测验 / 章节习题辅助与技术学习，**不用于考试、学分考核等场景**。使用后果由使用者自行承担。

## 功能

- 无障碍服务读取题目与选项（`AccessibilityNodeInfo` 语义树，免 root、免截图 OCR）
- 三层答题命中：本地 Room 题库缓存 → DeepSeek LLM 作答 → 不确定不答
- 悬浮窗显示答案与来源，支持一键开启自动点击（拟人化随机延迟）
- Jetpack Compose 主界面（填 API Key、开关、日志）
- 字体加密解密占位接口（后续接映射表）

## 技术栈

- Kotlin + Jetpack Compose
- AccessibilityService（取题 + 点击）
- Room (SQLite) 本地题库缓存
- OkHttp（DeepSeek `/chat/completions`）
- minSdk 26 / targetSdk 34

## 构建

要求：JDK 17+、Android SDK（platform 34）。

```bash
./gradlew assembleDebug    # Linux / macOS
gradlew.bat assembleDebug  # Windows
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

## 安装与使用

1. 安装 APK（`adb install app-debug.apk` 或手机直接安装）。
2. 打开 App → 填入 DeepSeek API Key → 保存。
3. App 内「开启无障碍服务」→ 系统设置里找到「识屏刷题·无障碍取题服务」→ 打开。
4. App 内「开启悬浮窗」→ 允许「显示在其他应用上层」。
5. 打开学习通进入答题页，悬浮窗显示答案；勾选「自动点击」可自动作答。

答案来源：`CACHE`（本地命中，最准）/ `LLM`（DeepSeek）/ `不确定`（需人工作答）。

## 已知限制（第一版）

- 字体解密为占位接口，学习通自定义字体置换的题目可能读到乱码（标记「需解密」，不阻塞主流程）。
- 取题为通用启发式，需真机实测调优。
- 仅支持客观单选；多选/判断/填空待加。
- 未做多采样投票、选项乱序对齐、拟人化参数面板。

## 参考项目

- [Samueli924/chaoxing](https://github.com/Samueli924/chaoxing)
- [DaRin1403/xuexitong-autostudy](https://github.com/DaRin1403/xuexitong-autostudy)
- [tzg-nz/ChaoxingAuto](https://github.com/tzg-nz/ChaoxingAuto)
- [227547089/HanakoAI-accessibility-reader](https://github.com/227547089/HanakoAI-accessibility-reader)

## License

[MIT](LICENSE)
