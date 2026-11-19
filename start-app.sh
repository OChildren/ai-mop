#!/bin/bash
# AI-MOP 应用启动脚本（M4-D2 定时补偿任务验证用）
# 关键点：
#  1. 用 Corretto 17 —— 项目 java.version=17，JDK23 编译产物可能有兼容问题
#  2. 不用 mvn spring-boot:run —— 它会解析 test 作用域依赖，离线仓库里缺 jar 会失败
#     改用 mvn dependency:build-classpath 生成 runtime classpath 后 java -cp 直接启动
export JAVA_HOME="/c/Users/liuxy/.jdks/corretto-17.0.14"
export PATH="$JAVA_HOME/bin:$PATH"
MVN="/d/Environment/apache-maven-3.8.5-bin/apache-maven-3.8.5/bin/mvn"
cd /d/ai-mop || exit 1

# 编译（离线模式，本地仓库已有依赖）
"$MVN" -q -o compile -DskipTests || exit 1

# 生成运行时类路径
"$MVN" -q -o dependency:build-classpath -Dmdep.outputFile=/tmp/cp.txt -DincludeScope=runtime || exit 1

CP="target/classes;src/main/resources;$(cat /tmp/cp.txt)"
exec "$JAVA_HOME/bin/java" -Dfile.encoding=UTF-8 -cp "$CP" com.aimop.AIMopApplication
