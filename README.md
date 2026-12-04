# Lite Launcher (branch stock-android-17)

Launcher ringan tanpa dependensi (Java, tanpa AndroidX) yang meniru Pixel Launcher di Android 17.

- Home: At a Glance (tanggal + alarm), grid 4x5 / 5x5 / 5x6, hotseat 4 app, bilah cari pil di bawah
- Geser atas = app drawer (blur, saran app, cari, tarik turun untuk menutup)
- Geser bawah di home = buka panel notifikasi (refleksi, bisa gagal di sebagian ROM)
- Tekan lama app = shortcut app, Info app, Tambah/Hapus dari home, Copot
- Tekan lama area kosong = Wallpaper & gaya, Setelan home
- Warna Material You (Android 12+), ikon bertema (Android 13+), nama app bisa disembunyikan
- String di `res/values` (EN) dan `res/values-in` (ID)

Belum ada: seret-lepas ikon, banyak halaman home, widget, badge notifikasi.

Build: Actions > Build APK (workflow_dispatch), arm64, ditandatangani testkey AOSP.
