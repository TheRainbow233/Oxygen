# Oxygen-1.8.9

A Minecraft 1.8.9 Forge utility client implemented with Mixin injection.

[中文文档](README.md) | English

## Build

> **JDK 8 is required** (ForgeGradle 1.8.9 / Gradle 6.9.1 does not support newer versions).

```bash
gradlew-jdk8.cmd clean build
```

- IDEA: set **Gradle JVM** to `1.8` under `Settings → Build Tools → Gradle`.
- If the coremod fails to load at runtime, add the VM option:
  `-Dfml.coreMods.load=org.oxygen.injection.MixinLoader`
- Asset download errors are handled by `seedAssets` in `build.gradle`; no extra setup is needed.

## Project Structure

```
src/main/java      Java sources and Mixins
src/main/kotlin    Kotlin sources
src/main/resources Assets, Mixin config and access transformer
```

- Third-party libraries are embedded as separate jars under `META-INF/jar/` and loaded at startup by `NestedJarLoader`.
- Modules live in `module/modules/<category>`, are registered in `ModuleManager`, and store configs in `run/Oxygen-1.8.9/`.
- Font rendering lives in `gui/font/`; UI and blur effects are built on `FlatUi` / `BlurEngine`.

## Development Conventions

See [AGENTS.md](AGENTS.md).

## License

[GNU General Public License v3.0](LICENSE)
