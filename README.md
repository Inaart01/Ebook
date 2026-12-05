# Pembaca PDF Pribadi

Aplikasi Android untuk membaca buku PDF secara **100% offline**. Tanpa backend, tanpa akun, tanpa iklan, dan gratis untuk penggunaan pribadi. Semua data tersimpan di perangkat.

> **Status:** prototipe fungsional. Kode disusun untuk dibuka di Android Studio, tetapi belum melalui pengujian di banyak perangkat.

## Fitur

**Rak buku**
- Impor PDF lewat Storage Access Framework (SAF). Sampul diambil otomatis dari halaman 1, lengkap dengan judul dan jumlah halaman.
- Kartu "Lanjutkan Membaca" untuk buku terakhir yang dibuka, dengan progres halaman.
- Filter `Semua`, `Sedang Dibaca`, `Selesai`; pencarian judul; urutan `Terakhir`, `Judul`, `Progres`.
- Tekan lama sebuah buku untuk menandainya selesai atau menghapusnya.

**Pembaca**
- **PDF Asli:** halaman dirender dengan `PdfRenderer`, mendukung zoom, scroll dua arah, dan potong margin putih otomatis.
- **Mode Teks (Reflow):** teks diekstrak dengan PDFBox dan ditampilkan sebagai teks Compose. Ukuran huruf, jarak baris, dan jenis huruf (Serif/Sans) bisa diatur.
- **OCR untuk PDF scan:** halaman yang berupa gambar dikenali teksnya langsung di perangkat (ML Kit, offline), disimpan supaya tidak diproses ulang, lalu tampil di Mode Teks dan bisa disorot serta dibacakan.
- **Tema baca:** Terang, Sepia, dan AMOLED (hitam pekat). Pada PDF Asli, tema diterapkan dengan `ColorMatrix` sehingga halaman putih ikut berubah tanpa merusak gambar.
- **Text-to-Speech:** membacakan halaman aktif lalu lanjut ke halaman berikutnya, dengan pilihan kecepatan.
- **Layar penuh:** ketuk 25% kiri untuk halaman sebelumnya, 25% kanan untuk berikutnya, 50% tengah untuk menampilkan atau menyembunyikan kontrol.

**Catatan**
- Bookmark per halaman.
- Sorotan teks dengan tiga warna (Mode Teks) dan catatan pada tiap sorotan.
- Daftar isi dari outline PDF.
- Ekspor bookmark dan catatan ke file Markdown (`.md`).

## Tech stack

| Bagian | Teknologi |
|---|---|
| Bahasa dan UI | Kotlin, Jetpack Compose, Material 3 |
| Arsitektur | MVVM dengan `StateFlow` |
| Database | Room |
| Render PDF | `android.graphics.pdf.PdfRenderer` |
| Ekstrak teks | [`pdfbox-android`](https://github.com/TomRoush/PdfBox-Android) |
| OCR | Google ML Kit Text Recognition (model Latin, offline) |
| Gambar sampul | Coil |
| Suara | `android.speech.tts.TextToSpeech` |
| Navigasi | Navigation Compose |

Versi pustaka ada di `gradle/libs.versions.toml`. Database saat ini versi 2; upgrade dari versi 1 ditangani migrasi otomatis.

## Cara build

Kebutuhan: Android Studio Ladybug (2024.2) atau lebih baru, JDK 17, dan perangkat atau emulator dengan Android 8.0 (API 26) ke atas.

```bash
git clone <url-repositori-anda>
cd PdfReader
```

1. Buka folder proyek di Android Studio, lalu tunggu Gradle sync selesai.
2. Pilih perangkat, lalu tekan **Run**.
3. Atau lewat terminal: `./gradlew assembleDebug`. APK ada di `app/build/outputs/apk/debug/`.

Jika `gradlew` belum ada, biarkan Android Studio membuatnya saat sync pertama.

## Mengunggah ke GitHub

1. Buat repositori kosong di github.com (tanpa README, karena proyek ini sudah punya).
2. Dari folder proyek:

```bash
git init -b main
git add .
git commit -m "Pembaca PDF pribadi: versi awal"
git remote add origin https://github.com/<username-anda>/PdfReader.git
git push -u origin main
```

Setiap push ke `main` menjalankan workflow **Build APK** (`.github/workflows/build.yml`). Hasilnya, file APK debug, ada di tab **Actions**, di bagian *Artifacts*. Workflow memakai Gradle 8.9 langsung. Jika Anda membuat Gradle wrapper lewat Android Studio dan meng-commit-nya, ganti perintah build menjadi `./gradlew assembleDebug`.

## Struktur proyek

```
app/src/main/java/com/pribadi/pdfreader/
├── PdfReaderApp.kt          Inisialisasi PDFBox
├── MainActivity.kt
├── data/
│   ├── local/               Entity, DAO, dan AppDatabase (Room)
│   ├── pdf/                 PdfHelper (impor, sampul, render) dan TextExtractor
│   ├── export/              MarkdownExporter
│   └── repository/          BookRepository
├── ui/
│   ├── navigation/          NavGraph
│   ├── home/                HomeScreen dan HomeViewModel
│   ├── reader/              ReaderScreen dan ReaderViewModel
│   └── theme/               Theme dan ReaderTheme (ColorMatrix)
└── util/                    TtsController, CropUtil, dan OcrHelper (OCR)
```

## Privasi dan izin

- Aplikasi **tidak meminta izin internet** dan tidak mengirim data apa pun.
- File PDF dibuka lewat SAF dan hanya dibaca. Aplikasi menyimpan izin baca ke file yang Anda pilih, bukan menyalin isinya.
- Sampul, database, dan pengaturan tersimpan di penyimpanan privat aplikasi.

## Batasan yang diketahui

- **OCR tidak selalu sempurna.** Hasil baik untuk cetakan yang jelas, tetapi bisa salah baca pada scan buram, huruf kecil, tabel, rumus, atau tulisan tangan. Tata letak berkolom dibaca per blok. Model OCR menambah ukuran APK sekitar 4 MB per arsitektur CPU.
- **Sorotan hanya di Mode Teks.** `PdfRenderer` menghasilkan gambar, sehingga teks pada PDF Asli tidak bisa dipilih.
- Kualitas Mode Teks bergantung pada struktur PDF. Tata letak berkolom, tabel, dan rumus bisa berantakan.
- PDFBox memuat seluruh dokumen ke memori, jadi file yang sangat besar bisa lambat atau berat.
- Pinch-zoom dan gestur geser untuk membalik halaman belum ada. Zoom memakai tombol di panel kontrol.
- Suara TTS bergantung pada mesin TTS dan paket bahasa yang terpasang di perangkat.

## Ide pengembangan

- OCR dari file gambar (foto halaman) selain PDF
- Pencarian teks di dalam buku
- Pinch-zoom dan geser untuk membalik halaman
- Estimasi sisa waktu baca
- Ikon aplikasi dan tema warna sendiri
- Cadangan dan pemulihan database

## Lisensi

Tambahkan berkas `LICENSE` sesuai pilihan Anda. Perhatikan bahwa `pdfbox-android` berlisensi Apache 2.0.
