"""Runs yt-dlp inside the iOS app. Called by PythonBridge.c."""
import os
import re
import shutil
import sys
import time
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).parent
BUNDLED = HERE / "yt-dlp"
LATEST = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp"

# iOS has no certificate file that Python can read, so the app carries its own.
os.environ.setdefault("SSL_CERT_FILE", str(HERE / "cacert.pem"))

# There is no ffmpeg on iOS, so only ask for files an iPhone can play as they are:
# H.264 video with AAC audio beside it (the app joins them), or one complete file.
FORMATS = "/".join([
    "bv[ext=mp4][vcodec~='^(avc1|h264)'][protocol^=http]+ba[ext=m4a][protocol^=http]",
    "b[ext=mp4][protocol^=http]",
    "b[protocol^=http]",
    "bv[ext=mp4][protocol^=http]",
])


def update_daily(newest):
    """Sites change often; a fresh yt-dlp keeps the app working without reinstalling it."""
    checked = newest.with_suffix(".checked")
    if checked.exists() and time.time() - checked.stat().st_mtime < 24 * 60 * 60:
        return
    partial = newest.with_suffix(".partial")
    try:
        with urllib.request.urlopen(LATEST, timeout=20) as source, partial.open("wb") as target:
            shutil.copyfileobj(source, target)
        with zipfile.ZipFile(partial) as archive:
            if archive.testzip() is None and "yt_dlp/version.py" in archive.namelist():
                partial.replace(newest)
                checked.touch()
    except Exception as error:
        print(f"Update failed; using the current yt-dlp: {error}")
    finally:
        partial.unlink(missing_ok=True)


def load_yt_dlp(storage):
    if "yt_dlp" not in sys.modules:
        newest = Path(storage) / "yt-dlp"
        update_daily(newest)
        for engine in (newest, BUNDLED):
            if not engine.exists():
                continue
            sys.path.insert(0, str(engine))
            try:
                import yt_dlp  # noqa: F401
                break
            except Exception as error:
                print(f"Can't use {engine}: {error}")
                sys.path.remove(str(engine))
                for name in [n for n in sys.modules if n.split(".")[0] == "yt_dlp"]:
                    del sys.modules[name]
    return sys.modules["yt_dlp"]


def readable(error):
    """yt-dlp's message without its "ERROR: [site] id:" prefix and command-line advice."""
    text = re.sub(r"\x1b\[[0-9;]*m", "", str(error))
    if "Requested format is not available" in text:
        return "This site streams its video in a way the iPhone app can't save yet."
    text = re.sub(r"^ERROR: (\[[^\]]+\] )?([\w-]+: )?", "", text)
    return re.split(r"; please report| \(caused by|\. Use --|\. See ", text)[0][:300] or "Something went wrong."


class Log:
    """Prints yt-dlp's messages and remembers its last error."""
    failure = None

    def debug(self, message):
        print(message)

    info = warning = debug

    def error(self, message):
        print(message)
        self.failure = message


def download(link, folder, storage, status):
    """Returns "OK", or a message for the user."""
    try:
        status("Getting ready…")
        yt_dlp = load_yt_dlp(storage)
        status("Getting the video…")

        def progress(info):
            total = info.get("total_bytes") or info.get("total_bytes_estimate")
            if info["status"] == "downloading" and total:
                status(f"Downloading… {int(100 * info['downloaded_bytes'] / total)}%")

        log = Log()
        options = {
            "format": FORMATS,
            "format_sort": ["vcodec:h264", "res", "fps", "acodec:aac"],
            "outtmpl": os.path.join(folder, "%(title).80B.%(ext)s"),
            "noplaylist": True,
            "playlist_items": "1",
            "fixup": "never",
            # Without ffmpeg, yt-dlp only keeps video and audio as two files if told to carry on.
            # Failed downloads are then logged instead of raised.
            "ignoreerrors": "only_download",
            "logger": log,
            "cachedir": False,
            "noprogress": True,
            "progress_hooks": [progress],
        }
        with yt_dlp.YoutubeDL(options) as ydl:
            ydl.extract_info(link)
        return readable(log.failure) if log.failure else "OK"
    except Exception as error:
        print(f"Failed: {error!r}")
        return readable(error)
