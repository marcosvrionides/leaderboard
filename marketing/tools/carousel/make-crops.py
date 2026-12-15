# Cuts the four screenshot crops used by carousel.html from the raw phone screenshots
# (raw-shots.js and raw-comments.js). Each crop is 390 x 411 CSS px at 3x.
# Usage: python make-crops.py [raw dir] [dark|light]
#   dark (default) writes shot-1-board.png and so on; light writes shot-1-board-light.png.
import sys

import cv2
import numpy as np

RAW = sys.argv[1] if len(sys.argv) > 1 else "raw"
SUFFIX = "-light" if len(sys.argv) > 2 and sys.argv[2] == "light" else ""
H = 1233  # 411 CSS px at 3x


def crop(src, top_css):
    im = cv2.imread(f"{RAW}/{src}")
    out = im[top_css * 3 : top_css * 3 + H, 0:1170]
    assert out.shape[0] == H, src
    return out


def pad_top(src, pad_css):
    # Repeats the header's background above the page, so the page title sits clear
    # of the screenshot's top-left corner (which crosses into the previous slide).
    im = cv2.imread(f"{RAW}/{src}")
    top = np.repeat(im[0:1], pad_css * 3, axis=0)
    return np.vstack([top, im[0 : H - pad_css * 3]])


cv2.imwrite(f"shot-1-board{SUFFIX}.png", crop("board-full.png", 0))
cv2.imwrite(f"shot-2-add{SUFFIX}.png", crop("add-game.png", 24))
cv2.imwrite(f"shot-3-comments{SUFFIX}.png", crop("comments-full.png", 1650))
cv2.imwrite(f"shot-4-home{SUFFIX}.png", pad_top("home-full.png", 48))
print("crops written", SUFFIX or "(dark)")
