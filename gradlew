#!/bin/sh
# Gradle wrapper 启动脚本（Linux / macOS）
# 显式寻找一个 JDK 21，因为 Minecraft 1.21.1 的开发环境需要 Java 21。
set -e

APP_HOME=$(cd "$(dirname "$0")" && pwd)
APP_BASE_NAME=$(basename "$0")
: "${GRADLE_USER_HOME:=$APP_HOME/.gradle-home}"
export GRADLE_USER_HOME

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVACMD="$JAVA_HOME/bin/java"
elif [ "$(uname)" = "Darwin" ] && [ -x "$(/usr/libexec/java_home -v 21 2>/dev/null)/bin/java" ]; then
    JAVACMD="$(/usr/libexec/java_home -v 21)/bin/java"
elif command -v java >/dev/null 2>&1; then
    JAVACMD=java
else
    echo "ERROR: 未找到 java，请设置 JAVA_HOME 指向 JDK 21。" >&2
    exit 1
fi

exec "$JAVACMD" $DEFAULT_JVM_OPTS $JAVA_OPTS $GRADLE_OPTS \
    -Dorg.gradle.appname="$APP_BASE_NAME" \
    -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
