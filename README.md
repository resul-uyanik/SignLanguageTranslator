# SignLanguageTranslator

Kamera görüntüsündeki el işaretlerini tanıyıp alt yazı olarak gösteren ve sesli okuyan Android uygulaması (Kotlin, Android Studio).

## Özellikler
- Ön kamera ile canlı görüntü (ön kamera yoksa arka kamera kullanılır)
- MediaPipe Hand Landmarker ile elin 21 noktasının bulunması
- Parmakların açık/kapalı durumuna göre işaret tanıma
- Tanınan kelimelerin cümle olarak alt yazıda biriktirilmesi (en fazla 8 kelime)
- Her yeni kelimenin Türkçe sesli okunması (Android TextToSpeech)
- "Cümleyi oku" ve "Temizle" düğmeleri
- Üst şeritte parmak durumlarının hata ayıklama bilgisi olarak gösterilmesi

## Tanınan işaretler (basitleştirilmiş set)
| Parmak durumu | Kelime |
|---|---|
| 5 parmak açık | Merhaba |
| Yumruk | Evet |
| Sadece işaret parmağı | Ben |
| İşaret + orta parmak | Hayır |
| Sadece başparmak | Tamam |
| Başparmak + işaret + serçe | Seni seviyorum |

Bu set gerçek bir işaret dilinin tamamı değil, projede kullanılan basitleştirilmiş bir örnektir.

## Nasıl çalışır
1. CameraX her kareyi `ImageAnalysis` ile alır.
2. Kare döndürülüp MediaPipe Hand Landmarker'a verilir.
3. `SignClassifier` el noktalarından her parmağın açık mı kapalı mı olduğunu hesaplar. Parmak ucu bileğe, orta ekleminden daha uzaksa parmak açıktır. Başparmak için ucun işaret parmağı tabanına uzaklığına bakılır.
4. Aynı işaret üst üste 8 kare görülürse kararlı sayılır, böylece titreme önlenir.
5. Kararlı işaret alt yazıya eklenir ve sesli okunur. Elin görüntüden çıkması aynı kelimenin yeniden eklenmesine izin verir.

## Kullanılan teknolojiler
- Kotlin, Android Studio
- CameraX (kamera önizleme ve kare analizi)
- MediaPipe Tasks Vision (Hand Landmarker)
- Android TextToSpeech

## Kurulum
1. Projeyi klonlayın ve Android Studio ile açın.
2. Gradle senkronizasyonunun bitmesini bekleyin. MediaPipe modeli (`app/src/main/assets/hand_landmarker.task`) repoda hazır gelir.
3. Gerçek bir Android telefonu USB ile bağlayın ve USB hata ayıklamayı açın.
4. Telefonu seçip **Run** düğmesine basın ve kamera iznini verin.

Gereksinimler: Android 8.0 (API 26) ve üzeri, Türkçe sesli okuma için telefonda Türkçe ses verisinin yüklü olması.

## Bilinen sınırlamalar
- **Emülatörde çalışmaz.** MediaPipe'ın yerel kütüphanesi x86_64 emülatör için pakete girmediğinden uygulama açılışta kapanır. ARM işlemcili gerçek bir telefon gerekir.
- İşaret tanıma kural tabanlıdır, ışığa ve elin duruşuna göre hata yapabilir. Başparmak eşiği `SignClassifier.kt` içindeki `THUMB_RATIO` ile ayarlanabilir.
- Sadece tek el ve altı işaret desteklenir. Konuşmayı işaret diline çeviren yön projeye dahil değildir.

## Dosya yapısı
- `app/src/main/java/.../MainActivity.kt`: kamera, MediaPipe, alt yazı ve sesli okuma
- `app/src/main/java/.../SignClassifier.kt`: parmak durumu ve işaret sınıflandırma
- `app/src/main/res/layout/activity_main.xml`: ekran düzeni
- `app/src/main/assets/hand_landmarker.task`: MediaPipe el modeli

## Geliştirme günleri
- 14 Aralık: proje iskeleti, kamera önizleme
- 15 Aralık: MediaPipe el takibi ve işaret tanıma
- 16 Aralık: alt yazı ve sesli okuma
