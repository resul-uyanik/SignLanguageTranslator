# SignLanguageTranslator

Kamera görüntüsündeki el işaretlerini tanıyıp alt yazı olarak gösteren ve sesli okuyan Android uygulaması (Kotlin, Android Studio).

Proje hem mobil uygulama geliştirmeyi (kamera, arayüz, sesli okuma) hem de görüntü işlemeyi (el takibi, el noktalarından işaret sınıflandırma, model eğitimi) içerir.

## Özellikler
- Ön kamera ile canlı görüntü (ön kamera yoksa arka kamera kullanılır)
- MediaPipe Hand Landmarker ile elin 21 noktasının bulunması
- 12 işaretin tanınması: eğitilmiş küçük bir sinir ağı, güveni düşükse kural tabanlı yedek
- Tanınan kelimelerin cümle olarak alt yazıda biriktirilmesi (en fazla 8 kelime)
- Her yeni kelimenin Türkçe sesli okunması (Android TextToSpeech)
- "Cümleyi oku" ve "Temizle" düğmeleri
- Üst şeritte hangi yöntemin karar verdiğinin ve güven oranının gösterilmesi

## Tanınan işaretler (basitleştirilmiş set)
Bunlar el şekilleridir, gerçek bir işaret dilinin kelimeleri değildir.

| Kelime | El şekli |
|---|---|
| Merhaba | 5 parmak açık |
| Evet | Yumruk |
| Ben | Sadece işaret parmağı |
| Hayır | İşaret + orta parmak (V) |
| Tamam | Sadece başparmak yukarı |
| Seni seviyorum | Başparmak + işaret + serçe |
| Üç | İşaret + orta + yüzük |
| Dört | Başparmak kapalı, dört parmak açık |
| Güzel | Başparmak ve işaret parmağı halka (OK) |
| Telefon | Başparmak + serçe |
| Müzik | İşaret + serçe |
| Yok | Başparmak + işaret (L şekli) |

## Nasıl çalışır
1. CameraX her kareyi `ImageAnalysis` ile alır.
2. Kare döndürülüp MediaPipe Hand Landmarker'a verilir, elin 21 noktası çıkar.
3. `SignModel` noktaları normalize eder (bilek orijin, bilek ile orta parmak tabanı arası uzaklık 1) ve küçük sinir ağıyla (42 giriş, 32 gizli nöron, 12 çıkış) tahmin yapar.
4. Model güveni %70 ve üzerindeyse model kararı kullanılır. Altındaysa `SignClassifier` (kural tabanlı: parmak açık/kapalı durumu) yedek olarak devreye girer. Yedek yalnızca ilk altı işareti bilir.
5. Aynı işaret üst üste 8 kare görülürse kararlı sayılır, böylece titreme önlenir.
6. Kararlı işaret alt yazıya eklenir ve sesli okunur. Elin görüntüden çıkması aynı kelimenin yeniden eklenmesine izin verir.

## Model eğitimi (`training/`)
- `signs.py`: 12 işaretin listesi
- `collect_data.py`: webcam ile her işaretten 300 örnek (toplam 3600) el noktası kaydeder, `training/data/landmarks.csv` dosyasına yazar
- `train.py`: yalnızca numpy ile küçük bir sinir ağı eğitir. Aynalama ve küçük gürültüyle veri çoğaltılır. Ağırlıklar `app/src/main/assets/sign_model.json` dosyasına yazılır ve uygulama doğrudan bunu okur, ek kütüphane gerekmez.

Yeniden eğitmek için:

```
cd training
py -m venv venv
source venv/Scripts/activate
pip install -r requirements.txt
python collect_data.py   # isteğe bağlı: yeni veri topla
python train.py
```

### Sonuçlar
- Test doğruluğu: **%97,1** (her işaretin %20'si test için ayrıldı).
- Test verisi eğitim verisiyle aynı kayıt oturumundan geldiği için bu oran iyimserdir. Farklı kişi, ışık ve kamerada daha düşük çıkması beklenir.
- En belirgin karışıklık Merhaba ile Dört arasında (fark yalnızca başparmak). Hayır ile Yok da ara sıra karışır.

## Kullanılan teknolojiler
- Kotlin, Android Studio
- CameraX (kamera önizleme ve kare analizi)
- MediaPipe Tasks Vision (Hand Landmarker)
- Android TextToSpeech
- Python, numpy, OpenCV, MediaPipe (veri toplama ve eğitim)

## Kurulum
1. Projeyi klonlayın ve Android Studio ile açın.
2. Gradle senkronizasyonunun bitmesini bekleyin. El modeli (`hand_landmarker.task`) ve eğitilmiş model (`sign_model.json`) `app/src/main/assets/` içinde hazır gelir.
3. Gerçek bir Android telefonu USB ile bağlayın ve USB hata ayıklamayı açın.
4. Telefonu seçip **Run** düğmesine basın ve kamera iznini verin.

Gereksinimler: Android 8.0 (API 26) ve üzeri, Türkçe sesli okuma için telefonda Türkçe ses verisinin yüklü olması.

## Bilinen sınırlamalar
- **Uygulama gerçek bir telefonda henüz test edilmemiştir.** Kod derlenmektedir, ancak cihaz üzerindeki doğruluk ve performans ölçülmemiştir.
- **Emülatörde çalışmaz.** MediaPipe'ın yerel kütüphanesi x86_64 emülatör için pakete girmediğinden uygulama açılışta kapanır. ARM işlemcili gerçek bir telefon gerekir.
- Eğitim verisi tek kişiden ve bilgisayar kamerasından toplandı. Telefon ön kamerasında doğruluk düşebilir.
- Sadece tek el ve anlık el şekli tanınır, hareketli işaretler desteklenmez.
- Konuşmayı işaret diline çeviren yön projeye dahil değildir.

## Dosya yapısı
- `app/src/main/java/.../MainActivity.kt`: kamera, MediaPipe, alt yazı ve sesli okuma
- `app/src/main/java/.../SignModel.kt`: eğitilmiş sinir ağıyla tahmin
- `app/src/main/java/.../SignClassifier.kt`: kural tabanlı yedek sınıflandırıcı
- `app/src/main/res/layout/activity_main.xml`: ekran düzeni
- `app/src/main/assets/`: `hand_landmarker.task` ve `sign_model.json`
- `training/`: veri toplama ve eğitim kodu, `data/landmarks.csv`

## Geliştirme günleri
- 14 Aralık: proje iskeleti, kamera önizleme
- 15 Aralık: MediaPipe el takibi ve işaret tanıma
- 16 Aralık: alt yazı ve sesli okuma
- 19 Aralık: README
- 21 Aralık: 12 işaretli veri toplama, model eğitimi ve modelin uygulamaya entegrasyonu