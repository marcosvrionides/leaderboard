# Your action list

Tick these off in order. Times are rough. Anything marked **(me)** is something you
can ask me to do. Just say the word.

## This morning (about 1½ hours)

- [ ] **Look through the plan and media** (15 min). Start with `PLAN.md` and the
      `images/` and `videos/` folders. Tell me anything you'd like changed (wording,
      colours, which game to lead with).
- [ ] **Safety first on Railway** (10 min), before you bring in new users:
  - [ ] Postgres service → Volume: increase the size (it's 500 MB, about 116 MB used,
        and photos make it grow)
  - [ ] Postgres service → Backups: turn on scheduled backups
- [ ] **Create the social accounts** (20 min): Instagram, TikTok, YouTube (for
      Shorts), X, and a Facebook page (optional). Use the same handle everywhere if
      you can. Check availability for ideas like `leaderboards.app`,
      `playleaderboards` or `leaderboardsuk`.
  - [ ] Profile picture: `images/brand/profile-picture.png` (or the `-400` version)
  - [ ] Banner: `images/brand/banner-x.png` (X); `images/brand/banner-wide.png`
        (LinkedIn or Facebook)
  - [ ] Bio and link: see the top of `copy/captions.md`
- [ ] **First posts** (15 min):
  - [ ] TikTok, Instagram Reels and YouTube Shorts: `videos/video-1-how-it-works.mp4`
        with a trending sound added in the app
  - [ ] Instagram feed: `images/feed/post-7-how-it-works.png`
  - [ ] Captions are in `copy/captions.md`
- [ ] **Your own network** (15 min): send message 1 from `copy/outreach.md` to your
      group chats, and personally ask 3 friends to start a board for one of their
      *other* groups.
- [ ] **Print posters** (10 min): 5 × `posters/poster-pub.pdf` and
      3 × `posters/poster-office.pdf` (A4).

## This week

- [ ] **Visit 3 local pubs** with pool tables or dartboards, using script 2 in
      `copy/outreach.md`. Set up each pub's board first; **(me)** I can make a
      "Played a game? Scan to log it" poster for any board.
- [ ] **Post on r/SideProject** (`copy/reddit-and-forums.md`). Read the rules first.
- [ ] **Email 5 clubs or university societies** (template 6).
- [ ] **Keep posting:** 3 short videos a week, plus feed posts, following the
      calendar in `PLAN.md`.

## Switching on Pro (when you're ready; about 1 hour)

Do this in Stripe's **test mode** first. Nobody is charged until you swap to live
keys.

1. [ ] **Create a Stripe account** at stripe.com/gb (sole trader is fine). You'll
       need your bank details and ID for live mode, but not for test mode.
2. [ ] **Products → Add product** "Leaderboards Pro" with two **recurring** prices:
       **£3.99 monthly** and **£29 yearly**. Copy both price IDs (`price_…`).
3. [ ] **Settings → Billing → Customer portal:** turn it on and allow customers to
       cancel, update their payment method and see invoices. Save.
4. [ ] **Developers → Webhooks → Add endpoint:**
       `https://leaderboard-production-d833.up.railway.app/api/billing/webhook`
       with these events:
       `checkout.session.completed`, `customer.subscription.created`,
       `customer.subscription.updated`, `customer.subscription.deleted`.
       Copy the **signing secret** (`whsec_…`).
5. [ ] **Developers → API keys:** copy the **secret key** (`sk_test_…`).
6. [ ] **Check the photo cap** before switching on. In Railway → Postgres → Data →
       Query, run the query below. Any board listed over 100 keeps its photos, but
       can't add more on the free plan.

       select m.leaderboard_name, count(*) from match_photos p
       join matches m on m.id = p.match_id
       group by 1 order by 2 desc;

7. [ ] **Tell me "merge Pro into master"** **(me)**. Billing stays off after the merge,
       so nothing changes for anyone.
8. [ ] **Railway → `leaderboard` (backend) service → Variables:** add these yourself.
       Don't paste keys into chat.

       APP_BILLING_ENABLED=true
       STRIPE_SECRET_KEY=sk_test_…
       STRIPE_WEBHOOK_SECRET=whsec_…
       STRIPE_PRICE_MONTHLY=price_…
       STRIPE_PRICE_YEARLY=price_…

9. [ ] **Test purchase:** on a throwaway board, go to Manage → Upgrade to Pro, and pay
       with the test card `4242 4242 4242 4242` (any future date, any CVC). Check that
       the PRO badge appears, then try Branding, the TV QR code and CSV export. Then go
       to Manage → Leaderboards Pro → Manage subscription → cancel, and check that the
       board shows "Pro until …". **(me)** I can check the Railway logs for you.
10. [ ] **Before going live:** add Terms, Privacy and refund pages **(me, drafts)**,
        and a contact email.
11. [ ] **Go live:** repeat steps 2–5 in **live mode**, and swap the four Stripe
        variables in Railway for the live values.

## Weeks 2–4

Follow the calendar in `PLAN.md` (section 3). The big moments:

- **Week 2:** community posts, the LinkedIn office post, and directory listings
- **Week 3:** schedule the Product Hunt launch, DM 10 office teams, and run a
  Christmas cup
- **Week 4:** launch on Product Hunt (Tue–Thu, 8:01am UK) and Show HN, then a day-30
  review

## Things I couldn't do for you

- Post anywhere, create accounts, or check whether a handle or domain is free
- Test a real Stripe payment (this session can't reach Stripe, and I don't have keys)
- Give tax or legal advice. `PLAN.md` lists the questions to ask an accountant.

## Things I can build next (just ask)

- A first-visit landing section that turns visitors into board creators
- A "Start your own board" banner on shared boards
- A printable QR poster for any board, from Manage
- A simple stats page (new boards, active boards, games per week)
- Draft Terms, Privacy and refund pages
- A tip-jar link while Stripe is being set up
