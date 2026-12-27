<div align="center">

  <img src="assets/brand/app_logo_wordmark.png" alt="PTMY" width="300" />

  <p>
    Nuvio TV tabanlı, Türkçe seslendirme (dublaj) destekli Android TV medya oynatıcısı.
    <br />
    Nuvio TV-based media player for Android TV with Turkish voice-over (dubbing) support.
  </p>

</div>

---

## Türkçe

### PTMY nedir?

PTMY, açık kaynak [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) oynatıcısının bir çatalıdır (fork). Kullandığın kaynakları (eklentiler, kütüphaneler) sen getirirsin; PTMY bunları kapak görselleri, puanlar, altyazılar ve her ekranda kaldığın yerle birlikte bir kütüphaneye dönüştürür. Üstüne Türkçe dublaj özellikleri eklenmiştir.

### Özellikler

- **Türkçe dublaj önceliği**: Kaynak listesinde Türkçe dublajlı / altyazılı kaynaklar üstte sıralanır; kaynakta "Dublajlı / Altyazılı" etiketi ve boyut gösterilir.
- **Otomatik Türkçe dublaj arama**: Oynatıcı ses menüsünden "Türkçe dublaj ara" (veya otomatik arama). Uzak dublaj kaynak listesi APK güncellemesi gerekmeden güncellenir; bulunan dublajlar ses parçası olarak eklenir.
- **Otomatik Türkçe altyazı**: İngilizce altyazıyı Gemini ile Türkçeye çevirir; model kotaya takılırsa yedek modellere geçer.
- **Altyazı TTS**: Altyazıları cihazın TTS motoruyla seslendirir (anında, kotasız).
- **Altyazı Gemini**: Altyazıları Gemini TTS ile daha doğal bir sesle seslendirir (kotaya tabi).
- **TMDB API anahtarı ayarı**: Ayarlar → Gelişmiş bölümünden girilir; cihazda saklanır, repoya yazılmaz. Metadata ve eklenti başlık çözümlemesinde kullanılır.
- **Hızlı ve kararlı eklenti motoru**: Aynı sağlayıcının kopyaları tekilleştirilir, eklenti JS derlemesi önbelleğe alınır, zamanlayıcılar (setTimeout) ve oynatıcı çökme düzeltmeleri.
- **Uygulama içi güncelleme**: Güncellemeler `ptmy53/PTMY` GitHub Releases üzerinden denetlenir.
- Dublaj gecikmesi, dublaj ses seviyesi ve orijinal ses seviyesi ayarları (oynatıcı → ses menüsü).
- Trakt / Simkl / MDBList ile takip senkronizasyonu.
- Tema desteği, çoklu profil, Nuvio Sync hesabı ile eşitleme.

### Kurulum

- **Release (önerilen)**: `com.ptmy.tv` paketi. GitHub Releases sayfasındaki APK'yı kur.
- **Debug**: `com.nuviodebug.com` paketi (geliştirme içindir, release ile yan yana kurulabilir).

> Release ve debug farklı paket adları kullanır; verileri birbirine taşınmaz.

### Derleme

Gereksinim: JDK 17+, Android SDK (compileSdk 36), Windows/macOS/Linux.

Anahtarlar ve kişisel bilgiler depoda **tutulmaz**; `local.properties` dosyasına yazılır (git tarafından yok sayılır).

`local.properties` örneği:

```properties
sdk.dir=C\:\\Users\\KULLANICI\\AppData\\Local\\Android\\Sdk
TRAKT_CLIENT_ID=<kendi Trakt API uygulamanin client id'si>
# Trakt artik yeni uygulamalara secret vermiyor (PKCE); secret gerekmez.
TMDB_API_KEY=<kendi TMDB anahtarin>
NUVIO_SUPABASE_URL=<isteğe bağlı>
NUVIO_SUPABASE_ANON_KEY=<isteğe bağlı>
```

Trakt girişi için [trakt.tv](https://trakt.tv) hesabınla `developer.trakt.tv/apps` üzerinden kendi API uygulamanı oluştur (Redirect URI: `urn:ietf:wg:oauth:2.0:oob`).

Derleme:

```powershell
$env:JAVA_HOME = '<JDK 17 yolu>'
.\gradlew.bat :app:assembleFullRelease     # release APK
.\gradlew.bat :app:assembleFullDebug       # debug APK
```

Çıktı: `app/build/outputs/apk/full/release/` (veya `debug/`).

> Not: Release imzası için depoda keystore yoksa `CI_USE_DEBUG_SIGNING=true` ortam değişkeni ile debug anahtarıyla imzalanabilir.

### Gizlilik

- API anahtarları, hesap bilgileri, token'lar uygulama paketine **gömülmez**.
- Hesaplar (Trakt, Nuvio Sync, debrid) uygulama içinde senin girişinle çalışma anında bağlanır.
- `local.properties` ve imza anahtarları git'e dahil edilmez.

---

## English

### What is PTMY?

PTMY is a fork of the open-source [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) player. Bring your own sources (addons, libraries); PTMY turns them into a library with artwork, ratings, subtitles and your place saved on every screen - plus Turkish dubbing features on top.

### Features

- **Turkish dubbing priority**: Turkish-dubbed / Turkish-subtitled sources are sorted first in the stream list, with a "Dublajlı / Altyazılı" label and file size.
- **Automatic Turkish dub search**: "Türkçe dublaj ara" from the player audio menu (or automatic search). The remote dub source list updates without a new APK; found dubs are added as audio tracks.
- **Automatic Turkish subtitles**: translates English subtitles to Turkish with Gemini; falls back to other models when a model hits its quota.
- **Subtitle TTS**: reads subtitles with the device TTS engine (instant, no quota).
- **Subtitle Gemini**: reads subtitles with Gemini TTS for a more natural voice (quota-limited).
- **TMDB API key setting**: entered from Settings → Advanced; stored on the device, never in the repo. Used for metadata and plugin title resolution.
- **Fast and stable plugin engine**: duplicate providers are de-duplicated, compiled plugin JS is cached, timers (setTimeout) and player crash fixes.
- **In-app updates**: update checks use the `ptmy53/PTMY` GitHub Releases.
- Dubbing delay, dubbing volume and original-audio volume controls (player → audio menu).
- Tracking sync with Trakt / Simkl / MDBList.
- Theme support, multiple profiles, Nuvio Sync account sync.

### Installation

- **Release (recommended)**: package `com.ptmy.tv`. Install the APK from GitHub Releases.
- **Debug**: package `com.nuviodebug.com` (for development; can be installed side by side).

> Release and debug use different package names; data is not shared between them.

### Building

Requires: JDK 17+, Android SDK (compileSdk 36).

Keys and personal data are **not** stored in the repository; they go into `local.properties` (git-ignored). See the Turkish section above for an example and build commands.

For Trakt login, create your own API application at `developer.trakt.tv/apps` (Redirect URI: `urn:ietf:wg:oauth:2.0:oob`).

### Privacy

- No API keys, account credentials or tokens are embedded in the app package.
- Accounts (Trakt, Nuvio Sync, debrid) are connected at runtime by your own login.
- `local.properties` and signing keys are never committed.
