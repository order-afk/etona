<p align="right">Türkçe | <a href="README.en.md">English</a></p>

<p align="center"><img src="docs/images/logo.svg" width="88" height="88" alt="Etona simgesi: üzerinde dantel örtü olan ahşap bir tüplü televizyon"></p>

<h1 align="center">Etona</h1>

<p align="center">Telefon, tablet ve televizyon için sade, Türkçe canlı TV uygulaması.<br>Ücretsiz, reklamsız, üyeliksiz.</p>

<p align="center">
  <a href="https://github.com/order-afk/etona/releases/latest"><img src="docs/images/download.svg" height="64" alt="APK'yı indir: Android 8.0 ve üzeri, ücretsiz"></a>
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/showcase-dark.png">
    <img src="docs/images/showcase-light.png" width="840" alt="Televizyonda tam ekran bir yayın, altında kanal adı ve programın ne kadarının geçtiği; yanında telefonda kanal kartları">
  </picture>
  <br>
  <sub>Ekranlar uygulamanın kendisinden. Kanal ve program adları örnektir, manzara yayının yerine çizilmiştir.</sub>
</p>

<p align="center">
  <a href="https://github.com/order-afk/etona/releases/latest"><img alt="Son sürüm" src="https://img.shields.io/github/v/release/order-afk/etona?style=flat&label=s%C3%BCr%C3%BCm&labelColor=1E1E1E&color=0B3D91"></a>
  <img alt="Android 8.0 ve üzeri" src="https://img.shields.io/badge/Android-8.0%2B-0B3D91?style=flat&labelColor=1E1E1E">
  <img alt="Google servisleri gerekmez" src="https://img.shields.io/badge/Google%20servisleri-gerekmez-0B3D91?style=flat&labelColor=1E1E1E">
  <img alt="Reklam yok" src="https://img.shields.io/badge/reklam-yok-0B3D91?style=flat&labelColor=1E1E1E">
  <a href="LICENSE"><img alt="Lisans: GPL-3.0 veya sonrası" src="https://img.shields.io/badge/lisans-GPL--3.0--or--later-0B3D91?style=flat&labelColor=1E1E1E"></a>
</p>

<p align="center">
  <a href="#televizyonda">Televizyonda</a> |
  <a href="#telefonda-ve-tablette">Telefonda ve tablette</a> |
  <a href="#özellikler">Özellikler</a> |
  <a href="#kurulum">Kurulum</a> |
  <a href="#sık-sorulanlar">Sık sorulanlar</a> |
  <a href="#yardım-ve-katkı">Yardım</a> |
  <a href="#geliştirme">Geliştirme</a>
</p>

## Neden Etona?

Etona, aile büyükleri de kimseye sormadan televizyon izleyebilsin diye yapıldı.

- **Açınca yayın başlar.** Televizyonda son izlediğiniz kanal doğrudan tam ekran gelir, arada ana menü yoktur.
- **Yazılar ve düğmeler büyüktür.** Oynatma düğmelerinin üzerinde simgeyle birlikte adı da yazar. Açık ve koyu
  görünümün ikisi de yüksek kontrastlıdır.
- **Yayın kesilirse kendisi uğraşır.** Kaynak yanıt vermezse ve kanalın yedeği varsa ona geçer.
- **Sizden bir şey istemez.** Üyelik, reklam ve kullanım takibi yoktur. İki izni vardır: internete bağlanmak ve
  bağlantının durumunu görmek.
- **Eski cihazda da çalışır.** 2 GB bellekli tabletlere ve TV kutularına göre ayarlanmıştır.

## Televizyonda

Tamamı kumandanın ok tuşlarıyla kullanılır:

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/remote-dark.png">
    <img src="docs/images/remote-light.png" width="760" alt="Kumanda tuşları. Yukarı ok: sonraki kanal. Aşağı ok: önceki kanal. OK veya sol ok: kanal listesi ve arama. Sağ ok: menü. Geri tuşuna iki kez: çıkış.">
  </picture>
</p>

Kanal listesindeyken sağ ok, üzerinde durduğunuz kanalın yayın akışını açar:

