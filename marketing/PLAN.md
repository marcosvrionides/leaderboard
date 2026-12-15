# Leaderboards: growth and money plan

> **Note (15 December):** the first set of images, videos and posters was removed.
> Where this plan names one (`post-*`, `video-*`, `story-*`, `poster-*`,
> `landscape-*`), use the Instagram carousel in `carousel/` for now, or ask Claude for
> something new.

**Constraints:** a budget of £0 (organic only), a UK audience covering friend groups,
offices, pubs and clubs, and the name "Leaderboards" kept for now.

The plan has two parts:

1. **Make money:** an optional **Leaderboards Pro** plan for each board, at
   **£3.99 a month or £29 a year**. It's already built on the branch
   `claude/stoic-darwin-irpqf6` and stays switched off until you connect Stripe.
   Everything that's free today stays free.
2. **Get users for free:** every board is shared in a group chat, and every member who
   sees one is a possible creator of the next board. So the marketing job is to plant
   boards in as many groups as possible, then let the share link do the rest. The
   tactics are short videos, the group chats you're already in, pubs and clubs in
   person, and a few honest launch posts.

Nothing in this plan is a forecast. The numbers are either arithmetic (fees and
prices) or targets for you to set and measure against.

---

## 1. Where Leaderboards stands

| | Leaderboards | Free apps (Foosey, eLadder, Rankat, Scored) | Office tools (PongUp) | League software (LeagueRepublic, LeagueLobster, Rackemapp) |
| --- | --- | --- | --- | --- |
| Price | Free (Pro later) | Free (some with ads) | Freemium | €16.50–€81.40/month (LeagueRepublic Gold), $9.95–$29.95/month (LeagueLobster) |
| Install needed | **No, it's a link** | App install | App or Slack | Web |
| Any game | **Yes** | Mostly one sport | Mostly table games | Leagues and fixtures |
| Social feed (photos, comments) | **Yes** | Rare | No | No |
| Seasons, knockouts, TV mode | **Yes** | Partly | TV, Slack | Fixtures and tables |

Sources: App Store listings for Foosey, eLadder and Rankat; AppGoblin for Scored;
AlternativeTo for PongUp; Capterra UK for LeagueRepublic and LeagueLobster;
rackemapp.com. Prices were checked during research and may have changed.

**Positioning in one line:** *Your group's leaderboard for any game. Free, no app,
just a link.*

**Don't compete with league software.** Pub and club leagues that run official
fixtures already use tools like Rackemapp or LeagueRepublic. Pitch Leaderboards as
the **social ladder**: regulars, club nights, the office, friends.

---

## 2. Money plan

### The model: Leaderboards Pro, per board

| Free (as today, forever) | Pro: £3.99/month or £29/year per board |
| --- | --- |
| Unlimited boards, players and games | Everything in Free |
| Elo, streaks, predictions, seasons, knockouts | **Your logo and accent colour** on the board and TV |
| Social feed: photos, comments, reactions | **Scan-to-play QR on the TV:** anyone in the room can add a game |
| TV mode, share previews, unlisted boards | **2,000 photos** (free boards keep 100 once Pro launches) |
| | **CSV export** of every game |

**Why this shape:**

- **Friend groups (most boards) never hit a paywall.** That protects the viral loop.
- **Pubs, clubs and offices are the ones who pay.** They care about their logo on the
  TV, the QR code (more games logged means more engagement in the venue) and keeping
  records. £3.99 is an easy yes for a venue and far below league software.
- **The yearly price (£29, about 40% off monthly) suits clubs,** which budget annually.

**The 100-photo cap only starts once Pro is switched on.** No board has to delete
anything. Today every board's photos are uncapped. When billing turns on, a free
board that already has more than 100 photos keeps them all but can't add more. Check
with the query in the action list how many boards that would affect before you switch
it on.

### What you'd keep from each payment (arithmetic, not a forecast)

Stripe UK fees are **1.5% + 20p** per standard UK card payment, and **Stripe Billing**
adds about **0.7%** for subscriptions. Check the current rates at
stripe.com/gb/pricing. Cards issued outside the UK cost more.

