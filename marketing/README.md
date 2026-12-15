# Marketing kit

Everything for promoting Leaderboards and switching on Leaderboards Pro.

| File or folder | What's in it |
| --- | --- |
| `ACTIONS.md` | **Start here.** Your checklist, in order |
| `PLAN.md` | The growth and money plan: pricing, Stripe, channels, 30-day calendar, metrics, name ideas |
| `copy/captions.md` | Captions and hashtags for every image and video, plus bios |
| `copy/outreach.md` | Messages for group chats, pubs, offices, clubs and societies |
| `copy/reddit-and-forums.md` | Reddit, Hacker News and directory drafts, with the rules to follow |
| `copy/product-hunt.md` | The Product Hunt listing, maker comment and launch-day checklist |
| `images/feed/` | 8 Instagram/Facebook posts (1080×1350) |
| `images/stories/` | 3 stories (1080×1920) |
| `images/landscape/` | 3 link-post images for X, LinkedIn and Facebook (1200×675) |
| `images/brand/` | Profile picture (1080 and 400), X banner (1500×500), wide banner (1584×396) |
| `images/product-hunt/` | 4 gallery images (1270×760) and a 240×240 thumbnail |
| `posters/` | A4 posters as print-ready PDF and PNG: pub and office. `poster-board-example` only shows the style: its QR code points to the demo board, which doesn't exist on the live site. Ask me for one for a real board |
| `videos/` | A 19s app walkthrough and a 12s teaser (1080×1920, silent; add a sound when posting) |
| `screenshots/` | Raw app screenshots: phone, desktop, TV, and Pro |
| `tools/` | The scripts that made all of this, so it can be regenerated |

**About the demo data:** the boards, players, scores and photos in the media are made
up for a local demo ("Thursday Pool Club" and others) and drawn as illustrations. They
aren't real users or real results.

## Regenerating the media

The scripts in `tools/` expect a scratch folder holding a `fonts/` folder (Bebas Neue
and DM Sans from Google Fonts), a `shots/` folder of screenshots, and a local
backend and frontend:

1. Seed an empty local database with `demo-seed.js`. The photos come from
   `make_demo_photos.py`.
2. Take screenshots with `shots-demo.js`.
3. Render images with `render-media.js`, which reads `media.html`, where each frame is
   defined.
4. Record with `record-video.js`, then assemble with `build-video.py` and
   `build-teaser.py` (these need `imageio-ffmpeg`).
