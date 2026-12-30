<div align="center">

  <img src="assets/brand/app_logo_wordmark.png" alt="PTMY" width="300" />

  <p>
    <b>Nuvio TV tabanlı, Türkçe dublaj ve altyazı destekli Android TV medya oynatıcısı.</b><br>
    <b>Nuvio TV-based Android TV media player with Turkish dubbing and subtitle support.</b>
  </p>

  <p>
    <img src="https://img.shields.io/github/stars/ptmy53/PTMY?style=flat&label=stars&labelColor=555555&color=dfb317&logo=github&logoColor=white" alt="stars">
    <img src="https://img.shields.io/github/downloads/ptmy53/PTMY/total?style=flat&label=downloads&labelColor=555555&color=4c1" alt="downloads">
    <img src="https://img.shields.io/github/v/release/ptmy53/PTMY?style=flat&label=latest&labelColor=555555&color=007ec6" alt="latest release">
    <img src="https://img.shields.io/github/forks/ptmy53/PTMY?style=flat&label=forks&labelColor=555555&color=007ec6&logo=github&logoColor=white" alt="forks">
    <img src="https://img.shields.io/badge/licence-GPL--3.0-007ec6?style=flat&labelColor=555555" alt="licence GPL-3.0">
    <img src="https://img.shields.io/badge/platform-Android%20TV%20%C2%B7%20Android-2eb851?style=flat&labelColor=555555" alt="platform Android TV · Android">
    <img src="https://img.shields.io/badge/Android-7.0%2B-007ec6?style=flat&labelColor=555555" alt="Android 7.0+">
  </p>

  <p>
    <img src="https://img.shields.io/badge/made%20by-ptmy53-ff69b4?style=flat&labelColor=555555" alt="made by ptmy53">
    <a href="https://github.com/ptmy53"><img src="https://img.shields.io/github/followers/ptmy53?label=Follow%20@ptmy53&style=social" alt="Follow @ptmy53 on GitHub"></a>
  </p>

</div>

---

## 🇹🇷 Türkçe

### PTMY nedir?

PTMY, açık kaynak [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) oynatıcısının bir çatalıdır (fork). Kullanmak istediğiniz kaynakları (eklentiler, kütüphaneler) siz eklersiniz; PTMY bunları kapak görselleri, puanlar, altyazılar ve her ekranda kaldığınız yer ile birlikte düzenli bir kütüphaneye dönüştürür. Üzerine Türkçe dublaj ve altyazı özellikleri eklenmiştir.

### Özellikler

- **Türkçe dublaj önceliği:** Kaynak listesinde Türkçe dublajlı / altyazılı kaynaklar üstte sıralanır; kaynakta "Dublajlı / Altyazılı" etiketi ve dosya boyutu gösterilir.
- **Otomatik Türkçe dublaj arama:** Oynatıcı ses menüsünden "Türkçe dublaj ara" (veya otomatik arama) ile dublaj kaynakları aranır. Uzak dublaj kaynak listesi APK güncellemesi gerekmeden güncellenir; bulunan dublajlar ses parçası olarak eklenir.
- **Otomatik Türkçe altyazı:** İngilizce altyazıyı Gemini ile Türkçeye çevirir; model kotaya (429) takılırsa beklemeden yedek modellere geçer.
- **Altyazı TTS:** Altyazıları cihazın TTS motoruyla seslendirir (anında, kotasız).
- **Altyazı Gemini:** Altyazıları Gemini TTS ile daha doğal bir sesle seslendirir (kotaya tabi).
- **Ses ayarları:** Dublaj modu (Canlı / Altyazı TTS / Altyazı Gemini), dublaj gecikmesi, dublaj ses seviyesi ve orijinal ses seviyesi (oynatıcı → ses menüsü).
- **TMDB API anahtarı ayarı:** Ayarlar → Gelişmiş bölümünden girilir; cihazda saklanır, depoya yazılmaz. Metadata ve eklenti başlık çözümlemesinde kullanılır.
- **Hızlı ve kararlı eklenti motoru:** Aynı isim ve sürümdeki sağlayıcı kopyaları tekilleştirilir, eklenti JS kodu bytecode olarak önbelleğe alınır; `setTimeout` / `setInterval` gerçek zamanlayıcı kuyruğuyla ve asenkron `fetch` ile çalışır.
- **Uygulama içi güncelleme:** Güncellemeler `ptmy53/PTMY` GitHub Releases üzerinden denetlenir.
- **Takip senkronizasyonu:** Trakt (PKCE), Simkl ve MDBList desteği.
- **Kişiselleştirme:** Tema desteği, çoklu profil ve Nuvio Sync hesabı ile eşitleme.
- **Türkçe arayüz:** Türkçe dublaj akışına uygun menüler, etiketler ve bilgilendirmeler.

