#!/usr/bin/env bash
# 构建 BattleCity1990 Android APK（原工程为 Eclipse/Ant 时代 target=android-8，无 Gradle 配置）
#
# 本目录是 ../BattleCity1990 的构建副本，已做以下必要修正（原始工程无法被新版工具链直接构建）：
#   1. res/drawable 下 about.ico / menu.ico -> about.png / menu.png（menu.xml 引用 @drawable/about、@drawable/menu）
#   2. res/drawable/endstage.PNG -> endstage.png（aapt2 不接受大写扩展名，代码引用 R.drawable.endstage）
#   3. 删除 res/drawable* 下的 .ico / Thumbs.db 等非法资源文件
#   4. 源码 GBK -> UTF-8（原工程混合编码，javac 无法统一处理）
#   5. Map.java: org.apache.http.util.EncodingUtils -> new String(bytes, "UTF-8")（Android 9+ 已移除 Apache HTTP）
#   6. AndroidManifest.xml: minSdkVersion 6 -> 9，新增 targetSdkVersion 30
#      （Android 14 起不允许安装 targetSdk < 23 的应用；保持在 30 可避开 31+ 的 exported/蓝牙运行时权限强制要求）
#
# 用法: ./build.sh   输出: ./BattleCity1990.apk
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}"
BUILD_TOOLS="$(ls -d "$SDK"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
PLATFORM_DIR="$(ls -d "$SDK"/platforms/android-*/ 2>/dev/null | sort -V | tail -1)"
ANDROID_JAR="${PLATFORM_DIR}android.jar"
AAPT2="${BUILD_TOOLS}aapt2"
D8="${BUILD_TOOLS}d8"
ZIPALIGN="${BUILD_TOOLS}zipalign"
APKSIGNER="${BUILD_TOOLS}apksigner"

[ -f "$ANDROID_JAR" ] || { echo "找不到 android.jar: $ANDROID_JAR"; exit 1; }

echo "==> 1/6 编译资源 (aapt2 compile)"
rm -rf build && mkdir -p build/gen build/classes build/dex
"$AAPT2" compile --dir res -o build/res.zip

echo "==> 2/6 链接资源 + 生成 R.java (aapt2 link)"
"$AAPT2" link -o build/base.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -R build/res.zip \
  --auto-add-overlay \
  --java build/gen \
  --min-sdk-version 9 \
  --target-sdk-version 30 \
  --version-code 1 \
  --version-name 1.0

echo "==> 3/6 编译 Java (javac --release 8)"
javac --release 8 -encoding UTF-8 -nowarn \
  -d build/classes -classpath "$ANDROID_JAR" \
  $(find src build/gen -name '*.java')

echo "==> 4/6 生成 dex (d8)"
find build/classes -name '*.class' > build/classlist.txt
"$D8" --release --min-api 9 --lib "$ANDROID_JAR" \
  --output build/dex $(cat build/classlist.txt)

echo "==> 5/6 打包并 zipalign"
cp build/base.apk build/unsigned.apk
( cd build/dex && zip -q ../unsigned.apk classes.dex )
"$ZIPALIGN" -f -p 4 build/unsigned.apk build/aligned.apk

echo "==> 6/6 签名 (debug keystore)"
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore \
    -storepass android -keypass android \
    -alias androiddebugkey \
    -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000
fi
"$APKSIGNER" sign \
  --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey \
  --out BattleCity1990.apk build/aligned.apk

"$APKSIGNER" verify --print-certs BattleCity1990.apk | head -2
echo "完成: $(pwd)/BattleCity1990.apk"
