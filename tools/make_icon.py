"""生成启动图标 res/drawable/ic_launcher.png（需要 Pillow，Windows 微软雅黑字体）。"""
from PIL import Image, ImageDraw, ImageFont
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
S = 192
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle([0, 0, S - 1, S - 1], radius=40, fill=(7, 193, 96, 255))
fp = r"C:\Windows\Fonts\msyhbd.ttc"
if not os.path.exists(fp):
    fp = r"C:\Windows\Fonts\msyh.ttc"
font = ImageFont.truetype(fp, 80)
text = "大字"
bbox = d.textbbox((0, 0), text, font=font)
w = bbox[2] - bbox[0]
h = bbox[3] - bbox[1]
d.text(((S - w) / 2 - bbox[0], (S - h) / 2 - bbox[1]), text, font=font, fill=(255, 255, 255, 255))
out_dir = os.path.join(ROOT, "res", "drawable")
os.makedirs(out_dir, exist_ok=True)
img.save(os.path.join(out_dir, "ic_launcher.png"))
print("icon ok")