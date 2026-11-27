#!/usr/bin/env python3
"""Builds the assets/ folder (logo, music, sound effects, game art, screenshots, Google Play
graphics) for the promo video and the store listing.

Everything comes from the game itself: the art is drawn by the app's own code
(AssetExporter, a Robolectric "test" that is skipped unless ASSET_OUT is set), the screenshots
are the ones the UI tests take, and the audio is res/raw (made by generate_music.py and
generate_sfx.py). Needs numpy-free Python 3 with Pillow, ffmpeg (libmp3lame), and the Android
build set up as in docs/HANDOFF.md.

    python3 tools/export_assets.py            # runs the exporter and the UI tests, then builds assets/
    python3 tools/export_assets.py --export DIR --shots DIR   # reuse an earlier run
"""
import argparse
import os
import shutil
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
OUT = os.path.join(ROOT, "assets")
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")
FONT = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"

# Play listing screenshots: (file, caption). "island:" ones come from the exported showcase island.
PLAY_SHOTS = [
    ("island:island_day_default.png", "放下手機，小島就會長大"),
    ("3_running.png", "專注計時，完成就拿金幣和經驗"),
    ("7_shield.png", "封印分心 App，打開就提醒你"),
    ("8_shop.png", "上百款像素建築，蓋出你的島"),
    ("5e_today_quests.png", "每日任務、連續天數、月通行證"),
    ("17_stalls.png", "專注累積攤位進度，開店賺金幣"),
    ("16_level_up.png", "升級就有獎勵，一路到 Lv100"),
    ("island:island_late_night_default.png", "清晨到深夜，島的樣貌都不一樣"),
]
# UI-test screenshots that only admins (or the test tools) ever see: left out.
ADMIN_ONLY = {"16f3_admin_feedback.png", "16f4_admin_crashes.png", "9e_settings_level.png"}

MUSIC = {
    "bgm_title": "標題（登入、第一次開啟、故事）",
    "bgm_island": "島嶼・白天",
    "bgm_night": "島嶼・夜晚與深夜",
    "bgm_focus": "專注",
    "bgm_shop": "商店",
}


def run(cmd, **kw):
    print("$", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True, **kw)


def gradle_export(export_dir, shots_dir):
    env = dict(os.environ, ASSET_OUT=export_dir, SCREENSHOT_DIR=shots_dir)
    run(["./gradlew", "--no-daemon", "-q", ":app:testDebugUnitTest"], cwd=ROOT, env=env)


def font(size):
    return ImageFont.truetype(FONT, size)


# ---- audio --------------------------------------------------------------------------------

def audio():
    music = os.path.join(OUT, "audio", "music")
    sfx = os.path.join(OUT, "audio", "sfx")
    os.makedirs(music, exist_ok=True)
    os.makedirs(sfx, exist_ok=True)
    for name in sorted(os.listdir(RAW)):
        src = os.path.join(RAW, name)
        base, ext = os.path.splitext(name)
        if ext != ".ogg":
            continue
        if base.startswith("bgm_"):
            shutil.copy(src, os.path.join(music, name))
            run(["ffmpeg", "-y", "-loglevel", "error", "-i", src, "-c:a", "libmp3lame", "-b:a", "192k", os.path.join(music, base + ".mp3")])
            # About two minutes of the loop, for laying under a video (the tracks loop seamlessly).
            run(["ffmpeg", "-y", "-loglevel", "error", "-stream_loop", "-1", "-i", src, "-t", "120",
                 "-af", "afade=t=out:st=117:d=3", "-c:a", "libmp3lame", "-b:a", "192k", os.path.join(music, base + "_2min.mp3")])
        elif base.startswith("sfx_"):
            shutil.copy(src, os.path.join(sfx, name))
            run(["ffmpeg", "-y", "-loglevel", "error", "-i", src, "-ar", "44100", os.path.join(sfx, base + ".wav")])


# ---- Google Play graphics ----------------------------------------------------------------

def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width, im.height), radius, fill=255)
    out = Image.new("RGBA", im.size)
    out.paste(im, (0, 0), mask)
    return out


