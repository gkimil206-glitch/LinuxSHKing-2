#!/usr/bin/env python3
"""
Memeriksa isi APK: library proot dan dependensinya harus ada di lib/arm64-v8a.
Dipakai di CI setelah assembleDebug. Gagal = build merah dengan pesan jelas.
"""
import sys, zipfile, io, struct, importlib.util, os

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location('c', os.path.join(HERE, 'check_native.py'))
chk = importlib.util.module_from_spec(spec); spec.loader.exec_module(chk)

REQUIRED = ['libproot.so', 'libtalloc.so', 'libandroid-shmem.so']

def main(apk):
    z = zipfile.ZipFile(apk)
    names = {n for n in z.namelist() if n.startswith('lib/arm64-v8a/')}
    have = {os.path.basename(n) for n in names}
    missing = [r for r in REQUIRED if r not in have]
    if missing:
        print('ERROR: APK tidak membawa:', ', '.join(missing))
        print('Isi lib/arm64-v8a di APK:', sorted(have) or '(kosong)')
        return 1
    # dependensi libproot harus ada di APK (atau library sistem)
    data = z.read('lib/arm64-v8a/libproot.so')
    tmp = '/tmp/_apk_libproot.so'
    open(tmp, 'wb').write(data)
    deps = chk.needed(tmp)
    bad = [d for d in deps if d not in have and d not in chk.SYSTEM_LIBS]
    if bad:
        print('ERROR: libproot.so butuh', bad, 'yang tidak ada di APK')
        return 1
    print('OK: APK membawa', ', '.join(REQUIRED), 'dan dependensinya lengkap')
    return 0

if __name__ == '__main__':
    sys.exit(main(sys.argv[1]))