<p align="center"><img src="docs/images/tv-schedule.png" width="840" alt="Televizyonda solda kanal listesi, yanında seçili kanalın saatleriyle yayın akışı"></p>

<table>
  <tr>
    <th width="50%">Arama</th>
    <th width="50%">Menü</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/tv-search.png" width="400" alt="Televizyonda arama: solda büyük harf tuşları, sağda bulunan kanallar"></td>
    <td align="center"><img src="docs/images/tv-menu.png" width="400" alt="Televizyonda menü: duraklat, ses, kalite, görüntü, favori, tema ve ayarlar"></td>
  </tr>
  <tr>
    <td valign="top">Kendi harf tuşlarıyla yazılır, Android'in klavyesi açılmaz.</td>
    <td valign="top">Duraklatma, ses, kalite, görüntü, favori ve tema tek yerdedir.</td>
  </tr>
</table>

Kumandada oynat/duraklat ve sessiz tuşları varsa onlar da çalışır. Bazı kutular sessiz tuşunu uygulamalara iletmez;
o zaman sesi menüden kapatabilirsiniz.

## Telefonda ve tablette

<table>
  <tr>
    <th width="50%">Kanallar ve arama</th>
    <th width="50%">Oynatıcı</th>
  </tr>
  <tr>
    <td align="center">
      <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/home-dark.png"><img src="docs/images/home-light.png" width="188" alt="Kanal kartları: kanalın adı ve şu anki program, üstte bölümler"></picture>
      <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/search-dark.png"><img src="docs/images/search-light.png" width="188" alt="Arama kutusunda “cocuk” yazıyor, altında adında Çocuk geçen iki kanal"></picture>
    </td>
    <td align="center">
      <img src="docs/images/player.png" width="188" alt="Dik tutulan telefonda oynatıcı: resmin köşesinde Tam ekran, altta beş büyük düğme">
      <img src="docs/images/picture.png" width="188" alt="Görüntü ve kalite paneli: Sığdır, Doldur, Esnet ve kalite seçenekleri">
    </td>
  </tr>
  <tr>
    <td valign="top">Kanallar bölümlere ayrılmıştır, favorileriniz ayrı bölümdedir. Aramada “cocuk” yazmak yeter; büyük harf ve Türkçe harf şart değildir.</td>
    <td valign="top">Beş büyük düğme altta, yıldız ve çark üsttedir. Yıldız kanalı favorilere ekler, çark görüntü ve kalite ayarını açar.</td>
  </tr>
</table>

<table>
  <tr>
    <th width="58%">Tam ekran</th>
    <th width="42%">Tablet</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/fullscreen.png" width="460" alt="Yan çevrilmiş telefonda büyük resim, köşesinde Küçült düğmesi"></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/tablet-dark.png"><img src="docs/images/tablet-light.png" width="330" alt="Tablette dört sütun kanal kartı"></picture></td>
  </tr>
  <tr>
    <td valign="top">Resmi yan çevirip büyütür. Telefonun döndürmesi kilitliyken de çalışır.</td>
    <td valign="top">Dik tutunca üç, yan tutunca dört sütun gösterir.</td>
  </tr>
</table>

## Özellikler

| Özellik | Ne yapar |
|---|---|
| **Kanallar** | 50'den fazla kanal hazır gelir. Liste internetten kendiliğinden güncellenir; bağlantı yoksa son indirilen kullanılır. |
| **Yedek yayın** | Hata veren kaynaktan sıradaki yedeğe geçer, hiç yanıt vermeyeni 8 saniye sonra bırakır. Yanıtsız kalan isteği önce yineler. Her kanalın yedeği yoktur: tek ya da son kaynağı 20 saniye dener. |
| **Yayın akışı** | Şu anki ve sonraki programı, televizyonda önümüzdeki 24 saati gösterir. Bazı kanalların bilgisi yoktur. |
| **Arama** | Büyük harf, Türkçe harf, boşluk ve noktalama fark etmez. Eski adı da bulur: “fox” yazınca NOW çıkar. |
| **Duraklatma** | Beklerken internet harcamaz. Devam edince canlı yayına döner; geri sarma ve kayıt yoktur. |
| **Ses** | Yalnızca Etona'nın sesini kapatır, cihazın ses düzeyine dokunmaz. |
| **Görüntü** | Sığdır, Doldur veya Esnet. |
| **Kalite** | Ekrana, belleğe ve internete göre kendisi seçer, isterseniz siz seçersiniz. Televizyonda en çok 1080p, telefon ve tablette en çok 1440p. |
| **Görünüm** | Açık, koyu veya cihazın ayarı. |
| **Dil** | Türkçe veya İngilizce. Kanal ve program adları değişmez. |
| **Kolay kullanım** | Sadece Favorilerim (Benim Kanallarım), Büyük Görünüm, Ses Yükseltme (+6 dB), köşe saat, telefonda açılışta son kanalı oynatma, sağ üstte Kapat düğmesi ve TV kumandasında `1–9` ile ilk 9 favoriye geçiş. |
| **Kendi listeniz** | Bir M3U adresi eklerseniz kanalları “Harici” bölümünde çıkar. |

