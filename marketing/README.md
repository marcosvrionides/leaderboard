# Marketing kit

Everything for promoting Leaderboards and switching on Leaderboards Pro.

| File or folder | What's in it |
| --- | --- |
| `ACTIONS.md` | Your checklist, in order (the sprint board is the short version) |
| `PLAN.md` | The growth and money plan: pricing, Stripe, channels, 30-day calendar, metrics, name ideas |
| `carousel/` | **The Instagram carousel:** 4 slides (1080×1350) that run into each other, in `dark/` and `light/` versions. Post one set, in order |
| `copy/captions.md` | The carousel caption, bios and hashtag sets |
| `copy/outreach.md` | Messages for group chats, pubs, offices, clubs and societies |
| `copy/reddit-and-forums.md` | Reddit, Hacker News and directory drafts, with the rules to follow |
| `copy/product-hunt.md` | The Product Hunt listing, maker comment and launch-day checklist |
| `images/brand/` | Profile picture (1080 and 400), X banner (1500×500), wide banner (1584×396) |
| `tools/` | The scripts that made the carousel and the demo data |

The first set of images, videos and posters was removed on 15 December. Where
`PLAN.md` or the copy names one of them, use the carousel for now, or ask Claude for
something new.

**About the demo data:** the boards, players, scores and photos in the carousel are
made up for a local demo ("Thursday Pool Club" and others), and the photos are drawn
illustrations. They aren't real users or real results.

## Regenerating the carousel

The scripts expect a scratch folder holding a `fonts/` folder (Bebas Neue and DM Sans
from Google Fonts) next to `tools/carousel/`, and a local backend and frontend:

1. Seed an empty local database with `tools/demo-seed.js`. Its photos come from
   `tools/make_demo_photos.py`.
2. Take the phone screenshots with `tools/carousel/raw-shots.js` and
   `tools/carousel/raw-comments.js`. Add `light` for the light version, and save it
   to its own folder (for example `raw-light/`).
3. Cut the four crops with `tools/carousel/make-crops.py` (`raw-light light` for the
   light version).
4. Render the slides with `tools/carousel/render.js <outdir> [dark|light]`, which
   reads `carousel.html`. The angle, card size and captions are set at the top of its
   script.
