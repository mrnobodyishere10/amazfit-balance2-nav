# Desain UI — Amazfit Nav Companion (redesign 5.3.0)

Identitas: instrumen touring yang hangat dan terasa dibuat dengan tangan, bukan kaca gelap generik.
Patokan mutu hierarki peta-pertama: Garmin Edge / Kurviger / OsmAnd (belajar hierarkinya, bukan meniru permukaannya).

## Keputusan

- Palet 3 inti + 1 aksen — ivory hangat `#FFFBF2`/`#FFF6E9`, tinta `#1B2420`, hijau rute `#0E5B43`, oranye sinyal `#E85D1F`: satu aksen saja supaya mata langsung tahu mana yang penting.
- CTA utama memakai oranye lebih dalam `#D94F14` — teks putih di atas `#E85D1F` hanya 3,49:1, di `#D94F14` naik dan lolos untuk teks besar tebal.
- Sage `#5C6B62` untuk teks sekunder dan hairline `#E7DCC8` untuk garis — netral hangat, bukan abu-biru dingin.
- Merah `#C62828` hanya untuk Akhiri dan Rekam — bahaya/berhenti harus satu-satunya yang merah.
- Tanpa neon dan tanpa warna per-chip — pelangi chip lama membuat semua elemen berteriak bersamaan.
- Peta tetap full-screen, UI melayang sebagai instrumen ivory dengan bayangan hangat — peta adalah produknya, panel hanya alatnya.
- Radius bersistem: sheet 28dp (atas), kartu 20dp, chip pill 999dp, tombol 16dp — tidak semua elemen pill supaya hierarki bentuk terbaca.
- Semua emoji diganti ikon vektor orisinal gaya garis (`res/drawable/ic_*.xml`) — emoji berbeda di tiap HP dan terlihat seperti mainan.
- Search bar satu-satunya elemen fokal saat idle (56dp, ikon hijau, aksi "Cari" oranye) — tugas utama aplikasi adalah mencari tujuan.
- Pintasan cepat jadi chip ivory ikon+label 44dp — target sentuh aman untuk dipakai sambil berhenti di motor.
- Kontrol kanan digabung satu stack ivory berdivider (tema, lokasi, kompas, pengaturan, panduan) 48dp — lima tombol melayang terpisah terlihat berantakan.
- Bar status idle jadi pill ivory ramping dengan titik hijau — status itu sekunder, bukan pengumuman.
- Sheet pratinjau: drag handle, judul tujuan 20sp, ringkasan rute angka besar hijau 22sp — angka yang dicari mata harus paling besar.
- Chip kendaraan aktif = hijau penuh teks ivory, idle = ivory tinta — keadaan aktif terbaca dari kontras, bukan warna-warni.
- Singgah/Ekspor GPX aksi tenang berbingkai, "Mulai navigasi" CTA oranye full-width 56dp, Offline/Langkah sekunder — satu aksi utama per layar.
- Banner navigasi aktif permukaan hijau dalam, teks ivory, panah dalam lingkaran oranye — terbaca sekilas saat berkendara.
- Bar bawah navigasi: ETA besar hijau, meta sage, Balik tenang, Akhiri outline merah — berhenti harus mudah ditemukan tapi tidak mengalahkan ETA.
- Garis rute di peta oranye sinyal dengan casing ivory, penanda lokasi hijau — rute harus menang dari warna jalan OSM.
- Tema Material3 terang kustom (`Theme.AmazfitNav`) — dialog, switch, dan checkbox mewarisi palet, bukan abu bawaan.
- Tipografi sans-serif / sans-serif-medium dengan skala jelas (judul 20, ringkasan 22, isi 14–15, caption 12,5) — tidak semua teks bold kecil.
- Target sentuh ≥44dp dan `contentDescription` di semua tombol ikon — dipakai di jalan, bukan di meja.
- Layar laporan 3D dan studio share memakai sistem yang sama; viewport 3D tetap gelap karena itu adegan render, bukan panel UI.
- Renderer peta jam hanya diganti warna neonnya ke hijau lembut/oranye — layar jam kecil butuh kontras, bukan identitas baru.
