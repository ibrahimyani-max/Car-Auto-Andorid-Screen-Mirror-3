# Arabaya Yansıt — Telefon ekranını Android Auto'ya aktarma

Xiaomi 14T Pro + Suzuki S-Cross (kablosuz Android Auto) için yazıldı; Android 10+ her telefonda çalışır.
Reklam yok, internet kullanmaz, hiçbir veri göndermez.

## Nasıl çalışır
- Android Auto'da **navigasyon uygulaması** olarak görünür (bu tür uygulamalar ekrana serbest çizim yapabilir).
- Telefonun ekranı MediaProjection ile doğrudan araba ekranına aynalanır (arada kodlama yok, gecikme düşük).
- Araba ekranındaki dokunuş, kaydırma, fırlatma ve iki parmak yakınlaştırma, erişilebilirlik servisiyle telefona uygulanır.
- Yansıtma sırasında telefon ekranı açık tutulur ve istenirse yatay moda zorlanır (araba ekranını tam doldurur).

## APK almak (bilgisayara bir şey kurmadan)
1. github.com → **New repository** → ad: `arabaya_yansit` → **Private** seç → Create.
   (Depoda imza anahtarı var; gizli tut.)
2. **uploading an existing file** → zip'ten çıkan klasörün **içindekileri** sürükle bırak → Commit.
   `.github` klasörü yüklenmezse: **Add file → Create new file** → ad `.github/workflows/android-apk.yml`, içeriği yapıştır.
3. **Actions** sekmesinde derleme biter (~5–8 dk) → **Releases** → `arabaya-yansit-N.apk`.
4. Telefonda GitHub'a giriş yap, APK'yı indir ve kur. Sonraki sürümler eskisinin üstüne kurulur.

## Telefonda kurulum (bir kez)
Uygulamayı aç, listedeki adımları sırayla yap (yeşil ✓ olana kadar):
1. **Kısıtlı ayarlara izin ver** — HyperOS/Android 13+ sonradan yüklenen uygulamada erişilebilirliği kilitler. Uygulama bilgisi → ⋮ → "Kısıtlı ayarlara izin ver".
2. **Erişilebilirlik** → "Arabaya Yansıt" → Aç.
3. **Diğer uygulamaların üzerinde göster** → İzin ver.
4. **Pil** → Kısıtlama yok.
5. **Xiaomi izinleri** → Otomatik başlatma + "Arka planda çalışırken açılır pencereleri göster".
6. **Android Auto geliştirici modu** → Android Auto ayarları → en alttaki sürüm numarasına 10 kez dokun → ⋮ → Geliştirici ayarları → **Bilinmeyen kaynaklar** açık. Sonra "Başlatıcıyı özelleştir"de uygulama işaretli olsun.

## Arabada kullanım
1. Telefon arabaya bağlanınca Android Auto'da **Arabaya Yansıt** simgesine dokun.
2. Telefonda ekran paylaşım izni çıkar → **Başlat** (Android 14+ bunu her seferinde ister; sistem kuralı).
   İstersen arabaya binmeden telefondaki uygulamadan "Yansıtmayı başlat" diyebilirsin.
3. Araba ekranında sağ üst: **Geri / Ana ekran / Son uygulamalar / Uzun bas**. Sağ alt: **kaydırma modu** ve **durdur**.

## Bilinen sınırlar
- **DRM korumalı uygulamalar** (Netflix, beIN Connect/TOD, Exxen, Disney+ vb.) ekran paylaşımını sistem seviyesinde engeller → arabada siyah görünür. YouTube, tarayıcı, sosyal medya, navigasyon vb. çalışır.
- Android Auto kaydırmanın başlangıç noktasını vermez; kaydırma ekranın ortasından başlatılır (listelerde/haritada sorun olmaz).
- Telefon ekranı yansıtma boyunca açık kalır (kapanırsa görüntü kararır). Parlaklığı en düşüğe alabilirsin.
- Ses: Android Auto bağlıyken telefonun medya sesi zaten araca gider.
- Google, Android Auto güncellemeleriyle bu tür uygulamaları zaman zaman zorlaştırabilir.

## Dosyalar
```
app/src/main/java/com/ibrahim/arabayansit/
  car/MirrorCarAppService.kt   Android Auto tarafı: yüzey, şablon, dokunuş olayları
  MirrorState.kt               Sanal ekran (aynalama) ve koordinat dönüşümü
  TouchService.kt              Dokunuşları telefona uygulayan erişilebilirlik servisi
  ProjectionService.kt         Ekran yakalama ön plan servisi + bildirim
  ConsentActivity.kt           "Ekranı paylaş" izni
  ScreenKeeper.kt              Ekranı açık tutma + yatay mod
  MainActivity.kt              Telefondaki kurulum/kontrol ekranı
.github/workflows/android-apk.yml   Bulutta APK derleme
keystore/release.jks         Sabit imza anahtarı (güncellemeler üstüne kurulsun diye)
```
