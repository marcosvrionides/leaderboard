# Reddit, Hacker News and directory drafts

## Rules first

- Read each subreddit's sidebar and rules before posting. Many ban self-promotion
  outright, or allow it only on certain days.
- Always say that you made it. Reddit users spot undisclosed promotion quickly,
  and it gets posts removed and accounts banned.
- Comment helpfully in the community for a week or two before your first post. New
  accounts that only post links get filtered.
- Reply to every comment within the first couple of hours.
- One subreddit a day at most, and never cross-post the same text.

---

## r/SideProject (self-promotion is welcome here)

**Title:** I built a free leaderboard for any game your group plays: Elo, seasons, knockouts, and a photo feed

**Body:**

> My friends and I have argued for years about who's best at pool and backgammon, so I
> built something to settle it.
>
> **Leaderboards** (https://leaderboards.vrionides.com) lets any group create a board,
> share the link in the group chat and log games from their phones. No app and no
> accounts: a board has a password, and anyone with the link can see the table.
>
> What it does:
> - Elo ratings (with an explainer on how they're calculated), plus ranking by wins
> - Form, streaks and movement since last week
> - "Who'd win?" odds between any two players
> - Seasons with past champions, and knockout tournaments
> - A feed: photos, comments and reactions on each result
> - TV mode for a pub or office screen
> - Share links with proper previews in WhatsApp and iMessage
>
> It's built with Spring Boot, React and Postgres, and hosted on Railway.
>
> It's free. I'm planning an optional paid tier for pubs, offices and clubs (logo,
> colours, a QR code on the TV screen, more photos, CSV export), and everything that's
> free now will stay free.
>
> I'd love feedback, especially: what's confusing the first time you open it, and
> which game you'd use it for.

---

## r/webdev: Showoff Saturday only

Post on a **Saturday**. Use the same body as above, but focus on the build: the
Elo implementation (computed on the client and mirrored on the server), Open Graph
share previews, the photo pipeline (resized to 1280px, EXIF/GPS stripped), and TV
mode's auto-sizing rows.

---

## r/pool and r/Darts

Check the rules first. If promotion isn't allowed, skip these, or ask the mods by
modmail whether a "free tool I made, feedback wanted" post is OK.

**Title (pool):** Made a free Elo ladder for our weekly pool night. Would love feedback from league players

**Body:**

> We play every week and were keeping score in a notes app, so I made a simple web app
> for it. You log frames from your phone; it keeps Elo ratings, streaks and a season
> table, and it can show the table on a TV by the pool table.
>
> It isn't a replacement for proper league software like Rackemapp or LeagueRepublic.
> It's more for the social side: the house ladder, a pub's regulars, or friends.
>
> Free, no app: https://leaderboards.vrionides.com
>
> What would make it useful for your pub or club?

For **r/Darts**, change "frames" to "legs" and "pool table" to "oche".

---

## r/tabletennis (office angle)

**Title:** Built a free ladder for our office table tennis: Elo, knockouts, TV mode

**Body:**

> Our office table had a whiteboard ladder that nobody updated. I made a web app instead:
> log a game in a few seconds, and it keeps Elo ratings and form, runs knockout cups,
> and shows the live table on a TV. Free, no sign-up:
> https://leaderboards.vrionides.com. Feedback welcome, especially from clubs.

---

## Hacker News: Show HN

Post on a weekday morning, US time (early afternoon in the UK). Keep it plain; HN
dislikes marketing language.

**Title:** Show HN: Leaderboards – Elo ladders for any game, shared by a link

**Text:**

> I built this to settle arguments in my friend group. Create a board, share the link,
> and log games from your phone. It computes Elo (client-side, mirrored server-side for
> share previews), streaks, "who'd win" odds, seasons and knockout brackets, and has a
> TV mode and a photo/comment feed per match.
>
> There are no accounts: each board has a password for writes, and reads are public by
> link (boards can be unlisted). Stack: Spring Boot, React, Postgres, on Railway.
>
> Happy to talk about the Elo choices (K-factor, multi-player games) or anything else.

---

## Directories (free listings)

| Site | Notes |
| --- | --- |
| AlternativeTo | List it as an alternative to eLadder, Foosey, Rankat and PongUp. Category: Sports / Games |
| Product Hunt | See `product-hunt.md` |
| Indie Hackers | A "Show IH" post, then build-in-public updates |
| BetaList | Free listing has a waiting time |
| SaaSHub | Free listing |

Use the same short description everywhere:

> Free leaderboards for any game. Log games from a link, with Elo ratings, streaks,
> seasons, knockouts, a photo feed and TV mode. No app, no sign-up.
