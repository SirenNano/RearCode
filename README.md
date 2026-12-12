# RearCode · 背屏付款码

**必须要有ROOT权限才能运行！！**（理论上临时ROOT也可以）

点一下桌面小组件，支付宝付款码直接出现在手机背屏上；正屏不变、不打开UI界面、不留后台

本意是我觉得原版的双击电源键打开付款码会顶掉打开手电筒这个很好用的功能，为了一个付款码不太值当，找了找GitHub好像没有类似的解决方案，因此开发了这么一个小程序

## 功能

- **小组件一键投放**：点桌面小组件 → 付款码出现在背屏 → 进程立即退出，可设置投放完成后弹一条通知。或者也可以点开app首页投放，我觉得小组件会更方便点
- 深浅色跟随系统，界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix)

## 未来可能的更新/不会更的内容

- 或许会加个支付宝乘车码？有需要的话可以给我提一个Issues

- 尝试过上岛，但是小米有白名单机制，只有白名单的应用有超级岛权限，如果一定要上的话就必须要Hook系统，不打算做
- 负一屏依旧白名单，搞不了
- 微信没有官方的背屏实现方式，因此不会对微信做相关的功能

## 环境要求

| 项目 | 要求 |
|---|---|
| 机型 | 小米17及以上带背屏的手机 |
| 权限 | 必须拥有ROOT权限！ |
| 支付宝 | ≥ 12.12.12.8000 |

已在小米 17 Pro Max（Android 17 / HyperOS 4.0.6.0 / KernelSU）上测试

## 隐私

网络请求为访问 GitHub API 检查更新，可以在应用里关掉

## 权限

把应用的 Activity 投到副屏（`display 1`）需要ROOT级权限。本软件不读写任何系统文件或HOOK任何程序。

## 构建

用 Gradle 构建：`./gradlew :app:assembleRelease`，环境与依赖见 `app/build.gradle.kts`。

## License

[GNU General Public License v3.0](LICENSE) © 2026 SirenNano

第三方开源组件及许可证见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。