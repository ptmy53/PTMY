# Dublaj özelliği (PTMY fork)

PTMY, Nuvio oynatıcısına **Gemini Live Translate** tabanlı canlı Türkçe dublaj ve
altyazı seslendirme (TTS) özellikleri ekler. `AudioPlaybackCapture` kullanmaz: ses,
oynatıcının kendi çözme hattından alınır (`PlaybackAudioTap`), bu yüzden Android 9'da da çalışır.

## Modlar

| Mod | Anahtar değeri | Ne yapar |
|---|---|---|
| Canlı dublaj | `live` | Yayın sesini gerçek zamanlı çevirir ve Türkçe seslendirir (Gemini Live) |
| Altyazı TTS | `tts` | Altyazıları cihazın TTS motoruyla okur (anında, kotasız) |
| Altyazı Gemini | `tts-gemini` | Altyazıları Gemini TTS ile daha doğal sesle okur (kotaya tabi) |

## Gemini API anahtarı alma

1. Tarayıcıdan [Google AI Studio](https://aistudio.google.com/) adresine git ve Google hesabınla giriş yap.
2. **Get API key** (veya `https://aistudio.google.com/apikey`) sayfasını aç.
3. **Create API key** ile yeni bir anahtar oluştur (gerekirse bir Google Cloud projesi seç).
4. Çıkan `AQ...` ile başlayan anahtarı kopyala. Bu anahtar senin kişisel anahtarındır: kimseyle paylaşma, uygulamaya gömme.

Not: Canlı dublaj ve Gemini TTS, anahtarının bulunduğu projede Gemini API erişiminin açık
olmasını ve kotanın olmasını gerektirir. Kota/hız limitleri Google tarafında geçerlidir.

## Anahtarı uygulamaya ekleme

Anahtar uygulamanın içine gömülmez; cihazdaki `SharedPreferences` dosyasına yazılır
(`dublaj.xml`). Şu an bunun için uygulama içi bir giriş alanı yok, adb ile eklenir.

Dosyadaki ayarlar:

| Anahtar | Anlamı | Varsayılan |
|---|---|---|
| `api_key` | Gemini API anahtarı | (boş) |
| `enabled` | Dublaj açık/kapalı | `true` |
| `mode` | `live`, `tts`, `tts-gemini` | `live` |
| `model` | Gemini model adı | `gemini-4-live-translate` |
| `dub_delay_ms` | Dublaj gecikmesi (ms) | `0` |
| `dub_volume` | Dublaj ses seviyesi (0-100) | `85` |
| `original_volume` | Orijinal ses seviyesi (0-100) | `100` |

### Debug derlemede (paket: com.nuviodebug.com)

`dublaj.xml` dosyasını oluşturup cihaza it:

```xml
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
  <string name="api_key">AQ....(anahtarin)</string>
  <boolean name="enabled" value="true" />
  <string name="mode">live</string>
</map>
```

Windows (PowerShell) ile:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb connect <CIHAZ_IP>:5555
& $adb push dublaj.xml /data/local/tmp/dublaj.xml
& $adb shell run-as com.nuviodebug.com sh -c "mkdir -p shared_prefs; cp /data/local/tmp/dublaj.xml shared_prefs/dublaj.xml"
& $adb shell am force-stop com.nuviodebug.com
```

### Release derlemede (paket: com.ptmy.tv)

Release derlemesi `debuggable=false` olduğu için `run-as` çalışmaz. Anahtarı yazmak için
cihazda root/`adb root` yetkisi gerekir:

```powershell
& $adb root
& $adb push dublaj.xml /data/data/com.ptmy.tv/shared_prefs/dublaj.xml
& $adb shell chown $( & $adb shell stat -c '%u:%g' /data/data/com.ptmy.tv ) /data/data/com.ptmy.tv/shared_prefs/dublaj.xml
& $adb shell am force-stop com.ptmy.tv
```

Root yoksa anahtarı girmek için debug derlemesini kullan.

## Kullanım

1. Bir içerik oynat, oynatıcıda **ses/altyazı menüsünü** aç.
2. **Dublaj** satırlarını kullan:
   - **Mod**: Canlı dublaj / Altyazı TTS / Altyazı Gemini arasında geçiş.
   - **Dublaj gecikmesi**: Türkçe sesin orijinalden sonra gelme süresi (ms).
   - **Dublaj sesi / Orijinal ses**: İki sesin karışım oranı.
3. Anahtar tanımlıysa ve mod seçiliyse dublaj oynatma sırasında otomatik başlar.

## Sorun giderme

- **Dublaj başlamıyor**: `api_key` boş olabilir (`DublajConfig.enabled` anahtar olmadan `false` döner). Anahtarı yaz, uygulamayı tamamen kapat/aç.
- **409/429 veya "kota" hatası**: Gemini kotası dolmuş ya da hız limiti aşılmış; bir süre sonra dene.
- **Model hatası**: `model` değerini hesabında erişilebilen bir Gemini model adıyla değiştir.
- **Ses gelmiyor / gecikme**: `dub_delay_ms` ve ses seviyelerini ayarla; ağ hızının stabil olması gerekir.

## Eklenen dosyalar

```
app/src/main/java/com/nuvio/tv/ui/screens/player/dublaj/
  DublajConfig.kt    anahtar/model/etkin ayarları (SharedPreferences "dublaj")
  MonoResampler.kt   mono float PCM -> 16 kHz s16le
  DublajEngine.kt    Gemini Live Translate WebSocket (OkHttp) + 24 kHz AudioTrack
  DublajTaps.kt      AudioSink sarmalayıcı + PCM köprüsü + orijinal sesi kısma
  DublajTts.kt       Altyazı TTS (cihaz TTS ve Gemini TTS)
```

Değiştirilen dosyalar:

- `PlayerRuntimeControllerInitialization.kt` (`buildAudioSink`): altyazı senkron tap'inin üzerine `DublajTaps.wrap(context, ...)` eklendi.
- `AudioSyncFallback.kt` (`release`): `DublajTaps.release()` eklendi.
- `AudioSelectionOverlay.kt`: dublaj modu/gecikme/ses satırları.
