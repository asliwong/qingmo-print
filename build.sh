#!/bin/bash
set -e
# 按自己的环境改这两行，或用环境变量传进来
export JAVA_HOME=${JAVA_HOME:-/opt/jdk17}
SDK=${SDK:-/opt/android-sdk}
BT=$SDK/build-tools/34.0.0
PLAT=$SDK/platforms/android-34/android.jar
SRC=$(cd "$(dirname "$0")" && pwd)
OUT=$SRC/out
APK=$SRC/qingmo-print.apk

rm -rf $OUT && mkdir -p $OUT/compiled $OUT/classes $OUT/dex $OUT/gen

echo "[1/6] 编译资源"
$BT/aapt2 compile --dir $SRC/res -o $OUT/compiled/res.zip

echo "[2/6] 链接资源"
$BT/aapt2 link -o $OUT/base.apk \
  -I $PLAT \
  --manifest $SRC/AndroidManifest.xml \
  --java $OUT/gen \
  --min-sdk-version 24 --target-sdk-version 34 \
  --version-code 8 --version-name 1.7.1 \
  $OUT/compiled/res.zip

echo "[3/6] 编译 Java"
find $SRC/src $OUT/gen -name "*.java" > $OUT/sources.txt
$JAVA_HOME/bin/javac -source 11 -target 11 -encoding UTF-8 -nowarn \
  -classpath $PLAT -d $OUT/classes @$OUT/sources.txt

echo "[4/6] 转 dex"
$BT/d8 --release --min-api 24 --lib $PLAT --output $OUT/dex $(find $OUT/classes -name "*.class")

echo "[5/6] 打包"
cp $OUT/base.apk $OUT/unsigned.apk
(cd $OUT/dex && zip -q -u $OUT/unsigned.apk classes.dex)
$BT/zipalign -f 4 $OUT/unsigned.apk $OUT/aligned.apk

echo "[6/6] 签名"
KS_PASS=${KS_PASS:-android}
if [ ! -f $SRC/keystore.jks ]; then
  $JAVA_HOME/bin/keytool -genkeypair -keystore $SRC/keystore.jks -alias qingmo \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=Qingmo Print, O=Qingmo, C=CN" >/dev/null 2>&1
fi
$BT/apksigner sign --ks $SRC/keystore.jks --ks-pass pass:"$KS_PASS" \
  --key-pass pass:"$KS_PASS" --out $APK $OUT/aligned.apk
$BT/apksigner verify --print-certs $APK | head -3
echo "✅ $APK  $(du -h $APK | cut -f1)"