### Kurulum

- **Release (önerilen):** `com.ptmy.tv` paketi. GitHub Releases sayfasındaki `app-full-armeabi-v7a-release.apk` (32-bit / Mi Box gibi cihazlar için önerilir) veya `app-full-universal-release.apk` dosyasını kurun.
- **Debug:** `com.nuviodebug.com` paketi (geliştirme içindir, release ile yan yana kurulabilir).

> Release ve debug farklı paket adları kullanır; verileri birbirine taşınmaz.

### Derleme

Gereksinim: JDK 17+, Android SDK (compileSdk 36), Windows / macOS / Linux.

Anahtarlar ve kişisel bilgiler depoda **tutulmaz**; `local.properties` dosyasına yazılır (git tarafından yok sayılır).

`local.properties` örneği:

```properties
sdk.dir=C\:\\Users\\KULLANICI\\AppData\\Local\\Android\\Sdk
TRAKT_CLIENT_ID=<kendi Trakt API uygulamanin client id'si>
# Trakt artik yeni uygulamalara secret vermiyor (PKCE); secret gerekmez.
TMDB_API_KEY=<kendi TMDB anahtarin>
NUVIO_SUPABASE_URL=<istege bagli>
NUVIO_SUPABASE_ANON_KEY=<istege bagli>
```

