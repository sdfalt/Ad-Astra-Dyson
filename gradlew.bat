@rem Gradle wrapper launcher (Windows). ASCII only: cmd.exe reads .bat in the OEM codepage.
@rem
@rem Differences from the official gradlew.bat:
@rem   * locates a JDK 21 explicitly (this machine has java 22 on PATH,
@rem     and Gradle 9 refuses to start on java 22)
@rem   * defaults GRADLE_USER_HOME to .gradle-home next to the project
@if "%DEBUG%"=="" @echo off

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.\
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

if not defined GRADLE_USER_HOME set "GRADLE_USER_HOME=%APP_HOME%.gradle-home"

set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if exist "%JAVA_EXE%" goto checkver
goto findjava

:findjava
for %%i in ("D:\java1" "F:\java21" "D:\jdk21" "C:\Program Files\Java\jdk-21") do (
    if exist "%%~i\bin\java.exe" (
        set "JAVA_HOME=%%~i"
        set "JAVA_EXE=%%~i\bin\java.exe"
        goto checkver
    )
)
echo ERROR: no JDK 21 found. Set JAVA_HOME to a JDK 21, or add its path to gradlew.bat. 1>&2
exit /b 1

:checkver
set JAVA_MAJOR=
for /f "tokens=3" %%v in ('"%JAVA_EXE%" -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VER=%%v"
if defined JAVA_VER (
    set "JAVA_VER=%JAVA_VER:"=%"
    for /f "tokens=1 delims=." %%m in ("%JAVA_VER%") do set "JAVA_MAJOR=%%m"
)
if not defined JAVA_MAJOR goto execute
if %JAVA_MAJOR% LSS 17 (
    echo ERROR: JAVA_HOME points at Java %JAVA_MAJOR%; Gradle needs 17 or newer. 1>&2
    exit /b 1
)

:execute
set "CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar"
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% -Dorg.gradle.appname=%APP_BASE_NAME% -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
