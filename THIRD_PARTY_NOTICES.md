# 第三方开源组件

RearCode 以 **GPL-3.0** 发布（见 [LICENSE](LICENSE)）。下面是本项目使用的第三方组件、它们的许可证以及版权归属。

| 组件 | 版本 | 用途 | 许可证 | 版权 |
|---|---|---|---|---|
| [Miuix](https://github.com/compose-miuix-ui/miuix)（`top.yukonga.miuix.kmp:miuix-android`） | 0.8.8 | 界面组件（卡片、开关、顶栏、对话框等） | Apache-2.0 | © compose-miuix-ui contributors |
| [Jetpack Compose](https://developer.android.com/jetpack/compose) / [AndroidX](https://developer.android.com/jetpack/androidx)（activity-compose、lifecycle-runtime-compose、compose-ui / foundation / runtime） | 见 `app/build.gradle.kts` | UI 框架与 Activity | Apache-2.0 | © The Android Open Source Project |
| [Material Icons Extended](https://fonts.google.com/icons)（`androidx.compose.material:material-icons-extended`） | 1.7.8 | 界面图标 | Apache-2.0 | © Google LLC |
| [Kotlin 标准库](https://kotlinlang.org/) | 见构建配置 | 语言运行时 | Apache-2.0 | © JetBrains s.r.o. |

Apache-2.0 许可证全文见 [`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt)。

## 说明

- 本项目**未修改**上述组件的源代码，只以依赖形式使用，因此无需声明修改。
- Apache-2.0 与 GPL-3.0 单向兼容：Apache-2.0 代码可以并入 GPL-3.0 项目，本项目据此发布。
- 构建工具（Gradle、Android Gradle Plugin、R8）只在编译阶段使用，不随应用分发，故不在上表中列出。
