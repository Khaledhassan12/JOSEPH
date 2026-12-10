# Joseph's messages

What the app reads to tell you something without a new release being installed.

The database is a Supabase project on the **free plan**, so it costs nothing and
nothing in it can bill: no card is on the account. It is `joseph-messages`
(ref `wrxgrwwvficokwfegzgc`), one table and one storage bucket, and the app can
only read.

## Publishing a message

Table Editor → `announcements` → Insert row:

| Column | What it is |
| --- | --- |
| `slug` | The message's name for good, lowercase letters, digits and dashes (`1-18-is-out`). Editing a message keeps its slug; the app notices the edit by the row's `updated_at`. |
| `severity` | `info`, `notice`, `warning` or `critical`. `warning` and `critical` go to the phone's *Important messages* channel, which is allowed to make a sound; the other two go to *Messages*. |
| `title_en`, `body_en` | The message in English. Both required, 120 and 2000 characters. |
| `title_ar`, `body_ar` | The same message in Arabic. Both required: a message missing either language is not shown at all. |
| `min_version_code` | The oldest version that should hear it. `11706` is 1.17.6, `11800` is 1.18.0 (MAJOR × 10000 + MINOR × 100 + PATCH). `0` means every version. |
| `max_version_code` | Optional ceiling, or empty for "and every version after". |
| `published` | Off while it is being written. On is what makes it reach phones. |
| `publish_at` | When it starts being shown. Leave `now()` unless it is meant to wait. |
| `expires_at` | When it stops being true, or empty for a message with no end. |
| `image_path` | Optional picture: the object's name in the `announcements` bucket, e.g. `1-18/cover.png`. |

A published message reaches a phone within about fifteen minutes of the app's
next background look, or the next time Joseph is opened with the look due. It
is announced **once**: a look that finds the same message again says nothing.
Editing the row (and so its `updated_at`) announces the edited message again.

## Pictures

Storage → `announcements`, a **public** bucket: an object in it is served to
anyone with its address, which is what a picture in a notification needs, and
what the app downloads it from.

- **1 MB at most.** The bucket refuses a bigger object, and the app refuses to
  keep one, so a picture over the limit is a message without a picture rather
  than a full phone.
- PNG, JPEG or WebP.
- The app downloads a message's picture once, keeps it in the app's own files,
  shows it in the notification (large icon, and the picture itself when the
  notice is pulled open) and in the sheet the notice opens. The picture is
  deleted when its message expires or is unpublished.

## What the app may do

`select` only, and only what the policy allows: rows that are `published`, due
(`publish_at <= now()`) and not expired. The publishable key in the APK can do
nothing else - an insert or a delete from the app is refused by the database
(verified 2026-12-10: `permission denied for table announcements`).

## The free plan's one trap

A free project **pauses after a week with no activity**, and a paused project
answers nothing. The app treats that as a failed look: it keeps the last copy it
had, shows no new messages, and says nothing to the user about it. Open the
dashboard once a week (any page) to keep the project awake, or a message written
after a pause reaches nobody until it is resumed.
