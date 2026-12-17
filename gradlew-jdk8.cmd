@echo off
@rem ===========================================================================
@rem  gradlew-jdk8.cmd - run gradlew with JDK 8
@rem
@rem  Why: this project uses ForgeGradle 1.8.9 + Gradle 6.9.1, which can only run
@rem  on Java 8. If the default "java" on PATH is 9/11/17/21/25 the build dies
@rem  while reading settings.gradle with:
@rem      Unsupported class file major version 69
@rem
@rem  This wrapper sets JAVA_HOME for this one build only; it does not modify
@rem  any system environment variable.
@rem
@rem  Usage: replace "gradlew" with "gradlew-jdk8", e.g.
@rem      gradlew-jdk8.cmd build
@rem      gradlew-jdk8.cmd clean build setupDevWorkspace genIntellijRuns
@rem
@rem  JDK 8 lookup order:
@rem    1) JAVA8_HOME environment variable (set this to point at your own JDK 8)
@rem    2) %USERPROFILE%\.jdks\azul-1.8.0_514  (where IntelliJ puts downloaded JDKs)
@rem    3) %USERPROFILE%\.jdks\*1.8*
@rem    4) %ProgramFiles%\Java\jdk1.8*
@rem ===========================================================================

if "%OS%"=="Windows_NT" setlocal
set "JDK8="

if defined JAVA8_HOME if exist "%JAVA8_HOME%\bin\java.exe" set "JDK8=%JAVA8_HOME%"

if not defined JDK8 if exist "%USERPROFILE%\.jdks\azul-1.8.0_514\bin\java.exe" set "JDK8=%USERPROFILE%\.jdks\azul-1.8.0_514"

if not defined JDK8 for /d %%D in ("%USERPROFILE%\.jdks\*1.8*") do if exist "%%D\bin\java.exe" if not defined JDK8 set "JDK8=%%D"

if not defined JDK8 for /d %%D in ("%ProgramFiles%\Java\jdk1.8*") do if exist "%%D\bin\java.exe" if not defined JDK8 set "JDK8=%%D"

if not defined JDK8 goto noJdk8

echo [gradlew-jdk8] JAVA_HOME=%JDK8%
set "JAVA_HOME=%JDK8%"
call "%~dp0gradlew.bat" %*
exit /b %ERRORLEVEL%

:noJdk8
echo.
echo [ERROR] No JDK 8 found. This project cannot be built with a newer Java.
echo.
echo The "java" on your PATH right now is:
java -version
echo.
echo Fix this in either way:
echo   1. In IntelliJ IDEA use "Download JDK" and pick 1.8 (Azul Zulu / Temurin);
echo      it is installed under %USERPROFILE%\.jdks\ and this script will find it.
echo   2. Point JAVA8_HOME at an existing JDK 8 folder, for example:
echo        set JAVA8_HOME=C:\path\to\jdk1.8
echo      then run this script again.
echo.
exit /b 1
