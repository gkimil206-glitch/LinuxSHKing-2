Taruh di folder ini dua binary arm64 (ELF aarch64):

  libproot.so          binary proot (wajib)
  libproot-loader.so   loader proot (disarankan)

Binary ini TIDAK disertakan di repo. Ambil dari paket proot untuk Android
(misalnya paket proot di Termux, lalu ganti nama sesuai di atas), atau build sendiri.
Tanpa libproot.so, aplikasi akan memberi tahu bahwa binary ini belum ada.