Trakt girişi için [trakt.tv](https://trakt.tv) hesabınızla `developer.trakt.tv/apps` üzerinden kendi API uygulamanızı oluşturun (Redirect URI: `urn:ietf:wg:oauth:2.0:oob`).

Derleme:

```powershell
$env:JAVA_HOME = '<JDK 17 yolu>'
.\gradlew.bat :app:assembleFullRelease     # release APK
.\gradlew.bat :app:assembleFullDebug       # debug APK
```

Çıktı: `app/build/outputs/apk/full/release/` (veya `debug/`).

> Not: Release imzası için depoda keystore yoksa `CI_USE_DEBUG_SIGNING=true` ortam değişkeni ile debug anahtarıyla imzalanabilir.

### Gizlilik

- API anahtarları, hesap bilgileri ve token'lar uygulama paketine **gömülmez**.
- Hesaplar (Trakt, Nuvio Sync, debrid) uygulama içinde sizin girişinizle çalışma anında bağlanır.
- `local.properties` ve imza anahtarları git'e dahil edilmez.

### Sürüm notları

Her sürümde eklenen özellikler ve düzeltmeler **[Releases](https://github.com/ptmy53/PTMY/releases)** sayfasında yayınlanır.

### Lisans

GPL-3.0 — ayrıntılar için [LICENSE](./LICENSE) dosyasına bakın. PTMY, [NuvioMedia/NuvioTV](https://github.com/NuvioMedia/NuvioTV) projesinin bir çatalıdır.

---

## 🇬🇧 English

### What is PTMY?

PTMY is a fork of the open-source [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) player. You bring your own sources (addons, libraries); PTMY turns them into an organized library with artwork, ratings, subtitles and resume position on every screen — plus Turkish dubbing and subtitle features on top.

### Features

- **Turkish dubbing priority:** Turkish-dubbed / Turkish-subtitled sources are sorted first in the stream list, with a "Dublajlı / Altyazılı" label and file size.
- **Automatic Turkish dub search:** Search dub sources from the player audio menu ("Türkçe dublaj ara", or automatic search). The remote dub source list updates without a new APK; found dubs are added as audio tracks.
- **Automatic Turkish subtitles:** Translates English subtitles to Turkish with Gemini; when a model hits its quota (429), it switches to backup models without waiting.
- **Subtitle TTS:** Reads subtitles with the device TTS engine (instant, no quota).
- **Subtitle Gemini:** Reads subtitles with Gemini TTS for a more natural voice (quota-limited).
- **Audio settings:** Dubbing mode (Live / Subtitle TTS / Subtitle Gemini), dubbing delay, dubbing volume and original-audio volume (player → audio menu).
- **TMDB API key setting:** Entered from Settings → Advanced; stored on the device, never written to the repository. Used for metadata and plugin title resolution.
- **Fast and stable plugin engine:** Duplicate providers with the same name and version are de-duplicated, compiled plugin JS is cached as bytecode, and `setTimeout` / `setInterval` run on a real timer queue with asynchronous `fetch`.
- **In-app updates:** Update checks use the `ptmy53/PTMY` GitHub Releases.
- **Tracking sync:** Trakt (PKCE), Simkl and MDBList support.
- **Personalization:** Theme support, multiple profiles and Nuvio Sync account sync.
- **Turkish interface:** Menus, labels and messages tailored to the Turkish dubbing workflow.

### Installation

- **Release (recommended):** package `com.ptmy.tv`. Install `app-full-armeabi-v7a-release.apk` (recommended for 32-bit devices such as Mi Box) or `app-full-universal-release.apk` from the GitHub Releases page.
- **Debug:** package `com.nuviodebug.com` (for development; can be installed side by side with the release build).

> Release and debug use different package names; data is not shared between them.

### Building

Requires: JDK 17+, Android SDK (compileSdk 36), Windows / macOS / Linux.

Keys and personal data are **not** stored in the repository; they go into `local.properties` (git-ignored).

Example `local.properties`:

```properties
sdk.dir=C\:\\Users\\USER\\AppData\\Local\\Android\\Sdk
TRAKT_CLIENT_ID=<your own Trakt API app client id>
# Trakt no longer issues secrets to new apps (PKCE); no secret is needed.
TMDB_API_KEY=<your own TMDB key>
NUVIO_SUPABASE_URL=<optional>
NUVIO_SUPABASE_ANON_KEY=<optional>
```

For Trakt login, create your own API application at `developer.trakt.tv/apps` with your [trakt.tv](https://trakt.tv) account (Redirect URI: `urn:ietf:wg:oauth:2.0:oob`).

Build:

```powershell
$env:JAVA_HOME = '<JDK 17 path>'
.\gradlew.bat :app:assembleFullRelease     # release APK
.\gradlew.bat :app:assembleFullDebug       # debug APK
```

Output: `app/build/outputs/apk/full/release/` (or `debug/`).

> Note: If there is no keystore in the repository for release signing, you can sign with the debug key using the `CI_USE_DEBUG_SIGNING=true` environment variable.

### Privacy

- No API keys, account credentials or tokens are embedded in the app package.
- Accounts (Trakt, Nuvio Sync, debrid) are connected at runtime by your own login.
- `local.properties` and signing keys are never committed.

### Release notes

Features and fixes added in each version are published on the **[Releases](https://github.com/ptmy53/PTMY/releases)** page.

### License

GPL-3.0 — see [LICENSE](./LICENSE) for details. PTMY is a fork of [NuvioMedia/NuvioTV](https://github.com/NuvioMedia/NuvioTV).
