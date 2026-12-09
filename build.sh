#!/usr/bin/env bash
# AmazingLobby 一键构建: 编译 + 打包 jar
set -e
cd "$(dirname "$0")"

rm -rf build
mkdir -p build/classes
echo "== 编译 (Server-All.jar 仅编译期; snakeyaml 会打进插件 jar; libs/* 通配免跨平台分隔符问题) =="
javac -encoding UTF-8 -cp "libs/*" -d build/classes \
    src/main/java/com/cn/Dongdong365/amazinglobby/AmazingLobbyPlugin.java \
    src/main/java/com/cn/Dongdong365/amazinglobby/LobbyConfig.java

echo "== 放置 plugin.json + config.yml 模板到 jar 根目录 =="
cp src/main/resources/plugin.json build/classes/plugin.json
cp src/main/resources/config.yml build/classes/config.yml

echo "== 把 SnakeYAML 打进 build/classes (服务端不自带 YAML 解析器) =="
( cd build/classes && jar xf ../../libs/snakeyaml-2.2.jar && rm -rf META-INF )

echo "== 打包 AmazingLobby.jar (plugin.json + config.yml 置于 jar 根目录, 供框架发现插件) =="
jar cf build/AmazingLobby.jar -C build/classes .
echo "完成 -> build/AmazingLobby.jar"
echo "把 build/AmazingLobby.jar 放入服务端 plugins/ 目录, 重启服务端即可生效。"
echo "配置文件生成在 服务端工作目录/data/plugins/amazinglobby/config.yml (插件文件夹内, 非根目录)。"
