# SignLanguageTranslator

Kamera görüntüsündeki el işaretlerini tanıyıp alt yazı olarak gösteren ve sesli okuyan Android uygulaması (Kotlin, Android Studio).

Proje hem mobil programlama (kamera, arayüz, sesli okuma) hem de görüntü işleme (el takibi, işaret sınıflandırma, model eğitimi) içerir.

## Özellikler
- Ön kamera ile canlı görüntü (ön kamera yoksa arka kamera)
- MediaPipe Hand Landmarker ile elin 21 noktasının bulunması
- 12 işaretin eğitilmiş sinir ağıyla tanınması, güven düşükse kural tabanlı yedek
- Tanınan kelimelerin alt yazıda biriktirilmesi (en fazla 8 kelime)
- Her yeni kelimenin Türkçe sesli okunması
- "Cümleyi oku" ve "Temizle" düğmeleri
- Üst şeritte kararı veren yöntemin ve güven oranının gösterilmesi

## Tanınan işaretler
Bunlar basitleştirilmiş el şekilleridir, gerçek bir işaret dilinin kelimeleri değildir.

| Kelime | El şekli |
|---|---|
| Merhaba | 5 parmak açık |
| Evet | Yumruk |
| Ben | Sadece işaret parmağı |
| Hayır | İşaret + orta parmak (V) |
| Tamam | Sadece başparmak yukarı |
| Seni seviyorum | Başparmak + işaret + serçe |
| Üç | İşaret + orta + yüzük |
| Dört | Dört parmak açık, başparmak kapalı |
| Güzel | Başparmak ve işaret parmağı halka (OK) |
| Telefon | Başparmak + serçe |
| Müzik | İşaret + serçe |
| Yok | Başparmak + işaret (L şekli) |

## Nasıl çalışır
1. CameraX kareleri alır, MediaPipe elin 21 noktasını çıkarır.
2. Noktalar normalize edilir (bilek orijin, bilek ile orta parmak tabanı arası 1).
3. Sinir ağı (42 giriş, 32 gizli nöron, 12 çıkış) tahmin yapar.
4. Güven %70'in altındaysa kural tabanlı yedek devreye girer (yalnızca ilk altı işaret).
5. İşaret 8 kare boyunca aynı kalırsa alt yazıya eklenir ve okunur.

## Model eğitimi
- `training/signs.py`: işaret listesi
- `training/collect_data.py`: webcam ile el noktası toplar (toplam 7600 örnek: Dört 1000, diğerleri 600)
- `training/train.py`: numpy ile modeli eğitir ve `sign_model.json` dosyasını yazar

```
cd training
py -m venv venv
source venv/Scripts/activate
pip install -r requirements.txt
python train.py
```

**Test doğruluğu: %96,3.** Test verisi eğitimle aynı kayıtlardan ayrıldığı için bu oran iyimserdir. Testte en çok Üç → Hayır, Merhaba → Dört ve Hayır → Yok karışmıştır.

## Kullanılan teknolojiler
Kotlin, CameraX, MediaPipe Tasks Vision, Android TextToSpeech, Python, numpy, OpenCV

## Kurulum
1. Projeyi Android Studio ile açıp Gradle senkronizasyonunu bekleyin.
2. USB hata ayıklaması açık bir Android telefon bağlayın (Android 8.0 ve üzeri).
3. **Run** düğmesine basıp kamera iznini verin.

## Bilinen sınırlamalar
- Uygulama gerçek bir telefonda çalıştırılmıştır, ancak telefondaki doğruluk sayısal olarak ölçülmemiştir.
- x86_64 emülatörde çalışmaz.
- Sadece tek el ve hareketsiz el şekilleri tanınır.

## Dosya yapısı
- `app/src/main/java/.../MainActivity.kt`: kamera, alt yazı ve sesli okuma
- `app/src/main/java/.../SignModel.kt`: sinir ağıyla tahmin
- `app/src/main/java/.../SignClassifier.kt`: kural tabanlı yedek
- `app/src/main/assets/`: el modeli ve eğitilmiş model
- `training/`: veri toplama, eğitim kodu ve veri

## Geliştirme günleri
- 14 Aralık: proje iskeleti, kamera önizleme
- 15 Aralık: MediaPipe el takibi ve işaret tanıma
- 16 Aralık: alt yazı ve sesli okuma
- 19 Aralık: README
- 21 Aralık: model eğitimi ve entegrasyonu
- 23 Aralık: ek veri, yeniden eğitim, telefonda test