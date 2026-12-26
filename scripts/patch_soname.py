#!/usr/bin/env python3
"""
Mengganti DT_NEEDED 'libtalloc.so.2' menjadi 'libtalloc.so' di dalam libproot.so.
Alasan: Gradle hanya memaketkan file berakhiran .so, jadi libtalloc.so.2 tidak ikut APK.
Penggantian dilakukan di tempat (panjang string sama), tanpa mengubah ukuran file.
"""
import sys

OLD = b'libtalloc.so.2\x00'
NEW = b'libtalloc.so\x00\x00\x00'

def patch(path):
    d = bytearray(open(path, 'rb').read())
    if OLD not in d:
        return 'sudah benar (tidak ada libtalloc.so.2)'
    if d.count(OLD) != 1:
        raise SystemExit(f'ERROR: pola ditemukan {d.count(OLD)} kali, harus tepat 1')
    i = d.index(OLD)
    d[i:i + len(OLD)] = NEW
    open(path, 'wb').write(bytes(d))
    return f'dipatch di offset {hex(i)}'

if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit('pemakaian: patch_soname.py <libproot.so>')
    print(patch(sys.argv[1]))
