# ZzZ Launcher

**Versi modifikasi tidak resmi** untuk Android ARM64, berbasis antarmuka dan kontrol Zalith Launcher 1. Versi `1.4.1.4-zzz.1` menggunakan ID aplikasi `com.zzz.launcher` dan kode versi `141401`. Kelas Java, namespace resource dan simbol JNI tetap memakai nama internal asal agar jembatan native dan kontrol lama tetap bekerja.

APK debug menargetkan Android 14 (API 34) dengan versi minimum Android 8 (API 26). Dukungan game 26.3 dan 26.4 masih perlu uji pada perangkat nyata. Baca [hasil uji dan batasan](HASIL-UJI.md) sebelum memasang.

## Mencoba game

1. Gunakan perangkat Android dengan ABI `arm64-v8a`. Utamakan perangkat dengan ukuran halaman memori 4 KB. Cadangkan dunia dan pengaturan jika memakai folder game lama.
2. Pasang APK debug. ID aplikasi yang terpisah memungkinkan instalasi berdampingan dengan Zalith. Data privat masing-masing aplikasi terpisah. Tunggu ekstraksi komponen awal dan pastikan Java **Internal-25** tersedia.
3. Gunakan akun yang memiliki Minecraft Java Edition. Pilih rilis vanilla **26.3** atau **26.4** melalui menu unduhan Zalith 1. Game dan asetnya diunduh dari sumber masing-masing. Arsip proyek dan APK ini tidak berisi klien Minecraft.
4. Mulai dengan **MobileGlues**, termasuk pada GPU Mali. Gunakan **Vulkan (SDL3)** hanya pada perangkat dengan dukungan driver yang memadai. Jika layar hitam atau pemuatan Vulkan gagal, pilih kembali MobileGlues dan mulai ulang game. Pilihan **Vulkan Zink** lama menjalankan OpenGL melalui Zink dan berbeda dari Vulkan langsung milik game.
5. Luncurkan game tanpa mod terlebih dahulu. Saat melapor, sertakan versi Android, GPU, ukuran halaman, renderer, versi game, serta bagian log kegagalan yang sudah dibersihkan dari data akun dan token.

Untuk versi berbasis SDL, launcher menyesuaikan `preferredGraphicsBackend` pada `options.txt` di direktori game menjadi `"opengl"` atau `"vulkan"` sesuai pilihan di launcher. Jika memakai renderer bawaan lama, launcher memilih MobileGlues selama sesi SDL. Pilihan tersimpan untuk versi lama tetap dipertahankan. Plugin renderer pihak ketiga memerlukan pengujian terpisah. Pada Mali dan Immortalis yang dikenali melalui EGL, launcher mengutamakan driver Vulkan sistem.

## Perubahan dari Zalith 1

| Bagian | Implementasi |
| --- | --- |
| UI dan input | Tata letak, editor, profil kontrol, mouse virtual dan alur navigasi Zalith 1 dipertahankan. Perubahan tampilan terbatas pada merek, keterangan modifikasi, kredit dan pilihan renderer. SDL menerima input dari jalur kontrol yang sama. |
| Java | Paket ARM64 Java 25 dari Zalith 2, penanda versi 25.0.5.1. Java 8, 17 dan 21 tetap tersedia untuk profil lama. Profil SDL membutuhkan Java 25 atau lebih baru. |
| LWJGL | Metadata pustaka menentukan pemilihan paket Android yang telah dimodifikasi oleh Zalith 2. Profil modern memakai 3.4.1 untuk permintaan LWJGL 3.4.3 dan 3.4.3-mojang. Jalur GLFW lama memakai 3.3.3 dengan lapisan LWJGLX untuk LWJGL 2. JAR LWJGL desktop dikecualikan dari classpath. |
| JNA | 26.3 memakai native 5.17.0 dan 26.4 memakai native 5.19.1 untuk alias 5.19.1-mojang. Hal ini menghindari permintaan AAR Mojang yang tidak tersedia. |
| SDL dan grafis | Jembatan SDL3 untuk SurfaceView dan TextureView, kompatibilitas SDL2, MobileGlues, SimpleFPEWrapper, OpenAL, Vulkan, shaderc, VMA dan SPIRV-Cross. |
| Integritas | Gradle menghasilkan daftar SHA-256 komponen runtime. Launcher memeriksa file yang dipilih dan mengekstrak ulang komponen yang rusak di penyimpanan privat. |

