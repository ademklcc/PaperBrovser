# PaperScreen Browser (Android APK)

Bu proje **GitHub Actions** kullanarak bilgisayarınıza Android Studio kurmadan doğrudan `.apk` dosyası üretmeniz için hazırlanmıştır.

## GitHub'da APK Nasıl Derlenir?

1. GitHub'da yeni bir repository (depo) oluşturun.
2. Bu ZIP içindeki tüm dosyaları (`.github/` klasörü dahil) deponuza yükleyin (`git push` veya GitHub web arayüzünden yükleme).
3. GitHub deponuzda üstteki **Actions** sekmesine tıklayın.
4. **Build PaperScreen APK** iş akışı otomatik çalışacaktır (veya **Run workflow** ile elle başlatabilirsiniz).
5. İşlem tamamlandığında sayfanın altındaki **Artifacts -> PaperScreen-Browser-APK** bağlantısına tıklayarak `app-debug.apk` dosyasını telefonunuza indirip kurabilirsiniz.
