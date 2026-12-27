"""Buat dan periksa catatan serah terima. Python 3.9+, tanpa paket tambahan."""
import argparse
import datetime as dt
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
LOG = ROOT / "CHANGELOG.md"
MARK = "<!-- catatan-terbaru -->"
FIELDS = ("Permintaan", "Hasil dan cara pakai", "Berkas", "Data dan izin",
          "Pengujian", "Distribusi", "Sisa pekerjaan")


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True)


def version():
    gradle = (ROOT / "app/build.gradle").read_text(encoding="utf-8")
    manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    name = re.search(r"""versionName\s+['"]([0-9]+\.[0-9]+\.[0-9]+)['"]""", gradle)
    code = re.search(r"versionCode\s+(\d+)", gradle)
    if not name or not code:
        raise ValueError("Versi Gradle tidak terbaca.")
    v, n = name[1], code[1]
    if f'android:versionName="{v}"' not in manifest or f'android:versionCode="{n}"' not in manifest:
        raise ValueError("Versi Gradle dan manifest berbeda.")
    if f"Bagus-Life-OS-v{v}.apk" not in (ROOT / "build-apk.sh").read_text(encoding="utf-8"):
        raise ValueError("Perbarui nama APK di build-apk.sh.")
    return f"v{v} · kode {n}"


def changes(base):
    sha = git("rev-parse", "--verify", "--end-of-options", base+"^{commit}").strip()
    paths = git("diff", "--name-only", "--no-renames", "-z", sha, "--").split("\0")
    return sha, [s for s in paths if s and s != LOG.name]


def latest(log):
    if log.count(MARK) != 1:
        raise ValueError("Penanda catatan tidak ditemukan atau ganda.")
    return log.split(MARK)[1].strip().split("\n## ", 1)[0].strip()


def run():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("aksi", choices=["tambah", "cek"])
    p.add_argument("--judul")
    p.add_argument("--base", default="HEAD", help="commit sebelum perubahan")
    args = p.parse_args()
    sha, paths = changes(args.base)
    log = LOG.read_text(encoding="utf-8")
    entry = latest(log)
    ver = version()
    if args.aksi == "tambah":
        if not args.judul or not args.judul.strip() or "\n" in args.judul:
            p.error("Isi --judul dengan satu baris.")
        if "[ISI]" in entry:
            raise ValueError("Lengkapi draf pertama sebelum menambah lagi.")
        day = dt.datetime.now(dt.timezone(dt.timedelta(hours=7))).date()
        rows = [f"## {day} · {ver} · {args.judul.strip()}", ""]
        for field in FIELDS:
            value = "[ISI]"
            if field == "Berkas":
                value = ", ".join(f"`{s}`" for s in paths) or "`CHANGELOG.md`"
            rows.append(f"- **{field}** — {value}")
        LOG.write_text(log.replace(MARK, MARK+"\n\n"+"\n".join(rows)), encoding="utf-8")
        print("Lengkapi [ISI] di CHANGELOG.md, lalu jalankan cek.")
        return
    if not entry.startswith("## ") or ver not in entry.splitlines()[0]:
        raise ValueError("Catatan paling atas harus mengikuti versi saat ini, "+ver)
    for field in FIELDS:
        if not re.search(r"^- \*\*"+re.escape(field)+r"\*\* — \S", entry, re.M):
            raise ValueError("Kolom belum diisi: "+field)
    if "[ISI]" in entry:
        raise ValueError("Masih ada [ISI] di catatan terbaru.")
    if paths:
        old = git("ls-tree", "--name-only", sha, "--", LOG.name)
        if old and latest(git("show", sha+":"+LOG.name)) == entry:
            raise ValueError("Ada perubahan tanpa pembaruan catatan teratas.")
        added = "\n".join(line[1:] for line in git("diff", "--unified=0", sha, "--", LOG.name).splitlines() if line.startswith("+"))
        missing = [s for s in paths if "`"+s+"`" not in added and "`"+s+"`" not in entry]
        if missing:
            raise ValueError("Cantumkan path lengkap di catatan: "+", ".join(missing))
    print("Dokumentasi sesuai", ver, "• berkas berubah di luar log:", len(paths))


if __name__ == "__main__":
    try:
        run()
    except (ValueError, OSError, subprocess.CalledProcessError) as e:
        sys.exit(str(e))