def gradient(size, top, bottom):
    w, h = size
    g = Image.new("RGB", (1, h))
    for y in range(h):
        t = y / max(1, h - 1)
        g.putpixel((0, y), tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    return g.resize(size)


def centered(draw, y, text, f, fill, width):
    w = draw.textlength(text, font=f)
    draw.text(((width - w) / 2, y), text, font=f, fill=fill)


def feature_graphic(export_dir, dest):
    """1024×500: the showcase island across the whole picture, the icon and the name on the left."""
    W, H = 1024, 500
    island = Image.open(os.path.join(export_dir, "images", "island", "island_dawn_default.png")).convert("RGB")
    # A band of the map below the status bar and its buttons, above the bottom bar.
    iw, ih = island.size
    band = int(iw * H / W)
    top = int(ih * 0.43)
    crop = island.crop((0, top, iw, top + band)).resize((W, H), Image.LANCZOS)
    canvas = crop.convert("RGBA")
    # Fade the left side into the night-blue panel behind the words.
    shade = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(shade)
    for x in range(W):
        a = 240 if x < 380 else int(240 * max(0, 1 - (x - 380) / 260))
        d.line([(x, 0), (x, H)], fill=(18, 44, 78, a))
    canvas = Image.alpha_composite(canvas, shade)
    icon = Image.open(os.path.join(export_dir, "logo", "icon-round-1024.png")).convert("RGBA").resize((150, 150), Image.LANCZOS)
    canvas.alpha_composite(icon, (56, 70))
    d = ImageDraw.Draw(canvas)
    d.text((56, 240), "孤島求生", font=font(84), fill=(255, 244, 214))
    d.text((60, 345), "專注養島", font=font(44), fill=(255, 207, 77))
    d.text((60, 410), "放下手機去專注，你的像素小島就會長大", font=font(24), fill=(230, 236, 245))
    canvas.convert("RGB").save(dest, optimize=True)


def play_screenshot(src, caption, dest, size=(1080, 1920)):
    """A phone screenshot on a branded background with a caption on top (Play: 9:16)."""
    W, H = size
    bg = gradient(size, (255, 236, 196), (255, 214, 150)).convert("RGBA")
    d = ImageDraw.Draw(bg)
    centered(d, 92, caption, font(64), (66, 42, 16), W)
    shot = Image.open(src).convert("RGB")
    top, bottom = 250, 60
    scale = (H - top - bottom) / shot.height
    shot = shot.resize((int(shot.width * scale), H - top - bottom), Image.LANCZOS)
    shot = rounded(shot, 36)
    shadow = Image.new("RGBA", (shot.width + 60, shot.height + 60), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((30, 36, 30 + shot.width, 36 + shot.height), 36, fill=(80, 50, 10, 90))
    shadow = shadow.filter(ImageFilter.GaussianBlur(14))
    x = (W - shot.width) // 2
    bg.alpha_composite(shadow, (x - 30, top - 30))
    bg.alpha_composite(shot, (x, top))
    bg.convert("RGB").save(dest, optimize=True)


def google_play(export_dir, shots_dir):
    play = os.path.join(OUT, "google-play")
    os.makedirs(os.path.join(play, "phone-screenshots"), exist_ok=True)
    shutil.copy(os.path.join(export_dir, "logo", "icon-512-google-play.png"), os.path.join(play, "icon-512.png"))
    feature_graphic(export_dir, os.path.join(play, "feature-graphic-1024x500.png"))
    for i, (name, caption) in enumerate(PLAY_SHOTS, 1):
        src = os.path.join(export_dir, "images", "island", name[7:]) if name.startswith("island:") else os.path.join(shots_dir, name)
        play_screenshot(src, caption, os.path.join(play, "phone-screenshots", f"{i:02d}.png"))
    tablet = os.path.join(play, "tablet-screenshots")
    os.makedirs(tablet, exist_ok=True)
    for name in sorted(os.listdir(shots_dir)):
        if name.startswith("tablet_"):
            shutil.copy(os.path.join(shots_dir, name), os.path.join(tablet, name[len("tablet_"):]))


# ---- art and screenshots -----------------------------------------------------------------

def copy_tree(src, dst):
    if os.path.exists(dst):
        shutil.rmtree(dst)
    shutil.copytree(src, dst)


def screenshots(shots_dir):
    groups = {"dark_": "dark-theme", "tabletp_": "tablet-portrait", "tablet_": "tablet", "en_": "english", "large_": "large-text"}
    root = os.path.join(OUT, "screenshots")
    if os.path.exists(root):
        shutil.rmtree(root)
    for name in sorted(os.listdir(shots_dir)):
        if not name.endswith(".png") or name in ADMIN_ONLY:
            continue
        folder, file = "phone", name
        for prefix, g in groups.items():
            if name.startswith(prefix):
                folder, file = g, name[len(prefix):]
                break
        os.makedirs(os.path.join(root, folder), exist_ok=True)
        shutil.copy(os.path.join(shots_dir, name), os.path.join(root, folder, file))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--export", help="an earlier AssetExporter output (ASSET_OUT)")
    ap.add_argument("--shots", help="an earlier UI-test screenshot folder (SCREENSHOT_DIR)")
    a = ap.parse_args()
    tmp = tempfile.mkdtemp(prefix="assets-")
    export_dir = a.export or os.path.join(tmp, "export")
    shots_dir = a.shots or os.path.join(tmp, "shots")
    if not (a.export and a.shots):
        os.makedirs(export_dir, exist_ok=True)
        os.makedirs(shots_dir, exist_ok=True)
        gradle_export(export_dir, shots_dir)
    os.makedirs(OUT, exist_ok=True)
    copy_tree(os.path.join(export_dir, "logo"), os.path.join(OUT, "logo"))
    copy_tree(os.path.join(export_dir, "images"), os.path.join(OUT, "images"))
    audio()
    screenshots(shots_dir)
    google_play(export_dir, shots_dir)
    print("done:", OUT)


if __name__ == "__main__":
    sys.exit(main())
