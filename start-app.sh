#!/usr/bin/env bash
# AI-MOP 启动脚本：编译项目后直接使用运行时 classpath 启动。
# 适用于本地测试依赖不完整、无法使用 mvn spring-boot:run 的场景。
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$SCRIPT_DIR"

# 可选读取 .env 并导出变量；.env 中的值会覆盖已有的同名环境变量。
if [[ -f "$PROJECT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$PROJECT_DIR/.env"
  set +a
fi

: "${JAVA_HOME:?请设置 JAVA_HOME，指向 JDK 17}"
: "${MYSQL_PASSWORD:?请设置 MYSQL_PASSWORD，可在 .env 或运行环境中配置}"
: "${JWT_SECRET:?请设置 JWT_SECRET，可在 .env 或运行环境中配置}"

JAVA_BIN="${JAVA_HOME%/}/bin/java"
MVN="${MVN:-mvn}"
MAVEN_ARGS="${MAVEN_ARGS:--o}"
MAIN_CLASS="${MAIN_CLASS:-com.aimop.AIMopApplication}"

if [[ ! -x "$JAVA_BIN" && ! -f "$JAVA_BIN" ]]; then
  echo "找不到 Java：$JAVA_BIN" >&2
  exit 1
fi

if ! command -v "$MVN" >/dev/null 2>&1 && [[ ! -x "$MVN" ]]; then
  echo "找不到 Maven：$MVN；请设置 MVN 环境变量" >&2
  exit 1
fi

# Windows classpath 使用分号，Linux / macOS 使用冒号。
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) PATH_SEPARATOR=';' ;;
  *) PATH_SEPARATOR=':' ;;
esac

cd "$PROJECT_DIR"

# MAVEN_ARGS 允许覆盖默认的离线模式；需要联网时设置 MAVEN_ARGS=""
# shellcheck disable=SC2086
"$MVN" $MAVEN_ARGS -q compile -DskipTests
# shellcheck disable=SC2086
"$MVN" $MAVEN_ARGS -q dependency:build-classpath \
  -Dmdep.outputFile="$PROJECT_DIR/target/runtime-classpath.txt" \
  -DincludeScope=runtime

CLASSPATH="target/classes${PATH_SEPARATOR}src/main/resources${PATH_SEPARATOR}$(cat "$PROJECT_DIR/target/runtime-classpath.txt")"

exec "$JAVA_BIN" -Dfile.encoding=UTF-8 -cp "$CLASSPATH" "$MAIN_CLASS"
