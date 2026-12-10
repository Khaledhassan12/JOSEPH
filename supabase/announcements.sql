-- Joseph's messages: what the app can be told without a new release.
--
-- Run in the project's SQL editor once, in this order. Written by the
-- maintainer in the dashboard; read by the app with the publishable key that
-- ships in the APK (AnnouncementSource). RLS is on and the only policy is
-- SELECT, so that key can read the messages and cannot write one.

create table if not exists public.announcements (
  id                uuid primary key default gen_random_uuid(),
  slug              text        not null unique,
  severity          text        not null default 'info'
                      check (severity in ('info', 'notice', 'warning', 'critical')),
  title_en          text        not null check (length(title_en) between 1 and 120),
  body_en           text        not null check (length(body_en) between 1 and 2000),
  title_ar          text        not null check (length(title_ar) between 1 and 120),
  body_ar           text        not null check (length(body_ar) between 1 and 2000),
  min_version_code  integer     not null default 0 check (min_version_code >= 0),
  max_version_code  integer     check (max_version_code is null or max_version_code >= min_version_code),
  published         boolean     not null default false,
  publish_at        timestamptz not null default now(),
  expires_at        timestamptz,
  image_path        text,
  created_at        timestamptz not null default now(),
  updated_at        timestamptz not null default now(),
  constraint announcements_window check (expires_at is null or expires_at > publish_at),
  constraint announcements_image_path_check check (
    image_path is null
    or (length(image_path) between 1 and 200 and image_path ~ '^[A-Za-z0-9][A-Za-z0-9._/-]*$')
  )
);

comment on table public.announcements is
  'In-app messages for Joseph. Bilingual (English + Arabic), version-scoped, expiring. Read-only to the app.';

comment on column public.announcements.slug is
  'Stable identifier the app uses to tell one announcement from another across edits.';
comment on column public.announcements.min_version_code is
  'Lowest versionCode that should see it (jemrecVersionCode: MAJOR*10000+MINOR*100+PATCH).';
comment on column public.announcements.max_version_code is
  'Highest versionCode that should see it, or null for every newer version.';
comment on column public.announcements.image_path is
  'Object name in the public announcements bucket: the picture the message carries, 1 MB at most.';

create index if not exists announcements_live_idx
  on public.announcements (publish_at desc)
  where published;

alter table public.announcements enable row level security;

revoke all on table public.announcements from anon, authenticated;
grant select on table public.announcements to anon, authenticated;

drop policy if exists announcements_read_live on public.announcements;
create policy announcements_read_live
  on public.announcements
  for select
  to anon, authenticated
  using (
    published
    and publish_at <= now()
    and (expires_at is null or expires_at > now())
  );

create or replace function public.announcements_touch_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at := now();
  return new;
end;
$$;

drop trigger if exists announcements_touch on public.announcements;
create trigger announcements_touch
  before update on public.announcements
  for each row execute function public.announcements_touch_updated_at();

-- The pictures a message may carry: a public bucket, so the shade can draw one
-- without a key, with the size the app enforces (1 MB) and the three formats
-- a phone draws.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('announcements', 'announcements', true, 1048576, array['image/png', 'image/jpeg', 'image/webp'])
on conflict (id) do update
  set public = true,
      file_size_limit = 1048576,
      allowed_mime_types = array['image/png', 'image/jpeg', 'image/webp'];
