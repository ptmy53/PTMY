# Dublaj TV entegrasyonu (fork)

Bu fork, Nuvio oynatıcısına Gemini Live Translate tabanlı canlı Türkçe dublaj ekler.
AudioPlaybackCapture kullanmaz: ses, oynatıcının kendi çözme hattından alınır
(`PlaybackAudioTap`), bu yüzden Android 9'da da çalışır.

## Eklenen dosyalar

```
app/src/main/java/com/nuvio/tv/ui/screens/player/dublaj/
  DublajConfig.kt    anahtar/model/etkin ayarları (SharedPreferences "dublaj")
  MonoResampler.kt   mono float PCM -> 16 kHz s16le
  DublajEngine.kt    Gemini Live Translate WebSocket (OkHttp) + 24 kHz AudioTrack
  DublajTaps.kt      AudioSink sarmalayıcı + PCM köprüsü + orijinal sesi kısma
```

## Değiştirilen dosyalar

- `PlayerRuntimeControllerInitialization.kt` (`buildAudioSink`): altyazı senkron tap'inin
  üzerine `DublajTaps.wrap(context, ...)` eklendi.
- `AudioSyncFallback.kt` (`release`): `DublajTaps.release()` eklendi.

## Yapılandırma

`SharedPreferences` dosyası: `dublaj.xml` (`api_key`, `enabled`, `model`).
Debug derlemede adb ile yazılabilir:

```bash
adb shell run-as com.nuvio.tv sh -c 'mkdir -p shared_prefs'
cat > dublaj.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
  <string name="api_key">AQ....</string>
  <boolean name="enabled" value="true" />
</map>
EOF
adb push dublaj.xml /data/local/tmp/dublaj.xml
adb shell run-as com.nuvio.tv cp /data/local/tmp/dublaj.xml shared_prefs/dublaj.xml
adb shell am force-stop com.nuvio.tv
```

## Derleme

```powershell
$env:JAVA_HOME = 'C:\Windows\Temp\opencode\jdk21\jdk-21.0.13.1+2'
.\gradlew.bat :app:assembleFullDebug
```

Çıktı: `app/build/outputs/apk/full/debug/app-full-debug.apk`
