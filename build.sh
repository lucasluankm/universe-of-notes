#!/usr/bin/env bash
# Build do APK "Universe of Notes" sem Gradle:
#   aapt2 (recursos+manifesto) -> javac -> d8 (dex) -> zipalign -> apksigner (debug)
#
# Pré-requisitos (em ~/workspace/tools, os mesmos do APK do Roda no meu PC?):
#   - JDK 17                      -> ~/workspace/tools/jdk
#   - Android platform 34         -> ~/workspace/tools/android-sdk/platforms/android-34
#   - Android build-tools 34.0.0  -> ~/workspace/tools/android-sdk/build-tools/34.0.0
set -euo pipefail

cd "$(dirname "$0")"
JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk}"
ANDROID_SDK="${ANDROID_SDK:-$HOME/workspace/tools/android-sdk}"
BT="$ANDROID_SDK/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK/platforms/android-34/android.jar"
OUT_DIR="${OUT_DIR:-$HOME/workspace/your_files/what-was-playing-apk}"
KEYSTORE="${KEYSTORE:-$HOME/workspace/tools/debug.keystore}"
APK="$OUT_DIR/Universe-of-Notes.apk"

export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

rm -rf build
mkdir -p build/compiled build/classes build/dex "$OUT_DIR"

echo "== testes JVM (dedup + snapshot + PKCE + mescla + posicao + agrupamento + batalha + etiquetas + capas + ordenacao + wrapped + historico + atualizacao) =="
mkdir -p build/test-classes
javac -encoding UTF-8 -d build/test-classes \
  src/com/lucas/whatwasplaying/DedupEngine.java \
  src/com/lucas/whatwasplaying/Pkce.java \
  src/com/lucas/whatwasplaying/MesclaRadar.java \
  src/com/lucas/whatwasplaying/PosicaoTela.java \
  src/com/lucas/whatwasplaying/AgrupamentoRadar.java \
  src/com/lucas/whatwasplaying/BatalhaMusicas.java \
  src/com/lucas/whatwasplaying/EtiquetasContexto.java \
  src/com/lucas/whatwasplaying/EndpointsSpotify.java \
  src/com/lucas/whatwasplaying/CapasRadar.java \
  src/com/lucas/whatwasplaying/OrdenacaoBiblioteca.java \
  src/com/lucas/whatwasplaying/WrappedDados.java \
  src/com/lucas/whatwasplaying/HistoricoImport.java \
  src/com/lucas/whatwasplaying/AtualizacaoGithub.java \
  src/com/lucas/whatwasplaying/GruposRecentes.java \
  src/com/lucas/whatwasplaying/TocandoAgora.java \
  tests/DedupTest.java tests/SnapshotTest.java tests/PkceTest.java tests/MesclaTest.java tests/PosicaoTelaTest.java tests/AgrupamentoTest.java tests/BatalhaTest.java tests/EtiquetasContextoTest.java tests/CapasRadarTest.java tests/OrdenacaoBibliotecaTest.java tests/WrappedTest.java tests/HistoricoImportTest.java tests/AtualizacaoGithubTest.java tests/GruposRecentesTest.java tests/TocandoAgoraTest.java
java -cp build/test-classes DedupTest | tail -2
java -cp build/test-classes SnapshotTest assets/snapshot.json | tail -3
java -cp build/test-classes PkceTest | tail -2
java -cp build/test-classes MesclaTest assets/radar-muse.json | tail -4
java -cp build/test-classes PosicaoTelaTest | tail -2
java -cp build/test-classes AgrupamentoTest assets/radar-muse.json | tail -6
java -cp build/test-classes BatalhaTest | tail -3
java -cp build/test-classes EtiquetasContextoTest | tail -3
java -cp build/test-classes CapasRadarTest | tail -2
java -cp build/test-classes OrdenacaoBibliotecaTest | tail -2
java -cp build/test-classes WrappedTest | tail -2
java -cp build/test-classes AtualizacaoGithubTest | tail -2
java -cp build/test-classes GruposRecentesTest | tail -2
java -cp build/test-classes TocandoAgoraTest | tail -2
# Parser do histórico: arquivo pessoal local se existir
# (só contagens no log); sem ele, sintético.
HISTORICO_REAL="$HOME/workspace/your_files/what-was-playing-apk/historico-spotify-2026.json"
if [ -f "$HISTORICO_REAL" ]; then
  java -cp build/test-classes HistoricoImportTest "$HISTORICO_REAL" | tail -3
else
  java -cp build/test-classes HistoricoImportTest | tail -2
fi

echo "== aapt2 compile (recursos) =="
"$BT/aapt2" compile --dir res -o build/compiled/res.zip

echo "== aapt2 link (manifesto + assets) =="
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  -A assets \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 37 --version-name 2.23 \
  -o build/unsigned.apk \
  build/compiled/res.zip

echo "== javac =="
find src -name '*.java' > build/sources.txt
javac -source 8 -target 8 -encoding UTF-8 \
  -bootclasspath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "== d8 (dex) =="
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 \
  --output build/dex \
  $(find build/classes -name '*.class')

echo "== empacotar classes.dex =="
cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes.dex)

echo "== zipalign =="
"$BT/zipalign" -f 4 build/with-dex.apk build/aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  echo "== gerando chave debug =="
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

echo "== apksigner (debug) =="
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$APK" \
  build/aligned.apk

echo "== verificação =="
"$BT/apksigner" verify --verbose "$APK" > build/verify.txt
sed -n '1,5p' build/verify.txt
"$BT/aapt2" dump badging "$APK" > build/badging.txt
sed -n '1,10p' build/badging.txt
"$BT/aapt2" dump permissions "$APK"
cp "$APK" "$OUT_DIR/UniverseOfNotes-v2.23.apk"
ls -lh "$APK" "$OUT_DIR/UniverseOfNotes-v2.23.apk"
sha256sum "$APK"
echo "OK: $APK"