| Plan | Price | Stripe fees (approx.) | You keep (approx.) |
| --- | --- | --- | --- |
| Monthly | £3.99 | ≈ 29p | **≈ £3.70 a month** |
| Yearly | £29.00 | ≈ 84p | **≈ £28.16 a year** (≈ £2.35 a month) |

| Pro boards (all monthly) | 10 | 25 | 50 | 100 |
| --- | --- | --- | --- | --- |
| Approx. kept per month | £37 | £93 | £185 | £370 |

Compare these with your Railway bill. The first few Pro boards should cover hosting.

**Tax and admin (check with an accountant; this isn't advice):**

- UK trading allowance: over £1,000 of trading income in a tax year means registering
  for Self Assessment.
- The UK VAT registration threshold is £90,000 a year of turnover.
- Selling digital services to **EU consumers** can bring EU VAT duties from the first
  sale. The simplest start is **Stripe Tax**, or limiting checkout to UK customers at
  first.
- Before taking real money, the site needs **Terms, a Privacy Policy and a
  refund/cancellation policy**, and a contact email. Stripe asks for these too. I can
  draft them if you ask.

### Other ways to make money (later, in order of effort)

1. **Tip jar** ("Support Leaderboards" through Ko-fi or Buy Me a Coffee): an hour of
   work and no Stripe setup. A good stopgap this week.
2. **Venue pack:** for pubs, a Pro year plus printed QR posters and TV setup, sold in
   person for a one-off price.
3. **Local sponsorship:** a local business sponsors a pub or club's board ("League
   table sponsored by …"). Only once boards have real traffic.
4. **Office plan:** several boards, one invoice, company branding. Only if offices
   ask for it.

**Not recommended now: display ads.** At small traffic they earn very little, and
they make the product look cheap at the moment you're trying to get it shared.

### What's built (on the branch, switched off)

- **Stripe Checkout** for the subscription, and the **Stripe customer portal** to
  cancel, change card or see invoices
- **Signed webhooks** turn Pro on and off per board. Cancelling keeps Pro until the
  end of the paid period.
- **Pro features:** a logo upload (resized to 256px PNG), six accent colours that meet
  contrast rules in light and dark mode, a PRO badge, a TV QR code that opens
  "Add Game" directly, a 2,000-photo limit, and CSV export
- **A thank-you screen** after payment, which updates itself as soon as Pro switches on
- **Off by default:** nothing appears unless `APP_BILLING_ENABLED=true` *and* the
  Stripe keys and a price are set
- **Tested:** 72 backend tests, 49 frontend tests, a 32-step browser test with billing
  on (fake keys, simulated Stripe), and checks that nothing changes with billing off

**Not tested yet:** a real payment through Stripe. This session can't reach Stripe and
has no keys, so the first step is a **test-mode** purchase. It's in the action list.

---

## 3. Growth plan (organic, £0)

### The loop to feed

1. Someone creates a board.
2. They share it in a group chat; the share preview shows the leader.
3. Group members open it and log games.
4. Some of them start boards for their *other* groups.

Every tactic below aims to get step 1 to happen in more groups. Pubs, clubs and
offices count double: one venue puts the board in front of many people, and they're
the ones who'll pay.

### Audiences, channels and pitch

| Audience | Best channels | Pitch | Media to use |
| --- | --- | --- | --- |
| **Friend groups** | Your own WhatsApp groups, TikTok, Reels, Shorts, Reddit | "Finally settle who's best" | `video-1`, `post-1`, `post-7`, `story-*` |
| **Pubs** | Walk in with a poster, Instagram DMs, local Facebook groups | "A live pool or darts table for your regulars, on your TV" | `poster-pub`, `post-8-tv`, `landscape-2-tv` |
| **Offices** | LinkedIn, your own workplace, DMs to social committees | "Settle the office rivalry; run the Christmas cup" | `poster-office`, `landscape-1-hero`, `post-4-tournament` |
| **Clubs and societies** | Email (Students' Union society pages, club sites), Instagram | "A free ladder for club nights, with Elo and knockouts" | `post-6-any-game`, `post-4-tournament` |

### Content plan for TikTok, Reels and Shorts (3 posts a week)

Short and vertical. Relatable beats polished. Rotate these themes:

1. **Rivalry and banter:** "POV: you finally have proof you're better than your mate",
   or a screen recording of an Elo jump after an upset.
2. **How it works:** the two videos made for you, plus feature clips (Who'd win?, TV
   mode, knockouts).
3. **Real games:** film a real game with friends (with their OK) and end on the board
   updating.
4. **Venue stories:** a pub or club using it on the TV (with permission).
5. **Building in public:** "I built this because…", and new features as they ship.

Add a trending sound in the app when posting; the videos are silent on purpose.

### 30-day calendar (about 30–45 minutes a day)

| Week | Focus | Actions |
| --- | --- | --- |
| **1** | Foundations and your own network | Set up the accounts and profiles (profile picture, banners, bio). Share your boards in your own group chats, and ask 3 friends to start boards for their other groups. Post `video-1`, `post-7` and `post-1`. Post on r/SideProject. Print 5 pub and 3 office posters, and visit 3 local pubs with pool or darts. |
| **2** | Communities | Post `video-2`, `post-2` and `post-3`, plus 1 real-game video. Post on r/pool or r/Darts if the rules allow, and r/webdev (Showoff Saturday). Write the LinkedIn office post. Email 5 clubs or societies. List on AlternativeTo, SaaSHub and Indie Hackers. Follow up the pubs. |
| **3** | Launch prep and venues | Post `post-4` and `post-8`, plus 1 real-game video. Use your Product Hunt account daily and schedule the launch. DM 10 office social or People teams. Run your own Christmas cup and film it. *If Pro is tested:* create a `CLUBTRIAL` promotion code. |
| **4** | Launch | Launch on Product Hunt (Tue–Thu, 8:01am UK), then Show HN the same or next day. Post `post-5` and `post-6`, plus the launch-day story. Go back to venues with the Pro offer if it's live. **Day 30 review:** what worked, what didn't, and what to do next. |

### What to measure

The site has no analytics yet, so measure from the database and logs (I can build a
simple stats page if you ask):

- **New boards per week:** the main number
- **Active boards:** boards with at least one game in the last 7 days
- **Games logged per week**
- **Share link opens:** `/share/` requests in the backend logs
- **Pubs, clubs and offices using it:** count by hand
- **Pro boards** (once live)

**Targets for the first 30 days** (your choice; these are suggestions, not
predictions): 30 new boards, 10 active boards, 3 venues (pubs, clubs or offices) using
it, and your first Pro board within a week of switching billing on.

### Product changes that would help growth (I can build these, just ask)

1. **A first-visit landing section.** Someone arriving from TikTok sees a list of
   other people's boards. A short "Make your group's leaderboard" hero with the three
   steps would turn more visitors into creators.
2. **A "Start your own" banner** on shared boards, for visitors who aren't in that
   group.
3. **A printable QR poster for any board** (free), from Manage.
4. **A simple stats page** for the metrics above.
5. **Terms, Privacy and refund pages:** needed before taking real money.

---

## 4. Name ideas

**Recommendation: keep "Leaderboards" for the launch.** It says exactly what it is,
and you already have the domain and share previews working. It's a generic word,
though, so it's hard to own in search and hard to trademark. If you rename later,
these are worth checking:

| Name | Why |
| --- | --- |
| **Bragboard** | Playful; says "bragging rights" |
| **Settled** | Matches the main pitch: "settle it" |
| **Rivalboard** | About rivalries, which is the emotional hook |
| **Who's Top** | Plain, British-sounding, says what it does |
| **Top Dog** | Friendly and memorable |
| **Podium** | Matches the logo mark |
| **Scoreline** | Sporty and neutral |

**Before switching,** check the `.com` or `.co.uk` domain, the Instagram and TikTok
handles, and a trademark search at the UK IPO (gov.uk "search for a trade mark"). I
haven't checked whether any of these are available.

---

## 5. Content rules (keep the account safe)

- **No made-up reviews, testimonials or user counts.** All the media uses fictional
  demo data, clearly from a demo board.
- **No trademarks in visuals:** FIFA, Mario Kart, EA, Nintendo and so on. Captions can
  name a game people play, but never use their logos.
- **Real people only with permission,** especially in pubs and offices.
- **Disclose that you made it** whenever you post in communities.
- **Don't ask for upvotes** on Product Hunt, Reddit or Hacker News.
