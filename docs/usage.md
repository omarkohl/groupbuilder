# Usage

The app has three pages:

| Page             | For                                                        |
|------------------|------------------------------------------------------------|
| `/`              | Participants: answer the questions, see the own group      |
| `/admin`         | The organizer: settings, participants, groups (user `admin`) |
| `/present`       | The projector: QR code, all groups, timer (no login)      |

All pages work on phone and desktop, update automatically, and are in English
and German (the browser language decides; the EN/DE switch changes it).

The admin page shows the state of the event and the next step:

![Admin page](images/admin-overview.webp)

## 1. Prepare

In `/admin` → **Settings**, set the title, description, topics (the texts) and,
if you want, places for the groups (tables or rooms). To keep strangers out,
set a join code ("Make a code").

Optional: add the names of the participants (**Participants** → "Add names").
People then pick their name from the list. If "People can add their name" is
on, people can also type a new name.

![Settings](images/admin-settings.webp)

## 2. Collect answers

Share the participant link ("Copy participant link"). While the form is open,
`/present` also shows a QR code.

A person picks a name. After that, nobody else can pick it. The person gets a
personal link to change the answers later or on another device.

<p>
  <img src="images/participant-names.webp" alt="Pick a name" width="280">
  <img src="images/participant-form.webp" alt="The form" width="280">
</p>

To free a name, the person clicks "Not …? Free this name" (this deletes the
answers), or the admin uses "Free name" in the menu of the participant.

**Participants** shows all answers:

![Participants](images/admin-participants.webp)

When everybody has answered, turn off **Form open**.

## 3. At the event

Uncheck **Here** for people who did not come. They are left out of new groups.
"Here…" marks all people who did not answer as not here. A person who comes
late can be added to the current round (menu → "Add to round N").

## 4. Make groups

**Groups** → "Make groups". The server tries many groupings and shows the best
one with a score: broken "Avoid" wishes, language conflicts, met "Together"
wishes, preferred topics, pairs that met before. Click "Try again" for a
different one, then "Accept".

![A proposal](images/admin-proposal.webp)

Repeat for more rounds. Later rounds avoid repeated pairs and used topics.

## 5. Show the groups

Turn on **Groups visible**. Each participant sees the own group:

<img src="images/participant-group.webp" alt="The own group" width="280">

For the projector, open `/present` ("Present" on the admin page). It shows the
round of the running timer, or else the newest round.

![Projector](images/present.webp)

Keys on `/present`: arrows for other rounds, `Home` or "Back to now" to go
back (also automatic after 2 minutes), `f` for full screen.

## 6. Timer (optional)

In **Groups**, enter the minutes on the round card and click "Start timer".
Phones and the projector show the countdown and when the round ends. You can
pause, resume, add or remove minutes, and stop it. When you start the timer of
the next round, `/present` goes to that round.

![Groups with a timer](images/admin-groups.webp)

## Data

- **Settings** → "Download backup" saves everything in one JSON file.
  "Restore backup" loads it again.
- "Start a new event" keeps the names and settings, and deletes the answers and
  groups.
- **Groups** → "Download as CSV" and "Print" export the groups.
