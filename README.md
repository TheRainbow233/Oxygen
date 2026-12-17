# Oxygen-1.8.9

基于 Mixin 注入实现的 Minecraft 1.8.9 Forge 客户端。

中文 | [English](README_EN.md)

## 构建

> 必须使用 **JDK 8**（ForgeGradle 1.8.9 / Gradle 6.9.1 不支持更高版本）。

```bash
gradlew-jdk8.cmd clean build
```

- IDEA：`Settings → Build Tools → Gradle` 中将 **Gradle JVM** 设为 `1.8`。
- 若运行时提示缺少 coremod，添加 VM 参数：
  `-Dfml.coreMods.load=org.oxygen.injection.MixinLoader`
- 素材下载报错已在 `build.gradle` 的 `seedAssets` 中处理，无需额外配置。

## 项目结构

```
src/main/java      Java 源码与 Mixin
src/main/kotlin    Kotlin 源码
src/main/resources 资源、Mixin 配置与访问转换器
```

- 第三方库以独立 jar 形式嵌在产物 `META-INF/jar/` 下，由 `NestedJarLoader` 在启动时释放加载。
- 模块位于 `module/modules/<category>`，在 `ModuleManager` 注册，配置保存在 `run/Oxygen-1.8.9/`。
- 字体渲染位于 `gui/font/`，界面与毛玻璃效果基于 `FlatUi` / `BlurEngine`。

## 开发约定

详见 [AGENTS.md](AGENTS.md)。

## License

[GNU General Public License v3.0](LICENSE)