## Build lokal

Gunakan Linux x86-64 dengan JDK 21, Python 3.10+, kompilator C, Bash, unzip, Android SDK command-line tools, `ANDROID_HOME` dan `JAVA_HOME`. JDK 21 digunakan untuk kompilasi launcher. Java 25 untuk game sudah ada di aset proyek. Gradle Wrapper 8.11.1 mengunduh dependensi pada build pertama. Siapkan lisensi SDK dengan `sdkmanager --licenses` jika diperlukan.

```bash
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-34" "build-tools;34.0.0" "ndk;25.2.9519653"
chmod +x gradlew
bash tools/test-host.sh
./gradlew --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process clean :ZalithLauncher:assembleDebug
apk=ZalithLauncher/build/outputs/apk/debug/ZalithLauncher-debug.apk
python3 tools/verify_apk.py "$apk"
```

Untuk membandingkan tanda tangan metode dan field LWJGL dengan dua versi game, jalankan perintah berikut. Skrip mengambil metadata dan JAR resmi Mojang ke direktori sementara, memeriksa SHA-1, lalu membaca struktur kelas tanpa menjalankan game. Unduhan sekitar 84 MB.

```bash
python3 tools/test-clients.py "$apk"
```

Jika JAR sudah tersedia di komputer, pakai `python3 tools/check_lwjgl.py "$apk" /path/26.3.jar /path/26.4.jar` untuk pemeriksaan referensi secara lokal.

## GitHub Actions

Gunakan isi direktori **ZzZ-Launcher** sebagai root repositori, termasuk folder tersembunyi `.github`. [Workflow ARM64](.github/workflows/android.yml) berjalan saat push, pull request atau melalui **Actions → ZzZ Launcher ARM64 → Run workflow**. Saat menjalankan manual, opsi `check_clients` mengaktifkan pemeriksaan JAR Mojang. Artefak berisi APK debug dan SHA-256. Tidak diperlukan kunci rilis. Tanpa `CURSEFORGE_API_KEY`, fitur CurseForge dinonaktifkan oleh launcher.

Gradle membuat keystore debug lokal. Runner baru dapat memakai sertifikat berbeda sehingga Android bisa menolak pembaruan langsung. Cadangkan data sebelum mengganti instalasi. Simpan kunci penandatanganan rilis pribadi di luar repositori. Keystore pengembang asli tidak dibagikan.

## Sumber dan lisensi

- Basis [Zalith Launcher 1, ed8a5c8](https://github.com/ZalithLauncher/ZalithLauncher/tree/ed8a5c873b25f19d08aef5bdfc1084fd9aff836c) oleh MovTery dan para kontributor, dengan fondasi PojavLauncher dan Boardwalk.
- Backport dari [Zalith Launcher 2, a82ffd6](https://github.com/ZalithLauncher/ZalithLauncher2/tree/a82ffd63b77cac3803132b953c574f49bc32d793) mencakup modul LWJGL, komponen Java dan JNA, jembatan input, SDL, serta pustaka native ARM64.
- Kode launcher didistribusikan di bawah [GNU GPL v3](LICENSE). Lihat juga [lisensi Zalith 2](LICENSE-Zalith-2), [ketentuan tambahan dan kredit Zalith 2](README-Zalith-2.md#-license), [kredit Zalith 1](README-Zalith-1.md) dan [catatan modifikasi](NOTICE-ZzZ.txt). Lisensi masing-masing pustaka tetap berlaku. Teks GPL dan kredit disertakan dalam aset APK. Saat membagikan APK, sertakan kode sumber yang bersesuaian dan pemberitahuan lisensinya.
- Minecraft merupakan milik Mojang dan Microsoft. ZzZ Launcher dikembangkan secara independen.