## Kurulum

Etona yalnızca [GitHub Releases](https://github.com/order-afk/etona/releases) sayfasından, APK dosyası olarak
dağıtılır. Google Play'de ve F-Droid'de yoktur.

### Telefon ve tablet

1. Cihazınızın tarayıcısında [son sürüm](https://github.com/order-afk/etona/releases/latest) sayfasını açın ve
   **Assets** altındaki `Etona-v….apk` dosyasına dokunun.
2. İnen dosyayı açın. Android ilk seferde izin ister; **Bu kaynaktan izin ver**'i açıp geri dönün.
3. **Yükle**'ye dokunun.

### TV kutusu

**USB bellekle:** APK dosyasını belleğe kopyalayın, belleği kutuya takın ve dosyayı kutudaki dosya yöneticisinden açın.

**Bilgisayardan:** Kutunun ayarlarında derleme numarasına 7 kez basıp Geliştirici seçenekleri'ni açın, oradan USB hata
ayıklamayı etkinleştirin. Sonra bilgisayarda, APK'nın bulunduğu klasörde:

```bash
adb connect KUTUNUN_IP_ADRESI:5555
adb install -r Etona-v*.apk
```

### Güncelleme

Etona kendini güncellemez. Yeni sürümün APK dosyasını aynı yolla kurun; favorileriniz ve ayarlarınız kalır.

<details>
<summary><b>İndirilen dosyayı doğrulama</b></summary>

<br>

APK ile aynı adlı `.sha256` dosyasını da indirin. İkisi aynı klasördeyken:

| Sistem | Komut |
|---|---|
| Linux | `sha256sum -c Etona-v*.apk.sha256` |
| macOS | `shasum -a 256 -c Etona-v*.apk.sha256` |
| Windows | `certutil -hashfile DOSYA.apk SHA256` çıktısını `.sha256` dosyasındaki değerle karşılaştırın |

</details>

<details>
<summary><b>Sade TV'den (1.1.0 ve öncesi) geçiş</b></summary>

<br>

Etona, Android için ayrı bir uygulamadır ve Sade TV'nin yanına kurulur. Favoriler ve ayarlar taşınmaz. Bunları
Etona'da yeniden seçtikten sonra Sade TV'yi kaldırabilirsiniz.

</details>

## Sık sorulanlar

**Bir kanal açılmıyor, ne yapmalıyım?**<br>
“Bu kanal şu an yanıt vermiyor” yazıyorsa Etona kanalın bütün kaynaklarını denemiştir. Biraz sonra **Tekrar Dene**'ye
basın. Bazı yayıncılar Türkiye dışından izlemeye izin vermez.

**Televizyonda telefon ekranı, telefonda televizyon ekranı açıldı. Nasıl düzeltirim?**<br>
Ayarlar'daki **Arayüz Modu** bölümünden **TV Box** veya **Tablet ve Telefon**'u seçin.

**Uygulamanın dilini nasıl değiştiririm?**<br>
Ayarlar'ın en üstündeki **Dil / Language** bölümünden seçin. Yayın kesilmez.

**Kendi kanal listemi nasıl eklerim?**<br>
Ayarlar'daki **Harici Kanal Listesi (M3U)** bölümünde **Harici listeyi kullan**'ı açın, altında çıkan alana listenin
adresini yazıp kaydedin.

**Bir kanalın adresi değişirse uygulamayı güncellemem gerekir mi?**<br>
Hayır. Kanal listesi ayrı bir depodadır: [etona-data](https://github.com/order-afk/etona-data). Orada düzeltilince
uygulama yeni listeyi kendisi alır.

## Yardım ve katkı

- **Hata, öneri ya da günlerdir açılmayan bir kanal için** [GitHub'da kayıt açın](https://github.com/order-afk/etona/issues/new)
  (ücretsiz hesap gerekir). Cihazınızın modelini, Android sürümünü ve Etona'nın sürümünü yazın; Etona'nın sürümü
  Android'in uygulama bilgisi ekranındadır.
- **Kayıtları herkes görür.** Harici listenizin adresini eklemeyin, içinde kullanıcı adınız ve parolanız olabilir.
- **Kanal eklemek ya da düzeltmek için** [etona-data deposundaki adımları](https://github.com/order-afk/etona-data#katkı)
  izleyin.
- **Kod katkısı için** önce [SPEC.md](SPEC.md) dosyasını okuyun. Değişiklik `./scripts/qa-gate.sh` denetiminden geçmelidir.

## Geliştirme

Kotlin, Jetpack Compose, Compose for TV, Media3 ExoPlayer, Room ve DataStore. JDK 17 veya üzeri ve Android SDK gerekir;
SDK'nın yolu `ANDROID_HOME` değişkeninde olmalıdır.

| İş | Komut |
|---|---|
| Hata ayıklama APK'sı | `./gradlew assembleDebug` |
| Testler, lint, küçültülmüş sürüm APK'sı ve denetimi | `./scripts/qa-gate.sh` |

`qa-gate.sh`, sürüm APK'sında izinleri, Google servislerinin bulunmadığını, telefon ve TV başlatıcı kayıtlarını ve 4 MiB
boyut sınırını da denetler. İmza anahtarı yoksa APK imzasız üretilir.

Bu sayfadaki ekran resimleri uygulamanın ekranlarından üretilir. Arayüz değişince yenilemek için:

```bash
ETONA_IMAGES="$PWD/docs/images" ./gradlew testDebugUnitTest --tests '*ReadmeImages' --rerun
```

- [SPEC.md](SPEC.md): teknik belirtim (İngilizce)
- [docs/SIDELOAD_CHECKLIST.md](docs/SIDELOAD_CHECKLIST.md): imzalama, sürüm yayımlama ve cihazda test adımları (İngilizce)
- [etona-data](https://github.com/order-afk/etona-data): kanal listesi

Uygulama kimliği `app.etona`'dır. Kod paketi, uygulamanın eski adından kalan `com.orderafk.sadetv` adını bilerek korur.

## Yasal uyarı

- Etona bir oynatıcıdır; yayın barındırmaz ve yeniden yayınlamaz. Yayınlar, listedeki üçüncü taraf adreslerinden
  doğrudan açılır. Erişilebilirlikleri garanti edilmez ve ülkeye göre değişebilir.
- Kanal adları, logolar ve yayın içerikleri kendi hak sahiplerine aittir ve bu lisansın kapsamında değildir.
- Etona'nın yayıncılarla resmî bir bağı yoktur. Eklediğiniz harici listelerin yasal kullanımından siz sorumlusunuz.
- Kanal listesi yalnızca HTTPS ile indirilir. Yayın, yayın akışı ve harici liste adresleri HTTP olabilir.

## Lisans

Copyright (C) 2026 order-afk

Etona özgür yazılımdır: Free Software Foundation tarafından yayımlanan **GNU Genel Kamu Lisansı**'nın 3. sürümü veya
(tercihinize göre) daha sonraki bir sürümünün koşulları altında dağıtabilir ve değiştirebilirsiniz
(**`GPL-3.0-or-later`**). Yararlı olması umuduyla, ancak **hiçbir garanti verilmeden** dağıtılır. Tam metin:
[LICENSE](LICENSE).
