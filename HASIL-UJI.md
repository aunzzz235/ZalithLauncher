# Hasil uji ZzZ Launcher 1.4.1.4-zzz.1

**Kesimpulan** — APK debug ARM64 berhasil dikompilasi, ditandatangani dan diperiksa pada host Linux. Pengujian belum mencakup sesi bermain pada perangkat Android. Dukungan Minecraft 26.3 dan 26.4 masih eksperimental.

## APK yang dibagikan

| Pemeriksaan | Hasil |
| --- | --- |
| Berkas | `ZzZ-Launcher-arm64-debug.apk`, 177.629.337 byte |
| SHA-256 | `aa41e9e5e241280a369e0d672f7a677d37bbf9b122fa582d868464c6dfa4bf35` |
| Identitas dari aapt | ZzZ Launcher, `com.zzz.launcher`, kode versi 141401 |
| Platform | Android API 26–34 untuk minimum dan target, hanya `arm64-v8a` |
| Build bersih | Lulus dengan JDK 21, Gradle 8.11.1, SDK 34 dan NDK 25.2.9519653. Ada peringatan deprekasi dan kode native lama. |
| Tanda tangan | `apksigner verify` lulus skema v2 dengan satu sertifikat debug. |
| Runtime dan JNI | 49 komponen cocok dengan daftar SHA-256. 53 berkas .so yang diperiksa langsung di APK adalah ELF64 AArch64. Pemeriksaan terpisah menemukan JVM Java 25 AArch64 di arsip runtime. Simbol kunci SDL, Vulkan dan input tersedia. |
| Kontrol dan atribusi | Hash SHA-256 `default.json` sama dengan Zalith 1, yaitu `813552f2e7ae13725f47ac1ec1b65ae369d8dc2939fb2757a89f0c4ddd9d707d`. Teks GPL, kredit dan penanda modifikasi tersedia. |
| GitHub Actions | Workflow lulus actionlint 1.7.7. Perintah build dan verifikasi dijalankan di Linux lokal. Belum ada eksekusi melalui runner GitHub. |

## Kesesuaian dengan rilis resmi

Skrip membandingkan metadata yang dipakai tes dengan JSON resmi dan memeriksa ukuran serta SHA-1 JAR Mojang. Kemudian skrip membaca referensi metode dan field LWJGL dari kelas klien dan mencocokkannya dengan JAR dalam APK, termasuk anggota yang diwariskan.

| Minecraft | Java | Pustaka yang diminta | Paket Android | JNA native | Referensi cocok | Tidak ditemukan |
| --- | --- | --- | --- | --- | --- | --- |
| [26.3](https://piston-meta.mojang.com/v1/packages/cf69ce90f2bff8d61728962f54cb96bd9fadb698/26.3.json) | 25 | 3.4.3 | 3.4.1 + patch SDL3 | 5.17.0 | 1.173 | 0 |
| [26.4](https://piston-meta.mojang.com/v1/packages/bd4b52d05a8ff49bef228d21b9ea5f60fda1d70a/26.4.json) | 25 | 3.4.3-mojang | 3.4.1 + patch SDL3 | 5.19.1 | 1.329 | 0 |

Kecocokan tanda tangan metode dan field belum membuktikan bahwa game bisa mencapai menu utama, menampilkan dunia, mengakses driver, atau mengolah input dengan benar. JAR game tidak disertakan.

## Hasil yang perlu diperhatikan

- Tes host untuk pilihan Java, argumen JVM, classpath, JNA, versi GLFW lama, dan deteksi nama GPU Mali, Immortalis serta Adreno lulus.
- Tes native `event_wait_test` lulus pada dua eksekusi terakhir tanpa pengulangan. Pada dua eksekusi sebelumnya, `frame_limiter_precision` sempat gagal dengan nilai maksimum 16,672 ms dan 6,230 ms di atas tenggat. Batasnya 5 ms, dengan rata-rata di bawah 1 ms. Skrip mencetak kegagalan dan hanya mengulang sekali jika tes ini satu-satunya yang gagal. Ketepatan waktu frame di Android belum diukur.
- Dari 53 pustaka yang diperiksa langsung di APK, 32 memiliki segmen PT_LOAD dengan penyelarasan kurang dari 16 KB. Perangkat dengan halaman memori 16 KB dapat mengalami kegagalan saat memuat pustaka. Gunakan perangkat 4 KB untuk pengujian pertama.
- ADB tidak menemukan perangkat dan host tidak menyediakan akselerasi KVM. Instalasi, autentikasi, unduhan melalui aplikasi, ekstraksi di Android, gameplay, Vulkan dan MobileGlues pada Mali, audio serta kontrol sentuh belum diuji langsung. Integrasi CurseForge dinonaktifkan karena build ini tanpa kunci API.

## Pengujian perangkat berikutnya

1. Catat hasil `adb shell getprop ro.product.cpu.abilist` dan `adb shell getconf PAGE_SIZE`. Pilih perangkat dengan ABI arm64-v8a dan mulai dari ukuran halaman 4096.
2. Pasang APK dengan `adb install ZzZ-Launcher-arm64-debug.apk`. Periksa ekstraksi Internal-25, judul, kredit dan editor kontrol.
3. Jalankan 26.3 dan 26.4 vanilla secara terpisah dengan MobileGlues. Periksa baris log `SDL3=true`, JNA, Java 25 dan hasil deteksi GPU. Buka dunia percobaan dan uji gerak, kamera, klik kiri serta kanan, inventaris, obrolan, suara, jeda dan kembali dari latar belakang.
4. Ulangi dengan Vulkan (SDL3) jika driver mendukungnya. Periksa backend yang benar-benar dipakai melalui log game. Catat kegagalan loader, kerusakan grafis, frame yang tersendat dan penutupan paksa.
5. Jalankan satu versi GLFW lama dan pastikan profil kontrol serta renderer yang tersimpan masih sesuai. Hindari membuka dunia yang sama dengan versi Minecraft yang lebih lama.
