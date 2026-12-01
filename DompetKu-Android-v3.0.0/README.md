# DompetKu v3.0.0 — Android Personal Finance Tracker

Project Android lengkap (Kotlin + Material 3 + Hybrid Offline WebView + 13 JUnit Test Suites) siap dikompilasi menjadi **`DompetKu-v3.0.0.apk`** melalui GitHub Actions.

## Ringkasan Pembaruan Iteration 2 (v3.0.0)
- **[1] Balance Visibility Toggle:** Saldo total otomatis tersembunyi (`Rp ••••••`) setiap cold start & resume dengan tombol mata + opsi `FLAG_SECURE`.
- **[2] 6-Digit PIN + Keystore:** Salted PBKDF2 + AndroidKeyStore AES-256-GCM, constant-time verify, exponential backoff lockout, migrasi aman dari PIN 4-digit lama, dan pemulihan Lupa PIN via kunci layar perangkat.
- **[3] Global Sign Color Rule:** `SignColorResolver` (hijau = tambah/hemat, merah = kurang/boros, abu = netral) + tanda `+/−` & panah `▲/▼`.
- **[4] Quantile Heatmap:** Pengeluaran (merah), Pemasukan (hijau), dan Bersih (diverging) tahan outlier + legenda.
- **[5] Compact Value Labels:** Label ringkas (`1,2jt`, `350rb`) anti-tumpang tindih pada Bar, Line, Candlestick, dan Heatmap.
- **[6] Tab Kantong:** Tanpa filter periode + Edit Kantong + Edit Saldo atomik lewat transaksi `Koreksi Saldo` (abu-abu, dikecualikan dari statistik belanja).
- **[7] Pengingat / Notifikasi:** Jadwal Tanggal/Waktu (sekali/harian/mingguan) + Countdown + Doze-safe `AlarmManager` + tahan reboot + deep-link langsung ke form Catat Transaksi.
- **[8] & [15] Donut 3 Varian + Fix Glitch Tab:** Pager geser (Keluar / Masuk / Gabungan), hint `"Tap untuk sorot"` di kiri bawah, tanpa animasi berputar ulang saat ganti tab.
- **[9] & [16] Line/Area 3 Varian + Zoom & Pan (Custom):** Pinch-zoom `1x–10x`, geser horizontal, tombol `−/+/Reset`, dan arbitrase gestur pager.
- **[10] Daftar Transaksi:** Grup tanggal dengan nama hari Indonesia (`Sen, 01 Des 2026`), *hanging indent*, dan subtotal harian.
- **[11] Insight Variatif:** `InsightEngine` (10+ jenis insight) dengan *tap-to-cycle*.
- **[12] Summary Badges:** Ikon gradien melingkar untuk Total Pemasukan & Total Pengeluaran + animasi angka.
- **[13] Fix Login Google Drive:** Membaca `ApiException` sebelum menyimpulkan batal, menampilkan kode error & SHA-1 APK runtime + tombol salin diagnostik + retry token kadaluarsa.
- **[14] Export dengan Pemilihan Periode:** Pilih Harian/Mingguan/Bulanan/Tahunan/Custom + preview jumlah transaksi sebelum export `.xlsx`/`.pdf`.
- **[17] Default Monthly Budget (Rp 5.875.000):** 13 pos kegiatan yang dapat diedit penuh + saran turunan timeframe lain tanpa menimpa budget kustom pengguna.
