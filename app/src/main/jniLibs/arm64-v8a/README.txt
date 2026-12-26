Library native arm64 untuk proot. Sudah ada:

  libproot.so          binary proot (arm64)
  libproot-loader.so   loader proot (arm64, statis)

libproot.so juga BUTUH dua library lagi di folder ini:

  libtalloc.so.2       dari paket libtalloc Termux
  libandroid-shmem.so  dari paket libandroid-shmem Termux

Build akan gagal dengan pesan jelas jika salah satunya belum ada
(lihat scripts/check_native.py).
