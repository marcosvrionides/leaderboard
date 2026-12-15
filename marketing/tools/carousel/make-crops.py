# Cuts the four screenshot crops used by carousel.html from the raw phone screenshots
# (raw-shots.js and raw-comments.js). Each crop is 390 x 411 CSS px at 3x.
# Usage: python make-crops.py   (run from the folder holding raw/)
import cv2
import numpy as np

H = 1233  # 411 CSS px at 3x


def crop(src, top_css):
    im = cv2.imread(src)
    out = im[top_css * 3 : top_css * 3 + H, 0:1170]
    assert out.shape[0] == H, src
    return out


def pad_top(src, pad_css):
    # Repeats the header's background above the page, so the page title sits clear
    # of the screenshot's top-left corner (which crosses into the previous slide).
    im = cv2.imread(src)
    top = np.repeat(im[0:1], pad_css * 3, axis=0)
    return np.vstack([top, im[0 : H - pad_css * 3]])


cv2.imwrite("shot-1-board.png", crop("raw/board-full.png", 0))
cv2.imwrite("shot-2-add.png", crop("raw/add-game.png", 24))
cv2.imwrite("shot-3-comments.png", crop("raw/comments-full.png", 1650))
cv2.imwrite("shot-4-home.png", pad_top("raw/home-full.png", 48))
print("crops written")
